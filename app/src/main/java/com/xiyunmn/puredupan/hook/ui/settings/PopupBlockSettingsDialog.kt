package com.xiyunmn.puredupan.hook.ui.settings

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.settings.registry.SettingsUserState
import com.xiyunmn.puredupan.hook.settings.runtime.SettingsRuntimeSession
import com.xiyunmn.puredupan.hook.ui.UiText
import com.xiyunmn.puredupan.hook.ui.settings.PageCustomizeSettingsDialogs.LOG_TAG
import com.xiyunmn.puredupan.hook.ui.settings.PageCustomizeSettingsRows.collectSwitchesByKey
import com.xiyunmn.puredupan.hook.ui.settings.PageCustomizeSettingsRows.createDialogRoot
import com.xiyunmn.puredupan.hook.ui.settings.PageCustomizeSettingsRows.createRowsByKey
import com.xiyunmn.puredupan.hook.ui.settings.PageCustomizeSettingsRows.visibleRows

internal object PopupBlockSettingsDialog {
    fun show(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
    ) {
        try {
            if (!settingsSession.isFeatureVisible(SettingsUserState.KEY_POPUP_BLOCK)) {
                XposedCompat.logW("$LOG_TAG showPopupBlock skipped: unsupported host")
                return
            }
            val density = context.resources.displayMetrics.density
            val padding = (16 * density).toInt()

            val root = createDialogRoot(context, padding)
            val popupBlockItems = PageCustomizeSettingsItemsBuilder.popupBlockItems(
                prefs = prefs,
                texts = texts,
                isFeatureVisible = settingsSession::isFeatureVisible,
            )
            val rowsByKey = createRowsByKey(context, prefs, padding, popupBlockItems)
            val switchesByKey = collectSwitchesByKey(rowsByKey)
            if (switchesByKey.values.any { it == null }) {
                XposedCompat.logW("$LOG_TAG showPopupBlock failed: switch view missing")
                return
            }

            val enableAllRow = SettingsSwitchRows.create(
                context = context,
                prefs = prefs,
                label = UiText.Settings.POPUP_BLOCK_ENABLE_ALL_LABEL,
                description = UiText.Settings.POPUP_BLOCK_ENABLE_ALL_DESC,
                prefKey = null,
                padding = padding,
                defaultValue = PageCustomizeSettingsItemsBuilder.areAllPopupBlockOptionsEnabled(
                    isFeatureVisible = settingsSession::isFeatureVisible,
                    isChecked = { key -> switchesByKey[key]?.isChecked == true },
                ),
            )
            val enableAllSwitch = SettingsSwitchRows.findSwitchView(enableAllRow) ?: return
            val visibleSwitches = popupBlockItems.filter { it.item.visible }
                .mapNotNull { switchesByKey[it.key] }
            fun persistPopupValues() {
                PageCustomizeSettingsItemsBuilder.putPopupBlockValues(
                    prefs = prefs,
                    editor = prefs.edit(),
                    isFeatureVisible = settingsSession::isFeatureVisible,
                    isChecked = { key -> switchesByKey[key]?.isChecked == true },
                    enableMaster = enableAllSwitch.isChecked,
                ).apply()
            }
            var updatingSwitches = false
            enableAllSwitch.setOnCheckedChangeListener { _, checked ->
                if (updatingSwitches) return@setOnCheckedChangeListener
                updatingSwitches = true
                try {
                    visibleSwitches.forEach { it.isChecked = checked }
                } finally {
                    updatingSwitches = false
                }
                persistPopupValues()
            }
            visibleSwitches.forEach { child ->
                child.setOnCheckedChangeListener { _, _ ->
                    if (updatingSwitches) return@setOnCheckedChangeListener
                    updatingSwitches = true
                    try {
                        enableAllSwitch.isChecked = PageCustomizeSettingsItemsBuilder
                            .areAllPopupBlockOptionsEnabled(
                                isFeatureVisible = settingsSession::isFeatureVisible,
                                isChecked = { key -> switchesByKey[key]?.isChecked == true },
                            )
                    } finally {
                        updatingSwitches = false
                    }
                    persistPopupValues()
                }
            }
            root.addView(enableAllRow)
            for (section in PopupBlockSettingsSection.entries) {
                val rows = popupBlockItems.filter {
                    PopupBlockSettingsRegistry.sectionFor(it.key) == section
                }.visibleRows(rowsByKey)
                SettingsDialogLayout.addTitledSection(
                    root = root,
                    context = context,
                    padding = padding,
                    titleView = SettingsDialogLayout.createPerformanceSectionTitle(context, padding, section.title),
                    rows = rows,
                    addDividerBefore = true,
                )
            }

            val dialog = AlertDialog.Builder(context, SettingsDialogWindows.themeFor(context))
                .setTitle(UiText.Settings.POPUP_BLOCK_LABEL)
                .setView(SettingsDialogLayout.createDialogScrollContainer(context, root))
                .setPositiveButton(UiText.Settings.DONE, null)
                .create()
            SettingsDialogWindows.showStableSubDialog(dialog, density, LOG_TAG)
        } catch (t: Throwable) {
            XposedCompat.logW("$LOG_TAG showPopupBlock failed: ${t.message}")
        }
    }
}
