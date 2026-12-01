package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.membercard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import android.widget.Toast
import com.xiyunmn.puredupan.hook.config.SettingsSnapshot
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.ui.UiText
import com.xiyunmn.puredupan.hook.ui.settings.MemberCardBackgroundSelectionState
import java.lang.ref.WeakReference
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.max

/** 每个宿主 Hook 独立持有位图弱缓存与后台异步渲染管线，避免在 OnPreDraw 主线程阻塞 I/O 与模糊计算。 */
internal class MemberCardBackgroundRenderer(private val logTag: String) {
    private data class AppliedBackground(
        val key: String,
        val bitmap: Bitmap,
    )

    private val appliedBackgrounds = Collections.synchronizedMap(WeakHashMap<ImageView, AppliedBackground>())
    private val pendingKeys = Collections.synchronizedMap(WeakHashMap<ImageView, String>())
    @Volatile private var deniedBackgroundSelection: Pair<String, Long>? = null

    fun disposeForReload() {
        appliedBackgrounds.clear()
        pendingKeys.clear()
        deniedBackgroundSelection = null
    }

    fun render(background: ImageView, snapshot: SettingsSnapshot) {
        if (!snapshot.isMemberCardCustomizeEnabled || !snapshot.isMemberCardBackgroundReplaced) {
            pendingKeys.remove(background)
            return
        }
        applyCustomBackground(background, snapshot)
    }

    private fun applyCustomBackground(background: ImageView, snapshot: SettingsSnapshot) {
        val uriString = snapshot.memberCardBackgroundUri?.takeIf { it.isNotBlank() } ?: return
        val blurRadius = snapshot.memberCardBackgroundBlurRadius.coerceIn(0, 25)
        val width = background.width.takeIf { it > 0 } ?: return
        val height = background.height.takeIf { it > 0 } ?: return
        val key = buildString {
            append(uriString)
            append('|').append(blurRadius)
            append('|').append(width).append('x').append(height)
            append('|').append(snapshot.memberCardBackgroundScalePercent)
            append('|').append(snapshot.memberCardBackgroundRotationDegrees)
            append('|').append(snapshot.memberCardBackgroundMirror)
            append('|').append(snapshot.memberCardBackgroundOffsetXPermille)
            append('|').append(snapshot.memberCardBackgroundOffsetYPermille)
        }
        val applied = appliedBackgrounds[background]?.takeUnless { it.bitmap.isRecycled }
        val currentBitmap = (background.drawable as? BitmapDrawable)?.bitmap
        if (applied != null && applied.key == key && currentBitmap === applied.bitmap) {
            synchronized(pendingKeys) { pendingKeys.remove(background) }
            background.alpha = 1f
            background.scaleType = ImageView.ScaleType.FIT_XY
            return
        }
        if (applied != null && applied.key == key) {
            synchronized(pendingKeys) { pendingKeys.remove(background) }
            background.alpha = 1f
            background.scaleType = ImageView.ScaleType.FIT_XY
            background.setImageBitmap(applied.bitmap)
            return
        }

        val selectionRevision = MemberCardBackgroundSelectionState.revision
        val deniedSelection = deniedBackgroundSelection
        if (deniedSelection != null && deniedSelection.first == uriString &&
            deniedSelection.second == selectionRevision
        ) return

        val shouldLaunch = synchronized(pendingKeys) {
            if (pendingKeys[background] == key) {
                false
            } else {
                pendingKeys[background] = key
                true
            }
        }
        if (!shouldLaunch) return

        val appContext = (background.context?.applicationContext ?: background.context) ?: run {
            pendingKeys.remove(background)
            return
        }
        val viewRef = WeakReference(background)
        val started = ModuleLifetime.launchWorker("PureDuPan-card-bg") {
            val bitmap = loadMemberCardBackground(
                appContext = appContext,
                uriString = uriString,
                selectionRevision = selectionRevision,
                snapshot = snapshot,
                targetWidth = width,
                targetHeight = height,
            )
            if (bitmap == null) {
                synchronized(pendingKeys) {
                    viewRef.get()?.let { view ->
                        if (pendingKeys[view] == key) pendingKeys.remove(view)
                    }
                }
                return@launchWorker
            }
            val posted = ModuleLifetime.postResult(mainHandler) {
                val target = viewRef.get()
                if (target == null) {
                    if (!bitmap.isRecycled) bitmap.recycle()
                    return@postResult
                }
                val stillExpected = synchronized(pendingKeys) {
                    val matched = pendingKeys[target] == key
                    if (matched) pendingKeys.remove(target)
                    matched
                }
                if (!stillExpected || !target.isAttachedToWindow || bitmap.isRecycled) {
                    if (!bitmap.isRecycled) bitmap.recycle()
                    return@postResult
                }
                target.alpha = 1f
                target.scaleType = ImageView.ScaleType.FIT_XY
                target.setImageBitmap(bitmap)
                appliedBackgrounds[target] = AppliedBackground(key, bitmap)
                XposedCompat.logD("[$logTag] member card background replaced")
            }
            if (!posted) {
                synchronized(pendingKeys) {
                    viewRef.get()?.let { view ->
                        if (pendingKeys[view] == key) pendingKeys.remove(view)
                    }
                }
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        }
        if (!started) {
            synchronized(pendingKeys) {
                if (pendingKeys[background] == key) pendingKeys.remove(background)
            }
        }
    }

    private fun loadMemberCardBackground(
        appContext: Context,
        uriString: String,
        selectionRevision: Long,
        snapshot: SettingsSnapshot,
        targetWidth: Int,
        targetHeight: Int,
    ): Bitmap? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        val resolver = appContext.contentResolver ?: return null
        try {
            val normalizedRotation = ((snapshot.memberCardBackgroundRotationDegrees % 360) + 360) % 360
            val swapSides = normalizedRotation % 180 != 0
            val baseWidth = if (swapSides) targetHeight else targetWidth
            val baseHeight = if (swapSides) targetWidth else targetHeight
            val decodeTargetWidth = (baseWidth * snapshot.memberCardBackgroundScalePercent / 100f)
                .toInt()
                .coerceAtLeast(baseWidth)
            val decodeTargetHeight = (baseHeight * snapshot.memberCardBackgroundScalePercent / 100f)
                .toInt()
                .coerceAtLeast(baseHeight)
            val decoded = MemberCardImageIo.decodeSampledBitmap(
                resolver, uri, decodeTargetWidth, decodeTargetHeight,
            ) ?: return null
            val transformed = try {
                renderMemberCardBackground(decoded, targetWidth, targetHeight, snapshot)
            } finally {
                if (!decoded.isRecycled) decoded.recycle()
            }
            val blurRadius = snapshot.memberCardBackgroundBlurRadius.coerceIn(0, 25)
            if (blurRadius <= 0) return transformed
            val blurred = boxBlur(transformed, blurRadius)
            if (blurred !== transformed && !transformed.isRecycled) {
                transformed.recycle()
            }
            return blurred
        } catch (e: SecurityException) {
            deniedBackgroundSelection = uriString to selectionRevision
            XposedCompat.logW("[$logTag] custom background permission denied; reselect image to retry: ${e.message}")
            ModuleLifetime.postResult(mainHandler) {
                Toast.makeText(
                    appContext,
                    UiText.Settings.MEMBER_CARD_BACKGROUND_PERMISSION_DENIED,
                    Toast.LENGTH_SHORT,
                ).show()
            }
            return null
        } catch (e: Exception) {
            XposedCompat.logW("[$logTag] load custom background failed: ${e.message}")
            return null
        }
    }

