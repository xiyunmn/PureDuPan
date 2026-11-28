package com.xiyunmn.puredupan.hook.ui.settings

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.view.View
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.settings.registry.SettingsUserState
import com.xiyunmn.puredupan.hook.settings.runtime.SettingsRuntimeSession
import com.xiyunmn.puredupan.hook.ui.UiText
import com.xiyunmn.puredupan.hook.ui.settings.PageCustomizeSettingsDialogs.LOG_TAG
import com.xiyunmn.puredupan.hook.ui.settings.PageCustomizeSettingsRows.collectSwitchesByKey
import com.xiyunmn.puredupan.hook.ui.settings.PageCustomizeSettingsRows.createDialogRoot
import com.xiyunmn.puredupan.hook.ui.settings.PageCustomizeSettingsRows.createRowsByKey
import com.xiyunmn.puredupan.hook.ui.settings.PageCustomizeSettingsRows.visibleRows

internal object MyPageCustomizeSettingsDialog {
    private const val MY_PAGE_CONTENT_OFFSET_MIN_DP = -160
    private const val MY_PAGE_CONTENT_OFFSET_MAX_DP = 160

    fun show(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
    ) {
        try {
            if (!settingsSession.isFeatureVisible(SettingsUserState.KEY_MY_PAGE_CUSTOMIZE)) {
                XposedCompat.logW("$LOG_TAG showMyPage skipped: unsupported host")
                return
            }
            val density = context.resources.displayMetrics.density
            val padding = (16 * density).toInt()

            val root = createDialogRoot(context, padding)
            val myPageItems = PageCustomizeSettingsItemsBuilder.myPageCustomizeItems(
                prefs = prefs,
                texts = texts,
                isFeatureVisible = settingsSession::isFeatureVisible,
            )
            val rowsByKey = createRowsByKey(context, prefs, padding, myPageItems)
            val offsetText = texts.text(
                SettingsUserState.KEY_MY_PAGE_CONTENT_OFFSET_Y_DP,
                UiText.Settings.MY_PAGE_CONTENT_OFFSET_Y_LABEL,
                UiText.Settings.MY_PAGE_CONTENT_OFFSET_Y_DESC,
            )
            val manualOffsetSlider = MemberCardSettingsControls.createIntSliderRow(
                context = context,
                label = offsetText.label,
                description = offsetText.description.orEmpty(),
                padding = padding,
                minValue = MY_PAGE_CONTENT_OFFSET_MIN_DP,
                maxValue = MY_PAGE_CONTENT_OFFSET_MAX_DP,
                initialValue = prefs.getInt(SettingsUserState.KEY_MY_PAGE_CONTENT_OFFSET_Y_DP, 0),
                valueFormatter = UiText.Settings::myPageContentOffset,
            )

            fun visibleMyPageRows(section: MyPageCustomizeSettingsSection): List<View> {
                return PageCustomizeSettingsItemsBuilder.myPageCustomizeItemsIn(section, myPageItems)
                    .visibleRows(rowsByKey)
            }

            val positionRows = visibleMyPageRows(MyPageCustomizeSettingsSection.POSITION).toMutableList()
            if (settingsSession.isFeatureVisible(SettingsUserState.KEY_MY_PAGE_CONTENT_OFFSET_Y_DP)) {
                positionRows += manualOffsetSlider.row
            }
            SettingsDialogLayout.addTitledSection(
                root = root,
                context = context,
                padding = padding,
                titleView = SettingsDialogLayout.createMyPageContentPositionSectionTitle(context, padding),
                rows = positionRows,
            )
            SettingsDialogLayout.addTitledSection(
                root = root,
                context = context,
                padding = padding,
                titleView = SettingsDialogLayout.createCustomHideWidgetSectionTitle(context, padding),
                rows = visibleMyPageRows(MyPageCustomizeSettingsSection.WIDGET),
                addDividerBefore = root.childCount > 0,
            )
            SettingsDialogLayout.addTitledSection(
                root = root,
                context = context,
                padding = padding,
                titleView = SettingsDialogLayout.createCustomHideTextWidgetSectionTitle(context, padding),
                rows = visibleMyPageRows(MyPageCustomizeSettingsSection.TEXT_WIDGET),
                addDividerBefore = root.childCount > 0,
            )

            val switchesByKey = collectSwitchesByKey(rowsByKey)
            if (switchesByKey.values.any { it == null }) {
                XposedCompat.logW("$LOG_TAG showMyPage failed: switch view missing")
                return
            }
            val autoFollowSwitch =
                switchesByKey[SettingsUserState.KEY_MY_PAGE_CONTENT_AUTO_FOLLOW_MEMBER_CARD]
            val manualOffsetSwitch =
                switchesByKey[SettingsUserState.KEY_MY_PAGE_CONTENT_MANUAL_OFFSET]
            if (autoFollowSwitch == null || manualOffsetSwitch == null) {
                XposedCompat.logW("$LOG_TAG showMyPage failed: position switch missing")
                return
            }
            if (autoFollowSwitch.isChecked && manualOffsetSwitch.isChecked) {
                manualOffsetSwitch.isChecked = false
            }

            fun updateManualOffsetRow() {
                SettingsSwitchRows.setRowEnabled(
                    manualOffsetSlider.row,
                    manualOffsetSwitch.isChecked,
                )
                manualOffsetSlider.setEnabled(manualOffsetSwitch.isChecked)
            }
            autoFollowSwitch.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked && manualOffsetSwitch.isChecked) {
                    manualOffsetSwitch.isChecked = false
                }
                updateManualOffsetRow()
            }
            manualOffsetSwitch.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked && autoFollowSwitch.isChecked) {
                    autoFollowSwitch.isChecked = false
                }
                updateManualOffsetRow()
            }
            updateManualOffsetRow()

            val dialog = AlertDialog.Builder(context, SettingsDialogWindows.themeFor(context))
                .setTitle(UiText.Settings.MY_PAGE_CUSTOMIZE_DIALOG_TITLE)
                .setView(SettingsDialogLayout.createDialogScrollContainer(context, root))
                .setPositiveButton(UiText.Settings.DONE, null)
                .create()
            val persistValues = {
                PageCustomizeSettingsItemsBuilder.putMyPageCustomizeValues(
                    editor = prefs.edit(),
                    isFeatureVisible = settingsSession::isFeatureVisible,
                    isChecked = { key -> switchesByKey[key]?.isChecked == true },
                    manualOffsetYDp = manualOffsetSlider.getValue(),
                ).apply()
            }
            SettingsSwitchRows.observeChanges(rowsByKey.values, persistValues)
            manualOffsetSlider.setOnValueChanged(persistValues)
            SettingsDialogWindows.showStableSubDialog(dialog, density, LOG_TAG)
        } catch (t: Throwable) {
            XposedCompat.logW("$LOG_TAG showMyPage failed: ${t.message}")
        }
    }
}
