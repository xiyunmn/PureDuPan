package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar.glass

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import kotlin.math.min
import kotlin.math.roundToInt

/** Both siblings are draw-only. The native controls own touch, focus and accessibility. */
internal class GlassBackdropView(
    context: Context,
    private val nativeTabs: ViewGroup,
    failure: (Throwable) -> Unit,
) : View(context), AutoCloseable {
    private var source: View? = null
    var onBarVisibility: (() -> Unit)? = null
    var onFocusRegained: (() -> Unit)? = null

    private val density = resources.displayMetrics.density
    val motion = GlassBarMotion(density)
    var onInteractionProgress: ((Float) -> Unit)? = null
    var halo = 0
        private set

    private val renderer = if (Build.VERSION.SDK_INT >= 33) {
        GlassRenderSurface(nativeTabs, ::invalidateLayers, failure)
    } else null
    val foreground: View? = if (renderer != null) {
        object : View(context) {
            override fun dispatchTouchEvent(event: MotionEvent): Boolean = false
            override fun onDraw(canvas: Canvas) = drawLayer(canvas, front = true)
        }.apply { configureLayer() }
    } else null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val location = IntArray(2)
    private var materialWidth = 0
    private var materialHeight = 0
    private var spec = GlassEffectsSpec()
    private var night = false
    private var translucentColor = 0
    private var durationScale = 1f
    private var lastProgress = 0f
    private var active = true
    private var focusLost = false
    private var renderingActive = false
    private var closed = false
    private var observer: ViewTreeObserver? = null
    private var frameScheduled = false
    private var lastFrame = 0L
    private var hasBackdrop = false

    private val animationFrame = Choreographer.FrameCallback { time ->
        frameScheduled = false
        if (renderingActive && motion.running && durationScale > 0f) {
            val seconds = if (lastFrame == 0L) 0f else {
                ((time - lastFrame) / 1_000_000_000f / durationScale).coerceIn(0f, 0.064f)
            }
            lastFrame = time
            // advance publishes the final frame too. Only running springs request another one.
            motion.advance(seconds)
        } else lastFrame = 0L
    }

    private val preDraw = ViewTreeObserver.OnPreDrawListener {
        val page = source
        if (renderingActive && renderer != null && isHardwareAccelerated &&
            (page == null || page.isAttachedToWindow && page.isShown) && (parent as? View)?.alpha != 0f
        ) {
            nativeTabs.getLocationOnScreen(location)
            // During a host fade the live row already has its own alpha. Keep the glass behind
            // it until the foreground can completely cover the native ink in one pass.
            val tabs = nativeTabs.takeIf { foreground?.isShown == true && foreground.alpha == 1f && it.alpha == 1f }
            val hadForeground = renderer.foregroundReady
            val ready = renderer.prepare(page, location[0], location[1], tabs)
            if (hasBackdrop != ready || hadForeground != renderer.foregroundReady) {
                hasBackdrop = ready
                invalidateLayers()
            }
        }
        true
    }

    init {
        configureLayer()
        motion.setActive(false)
        motion.onChanged = ::updateVisuals
    }

    private fun View.configureLayer() {
        isClickable = false
        isLongClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        importantForAutofill = IMPORTANT_FOR_AUTOFILL_NO
        setWillNotDraw(false)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean = false

    /** 页面切换时清空旧显示列表。没有可采样的原生区域时，渲染器使用主题底色。 */
    fun setSource(page: View?) {
        if (closed || source === page) return
        source = page
        hasBackdrop = false
        renderer?.clearSource()
        invalidateLayers()
    }

    fun configure(width: Int, height: Int, effects: GlassEffectsSpec, night: Boolean) {
        if (closed) return
        val scale = when {
            !ValueAnimator.areAnimatorsEnabled() -> 0f
            Build.VERSION.SDK_INT >= 33 -> ValueAnimator.getDurationScale()
            else -> 1f
        }
        val margin = GlassRenderOutset.pixels(width, height, density, effects, maxTabWidth(), renderer != null)
        if (materialWidth == width && materialHeight == height && spec == effects && this.night == night &&
            halo == margin && durationScale == scale
        ) return
        materialWidth = width
        materialHeight = height
        spec = effects
        this.night = night
        translucentColor = translucentSurfaceColor(effects.surfaceOpacity, night)
        halo = margin
        durationScale = scale
        renderer?.configure(width, height, density, effects, night, margin)
        motion.configure(width, height, effects.press, scale > 0f, effects.dragStrength, effects.capsuleScale, effects.clickSpeed)
        // The session registers its geometry listener before calling configure for the first time.
        // Capture after that listener so new tab bounds and the recorded ink belong to one frame.
        updateActive()
    }

    private fun maxTabWidth(): Float {
        val tabs = nativeTabs
        var widest = 0
        for (index in 0 until tabs.childCount) {
            val child = tabs.getChildAt(index)
            if (child.visibility == VISIBLE) widest = maxOf(widest, child.width)
        }
        return widest.toFloat()
    }

    fun setTabContent(content: GlassTabContent?) {
        if (closed || foreground == null) return
        if (renderer?.setTabContent(content) == true) invalidateLayers()
    }

    fun setActive(value: Boolean) {
        if (closed || active == value) return
        active = value
        updateActive()
    }

    private fun updateVisuals() {
        if (closed) return
        renderer?.update(motion)
        if (lastProgress != motion.progress) {
            lastProgress = motion.progress
            onInteractionProgress?.invoke(lastProgress)
        }
        invalidateLayers()
        if (!renderingActive || !motion.running) {
            stopFrames()
        } else if (!frameScheduled) {
            frameScheduled = true
            Choreographer.getInstance().postFrameCallback(animationFrame)
        }
    }

    private fun stopFrames() {
        if (frameScheduled) Choreographer.getInstance().removeFrameCallback(animationFrame)
        frameScheduled = false
        lastFrame = 0L
    }

    private fun invalidateLayers() {
        invalidate()
        foreground?.invalidate()
    }

    private fun updateActive() {
        if (closed) return
        val visible = isAttachedToWindow && isShown && windowVisibility == VISIBLE && materialWidth > 0 && materialHeight > 0
        // The session supplies initial activation. A newly attached window may still be
        // waiting for its first focus callback when the host starts delivering input.
        val enabled = active && visible && !focusLost
        if (enabled && observer == null && renderer != null) {
            observer = viewTreeObserver.also { it.addOnPreDrawListener(preDraw) }
        }
        if (!enabled && observer != null) {
            observer?.takeIf { it.isAlive }?.removeOnPreDrawListener(preDraw)
            observer = null
        }
        if (enabled != renderingActive) {
            renderingActive = enabled
            if (enabled) renderer?.invalidateMaterials() else stopFrames()
            motion.setActive(enabled)
            invalidateLayers()
        }
        renderer?.setActive(enabled && isHardwareAccelerated && hasWindowFocus())
    }

    override fun onDraw(canvas: Canvas) = drawLayer(canvas, front = false)

    private fun drawLayer(canvas: Canvas, front: Boolean) {
        if (closed || materialWidth <= 0 || materialHeight <= 0) return
        val save = canvas.save()
        try {
            // 以当前真实位置对齐，避免尺寸变化和外扩边距分两次布局时画错一帧。
            val layer = if (front) foreground ?: return else this
            canvas.translate(nativeTabs.x - layer.x, nativeTabs.y - layer.y)
            if (renderer?.draw(canvas, front) != true && !front) drawTranslucent(canvas)
        } finally {
            canvas.restoreToCount(save)
        }
    }

    private fun translucentSurfaceColor(opacity: Float, night: Boolean): Int {
        // Keep the original wash at the default 50% and preserve both ends of the slider.
        val midpoint = 0xD9
        val position = opacity.coerceIn(0f, 1f) * 2f
        val alpha = if (position <= 1f) midpoint * position else midpoint + (255 - midpoint) * (position - 1f)
        val rgb = if (night) 0x262628 else 0xF2F2F7
        return (alpha.roundToInt() shl 24) or rgb
    }

    private fun drawTranslucent(canvas: Canvas) {
        val w = materialWidth.toFloat()
        val h = materialHeight.toFloat()
        val growth = 8f * density * motion.progress
        val vertical = growth * h / w
        val radius = min(w + 2f * growth, h + 2f * vertical) / 2f
        paint.color = translucentColor
        canvas.drawRoundRect(-growth, -vertical, w + growth, h + vertical, radius, radius, paint)
        if (motion.selectionVisible) {
            val rect = motion.selectionRect
            val r = min(rect.width(), rect.height()) / 2f
            paint.color = if (night) 0x1AFFFFFF else 0x1A000000
            canvas.scale(motion.scaleX, motion.scaleY, rect.centerX(), rect.centerY())
            canvas.drawRoundRect(rect, r, r, paint)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateActive()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateActive()
        if (changedView === parent) onBarVisibility?.invoke()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        updateActive()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus && focusLost && !closed) onFocusRegained?.invoke()
        focusLost = !hasWindowFocus
        updateActive()
    }

    override fun onDetachedFromWindow() {
        if (!closed) {
            stopRendering()
            focusLost = false
            motion.setActive(false)
            renderer?.release()
        }
        super.onDetachedFromWindow()
    }

    private fun stopRendering() {
        renderingActive = false
        hasBackdrop = false
        observer?.takeIf { it.isAlive }?.removeOnPreDrawListener(preDraw)
        observer = null
        stopFrames()
    }

    override fun close() {
        if (closed) return
        closed = true
        stopRendering()
        motion.close()
        renderer?.release()
        onInteractionProgress?.invoke(0f)
        onInteractionProgress = null
        onBarVisibility = null
        onFocusRegained = null
        source = null
        invalidateLayers()
    }
}
