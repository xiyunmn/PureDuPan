package com.xiyunmn.puredupan.hook.ui.settings

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Switch
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.settings.registry.SettingsUserState
import com.xiyunmn.puredupan.hook.settings.runtime.SettingsRuntimeSession
import com.xiyunmn.puredupan.hook.ui.UiText

internal object PageCustomizeSettingsDialogs {
    private const val LOG_TAG = "[PageCustomizeSettingsDialogs]"
    private const val MY_PAGE_CONTENT_OFFSET_MIN_DP = -160
    private const val MY_PAGE_CONTENT_OFFSET_MAX_DP = 160

    fun showFilePage(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
    ) {
        try {
            if (!settingsSession.isFeatureVisible(SettingsUserState.KEY_FILE_PAGE_CUSTOMIZE)) {
                XposedCompat.logW("$LOG_TAG showFilePage skipped: unsupported host")
                return
            }
            val density = context.resources.displayMetrics.density
            val padding = (16 * density).toInt()

            val root = createDialogRoot(context, padding)
            val filePageItems = PageCustomizeSettingsItemsBuilder.filePageCustomizeItems(
                prefs = prefs,
                texts = texts,
                isFeatureVisible = settingsSession::isFeatureVisible,
            )
            val rowsByKey = createRowsByKey(context, prefs, padding, filePageItems)
            SettingsDialogLayout.addTitledSection(
                root = root,
                context = context,
                padding = padding,
                titleView = SettingsDialogLayout.createCustomHideWidgetSectionTitle(context, padding),
                rows = filePageItems.visibleRows(rowsByKey),
            )

            val switchesByKey = collectSwitchesByKey(rowsByKey)
            if (switchesByKey.values.any { it == null }) {
                XposedCompat.logW("$LOG_TAG showFilePage failed: switch view missing")
                return
            }

            val dialog = AlertDialog.Builder(context, SettingsDialogWindows.themeFor(context))
                .setTitle(UiText.Settings.FILE_PAGE_CUSTOMIZE_DIALOG_TITLE)
                .setView(SettingsDialogLayout.createDialogScrollContainer(context, root))
                .setPositiveButton(UiText.Settings.DONE, null)
                .create()
            SettingsSwitchRows.observeChanges(rowsByKey.values) {
                PageCustomizeSettingsItemsBuilder.putFilePageCustomizeValues(
                    editor = prefs.edit(),
                    isFeatureVisible = settingsSession::isFeatureVisible,
                    isChecked = { key -> switchesByKey[key]?.isChecked == true },
                ).apply()
            }
            SettingsDialogWindows.showStableSubDialog(dialog, density, LOG_TAG)
        } catch (t: Throwable) {
            XposedCompat.logW("$LOG_TAG showFilePage failed: ${t.message}")
        }
    }

    fun showDownloadPage(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
    ) {
        try {
            if (!settingsSession.isFeatureVisible(SettingsUserState.KEY_DOWNLOAD_PAGE_CUSTOMIZE)) {
                XposedCompat.logW("$LOG_TAG showDownloadPage skipped: unsupported host")
                return
            }
            val density = context.resources.displayMetrics.density
            val padding = (16 * density).toInt()

            val root = createDialogRoot(context, padding)
            val downloadPageItems = PageCustomizeSettingsItemsBuilder.downloadPageCustomizeItems(
                prefs = prefs,
                texts = texts,
                isFeatureVisible = settingsSession::isFeatureVisible,
            )
            val rowsByKey = createRowsByKey(context, prefs, padding, downloadPageItems)
            SettingsDialogLayout.addTitledSection(
                root = root,
                context = context,
                padding = padding,
                titleView = SettingsDialogLayout.createCustomHideWidgetSectionTitle(context, padding),
                rows = downloadPageItems.visibleRows(rowsByKey),
            )

            val switchesByKey = collectSwitchesByKey(rowsByKey)
            if (switchesByKey.values.any { it == null }) {
                XposedCompat.logW("$LOG_TAG showDownloadPage failed: switch view missing")
                return
            }

            val dialog = AlertDialog.Builder(context, SettingsDialogWindows.themeFor(context))
                .setTitle(UiText.Settings.DOWNLOAD_PAGE_CUSTOMIZE_DIALOG_TITLE)
                .setView(SettingsDialogLayout.createDialogScrollContainer(context, root))
                .setPositiveButton(UiText.Settings.DONE, null)
                .create()
            SettingsSwitchRows.observeChanges(rowsByKey.values) {
                PageCustomizeSettingsItemsBuilder.putDownloadPageCustomizeValues(
                    editor = prefs.edit(),
                    isFeatureVisible = settingsSession::isFeatureVisible,
                    isChecked = { key -> switchesByKey[key]?.isChecked == true },
                ).apply()
            }
            SettingsDialogWindows.showStableSubDialog(dialog, density, LOG_TAG)
        } catch (t: Throwable) {
            XposedCompat.logW("$LOG_TAG showDownloadPage failed: ${t.message}")
        }
    }