    private fun renderMemberCardBackground(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        snapshot: SettingsSnapshot,
    ): Bitmap {
        val safeWidth = targetWidth.coerceAtLeast(1)
        val safeHeight = targetHeight.coerceAtLeast(1)
        val output = Bitmap.createBitmap(safeWidth, safeHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.TRANSPARENT)
        val matrix = buildBackgroundMatrix(
            sourceWidth = source.width.toFloat().coerceAtLeast(1f),
            sourceHeight = source.height.toFloat().coerceAtLeast(1f),
            targetWidth = safeWidth.toFloat(),
            targetHeight = safeHeight.toFloat(),
            scalePercent = snapshot.memberCardBackgroundScalePercent,
            rotationDegrees = snapshot.memberCardBackgroundRotationDegrees,
            mirrored = snapshot.memberCardBackgroundMirror,
            offsetXPermille = snapshot.memberCardBackgroundOffsetXPermille,
            offsetYPermille = snapshot.memberCardBackgroundOffsetYPermille,
        )
        canvas.drawBitmap(source, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return output
    }

    private fun boxBlur(source: Bitmap, radius: Int): Bitmap {
        val safeRadius = radius.coerceIn(1, 25)
        val width = source.width
        val height = source.height
        if (width <= 1 || height <= 1) return source

        val input = IntArray(width * height)
        val temp = IntArray(width * height)
        val output = IntArray(width * height)
        source.getPixels(input, 0, width, 0, 0, width, height)

        for (y in 0 until height) {
            var alpha = 0
            var red = 0
            var green = 0
            var blue = 0
            for (x in -safeRadius..safeRadius) {
                val pixel = input[y * width + x.coerceIn(0, width - 1)]
                alpha += pixel ushr 24
                red += (pixel shr 16) and 0xff
                green += (pixel shr 8) and 0xff
                blue += pixel and 0xff
            }
            for (x in 0 until width) {
                val count = safeRadius * 2 + 1
                temp[y * width + x] =
                    ((alpha / count) shl 24) or
                        ((red / count) shl 16) or
                        ((green / count) shl 8) or
                        (blue / count)

                val removePixel = input[y * width + (x - safeRadius).coerceIn(0, width - 1)]
                val addPixel = input[y * width + (x + safeRadius + 1).coerceIn(0, width - 1)]
                alpha += (addPixel ushr 24) - (removePixel ushr 24)
                red += ((addPixel shr 16) and 0xff) - ((removePixel shr 16) and 0xff)
                green += ((addPixel shr 8) and 0xff) - ((removePixel shr 8) and 0xff)
                blue += (addPixel and 0xff) - (removePixel and 0xff)
            }
        }

        for (x in 0 until width) {
            var alpha = 0
            var red = 0
            var green = 0
            var blue = 0
            for (y in -safeRadius..safeRadius) {
                val pixel = temp[y.coerceIn(0, height - 1) * width + x]
                alpha += pixel ushr 24
                red += (pixel shr 16) and 0xff
                green += (pixel shr 8) and 0xff
                blue += pixel and 0xff
            }
            for (y in 0 until height) {
                val count = safeRadius * 2 + 1
                output[y * width + x] =
                    ((alpha / count) shl 24) or
                        ((red / count) shl 16) or
                        ((green / count) shl 8) or
                        (blue / count)

                val removePixel = temp[(y - safeRadius).coerceIn(0, height - 1) * width + x]
                val addPixel = temp[(y + safeRadius + 1).coerceIn(0, height - 1) * width + x]
                alpha += (addPixel ushr 24) - (removePixel ushr 24)
                red += ((addPixel shr 16) and 0xff) - ((removePixel shr 16) and 0xff)
                green += ((addPixel shr 8) and 0xff) - ((removePixel shr 8) and 0xff)
                blue += (addPixel and 0xff) - (removePixel and 0xff)
            }
        }

        return Bitmap.createBitmap(output, width, height, Bitmap.Config.ARGB_8888)
    }

    companion object {
        private val mainHandler = Handler(Looper.getMainLooper())

        fun calculateOverflow(
            sourceWidth: Float,
            sourceHeight: Float,
            targetWidth: Float,
            targetHeight: Float,
            scalePercent: Int,
            rotationDegrees: Int,
        ): Pair<Float, Float> {
            val normalizedRotation = ((rotationDegrees % 360) + 360) % 360
            val rotatedWidth = if (normalizedRotation % 180 == 0) sourceWidth else sourceHeight
            val rotatedHeight = if (normalizedRotation % 180 == 0) sourceHeight else sourceWidth
            val coverScale = max(targetWidth / rotatedWidth, targetHeight / rotatedHeight)
            val userScale = scalePercent.coerceIn(100, 300) / 100f
            val drawScale = coverScale * userScale
            return Pair(
                ((rotatedWidth * drawScale) - targetWidth).coerceAtLeast(0f) / 2f,
                ((rotatedHeight * drawScale) - targetHeight).coerceAtLeast(0f) / 2f,
            )
        }

        fun buildBackgroundMatrix(
            sourceWidth: Float,
            sourceHeight: Float,
            targetWidth: Float,
            targetHeight: Float,
            scalePercent: Int,
            rotationDegrees: Int,
            mirrored: Boolean,
            offsetXPermille: Int,
            offsetYPermille: Int,
            targetLeft: Float = 0f,
            targetTop: Float = 0f,
            outMatrix: Matrix = Matrix(),
        ): Matrix {
            val normalizedRotation = ((rotationDegrees % 360) + 360) % 360
            val rotatedWidth = if (normalizedRotation % 180 == 0) sourceWidth else sourceHeight
            val rotatedHeight = if (normalizedRotation % 180 == 0) sourceHeight else sourceWidth
            val coverScale = max(targetWidth / rotatedWidth, targetHeight / rotatedHeight)
            val userScale = scalePercent.coerceIn(100, 300) / 100f
            val drawScale = coverScale * userScale
            val overflowX = ((rotatedWidth * drawScale) - targetWidth).coerceAtLeast(0f) / 2f
            val overflowY = ((rotatedHeight * drawScale) - targetHeight).coerceAtLeast(0f) / 2f
            val offsetX = overflowX * offsetXPermille.coerceIn(-1000, 1000) / 1000f
            val offsetY = overflowY * offsetYPermille.coerceIn(-1000, 1000) / 1000f

            outMatrix.reset()
            outMatrix.postTranslate(-sourceWidth / 2f, -sourceHeight / 2f)
            outMatrix.postRotate(normalizedRotation.toFloat())
            outMatrix.postScale(if (mirrored) -drawScale else drawScale, drawScale)
            outMatrix.postTranslate(
                targetLeft + targetWidth / 2f + offsetX,
                targetTop + targetHeight / 2f + offsetY,
            )
            return outMatrix
        }
    }
}
