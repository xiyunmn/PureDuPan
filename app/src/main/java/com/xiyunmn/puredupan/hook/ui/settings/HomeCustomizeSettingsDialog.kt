package com.xiyunmn.puredupan.hook.ui.settings

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.settings.registry.SettingsUserState
import com.xiyunmn.puredupan.hook.settings.runtime.SettingsRuntimeSession
import com.xiyunmn.puredupan.hook.ui.UiStyle
import com.xiyunmn.puredupan.hook.ui.UiText
import com.xiyunmn.puredupan.hook.ui.settings.PageCustomizeSettingsDialogs.LOG_TAG
import com.xiyunmn.puredupan.hook.ui.settings.PageCustomizeSettingsRows.collectSwitchesByKey
import com.xiyunmn.puredupan.hook.ui.settings.PageCustomizeSettingsRows.createDialogRoot
import com.xiyunmn.puredupan.hook.ui.settings.PageCustomizeSettingsRows.createRowsByKey
import com.xiyunmn.puredupan.hook.ui.settings.PageCustomizeSettingsRows.visibleRows

internal object HomeCustomizeSettingsDialog {
    fun show(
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

        val buttons = mutableListOf<Pair<String, TextView>>()
        fun styleOption(view: TextView, selected: Boolean, tokens: UiStyle.Tokens) {
            val strokePx = ((if (selected) 1.5f else 1f) * density).toInt().coerceAtLeast(1)
            view.background = GradientDrawable().apply {
                cornerRadius = 10f * density
                setColor(if (selected) tokens.accentSoft else tokens.surfaceAlt)
                setStroke(strokePx, if (selected) tokens.accent else tokens.divider)
            }
            view.setTextColor(if (selected) tokens.accent else tokens.textSecondary)
            view.typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

        fun repaintAll() {
            val tokens = UiStyle.tokens(context)
            buttons.forEach { (value, button) ->
                styleOption(button, value == currentValue, tokens)
            }
        }

        listOf(leftLabel to leftValue, rightLabel to rightValue).forEachIndexed { index, (label, value) ->
            val optionView = TextView(context).apply {
                text = label
                textSize = 14f
                gravity = Gravity.CENTER
                includeFontPadding = false
                isClickable = true
                isFocusable = true
                UiStyle.bindTheme(this) { tokens ->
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
}