    fun showPopupBlock(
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

    fun showSearchPage(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
    ) {
        try {
            if (!settingsSession.isFeatureVisible(SettingsUserState.KEY_SEARCH_PAGE_CUSTOMIZE)) {
                XposedCompat.logW("$LOG_TAG showSearchPage skipped: unsupported host")
                return
            }
            val density = context.resources.displayMetrics.density
            val padding = (16 * density).toInt()

            val root = createDialogRoot(context, padding)
            val searchPageItems = PageCustomizeSettingsItemsBuilder.searchPageCustomizeItems(
                prefs = prefs,
                texts = texts,
                isFeatureVisible = settingsSession::isFeatureVisible,
            )
            val rowsByKey = createRowsByKey(context, prefs, padding, searchPageItems)
            SettingsDialogLayout.addTitledSection(
                root = root,
                context = context,
                padding = padding,
                titleView = SettingsDialogLayout.createCustomHideWidgetSectionTitle(context, padding),
                rows = searchPageItems.visibleRows(rowsByKey),
            )

            val switchesByKey = collectSwitchesByKey(rowsByKey)
            if (switchesByKey.values.any { it == null }) {
                XposedCompat.logW("$LOG_TAG showSearchPage failed: switch view missing")
                return
            }

            val dialog = AlertDialog.Builder(context, SettingsDialogWindows.themeFor(context))
                .setTitle(UiText.Settings.SEARCH_PAGE_CUSTOMIZE_DIALOG_TITLE)
                .setView(SettingsDialogLayout.createDialogScrollContainer(context, root))
                .setPositiveButton(UiText.Settings.DONE, null)
                .create()
            SettingsSwitchRows.observeChanges(rowsByKey.values) {
                PageCustomizeSettingsItemsBuilder.putSearchPageCustomizeValues(
                    editor = prefs.edit(),
                    isFeatureVisible = settingsSession::isFeatureVisible,
                    isChecked = { key -> switchesByKey[key]?.isChecked == true },
                ).apply()
            }
            SettingsDialogWindows.showStableSubDialog(dialog, density, LOG_TAG)
        } catch (t: Throwable) {
            XposedCompat.logW("$LOG_TAG showSearchPage failed: ${t.message}")
        }
    }

    fun showHome(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
    ) {
        try {
            if (!settingsSession.isFeatureVisible(SettingsUserState.KEY_HOME_CUSTOMIZE)) {
                XposedCompat.logW("$LOG_TAG showHome skipped: unsupported host")
                return
            }
            val density = context.resources.displayMetrics.density
            val padding = (16 * density).toInt()

            val root = createDialogRoot(context, padding)
            val homeItems = PageCustomizeSettingsItemsBuilder.homeCustomizeItems(
                prefs = prefs,
                texts = texts,
                isFeatureVisible = settingsSession::isFeatureVisible,
            )
            val rowsByKey = createRowsByKey(context, prefs, padding, homeItems)
            val recentItemLimitSlider = MemberCardSettingsControls.createIntSliderRow(
                context = context,
                label = UiText.Settings.HOME_RECENT_ITEM_LIMIT_VALUE_LABEL,
                description = UiText.Settings.HOME_RECENT_ITEM_LIMIT_VALUE_DESC,
                padding = padding,
                minValue = SettingsUserState.HOME_RECENT_ITEM_LIMIT_MIN,
                maxValue = SettingsUserState.HOME_RECENT_ITEM_LIMIT_MAX,
                initialValue = SettingsUserState.readHomeRecentItemLimit(prefs),
                valueFormatter = { value -> "${value} 条" },
            )
            val saveItemLimitSlider = MemberCardSettingsControls.createIntSliderRow(
                context = context,
                label = UiText.Settings.HOME_SAVE_ITEM_LIMIT_LABEL,
                description = UiText.Settings.HOME_SAVE_ITEM_LIMIT_DESC,
                padding = padding,
                minValue = SettingsUserState.HOME_SAVE_ITEM_LIMIT_MIN,
                maxValue = SettingsUserState.HOME_SAVE_ITEM_LIMIT_MAX,
                initialValue = SettingsUserState.readHomeSaveItemLimit(prefs),
                valueFormatter = { value -> "${value} 项" },
            )
            val linkItemLimitSlider = MemberCardSettingsControls.createIntSliderRow(
                context = context,
                label = UiText.Settings.HOME_LINK_ITEM_LIMIT_LABEL,
                description = UiText.Settings.HOME_LINK_ITEM_LIMIT_DESC,
                padding = padding,
                minValue = SettingsUserState.HOME_LINK_ITEM_LIMIT_MIN,
                maxValue = SettingsUserState.HOME_LINK_ITEM_LIMIT_MAX,
                initialValue = SettingsUserState.readHomeLinkItemLimit(prefs),
                valueFormatter = { value -> "${value} 项" },
            )
            var selectedTopBarLockMode = SettingsUserState.readHomeTopBarLockMode(prefs)
            var onTopBarLockModeChanged: (() -> Unit)? = null
            val topBarLockModeSelector = createBinaryHighlightSelectorRow(
                context = context,
                padding = padding,
                leftLabel = UiText.Settings.HOME_TOP_BAR_LOCK_COMPACT_LABEL,
                leftValue = SettingsUserState.HOME_TOP_BAR_LOCK_MODE_COMPACT,
                rightLabel = UiText.Settings.HOME_TOP_BAR_LOCK_EXPANDED_LABEL,
                rightValue = SettingsUserState.HOME_TOP_BAR_LOCK_MODE_EXPANDED,
                initialValue = selectedTopBarLockMode,
                onSelected = { mode ->
                    selectedTopBarLockMode = mode
                    onTopBarLockModeChanged?.invoke()
                },
            )

            fun visibleHomeRows(section: HomeCustomizeSettingsSection): List<View> {
                return PageCustomizeSettingsItemsBuilder.homeCustomizeItemsIn(section, homeItems)
                    .visibleRows(rowsByKey)
            }

            val extendedFeatureRows = buildList {
                PageCustomizeSettingsItemsBuilder.homeCustomizeItemsIn(
                    HomeCustomizeSettingsSection.EXTENDED_FEATURE,
                    homeItems,
                ).filter { it.item.visible }.forEach { entry ->
                    rowsByKey[entry.key]?.let(::add)
                    if (
                        entry.key == SettingsUserState.KEY_HOME_TOP_BAR_LOCK_ENABLED &&
                        settingsSession.isFeatureVisible(SettingsUserState.KEY_HOME_TOP_BAR_LOCK_MODE)
                    ) {
                        add(topBarLockModeSelector.row)
                    }
                }
            }

            SettingsDialogLayout.addTitledSection(
                root = root,
                context = context,
                padding = padding,
                titleView = SettingsDialogLayout.createHomeExtendedFeaturesSectionTitle(context, padding),
                rows = extendedFeatureRows,
                addDividerBefore = root.childCount > 0,
            )
            SettingsDialogLayout.addTitledSection(
                root = root,
                context = context,
                padding = padding,
                titleView = SettingsDialogLayout.createCustomHideWidgetSectionTitle(context, padding),
                rows = visibleHomeRows(HomeCustomizeSettingsSection.TOP_WIDGET),
                addDividerBefore = root.childCount > 0,
            )
            SettingsDialogLayout.addTitledSection(
                root = root,
                context = context,
                padding = padding,
                titleView = SettingsDialogLayout.createCustomHideSectionSectionTitle(context, padding),
                rows = visibleHomeRows(HomeCustomizeSettingsSection.CONTENT_SECTION),
                addDividerBefore = root.childCount > 0,
            )
            val customSectionRows = buildList {
                PageCustomizeSettingsItemsBuilder.homeCustomizeItemsIn(
                    HomeCustomizeSettingsSection.CUSTOM_SECTION_DISPLAY,
                    homeItems,
                ).filter { it.item.visible }.forEach { entry ->
                    rowsByKey[entry.key]?.let(::add)
                    if (
                        entry.key == SettingsUserState.KEY_HOME_RECENT_ITEM_LIMIT_ENABLED &&
                        settingsSession.isFeatureVisible(SettingsUserState.KEY_HOME_RECENT_ITEM_LIMIT)
                    ) {
                        add(recentItemLimitSlider.row)
                    }
                    if (
                        (
                            entry.key == SettingsUserState.KEY_HOME_SAVE_VERTICAL_LAYOUT ||
                                entry.key == SettingsUserState.KEY_HOME_SAVE_ITEM_LIMIT_ENABLED
                            ) &&
                        settingsSession.isFeatureVisible(SettingsUserState.KEY_HOME_SAVE_ITEM_LIMIT)
                    ) {
                        add(saveItemLimitSlider.row)
                    }
                    if (
                        (
                            entry.key == SettingsUserState.KEY_HOME_SAVE_VERTICAL_LAYOUT ||
                                entry.key == SettingsUserState.KEY_HOME_LINK_ITEM_LIMIT_ENABLED
                            ) &&
                        settingsSession.isFeatureVisible(SettingsUserState.KEY_HOME_LINK_ITEM_LIMIT)
                    ) {
                        add(linkItemLimitSlider.row)
                    }
                }
            }
            SettingsDialogLayout.addTitledSection(
                root = root,
                context = context,
                padding = padding,
                titleView = SettingsDialogLayout.createCustomSectionDisplaySectionTitle(context, padding),
                rows = customSectionRows,
                addDividerBefore = root.childCount > 0,
            )

            val switchesByKey = collectSwitchesByKey(rowsByKey)
            if (switchesByKey.values.any { it == null }) {
                XposedCompat.logW("$LOG_TAG showHome failed: switch view missing")
                return
            }
            val recentItemLimitSwitch =
                switchesByKey[SettingsUserState.KEY_HOME_RECENT_ITEM_LIMIT_ENABLED]
            val topBarLockSwitch =
                switchesByKey[SettingsUserState.KEY_HOME_TOP_BAR_LOCK_ENABLED]
            fun updateTopBarLockModeSelectorEnabled() {
                setViewTreeEnabled(
                    topBarLockModeSelector.row,
                    topBarLockSwitch?.isChecked == true,
                )
            }
            topBarLockSwitch?.setOnCheckedChangeListener { _, _ ->
                updateTopBarLockModeSelectorEnabled()
            }
            updateTopBarLockModeSelectorEnabled()
            val saveLimitParentKey =
                if (settingsSession.isFeatureVisible(SettingsUserState.KEY_HOME_SAVE_ITEM_LIMIT_ENABLED)) {
                    SettingsUserState.KEY_HOME_SAVE_ITEM_LIMIT_ENABLED
                } else {
                    SettingsUserState.KEY_HOME_SAVE_VERTICAL_LAYOUT
                }
            val linkLimitParentKey =
                if (settingsSession.isFeatureVisible(SettingsUserState.KEY_HOME_LINK_ITEM_LIMIT_ENABLED)) {
                    SettingsUserState.KEY_HOME_LINK_ITEM_LIMIT_ENABLED
                } else {
                    SettingsUserState.KEY_HOME_SAVE_VERTICAL_LAYOUT
                }
            val saveItemLimitToggleSwitch = switchesByKey[saveLimitParentKey]
            val linkItemLimitToggleSwitch = switchesByKey[linkLimitParentKey]
            fun updateRecentItemLimitSliderEnabled() {
                setViewTreeEnabled(
                    recentItemLimitSlider.row,
                    recentItemLimitSwitch?.isChecked == true,
                )
            }
            recentItemLimitSwitch?.setOnCheckedChangeListener { _, _ ->
                updateRecentItemLimitSliderEnabled()
            }
            updateRecentItemLimitSliderEnabled()
            fun updateSaveItemLimitSliderEnabled() {
                setViewTreeEnabled(
                    saveItemLimitSlider.row,
                    saveItemLimitToggleSwitch?.isChecked == true,
                )
            }
            fun updateLinkItemLimitSliderEnabled() {
                setViewTreeEnabled(
                    linkItemLimitSlider.row,
                    linkItemLimitToggleSwitch?.isChecked == true,
                )
            }
            if (saveItemLimitToggleSwitch === linkItemLimitToggleSwitch) {
                saveItemLimitToggleSwitch?.setOnCheckedChangeListener { _, _ ->
                    updateSaveItemLimitSliderEnabled()
                    updateLinkItemLimitSliderEnabled()
                }
            } else {
                saveItemLimitToggleSwitch?.setOnCheckedChangeListener { _, _ ->
                    updateSaveItemLimitSliderEnabled()
                }
                linkItemLimitToggleSwitch?.setOnCheckedChangeListener { _, _ ->
                    updateLinkItemLimitSliderEnabled()
                }
            }
            updateSaveItemLimitSliderEnabled()
            updateLinkItemLimitSliderEnabled()

            val dialog = AlertDialog.Builder(context, SettingsDialogWindows.themeFor(context))
                .setTitle(UiText.Settings.HOME_CUSTOMIZE_DIALOG_TITLE)
                .setView(SettingsDialogLayout.createDialogScrollContainer(context, root))
                .setPositiveButton(UiText.Settings.DONE, null)
                .create()
            val persistValues = {
                PageCustomizeSettingsItemsBuilder.putHomeCustomizeValues(
                    editor = prefs.edit(),
                    isFeatureVisible = settingsSession::isFeatureVisible,
                    isChecked = { key -> switchesByKey[key]?.isChecked == true },
                    recentItemLimit = recentItemLimitSlider.getValue(),
                    saveItemLimit = saveItemLimitSlider.getValue(),
                    linkItemLimit = linkItemLimitSlider.getValue(),
                    topBarLockMode = selectedTopBarLockMode,
                ).apply()
            }
            onTopBarLockModeChanged = persistValues
            SettingsSwitchRows.observeChanges(rowsByKey.values, persistValues)
            recentItemLimitSlider.setOnValueChanged(persistValues)
            saveItemLimitSlider.setOnValueChanged(persistValues)
            linkItemLimitSlider.setOnValueChanged(persistValues)
            SettingsDialogWindows.showStableSubDialog(dialog, density, LOG_TAG)
        } catch (t: Throwable) {
            XposedCompat.logW("$LOG_TAG showHome failed: ${t.message}")
        }
    }

    fun showMyPage(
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

    private class BinaryHighlightSelectorRow(
        val row: LinearLayout,
    )

    /** 左右排布、高亮选中态的双选项分段控件，跟随宿主主题实时重绘。 */
    private fun createBinaryHighlightSelectorRow(
        context: Context,
        padding: Int,
        leftLabel: String,
        leftValue: String,
        rightLabel: String,
        rightValue: String,
        initialValue: String,
        onSelected: (String) -> Unit,
    ): BinaryHighlightSelectorRow {
        val density = context.resources.displayMetrics.density
        var currentValue = initialValue
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, (4 * density).toInt(), 0, (padding * 0.6f).toInt())
        }

        val buttons = mutableListOf<Pair<String, android.widget.TextView>>()
        fun styleOption(view: android.widget.TextView, selected: Boolean, tokens: com.xiyunmn.puredupan.hook.ui.UiStyle.Tokens) {
            val strokePx = ((if (selected) 1.5f else 1f) * density).toInt().coerceAtLeast(1)
            view.background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 10f * density
                setColor(if (selected) tokens.accentSoft else tokens.surfaceAlt)
                setStroke(strokePx, if (selected) tokens.accent else tokens.divider)
            }
            view.setTextColor(if (selected) tokens.accent else tokens.textSecondary)
            view.typeface = if (selected) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
        }

