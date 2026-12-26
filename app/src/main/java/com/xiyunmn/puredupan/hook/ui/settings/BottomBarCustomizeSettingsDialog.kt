package com.xiyunmn.puredupan.hook.ui.settings

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.settings.registry.SettingsUserState
import com.xiyunmn.puredupan.hook.settings.runtime.SettingsRuntimeSession
import com.xiyunmn.puredupan.hook.ui.UiText.Settings as Text
import com.xiyunmn.puredupan.hook.ui.settings.PageCustomizeSettingsRows.visibleRows

internal object BottomBarCustomizeSettingsDialog {
    private const val LOG_TAG = "[BottomBarCustomizeSettingsDialog]"

    fun show(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
    ) {
        if (!settingsSession.isFeatureVisible(SettingsUserState.KEY_CUSTOM_BOTTOM_BAR)) return
        try {
            val density = context.resources.displayMetrics.density
            val padding = (16 * density).toInt()
            val groups = BottomBarSettingsItemsBuilder.bottomBarCustomizeGroups(
                prefs, texts, settingsSession::isFeatureVisible,
            )
            val floating = SettingsUserState.KEY_FLOATING_BOTTOM_BAR
            val items = (groups.directItems + groups.tabSection.items).filter { it.item.visible }
            val rows = PageCustomizeSettingsRows.createRowsByKey(context, prefs, padding, items)
            val switches = PageCustomizeSettingsRows.collectSwitchesByKey(rows).mapValues { checkNotNull(it.value) }
            for ((key, row) in rows) {
                val switch = switches.getValue(key)
                row.minimumHeight = (46 * density).toInt()
                row.setOnClickListener { switch.toggle() }
            }

            val body = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(padding, 0, padding, 0)
            }
            rows[floating]?.let(body::addView)
            val controlsIndex = body.childCount
            val scroll = SettingsDialogLayout.createDialogScrollContainer(context, body)
            val directRows = groups.directItems.filter { it.key != floating }.visibleRows(rows)
            SettingsDialogLayout.addTitledSection(
                body, context, padding,
                SettingsDialogLayout.createSectionTitle(context, padding, Text.FLOATING_BAR_TABS),
                directRows, addDividerBefore = true,
            )
            SettingsDialogLayout.addTitledSection(
                body, context, padding,
                SettingsDialogLayout.createSectionTitle(context, padding, groups.tabSection.title),
                tabRows(context, groups.tabSection.items.visibleRows(rows), padding),
                addDividerBefore = true,
            )

            val dialog = AlertDialog.Builder(context, SettingsDialogWindows.themeFor(context))
                .setTitle(Text.BOTTOM_BAR_DIALOG_TITLE)
                .setView(scroll)
                .setNeutralButton(Text.FLOATING_BAR_RESET, null)
                .setPositiveButton(Text.DONE, null)
                .create()
            var controls: FloatingBarControls? = null
            fun updateControls() {
                val enabled = switches[floating]?.isChecked == true
                if (enabled && controls == null) {
                    controls = FloatingBarControls(context, prefs, padding).also {
                        body.addView(it.view, controlsIndex)
                    }
                }
                controls?.show(enabled)
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.visibility = if (enabled) View.VISIBLE else View.GONE
            }

            var reverting = false
            switches.forEach { (key, changedSwitch) ->
                changedSwitch.setOnCheckedChangeListener { _, checked ->
                    if (reverting) return@setOnCheckedChangeListener
                    val values = BottomBarSettingsItemsBuilder.bottomBarCustomizeSaveValues(
                        isFeatureVisible = settingsSession::isFeatureVisible,
                        isChecked = { switches[it]?.isChecked == true },
                    )
                    if (!values.hasVisibleTab) {
                        reverting = true
                        changedSwitch.isChecked = !checked
                        reverting = false
                        Toast.makeText(context, Text.BOTTOM_BAR_AT_LEAST_ONE, Toast.LENGTH_SHORT).show()
                        return@setOnCheckedChangeListener
                    }
                    BottomBarSettingsItemsBuilder.putBottomBarCustomizeValues(prefs.edit(), values).apply()
                    if (key == floating) updateControls()
                }
            }
            scroll.setOnScrollChangeListener { _, _, _, _, _ -> controls?.updateViewport() }
            SettingsReloadCleanup.onDispose(dialog) {
                scroll.setOnScrollChangeListener(null)
                controls?.close()
            }
            updateControls()
            SettingsDialogWindows.showStableSubDialog(dialog, density, LOG_TAG)
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setOnClickListener { controls?.reset() }
            updateControls()
        } catch (error: Throwable) {
            XposedCompat.logW("$LOG_TAG show failed: ${error.message}")
        }
    }

    private fun tabRows(context: Context, rows: List<View>, padding: Int): List<View> {
        val config = context.resources.configuration
        if (config.screenWidthDp < 340 || config.fontScale > 1.15f) return rows
        return rows.chunked(2).map { pair ->
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                pair.forEachIndexed { index, row ->
                    addView(row, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (index > 0) marginStart = padding
                    })
                }
            }
        }
    }
}
