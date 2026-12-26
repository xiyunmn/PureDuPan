package com.xiyunmn.puredupan.hook.ui.settings

import com.xiyunmn.puredupan.hook.ui.UiText

internal object TopLevelSettingsItemsBuilder {
    fun topLevelGroups(
        primarySplashAdFeatureKey: String?,
        restrictedUnlocked: Boolean,
        defaultValues: TopLevelSettingsDefaultValues,
        actionHandlers: TopLevelSettingsActionHandlers,
        texts: SettingsTextResolver,
        isFeatureVisible: (String) -> Boolean,
    ): TopLevelSettingsGroups {
        val contentBlockItems = buildList {
            if (restrictedUnlocked) {
                addAll(
                    topLevelItems(
                        TopLevelSettingsRegistry.restrictedContentSpecs(primarySplashAdFeatureKey),
                        defaultValues,
                        actionHandlers,
                        texts,
                        isFeatureVisible,
                    )
                )
            }
            addAll(
                topLevelItems(
                    TopLevelSettingsRegistry.contentSpecs,
                    defaultValues,
                    actionHandlers,
                    texts,
                    isFeatureVisible,
                )
            )
        }

        val uiSimplifyItems = buildList {
            if (restrictedUnlocked) {
                addAll(
                    topLevelItems(
                        TopLevelSettingsRegistry.restrictedUiSpecs,
                        defaultValues,
                        actionHandlers,
                        texts,
                        isFeatureVisible,
                    )
                )
            }
            addAll(
                topLevelItems(
                    TopLevelSettingsRegistry.uiSpecs,
                    defaultValues,
                    actionHandlers,
                    texts,
                    isFeatureVisible,
                )
            )
        }

        val themeItems = buildList {
            addAll(
                topLevelItems(
                    TopLevelSettingsRegistry.themeSpecs(),
                    defaultValues,
                    actionHandlers,
                    texts,
                    isFeatureVisible,
                )
            )
            addAll(
                topLevelItems(
                    TopLevelSettingsRegistry.storageSpecs,
                    defaultValues,
                    actionHandlers,
                    texts,
                    isFeatureVisible,
                ),
            )
            if (restrictedUnlocked) {
                addAll(
                    topLevelItems(
                        TopLevelSettingsRegistry.restrictedThemeSpecs,
                        defaultValues,
                        actionHandlers,
                        texts,
                        isFeatureVisible,
                    )
                )
            }
        }

        return TopLevelSettingsGroups(
            contentBlockItems = contentBlockItems,
            uiSimplifyItems = uiSimplifyItems,
            themeItems = themeItems,
        )
    }

    fun debugItems(
        hostPackageName: String,
        showDexKitStatus: Boolean,
        dexKitSummaryText: String,
        actionHandlers: DebugSettingsActionHandlers,
        texts: SettingsTextResolver,
    ): List<SwitchItem> {
        return DebugSettingsRegistry.specs(hostPackageName).map { spec ->
            switchItemForDebugSpec(
                spec = spec,
                showDexKitStatus = showDexKitStatus,
                dexKitSummaryText = dexKitSummaryText,
                actionHandlers = actionHandlers,
                texts = texts,
            )
        }
    }

    private fun topLevelItems(
        specs: List<TopLevelSwitchSpec>,
        defaultValues: TopLevelSettingsDefaultValues,
        actionHandlers: TopLevelSettingsActionHandlers,
        texts: SettingsTextResolver,
        isFeatureVisible: (String) -> Boolean,
    ): List<SwitchItem> {
        return specs.map { spec ->
            switchItemForTopLevelSpec(
                spec = spec,
                defaultValues = defaultValues,
                actionHandlers = actionHandlers,
                texts = texts,
                isFeatureVisible = isFeatureVisible,
            )
        }
    }

    private fun switchItemForTopLevelSpec(
        spec: TopLevelSwitchSpec,
        defaultValues: TopLevelSettingsDefaultValues,
        actionHandlers: TopLevelSettingsActionHandlers,
        texts: SettingsTextResolver,
        isFeatureVisible: (String) -> Boolean,
    ): SwitchItem {
        val text = texts.text(spec.key, spec.label, spec.description)
        return SwitchItem(
            label = text.label,
            description = text.description,
            prefKey = spec.key,
            supported = isFeatureVisible(spec.key),
            defaultValue = defaultValueForTopLevelSpec(spec, defaultValues),
            actionIcon = actionIconForTopLevelSpec(spec),
            onActionClick = actionClickForTopLevelSpec(spec, actionHandlers),
            visible = isFeatureVisible(spec.key),
        )
    }

