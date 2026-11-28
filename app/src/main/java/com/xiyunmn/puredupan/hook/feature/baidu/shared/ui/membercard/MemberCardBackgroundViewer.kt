package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.membercard

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.ui.UiStyle
import com.xiyunmn.puredupan.hook.ui.UiText
import com.xiyunmn.puredupan.hook.ui.ZoomableImageView
import com.xiyunmn.puredupan.hook.ui.settings.SettingsReloadCleanup
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean

internal object MemberCardBackgroundViewer {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val savingToAlbum = AtomicBoolean(false)
    private var activeDialogRef: WeakReference<Dialog>? = null

    fun disposeForReload() {
        mainHandler.removeCallbacksAndMessages(null)
        activeDialogRef = null
    }

    fun open(view: View, logTag: String) {
        if (ModuleLifetime.isRetiring) return
        try {
            val context = view.context ?: return
            val activity = findActivity(context)
            if (activity != null && (activity.isFinishing || activity.isDestroyed)) return
            if (activeDialogRef?.get()?.isShowing == true) return

            val snapshot = HookSettings.memberCardSnapshot()
            val uriString = snapshot.memberCardBackgroundUri?.takeIf { it.isNotBlank() } ?: return
            val appContext = context.applicationContext ?: context
            val density = context.resources.displayMetrics.density
            val container = FrameLayout(context).apply {
                setBackgroundColor(Color.TRANSPARENT)
                addView(TextView(context).apply {
                    text = UiText.Settings.MEMBER_CARD_BACKGROUND_LOADING
                    gravity = Gravity.CENTER
                    setTextColor(Color.WHITE)
                }, FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ))
            }

            val dialog = Dialog(context).apply {
                requestWindowFeature(Window.FEATURE_NO_TITLE)
                setContentView(container)
                setCanceledOnTouchOutside(true)
            }
            var shownBitmap: Bitmap? = null
            SettingsReloadCleanup.onDispose(dialog) {
                container.removeAllViews()
                shownBitmap?.let { bmp ->
                    if (!bmp.isRecycled) bmp.recycle()
                }
                shownBitmap = null
                if (activeDialogRef?.get() === dialog) {
                    activeDialogRef = null
                }
            }
            activeDialogRef = WeakReference(dialog)
            SettingsReloadCleanup.showDialog(dialog)
            dialog.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setDimAmount(0.45f)
                decorView.setPadding(0, 0, 0, 0)
                setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
            }
            val started = ModuleLifetime.launchWorker("PureDuPan-card-preview") {
                val bitmap = MemberCardImageIo.loadOriginalBackgroundPreviewBitmap(appContext, uriString, logTag)
                val posted = ModuleLifetime.postResult(mainHandler) {
                    val hostDead = activity != null && (activity.isFinishing || activity.isDestroyed)
                    if (hostDead || !dialog.isShowing) {
                        bitmap?.let { if (!it.isRecycled) it.recycle() }
                        return@postResult
                    }
                    if (bitmap == null) {
                        dialog.dismiss()
                        Toast.makeText(
                            appContext,
                            UiText.Settings.MEMBER_CARD_BACKGROUND_EDITOR_FAILED,
                            Toast.LENGTH_SHORT,
                        ).show()
                        return@postResult
                    }
                    shownBitmap = bitmap
                    container.removeAllViews()
                    container.addView(ZoomableImageView(context, bitmap), FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    ))
                    container.addView(TextView(context).apply {
                        text = UiText.Settings.MEMBER_CARD_BACKGROUND_VIEWER_HINT
                        textSize = 12f
                        setTextColor(Color.WHITE)
                        setShadowLayer(3f * density, 0f, density, Color.BLACK)
                        gravity = Gravity.CENTER
                        setPadding((8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt())
                    }, FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
                    ).apply { bottomMargin = (12 * density).toInt() })
                    container.addView(createSaveImageButton(context, appContext, uriString, logTag), FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        (44 * density).toInt(),
                        Gravity.TOP or Gravity.END,
                    ).apply {
                        topMargin = (12 * density).toInt()
                        marginEnd = (12 * density).toInt()
                    })
                }
                if (!posted) {
                    bitmap?.let { if (!it.isRecycled) it.recycle() }
                }
            }
            if (!started) {
                dialog.dismiss()
                return
            }
            XposedCompat.logD("[$logTag] custom background preview opened")
        } catch (e: Exception) {
            XposedCompat.logW("[$logTag] open custom background failed: ${e.message}")
        }
    }

    private fun createSaveImageButton(
        context: Context,
        appContext: Context,
        uriString: String,
        logTag: String,
    ): View {
        val density = context.resources.displayMetrics.density
        return TextView(context).apply {
            text = UiText.Settings.SAVE
            contentDescription = UiText.Settings.MEMBER_CARD_BACKGROUND_SAVE_TO_ALBUM
            textSize = 14f
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextColor(Color.WHITE)
            setPadding((16 * density).toInt(), 0, (16 * density).toInt(), 0)
            background = GradientDrawable().apply {
                setColor(Color.argb(184, 24, 24, 26))
                cornerRadius = 24f * density
            }
            val icon = UiStyle.imageViewerSaveIcon(density).apply {
                setBounds(0, 0, (18 * density).toInt(), (18 * density).toInt())
            }
            setCompoundDrawablesRelative(icon, null, null, null)
            compoundDrawablePadding = (6 * density).toInt()
            setOnClickListener { button ->
                saveOriginalMemberCardBackgroundToAlbum(button, appContext, uriString, logTag)
            }
        }
    }

    private fun saveOriginalMemberCardBackgroundToAlbum(
        button: View,
        appContext: Context,
        uriString: String,
        logTag: String,
    ) {
        if (!savingToAlbum.compareAndSet(false, true)) return
        button.isEnabled = false
        val buttonRef = WeakReference(button)
        Toast.makeText(appContext, UiText.Settings.MEMBER_CARD_BACKGROUND_SAVING, Toast.LENGTH_SHORT).show()
        val started = ModuleLifetime.launchWorker("PureDuPan-card-save") {
            val success = try {
                runCatching {
                    MemberCardImageIo.writeOriginalBackgroundToAlbum(appContext, uriString)
                }.onFailure {
                    XposedCompat.logW("[$logTag] save original background failed: ${it.message}")
                }.getOrDefault(false)
            } finally {
                savingToAlbum.set(false)
            }
            ModuleLifetime.postResult(mainHandler) {
                buttonRef.get()?.isEnabled = true
                Toast.makeText(
                    appContext,
                    if (success) {
                        UiText.Settings.MEMBER_CARD_BACKGROUND_SAVED_TO_ALBUM
                    } else {
                        UiText.Settings.MEMBER_CARD_BACKGROUND_SAVE_TO_ALBUM_FAILED
                    },
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
        if (!started) {
            savingToAlbum.set(false)
            button.isEnabled = true
        }
    }

    private tailrec fun findActivity(context: Context?): Activity? = when (context) {
        is Activity -> context
        is ContextWrapper -> findActivity(context.baseContext)
        else -> null
    }
}
