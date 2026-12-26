package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar.glass

import kotlin.math.ceil
import kotlin.math.max

/** Shared capture and layer padding, in pixels; no frame content needs to be read back. */
internal object GlassRenderOutset {
    fun pixels(
        width: Int,
        height: Int,
        density: Float,
        effects: GlassEffectsSpec,
        maxSelectionWidth: Float = width.toFloat(),
        optical: Boolean = true,
    ): Int {
        val hasSelection = maxSelectionWidth > 0f
        val growth = if (effects.press && width > 0) {
            8f * density * max(1f, height.toFloat() / width)
        } else 0f
        val scaleX = if (effects.press) GlassBarMotion.MAX_SCALE_X else 1f
        val scaleY = if (effects.press) GlassBarMotion.MAX_SCALE_Y else 1f
        val deformation = if (hasSelection) max(
            maxSelectionWidth * (scaleX - 1f).coerceAtLeast(0f) / 2f +
                if (effects.press) height * scaleY * GlassBarMotion.MAX_SKEW / 2f else 0f,
            height * (scaleY - 1f).coerceAtLeast(0f) / 2f,
        ) else 0f
        val rubberOffset = if (effects.press && hasSelection) 4f * density else 0f
        fun blurSupport(radius: Float) = if (radius > 0f) ceil(3f * (0.57735f * radius + 0.5f)) else 0f
        val motionExtent = deformation + if (hasSelection) GlassBarMotion.SELECTION_OVERSHOOT_DP * density else 0f
        if (!optical) return ceil(max(growth, motionExtent) + rubberOffset).toInt()
        val actionLift = effects.press && !hasSelection
        val shadowKernel = if (effects.shadow) {
            blurSupport((if (actionLift) 12f else 10f) * density) + if (actionLift) 2f * density else 0f
        } else 0f
        val selectionShadow = if (effects.shadow && hasSelection) blurSupport(24f * density) + 4f * density else 0f
        val sampling = (effects.refractionDp + if (hasSelection) 9.8f * effects.refractionScale else 0f) * density +
            blurSupport(effects.blurRadiusDp * density)
        val surfaceExtent = growth + max(sampling, shadowKernel)
        return ceil(max(surfaceExtent, motionExtent + max(sampling, selectionShadow)) + rubberOffset).toInt()
    }
}
