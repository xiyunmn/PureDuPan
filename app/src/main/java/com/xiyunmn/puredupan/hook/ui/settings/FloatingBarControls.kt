package com.xiyunmn.puredupan.hook.ui.settings

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.view.View
import android.widget.LinearLayout
import android.widget.Switch
import com.xiyunmn.puredupan.hook.config.model.BarSlider
import com.xiyunmn.puredupan.hook.config.model.BarToggle
import com.xiyunmn.puredupan.hook.config.model.FloatingBarStyle
import com.xiyunmn.puredupan.hook.settings.registry.SettingsUserState
import com.xiyunmn.puredupan.hook.ui.UiText.Settings as Text

internal class FloatingBarControls(
    private val context: Context,
    private val prefs: SharedPreferences,
    private val padding: Int,
) : AutoCloseable {
    private var style = SettingsUserState.readFloatingBarStyle(prefs)
    private val preview = FloatingBarPreview(context, style)
    private val sliders = linkedMapOf<BarSlider, IntSliderControl>()
    private val switches = linkedMapOf<BarToggle, Switch>()
    val view = column()

    init {
        val layout = column().apply {
            slider(BarSlider.WIDTH, Text.FLOATING_BOTTOM_BAR_WIDTH)
            slider(BarSlider.HEIGHT, Text.FLOATING_BOTTOM_BAR_HEIGHT, " dp")
            slider(BarSlider.GAP, Text.FLOATING_BOTTOM_BAR_GAP, " dp")
            slider(BarSlider.CAPSULE, Text.FLOATING_BOTTOM_BAR_CAPSULE)
        }
        val glass = column().apply {
            if (Build.VERSION.SDK_INT >= 33) {
                slider(BarSlider.BLUR, Text.FLOATING_BOTTOM_BAR_BLUR, " dp")
                slider(BarSlider.REFRACTION, Text.FLOATING_BOTTOM_BAR_REFRACTION)
            }
            slider(BarSlider.TINT, Text.FLOATING_BOTTOM_BAR_TINT)
            if (Build.VERSION.SDK_INT >= 33) {
                slider(BarSlider.HIGHLIGHT, Text.FLOATING_BOTTOM_BAR_HIGHLIGHT)
                slider(BarSlider.SHADOW, Text.FLOATING_BOTTOM_BAR_SHADOW)
                toggle(BarToggle.TILT, Text.FLOATING_BOTTOM_BAR_TILT)
            }
        }
        val motion = column().apply {
            slider(BarSlider.SPEED, Text.FLOATING_BOTTOM_BAR_SPEED)
            slider(BarSlider.DRAG, Text.FLOATING_BOTTOM_BAR_DRAG)
            toggle(BarToggle.PRESS, Text.FLOATING_BOTTOM_BAR_PRESS)
            toggle(BarToggle.HAPTICS, Text.FLOATING_BOTTOM_BAR_HAPTICS)
        }
        val options = listOf(
            Text.FLOATING_BAR_LAYOUT to layout,
            Text.FLOATING_BAR_GLASS to glass,
            Text.FLOATING_BAR_MOTION to motion,
        )
        view.addView(preview)
        view.addView(SettingsDialogLayout.createHighlightSelectorRow(context, padding, options, layout) { active ->
            for ((_, panel) in options) panel.visibility = if (panel === active) View.VISIBLE else View.GONE
        })
        for ((_, panel) in options) {
            panel.visibility = if (panel === layout) View.VISIBLE else View.GONE
            view.addView(panel)
        }
    }

    private fun column() = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    private fun LinearLayout.slider(option: BarSlider, label: String, unit: String = "%") {
        val slider = MemberCardSettingsControls.createIntSliderRow(
            context = context,
            label = label,
            description = "",
            padding = padding,
            minValue = option.range.first,
            maxValue = option.range.last,
            initialValue = style[option],
            valueFormatter = { "$it$unit" },
        )
        slider.setPreview { value ->
            style = style.withValue(option, value)
            preview.update(style)
        }
        slider.setOnValueChanged { prefs.edit().putInt(option.key, slider.getValue()).apply() }
        sliders[option] = slider
        addView(slider.row)
    }

    private fun LinearLayout.toggle(option: BarToggle, label: String) {
        val row = SettingsSwitchRows.create(
            context, prefs, label, null, prefKey = option.key, padding = padding, defaultValue = true,
        )
        val switch = checkNotNull(SettingsSwitchRows.findSwitchView(row))
        switches[option] = switch
        row.setOnClickListener { switch.toggle() }
        SettingsSwitchRows.observeChanges(listOf(row)) {
            style = style.withValue(option, switch.isChecked)
            preview.update(style)
        }
        addView(row)
    }

    fun show(enabled: Boolean) {
        view.visibility = if (enabled) View.VISIBLE else View.GONE
    }

    fun updateViewport() = preview.updateViewport()

    fun reset() {
        val editor = prefs.edit()
        for ((key, slider) in sliders) {
            slider.setProgress(key.initial - key.range.first)
            editor.remove(key.key)
        }
        for ((key, switch) in switches) {
            SettingsSwitchRows.setCheckedFromPreferences(switch, true)
            editor.remove(key.key)
        }
        editor.apply()
        style = FloatingBarStyle.defaults
        preview.update(style)
    }

    override fun close() {
        sliders.values.forEach { it.flushPendingValue() }
        preview.close()
    }
}
