package com.xiyunmn.puredupan.hook.config.model

import android.content.SharedPreferences
import java.util.EnumMap

/** 滑块、渲染和跨宿主备份共用同一组单位与边界。 */
enum class BarSlider(val key: String, val range: IntRange, val initial: Int) {
    WIDTH(FeatureKeys.KEY_FLOATING_BOTTOM_BAR_WIDTH, 70..100, 90),
    HEIGHT(FeatureKeys.KEY_FLOATING_BOTTOM_BAR_HEIGHT, 48..68, 58),
    GAP(FeatureKeys.KEY_FLOATING_BOTTOM_BAR_GAP, 0..56, 28),
    CAPSULE(FeatureKeys.KEY_FLOATING_BOTTOM_BAR_CAPSULE, 75..125, 100),
    BLUR(FeatureKeys.KEY_FLOATING_BOTTOM_BAR_BLUR, 0..14, 7),
    REFRACTION(FeatureKeys.KEY_FLOATING_BOTTOM_BAR_REFRACTION, 0..200, 100),
    TINT(FeatureKeys.KEY_FLOATING_BOTTOM_BAR_TINT, 0..100, 50),
    HIGHLIGHT(FeatureKeys.KEY_FLOATING_BOTTOM_BAR_HIGHLIGHT, 0..200, 100),
    SHADOW(FeatureKeys.KEY_FLOATING_BOTTOM_BAR_SHADOW, 0..200, 100),
    SPEED(FeatureKeys.KEY_FLOATING_BOTTOM_BAR_SPEED, 25..175, 100),
    DRAG(FeatureKeys.KEY_FLOATING_BOTTOM_BAR_DRAG, 0..200, 100),
}

enum class BarToggle(val key: String) {
    TILT(FeatureKeys.KEY_FLOATING_BOTTOM_BAR_TILT),
    PRESS(FeatureKeys.KEY_FLOATING_BOTTOM_BAR_PRESS),
    HAPTICS(FeatureKeys.KEY_FLOATING_BOTTOM_BAR_HAPTICS),
}

data class FloatingBarStyle(
    private val numbers: Map<BarSlider, Int> = emptyMap(),
    private val flags: Map<BarToggle, Boolean> = emptyMap(),
) {
    operator fun get(control: BarSlider) = numbers[control] ?: control.initial
    operator fun get(control: BarToggle) = flags[control] ?: true

    fun withValue(control: BarSlider, value: Int) = copy(numbers = numbers + (control to value.coerceIn(control.range)))
    fun withValue(control: BarToggle, value: Boolean) = copy(flags = flags + (control to value))

    companion object {
        val defaults = FloatingBarStyle()

        fun read(prefs: SharedPreferences, available: (String) -> Boolean): FloatingBarStyle {
            val numbers = EnumMap<BarSlider, Int>(BarSlider::class.java)
            val flags = EnumMap<BarToggle, Boolean>(BarToggle::class.java)
            for (slider in BarSlider.entries) {
                if (available(slider.key)) {
                    numbers[slider] = prefs.getInt(slider.key, slider.initial).coerceIn(slider.range)
                }
            }
            for (toggle in BarToggle.entries) {
                if (available(toggle.key)) flags[toggle] = prefs.getBoolean(toggle.key, true)
            }
            return FloatingBarStyle(numbers, flags)
        }
    }
}