    private fun actionIconForTopLevelSpec(spec: TopLevelSwitchSpec): String? {
        return when (spec.action) {
            TopLevelSettingsAction.AUTO_DAILY_SIGN_IN_NOW -> UiText.Settings.ACTION_ICON_SIGN_IN
            TopLevelSettingsAction.NONE -> null
            else -> UiText.Settings.ACTION_ICON_SETTINGS
        }
    }

    private fun defaultValueForTopLevelSpec(
        spec: TopLevelSwitchSpec,
        defaultValues: TopLevelSettingsDefaultValues,
    ): Boolean {
        return when (spec.action) {
            TopLevelSettingsAction.POPUP_BLOCK -> defaultValues.popupBlock
            TopLevelSettingsAction.HOME_CUSTOMIZE -> defaultValues.homeCustomize
            TopLevelSettingsAction.FILE_PAGE_CUSTOMIZE -> defaultValues.filePageCustomize
            TopLevelSettingsAction.DOWNLOAD_PAGE_CUSTOMIZE -> defaultValues.downloadPageCustomize
            TopLevelSettingsAction.SEARCH_PAGE_CUSTOMIZE -> defaultValues.searchPageCustomize
            TopLevelSettingsAction.MY_PAGE_CUSTOMIZE -> defaultValues.myPageCustomize
            TopLevelSettingsAction.MEMBER_CARD_CUSTOMIZE -> defaultValues.memberCardCustomize
            TopLevelSettingsAction.BOTTOM_BAR_CUSTOMIZE -> defaultValues.bottomBarCustomize
            TopLevelSettingsAction.VIDEO_OPTIONS -> false
            TopLevelSettingsAction.PERFORMANCE_OPTIMIZE -> defaultValues.performanceOptimize
            TopLevelSettingsAction.AUTO_DAILY_SIGN_IN_NOW -> false
            TopLevelSettingsAction.STORAGE_PATH_MANAGEMENT -> defaultValues.storageRedirect
            TopLevelSettingsAction.DEFAULT_STARTUP_TAB -> false
            TopLevelSettingsAction.NONE -> false
        }
    }

    private fun actionClickForTopLevelSpec(
        spec: TopLevelSwitchSpec,
        actionHandlers: TopLevelSettingsActionHandlers,
    ): (() -> Unit)? {
        return when (spec.action) {
            TopLevelSettingsAction.POPUP_BLOCK -> actionHandlers.onPopupBlockClick
            TopLevelSettingsAction.HOME_CUSTOMIZE -> actionHandlers.onHomeCustomizeClick
            TopLevelSettingsAction.FILE_PAGE_CUSTOMIZE -> actionHandlers.onFilePageCustomizeClick
            TopLevelSettingsAction.DOWNLOAD_PAGE_CUSTOMIZE -> actionHandlers.onDownloadPageCustomizeClick
            TopLevelSettingsAction.SEARCH_PAGE_CUSTOMIZE -> actionHandlers.onSearchPageCustomizeClick
            TopLevelSettingsAction.MY_PAGE_CUSTOMIZE -> actionHandlers.onMyPageCustomizeClick
            TopLevelSettingsAction.MEMBER_CARD_CUSTOMIZE -> actionHandlers.onMemberCardCustomizeClick
            TopLevelSettingsAction.BOTTOM_BAR_CUSTOMIZE -> actionHandlers.onBottomBarCustomizeClick
            TopLevelSettingsAction.VIDEO_OPTIONS -> actionHandlers.onVideoOptionsClick
            TopLevelSettingsAction.PERFORMANCE_OPTIMIZE -> actionHandlers.onPerformanceOptimizeClick
            TopLevelSettingsAction.AUTO_DAILY_SIGN_IN_NOW -> actionHandlers.onAutoDailySignInNowClick
            TopLevelSettingsAction.STORAGE_PATH_MANAGEMENT -> actionHandlers.onStoragePathManagementClick
            TopLevelSettingsAction.DEFAULT_STARTUP_TAB -> actionHandlers.onDefaultStartupTabClick
            TopLevelSettingsAction.NONE -> null
        }
    }