        fun repaintAll() {
            val tokens = com.xiyunmn.puredupan.hook.ui.UiStyle.tokens(context)
            buttons.forEach { (value, button) ->
                styleOption(button, value == currentValue, tokens)
            }
        }

        listOf(leftLabel to leftValue, rightLabel to rightValue).forEachIndexed { index, (label, value) ->
            val optionView = android.widget.TextView(context).apply {
                text = label
                textSize = 14f
                gravity = android.view.Gravity.CENTER
                includeFontPadding = false
                isClickable = true
                isFocusable = true
                com.xiyunmn.puredupan.hook.ui.UiStyle.bindTheme(this) { tokens ->
                    styleOption(this, value == currentValue, tokens)
                }
                setOnClickListener {
                    if (currentValue != value) {
                        currentValue = value
                        repaintAll()
                        onSelected(value)
                    }
                }
            }
            buttons += value to optionView
            row.addView(
                optionView,
                LinearLayout.LayoutParams(0, (44 * density).toInt(), 1f).apply {
                    if (index > 0) marginStart = (8 * density).toInt()
                },
            )
        }
        return BinaryHighlightSelectorRow(row)
    }

    private fun createDialogRoot(context: Context, padding: Int): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding, padding, 0)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }
    }

    private fun createRowsByKey(
        context: Context,
        prefs: SharedPreferences,
        padding: Int,
        items: List<KeyedSwitchItem>,
    ): LinkedHashMap<String, View> {
        val rowsByKey = linkedMapOf<String, View>()
        for (entry in items) {
            val item = entry.item
            rowsByKey[entry.key] = SettingsSwitchRows.create(
                context = context,
                prefs = prefs,
                label = item.label,
                description = item.description,
                prefKey = item.prefKey,
                padding = padding,
                enabled = item.supported,
                defaultValue = item.defaultValue,
                actionIcon = item.actionIcon,
                onActionClick = item.onActionClick,
                linkedPrefKeys = item.linkedPrefKeys,
                showSwitch = item.showSwitch,
            )
        }
        return rowsByKey
    }

    private fun collectSwitchesByKey(rowsByKey: Map<String, View>): LinkedHashMap<String, Switch?> {
        val switchesByKey = linkedMapOf<String, Switch?>()
        for ((key, row) in rowsByKey) {
            switchesByKey[key] = SettingsSwitchRows.findSwitchView(row)
        }
        return switchesByKey
    }

    private fun setViewTreeEnabled(root: View, enabled: Boolean) {
        setViewEnabledRecursively(root, enabled)
        root.alpha = if (enabled) 1f else 0.45f
    }

    private fun setViewEnabledRecursively(root: View, enabled: Boolean) {
        root.isEnabled = enabled
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) {
                setViewEnabledRecursively(root.getChildAt(index), enabled)
            }
        }
    }

    private fun List<KeyedSwitchItem>.visibleRows(rowsByKey: Map<String, View>): List<View> {
        return filter { it.item.visible }
            .mapNotNull { rowsByKey[it.key] }
    }

}
