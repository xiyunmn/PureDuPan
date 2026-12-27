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

internal object BasicPageCustomizeSettingsDialogs {
    fun showFilePage(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
    ) = showBasicPage(
        context = context,
        prefs = prefs,
        settingsSession = settingsSession,
        texts = texts,
        actionName = "showFilePage",
        featureKey = SettingsUserState.KEY_FILE_PAGE_CUSTOMIZE,
        dialogTitle = UiText.Settings.FILE_PAGE_CUSTOMIZE_DIALOG_TITLE,
        sectionTitle = FilePageCustomizeSettingsRegistry::sectionTitle,
        buildItems = PageCustomizeSettingsItemsBuilder::filePageCustomizeItems,
        putValues = PageCustomizeSettingsItemsBuilder::putFilePageCustomizeValues,
    )

    fun showDownloadPage(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
    ) = showBasicPage(
        context = context,
        prefs = prefs,
        settingsSession = settingsSession,
        texts = texts,
        actionName = "showDownloadPage",
        featureKey = SettingsUserState.KEY_DOWNLOAD_PAGE_CUSTOMIZE,
        dialogTitle = UiText.Settings.DOWNLOAD_PAGE_CUSTOMIZE_DIALOG_TITLE,
        buildItems = PageCustomizeSettingsItemsBuilder::downloadPageCustomizeItems,
        putValues = PageCustomizeSettingsItemsBuilder::putDownloadPageCustomizeValues,
    )

    fun showSearchPage(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
    ) = showBasicPage(
        context = context,
        prefs = prefs,
        settingsSession = settingsSession,
        texts = texts,
        actionName = "showSearchPage",
        featureKey = SettingsUserState.KEY_SEARCH_PAGE_CUSTOMIZE,
        dialogTitle = UiText.Settings.SEARCH_PAGE_CUSTOMIZE_DIALOG_TITLE,
        buildItems = PageCustomizeSettingsItemsBuilder::searchPageCustomizeItems,
        putValues = PageCustomizeSettingsItemsBuilder::putSearchPageCustomizeValues,
    )

    private fun showBasicPage(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
        actionName: String,
        featureKey: String,
        dialogTitle: String,
        sectionTitle: (String) -> String = { UiText.Settings.CUSTOM_HIDE_WIDGET_SECTION_TITLE },
        buildItems: (SharedPreferences, SettingsTextResolver, (String) -> Boolean) -> List<KeyedSwitchItem>,
        putValues: (SharedPreferences.Editor, (String) -> Boolean, (String) -> Boolean) -> SharedPreferences.Editor,
    ) {
        try {
            if (!settingsSession.isFeatureVisible(featureKey)) {
                XposedCompat.logW("$LOG_TAG $actionName skipped: unsupported host")
                return
            }
            val density = context.resources.displayMetrics.density
            val padding = (16 * density).toInt()

            val root = createDialogRoot(context, padding)
            val items = buildItems(prefs, texts, settingsSession::isFeatureVisible)
            val rowsByKey = createRowsByKey(context, prefs, padding, items)
            for ((title, group) in items.groupBy { sectionTitle(it.key) }) {
                SettingsDialogLayout.addTitledSection(
                    root = root,
                    context = context,
                    padding = padding,
                    titleView = SettingsDialogLayout.createSectionTitle(context, padding, title),
                    rows = group.visibleRows(rowsByKey),
                    addDividerBefore = root.childCount > 0,
                )
            }

            val switchesByKey = collectSwitchesByKey(rowsByKey)
            if (switchesByKey.values.any { it == null }) {
                XposedCompat.logW("$LOG_TAG $actionName failed: switch view missing")
                return
            }

            val dialog = AlertDialog.Builder(context, SettingsDialogWindows.themeFor(context))
                .setTitle(dialogTitle)
                .setView(SettingsDialogLayout.createDialogScrollContainer(context, root))
                .setPositiveButton(UiText.Settings.DONE, null)
                .create()
            SettingsSwitchRows.observeChanges(rowsByKey.values) {
                putValues(
                    prefs.edit(),
                    settingsSession::isFeatureVisible,
                ) { key -> switchesByKey[key]?.isChecked == true }.apply()
            }
            SettingsDialogWindows.showStableSubDialog(dialog, density, LOG_TAG)
        } catch (t: Throwable) {
            XposedCompat.logW("$LOG_TAG $actionName failed: ${t.message}")
        }
    }
}