    private fun switchItemForDebugSpec(
        spec: DebugSwitchSpec,
        showDexKitStatus: Boolean,
        dexKitSummaryText: String,
        actionHandlers: DebugSettingsActionHandlers,
        texts: SettingsTextResolver,
    ): SwitchItem {
        val visible = when (spec.action) {
            DebugSettingsAction.DEXKIT_STATUS -> showDexKitStatus
            else -> true
        }
        val text = spec.key?.let { key -> texts.text(key, spec.label, spec.description) }
            ?: SettingsText(spec.label, spec.description)
        return SwitchItem(
            label = text.label,
            description = text.description,
            prefKey = spec.key,
            supported = visible,
            defaultValue = false,
            actionIcon = actionIconForDebugSpec(spec, dexKitSummaryText),
            actionButtonText = spec.actionButtonText,
            statusBadgeText = statusBadgeTextForDebugSpec(spec, dexKitSummaryText),
            onStatusBadgeClick = statusBadgeClickForDebugSpec(spec, actionHandlers),
            showSwitch = spec.showSwitch,
            onActionClick = actionClickForDebugSpec(spec, actionHandlers),
            secondaryActionIcon = when (spec.action) {
                DebugSettingsAction.MANAGE_LOGS -> UiText.Settings.ACTION_ICON_CLEAR
                DebugSettingsAction.MANAGE_MODULE_SETTINGS -> UiText.Settings.IMPORT_SETTINGS_LABEL
                else -> null
            },
            onSecondaryActionClick = when (spec.action) {
                DebugSettingsAction.MANAGE_LOGS -> actionHandlers.onClearLogsClick
                DebugSettingsAction.MANAGE_MODULE_SETTINGS -> actionHandlers.onImportSettingsClick
                else -> null
            },
            visible = visible,
        )
    }

    private fun actionIconForDebugSpec(
        spec: DebugSwitchSpec,
        dexKitSummaryText: String,
    ): String? {
        return when (spec.action) {
            DebugSettingsAction.DEXKIT_STATUS -> UiText.Settings.ACTION_ICON_SIGN_IN
            DebugSettingsAction.MANAGE_LOGS -> UiText.Settings.EXPORT_LOGS_LABEL
            DebugSettingsAction.MANAGE_MODULE_SETTINGS -> UiText.Settings.EXPORT_SETTINGS_LABEL
            DebugSettingsAction.RESET_MODULE_SETTINGS -> UiText.Settings.ACTION_ICON_RESET
            DebugSettingsAction.NONE -> null
        }
    }

    private fun statusBadgeTextForDebugSpec(
        spec: DebugSwitchSpec,
        dexKitSummaryText: String,
    ): String? {
        return when (spec.action) {
            DebugSettingsAction.DEXKIT_STATUS ->
                "${UiText.Settings.DEXKIT_STATUS_BADGE_PREFIX}: ${formatDexKitSummaryForBadge(dexKitSummaryText)}"
            DebugSettingsAction.MANAGE_LOGS,
            DebugSettingsAction.MANAGE_MODULE_SETTINGS,
            DebugSettingsAction.RESET_MODULE_SETTINGS,
            DebugSettingsAction.NONE -> null
        }
    }

    private fun formatDexKitSummaryForBadge(summary: String): String {
        val parts = summary.split("/")
        return if (parts.size == 2) {
            "${parts[0].trim()} / ${parts[1].trim()}"
        } else {
            summary
        }
    }

    private fun statusBadgeClickForDebugSpec(
        spec: DebugSwitchSpec,
        actionHandlers: DebugSettingsActionHandlers,
    ): (() -> Unit)? {
        return when (spec.action) {
            DebugSettingsAction.DEXKIT_STATUS -> actionHandlers.onDexKitDetailsClick
            DebugSettingsAction.MANAGE_LOGS,
            DebugSettingsAction.MANAGE_MODULE_SETTINGS,
            DebugSettingsAction.RESET_MODULE_SETTINGS,
            DebugSettingsAction.NONE -> null
        }
    }

    private fun actionClickForDebugSpec(
        spec: DebugSwitchSpec,
        actionHandlers: DebugSettingsActionHandlers,
    ): (() -> Unit)? {
        return when (spec.action) {
            DebugSettingsAction.DEXKIT_STATUS -> actionHandlers.onDexKitScanClick
            DebugSettingsAction.MANAGE_LOGS -> actionHandlers.onExportLogsClick
            DebugSettingsAction.MANAGE_MODULE_SETTINGS -> actionHandlers.onExportSettingsClick
            DebugSettingsAction.RESET_MODULE_SETTINGS -> actionHandlers.onResetModuleSettingsClick
            DebugSettingsAction.NONE -> null
        }
    }
}
