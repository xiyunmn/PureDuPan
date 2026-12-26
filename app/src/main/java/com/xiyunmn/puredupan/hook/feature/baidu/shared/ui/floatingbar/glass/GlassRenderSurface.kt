package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar.glass

import android.annotation.TargetApi
import android.graphics.Canvas
import android.view.View

/** Only created on Android 13+. Both draw-only views share the same nodes and tilt listener. */
@TargetApi(33)
internal class GlassRenderSurface(
    private val owner: View,
    private val invalidate: () -> Unit,
    private val failure: (Throwable) -> Unit,
) {
    private var tilt: GlassTilt? = null
    private var tracksLight = false
    private val renderer = GlassLensRenderer { error ->
        tilt?.setActive(false)
        invalidate()
        failure(error)
    }
    val foregroundReady: Boolean get() = renderer.foregroundReady

    fun configure(width: Int, height: Int, density: Float, effects: GlassEffectsSpec, night: Boolean, margin: Int) {
        tracksLight = effects.tracksLight
        renderer.configure(width, height, density, effects, night, margin)
    }

    fun update(motion: GlassBarMotion) {
        renderer.setPress(
            motion.progress,
            motion.selectionCenterX ?: motion.touchX,
            if (motion.selectionVisible) motion.selectionRect.centerY() else motion.touchY,
            motion.highlight,
        )
        renderer.setSelection(motion.selectionRect, motion.selectionVisible, motion.scaleX, motion.scaleY, motion.lensSkew)
    }

    fun setTabContent(content: GlassTabContent?) = renderer.setTabContent(content)

    fun setActive(active: Boolean) {
        val enabled = active && tracksLight && !renderer.broken
        if (enabled && tilt == null) {
            tilt = GlassTilt(owner.context, { owner.display?.rotation ?: 0 }, { angle ->
                renderer.setLightAngle(angle)
                invalidate()
            }, failure)
        }
        tilt?.setActive(enabled)
        if (!tracksLight) renderer.setLightAngle(GlassTilt.REST_ANGLE)
    }

    fun clearSource() = renderer.clearSource()

    fun prepare(source: View?, x: Int, y: Int, nativeTabs: View?) = renderer.prepare(source, x, y, nativeTabs)
    fun invalidateMaterials() = renderer.invalidateMaterials()

    fun draw(canvas: Canvas, foreground: Boolean): Boolean =
        if (foreground) renderer.drawForeground(canvas) else renderer.draw(canvas)

    fun release() {
        tilt?.setActive(false)
        tilt = null
        renderer.release()
    }
}
