package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar.glass

import com.xiyunmn.puredupan.hook.config.model.BarSlider
import com.xiyunmn.puredupan.hook.config.model.BarToggle
import com.xiyunmn.puredupan.hook.config.model.FloatingBarStyle

internal fun FloatingBarStyle.glassEffects() = GlassEffectsSpec(
    // 为减弱列表文字对标签的干扰，模糊半径按标称值放大 1.4 倍。
    blurRadiusDp = this[BarSlider.BLUR] * 1.4f,
    refractionScale = this[BarSlider.REFRACTION] / 100f,
    surfaceOpacity = this[BarSlider.TINT] / 100f,
    highlightOpacity = this[BarSlider.HIGHLIGHT] / 100f * 0.75f,
    shadowScale = this[BarSlider.SHADOW] / 100f,
    dragStrength = this[BarSlider.DRAG] / 100f,
    capsuleScale = this[BarSlider.CAPSULE] / 100f,
    clickSpeed = this[BarSlider.SPEED] / 100f * 0.6f,
    tilt = this[BarToggle.TILT],
    press = this[BarToggle.PRESS],
)

internal data class GlassEffectsSpec(
    val blurRadiusDp: Float = 7f,
    val refractionScale: Float = 1f,
    val surfaceOpacity: Float = 0.5f,
    val highlightOpacity: Float = 0.75f,
    val shadowScale: Float = 1f,
    val dragStrength: Float = 1f,
    val capsuleScale: Float = 1f,
    val clickSpeed: Float = 0.6f,
    val tilt: Boolean = true,
    val press: Boolean = true,
) {
    val blur: Boolean get() = blurRadiusDp > 0f
    val refraction: Boolean get() = refractionScale > 0f
    val highlight: Boolean get() = highlightOpacity > 0f
    val shadow: Boolean get() = shadowScale > 0f
    val tracksLight: Boolean get() = highlight && tilt
    val refractionDp: Float get() = 32f * refractionScale

    companion object {
        /** 以完整 Tab 为基准。100% 留 2.75dp，最大档也保留 2dp 的玻璃边。 */
        fun capsuleInset(span: Float, density: Float, scale: Float): Float {
            val size = scale.coerceIn(0.75f, 1.25f)
            val normal = minOf(2.75f * density, span / 4f)
            return if (size <= 1f) {
                normal + (span / 2f - normal) * (1f - size)
            } else {
                normal - (normal - minOf(normal, 2f * density)) * (size - 1f) * 4f
            }
        }
    }
}
