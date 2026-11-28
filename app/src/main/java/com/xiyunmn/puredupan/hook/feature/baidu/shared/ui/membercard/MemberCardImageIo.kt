package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.membercard

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.xiyunmn.puredupan.hook.core.XposedCompat

internal object MemberCardImageIo {
    private const val MAX_BITMAP_SIDE = 4096
    private val KNOWN_IMAGE_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif",
    )

    fun decodeSampledBitmap(
        resolver: ContentResolver,
        uri: Uri,
        targetWidth: Int,
        targetHeight: Int,
    ): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }
        if (options.outWidth <= 0 || options.outHeight <= 0) return null
        val orientation = readExifOrientation(resolver, uri)
        val swapped = orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
            orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
            orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
            orientation == ExifInterface.ORIENTATION_TRANSVERSE
        val reqWidth = if (swapped) targetHeight else targetWidth
        val reqHeight = if (swapped) targetWidth else targetHeight
        options.inSampleSize = calculateInSampleSize(
            options.outWidth,
            options.outHeight,
            reqWidth,
            reqHeight,
        )
        options.inJustDecodeBounds = false
        options.inPreferredConfig = Bitmap.Config.ARGB_8888
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: return null
        return applyExifOrientation(decoded, orientation)
    }

    fun loadOriginalBackgroundPreviewBitmap(
        context: Context,
        uriString: String,
        logTag: String,
    ): Bitmap? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        val resolver = context.contentResolver ?: return null
        val metrics = context.resources.displayMetrics
        val targetWidth = (metrics.widthPixels * 2).coerceAtMost(2400).coerceAtLeast(720)
        val targetHeight = (metrics.heightPixels * 2).coerceAtMost(2400).coerceAtLeast(720)
        return try {
            decodeSampledBitmap(resolver, uri, targetWidth, targetHeight)
        } catch (e: Exception) {
            XposedCompat.logW("[$logTag] load original background preview failed: ${e.message}")
            null
        }
    }

    fun writeOriginalBackgroundToAlbum(
        context: Context,
        uriString: String,
    ): Boolean {
        val resolver = context.contentResolver ?: return false
        val sourceUri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val bitmap = decodeSampledBitmap(resolver, sourceUri, MAX_BITMAP_SIDE, MAX_BITMAP_SIDE)
                ?: return false
            return try {
                writeLegacyBitmapToAlbum(resolver, bitmap)
            } finally {
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        }

        val mimeType = resolver.getType(sourceUri)
            ?.takeIf { it.startsWith("image/", ignoreCase = true) }
            ?: "image/jpeg"
        val displayName = queryDisplayName(resolver, sourceUri)
            ?.let { ensureImageExtension(it, mimeType) }
            ?: "member_card_background_${System.currentTimeMillis()}.${extensionForMimeType(mimeType)}"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PureDuPan")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val targetUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        return try {
            val saved = resolver.openInputStream(sourceUri)?.use { input ->
                resolver.openOutputStream(targetUri)?.use { output ->
                    input.copyTo(output)
                }
            } != null
            if (saved) {
                resolver.update(
                    targetUri,
                    ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                    null,
                    null,
                )
            } else {
                runCatching { resolver.delete(targetUri, null, null) }
            }
            saved
        } catch (e: Exception) {
            runCatching { resolver.delete(targetUri, null, null) }
            throw e
        }
    }

    private fun readExifOrientation(resolver: ContentResolver, uri: Uri): Int =
        runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        return runCatching {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap && !bitmap.isRecycled) bitmap.recycle()
            rotated
        }.getOrDefault(bitmap)
    }

    private fun queryDisplayName(
        resolver: ContentResolver,
        uri: Uri,
    ): String? {
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index < 0) null else cursor.getString(index)
            }
        }.getOrNull()
            ?.replace('/', '_')
            ?.replace('\\', '_')
            ?.takeIf { it.isNotBlank() }
    }

    private fun ensureImageExtension(
        displayName: String,
        mimeType: String,
    ): String {
        val ext = displayName.substringAfterLast('.', "").lowercase()
        return if (ext in KNOWN_IMAGE_EXTENSIONS) {
            displayName
        } else {
            "$displayName.${extensionForMimeType(mimeType)}"
        }
    }

    private fun extensionForMimeType(mimeType: String): String {
        return MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "jpg"
    }

    private fun writeLegacyBitmapToAlbum(
        resolver: ContentResolver,
        bitmap: Bitmap,
    ): Boolean {
        val fileName = "member_card_background_${System.currentTimeMillis()}.jpg"
        val nowSeconds = System.currentTimeMillis() / 1000
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.DATE_ADDED, nowSeconds)
            put(MediaStore.Images.Media.DATE_MODIFIED, nowSeconds)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        return try {
            val saved = resolver.openOutputStream(uri)?.use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream)
            } == true
            if (!saved) {
                runCatching { resolver.delete(uri, null, null) }
            }
            saved
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }

    internal fun calculateInSampleSize(
        sourceWidth: Int,
        sourceHeight: Int,
        targetWidth: Int,
        targetHeight: Int,
    ): Int {
        val safeTargetW = targetWidth.coerceAtLeast(1)
        val safeTargetH = targetHeight.coerceAtLeast(1)
        var sampleSize = 1
        while (
            (sourceWidth / (sampleSize * 2) >= safeTargetW &&
                sourceHeight / (sampleSize * 2) >= safeTargetH) ||
            sourceWidth / sampleSize > MAX_BITMAP_SIDE ||
            sourceHeight / sampleSize > MAX_BITMAP_SIDE
        ) {
            val next = sampleSize * 2
            if (next <= 0) break
            sampleSize = next
        }
        return sampleSize.coerceAtLeast(1)
    }
}
