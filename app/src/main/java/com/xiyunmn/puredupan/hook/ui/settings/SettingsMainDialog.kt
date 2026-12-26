package com.xiyunmn.puredupan.hook.ui.settings

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.text.Selection
import android.text.Spannable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.runtime.AutoDailySignInRuntime
import com.xiyunmn.puredupan.hook.settings.registry.SettingsDexKitState
import com.xiyunmn.puredupan.hook.settings.registry.SettingsUserState
import com.xiyunmn.puredupan.hook.settings.runtime.SettingsRuntimeSession
import com.xiyunmn.puredupan.hook.ui.SettingsMenuHook
import com.xiyunmn.puredupan.hook.ui.UiStyle
import com.xiyunmn.puredupan.hook.ui.UiText
import com.xiyunmn.puredupan.hook.ui.showRestrictedFeatureWarningDialog

private const val RESTRICTED_FEATURE_UNLOCK_TAP_COUNT = 5
private const val DEXKIT_SUMMARY_REFRESH_MS = 1000L

internal object SettingsMainDialog {
    @Volatile private var versionTapCount = 0
    private val reopenHandler = Handler(Looper.getMainLooper())

    fun disposeForReload() {
        reopenHandler.removeCallbacksAndMessages(null)
    }

    fun show(
        context: Context,
        initialScrollY: Int = 0,
        onChooseMemberCardBackground: () -> Unit,
        onReopenSettings: (Int) -> Unit,
        onRestartHost: () -> Unit,
    ) {
        if (com.xiyunmn.puredupan.hook.runtime.ModuleLifetime.isRetiring) return
        try {
            val settingsSession = SettingsRuntimeSession.create(context)
            val prefs = settingsSession.prefs
            val texts = SettingsHostTextCatalog.forHostId(settingsSession.hostId)
            val density = context.resources.displayMetrics.density
            val padding = (20 * density).toInt()
            val defaultValues = topLevelDefaultValues(settingsSession)

            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(padding, padding / 2, padding, padding / 2)
            }

            val topLevelGroups = TopLevelSettingsItemsBuilder.topLevelGroups(
                primarySplashAdFeatureKey = settingsSession.primarySplashAdFeatureKey,
                restrictedUnlocked = SettingsUserState.areRestrictedFeaturesUnlocked,
                defaultValues = defaultValues,
                actionHandlers = TopLevelSettingsActionHandlers(
                    onPopupBlockClick = {
                        PageCustomizeSettingsDialogs.showPopupBlock(context, prefs, settingsSession, texts)
                    },
                    onHomeCustomizeClick = { PageCustomizeSettingsDialogs.showHome(context, prefs, settingsSession, texts) },
                    onFilePageCustomizeClick = {
                        PageCustomizeSettingsDialogs.showFilePage(context, prefs, settingsSession, texts)
                    },
                    onDownloadPageCustomizeClick = {
                        PageCustomizeSettingsDialogs.showDownloadPage(context, prefs, settingsSession, texts)
                    },
                    onSearchPageCustomizeClick = {
                        PageCustomizeSettingsDialogs.showSearchPage(context, prefs, settingsSession, texts)
                    },
                    onMyPageCustomizeClick = {
                        PageCustomizeSettingsDialogs.showMyPage(context, prefs, settingsSession, texts)
                    },
                    onMemberCardCustomizeClick = {
                        MemberCardCustomizeSettingsDialog.show(
                            context = context,
                            prefs = prefs,
                            settingsSession = settingsSession,
                            texts = texts,
                            onChooseBackground = onChooseMemberCardBackground,
                        )
                    },
                    onBottomBarCustomizeClick = {
                        BottomBarCustomizeSettingsDialog.show(context, prefs, settingsSession, texts)
                    },
                    onVideoOptionsClick = {
                        VideoOptionsSettingsDialog.show(context, settingsSession, texts)
                    },
                    onPerformanceOptimizeClick = {
                        PerformanceOptimizeSettingsDialog.show(context, prefs, settingsSession, texts)
                    },
                    onAutoDailySignInNowClick = {
                        if (!AutoDailySignInRuntime.triggerNow(context)) {
                            Toast.makeText(
                                context,
                                UiText.Settings.AUTO_DAILY_SIGN_IN_FAILED_TOAST,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                    onStoragePathManagementClick = {
                        StoragePathSettingsDialog.show(context, prefs)
                    },
                    onDefaultStartupTabClick = {
                        DefaultStartupTabSettingsDialog.show(context, prefs)
                    },
                ),
                texts = texts,
                isFeatureVisible = settingsSession::isFeatureVisible,
            )
            var requestDexKitSummaryRefresh: (() -> Unit)? = null
            val debugItems = TopLevelSettingsItemsBuilder.debugItems(
                hostPackageName = context.packageName,
                showDexKitStatus = settingsSession.showDexKitStatus,
                dexKitSummaryText = if (settingsSession.showDexKitStatus) {
                    SettingsDexKitState.summaryText(context)
                } else {
                    ""
                },
                actionHandlers = DebugSettingsActionHandlers(
                    onDexKitScanClick = {
                        SettingsDebugActions.executeDexKitScan(context)
                        requestDexKitSummaryRefresh?.invoke()
                    },
                    onDexKitDetailsClick = { SettingsDebugActions.showDexKitStatusDialog(context) },
                    onClearLogsClick = { SettingsDebugActions.showClearLogsConfirmDialog(context) },
                    onExportLogsClick = { SettingsMenuHook.launchLogExportPicker(context) },
                    onImportSettingsClick = { ModuleSettingsBackupActions.launchPicker(context, importing = true) },
                    onExportSettingsClick = { ModuleSettingsBackupActions.launchPicker(context, importing = false) },
                    onResetModuleSettingsClick = {
                        SettingsDebugActions.showResetModuleSettingsConfirmDialog(context) {
                            onRestartHost()
                        }
                    },
                ),
                texts = texts,
            )

            val groups = mutableListOf(
                SettingGroup(UiText.Settings.GROUP_CONTENT_BLOCK, topLevelGroups.contentBlockItems),
                SettingGroup(UiText.Settings.GROUP_UI_OPTIMIZE, topLevelGroups.uiSimplifyItems),
                SettingGroup(UiText.Settings.GROUP_THEME, topLevelGroups.themeItems),
                SettingGroup(UiText.Settings.GROUP_DEBUG, debugItems),
            )

            val runtimeSupportByKey = mutableMapOf<String?, SwitchRuntimeSupport>()
            val rowsByPrefKey = mutableMapOf<String, View>()
            val switchesByPrefKey = mutableMapOf<String, Switch>()
            fun supportOf(item: SwitchItem): SwitchRuntimeSupport {
                return runtimeSupportByKey.getOrPut(item.prefKey) {
                    resolveSwitchRuntimeSupport(item)
                }
            }

            var hasRenderedGroup = false
            groups.forEach { group ->
                val visibleItems = group.items.filter { it.visible }
                if (visibleItems.isEmpty()) {
                    return@forEach
                }
                if (hasRenderedGroup) {
                    val gap = View(context)
                    gap.layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        (12 * density).toInt(),
                    )
                    root.addView(gap)
                }
                val headerLabel = TextView(context).apply {
                    text = group.name
                    textSize = 12.5f
                    letterSpacing = 0.04f
                    UiStyle.bindTheme(this) { tokens -> setTextColor(tokens.accent) }
                    typeface = Typeface.DEFAULT_BOLD
                    includeFontPadding = false
                    setPadding(0, (padding * 0.7f).toInt(), 0, (padding * 0.35f).toInt())
                }
                root.addView(headerLabel)

                visibleItems.forEach { item ->
                    val support = supportOf(item)
                    val finalLabel = if (!support.supported) {
                        UiText.Settings.withUnsupportedSuffix(item.label)
                    } else if (support.partial) {
                        UiText.Settings.withPartialSuffix(item.label)
                    } else {
                        item.label
                    }
                    val finalDesc = if (!support.note.isNullOrBlank()) {
                        val base = item.description
                        if (base.isNullOrBlank()) support.note else "$base\n${support.note}"
                    } else {
                        item.description
                    }

                    val rowView = SettingsSwitchRows.create(
                        context,
                        prefs,
                        finalLabel,
                        finalDesc,
                        item.prefKey,
                        padding,
                        support.supported,
                        if (support.supported) item.defaultValue else false,
                        item.actionIcon,
                        item.onActionClick,
                        item.linkedPrefKeys,
                        item.showSwitch,
                        item.actionButtonText,
                        item.statusBadgeText,
                        item.onStatusBadgeClick,
                        item.secondaryActionIcon,
                        item.onSecondaryActionClick,
                    )
                    if (item.prefKey == SettingsUserState.KEY_ENABLE_DETAILED_LOGGING) {
                        rowView.setOnLongClickListener {
                            SettingsDebugActions.copyLogDirectoryPath(context)
                            true
                        }
                    }
                    root.addView(rowView)
                    item.prefKey?.let { key ->
                        rowsByPrefKey[key] = rowView
                        SettingsSwitchRows.findSwitchView(rowView)?.let { switchView ->
                            switchesByPrefKey[key] = switchView
                        }
                    }
                }
                hasRenderedGroup = true
            }

            var settingsDialog: AlertDialog? = null
            val versionClickListener = if (!SettingsUserState.areRestrictedFeaturesUnlocked) {
                View.OnClickListener {
                    versionTapCount++
                    if (versionTapCount >= RESTRICTED_FEATURE_UNLOCK_TAP_COUNT) {
                        versionTapCount = 0
                        showRestrictedFeatureWarningDialog(context) {
                            SettingsUserState.setRestrictedFeaturesUnlocked(context, true)
                            settingsDialog?.dismiss()
                            reopenHandler.postDelayed({
                                if (!com.xiyunmn.puredupan.hook.runtime.ModuleLifetime.isRetiring) onReopenSettings(0)
                            }, 100)
                            Toast.makeText(
                                context,
                                UiText.Settings.RESTRICTED_FEATURE_UNLOCKED_TEXT,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                }
            } else null

            root.addView(SettingsDialogLayout.createDivider(context, padding))
            val showDeviceFingerprint = {
                prefs.getBoolean(SettingsUserState.KEY_SHOW_DEVICE_FINGERPRINT, false)
            }
            val aboutSection = SettingsAboutSection.create(
                context = context,
                padding = padding,
                hostId = settingsSession.hostId,
                versionClickListener = versionClickListener,
                showDeviceFingerprint = showDeviceFingerprint,
                setShowDeviceFingerprint = { enabled ->
                    prefs.edit()
                        .putBoolean(SettingsUserState.KEY_SHOW_DEVICE_FINGERPRINT, enabled)
                        .commit()
                },
            )
            root.addView(aboutSection.root)

            val scrollContainer = ScrollView(context).apply {
                addView(
                    root,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    ),
                )
            }
            if (initialScrollY > 0) {
                com.xiyunmn.puredupan.hook.runtime.ModuleLifetime.postResult(android.os.Handler(android.os.Looper.getMainLooper())) {
                    scrollContainer.scrollTo(0, initialScrollY)
                }
            }
            val titleView = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                isFocusableInTouchMode = true
                setPadding(padding, padding, padding, padding / 2)

                addView(TextView(context).apply {
                    text = UiText.Settings.MODULE_SETTINGS
                    textSize = 22f
                    letterSpacing = 0.02f
                    UiStyle.bindTheme(this) { tokensTitle -> setTextColor(tokensTitle.textPrimary) }
                    typeface = Typeface.DEFAULT_BOLD
                })

                val brandTag = TextView(context).apply {
                    text = UiText.Settings.BRAND_TAG
                    textSize = 11.5f
                    letterSpacing = 0.06f
                    typeface = Typeface.MONOSPACE
                    UiStyle.bindTheme(this) { tokensTitle -> setTextColor(tokensTitle.textMuted) }
                    setPadding(0, (2 * density).toInt(), 0, 0)
                }
                addView(brandTag)
                UiStyle.animateBrandTagShimmer(brandTag)
            }

            val dialog = AlertDialog.Builder(context, SettingsDialogWindows.themeFor(context))
                .setCustomTitle(titleView)
                .setView(scrollContainer)
                .setPositiveButton(UiText.Settings.SAVE_AND_RESTART) { _, _ ->
                    Toast.makeText(
                        context,
                        UiText.Settings.SETTINGS_SAVED_RESTARTING,
                        Toast.LENGTH_SHORT,
                    ).show()
                    onRestartHost()
                }
                .create()
            settingsDialog = dialog

            SettingsReloadCleanup.showDialog(dialog)
            addCompletionHint(dialog, density)
            var active = true
            val unregisterImportedSettings = ModuleSettingsBackupActions.bindImportedListener {
                val activity = context as? Activity
                if (active && !com.xiyunmn.puredupan.hook.runtime.ModuleLifetime.isRetiring && dialog.isShowing && activity?.isFinishing != true && activity?.isDestroyed != true) {
                    val scrollY = scrollContainer.scrollY
                    dialog.dismiss()
                    onReopenSettings(scrollY)
                }
            }
            val unregisterDeviceFingerprintVisibilityRefresh = bindDeviceFingerprintVisibilityRefresh(
                prefs = prefs,
                refresh = aboutSection.refreshDeviceFingerprintDescription,
            )
            val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (!active || com.xiyunmn.puredupan.hook.runtime.ModuleLifetime.isRetiring) return@OnSharedPreferenceChangeListener
                val switch = switchesByPrefKey[key] ?: return@OnSharedPreferenceChangeListener
                SettingsSwitchRows.setCheckedFromPreferences(
                    switch, prefs.getBoolean(key, switch.isChecked),
                )
            }
            prefs.registerOnSharedPreferenceChangeListener(preferenceListener)
            val dexKitSummaryRefresh = bindDexKitSummaryRefresh(
                context = context,
                prefs = prefs,
                showDexKitStatus = settingsSession.showDexKitStatus,
                dexKitRow = rowsByPrefKey[SettingsUserState.KEY_DEXKIT_STATUS],
            )
            requestDexKitSummaryRefresh = dexKitSummaryRefresh?.requestRefresh
            SettingsReloadCleanup.onDispose(dialog) {
                active = false
                requestDexKitSummaryRefresh = null
                unregisterImportedSettings()
                unregisterDeviceFingerprintVisibilityRefresh()
                prefs.unregisterOnSharedPreferenceChangeListener(preferenceListener)
                dexKitSummaryRefresh?.unregister?.invoke()
            }
            dialog.window?.let { window ->
                val originalCallback = window.callback
                window.callback = object : Window.Callback by originalCallback {
                    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                            val selectedText = window.currentFocus as? TextView
                            if (selectedText?.isTextSelectable == true) {
                                val bounds = Rect()
                                selectedText.getGlobalVisibleRect(bounds)
                                if (!bounds.contains(event.x.toInt(), event.y.toInt())) {
                                    titleView.requestFocus()
                                    (selectedText.text as? Spannable)?.let(Selection::removeSelection)
                                }
                            }
                        }
                        return originalCallback.dispatchTouchEvent(event)
                    }
                }
                val windowDensity = context.resources.displayMetrics.density
                SettingsDialogWindows.applyCardStyle(window, windowDensity)
                UiStyle.animateDialogEntry(window.decorView, windowDensity)
            }
        } catch (t: Throwable) {
            XposedCompat.log("[SettingsMainDialog] FAILED to show settings dialog: ${t.message}")
            XposedCompat.log(t)
        }
    }

    private fun addCompletionHint(dialog: AlertDialog, density: Float) {
        val button = dialog.getButton(AlertDialog.BUTTON_POSITIVE) ?: return
        val oldBar = button.parent as? ViewGroup ?: return
        val panel = oldBar.parent as? ViewGroup ?: return
        val index = panel.indexOfChild(oldBar)
        val footer = object : LinearLayout(dialog.context) {
            // AlertDialog 按此高度预留按钮区，避免长内容挤掉底部说明。
            override fun getMinimumHeight(): Int = measuredHeight
        }.apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((12 * density).toInt(), (2 * density).toInt(), (12 * density).toInt(), (2 * density).toInt())
        }
        footer.addView(TextView(dialog.context).apply {
            text = UiText.Settings.SETTINGS_REALTIME_HINT
            textSize = 11f
            includeFontPadding = false
            setPadding((8 * density).toInt(), 0, (8 * density).toInt(), 0)
            UiStyle.bindTheme(this) { tokens -> setTextColor(tokens.textSecondary) }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        oldBar.removeView(button)
        footer.addView(button, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        panel.removeView(oldBar)
        panel.addView(footer, index, oldBar.layoutParams)
    }

    private data class DexKitSummaryRefreshBinding(
        val requestRefresh: () -> Unit,
        val unregister: () -> Unit,
    )

    private fun bindDexKitSummaryRefresh(
        context: Context,
        prefs: SharedPreferences,
        showDexKitStatus: Boolean,
        dexKitRow: View?,
    ): DexKitSummaryRefreshBinding? {
        if (!showDexKitStatus) return null
        val summaryView = dexKitRow?.let(SettingsSwitchRows::findStatusBadgeTextView) ?: return null
        val mainHandler = Handler(Looper.getMainLooper())

        var active = true

        fun refreshSummary() {
            if (!active || com.xiyunmn.puredupan.hook.runtime.ModuleLifetime.isRetiring) return
            summaryView.text = SettingsSwitchRows.emphasizeDexKitStatusBadge(
                dexKitStatusBadgeText(SettingsDexKitState.summaryText(context)),
                UiStyle.tokens(context),
            )
        }

        val refreshRunnable = object : Runnable {
            override fun run() {
                if (!active || com.xiyunmn.puredupan.hook.runtime.ModuleLifetime.isRetiring) return
                refreshSummary()
                if (SettingsDexKitState.shouldContinueStatusRefresh(context)) {
                    mainHandler.postDelayed(this, DEXKIT_SUMMARY_REFRESH_MS)
                }
            }
        }

        fun scheduleRefresh(forceNextTick: Boolean = false) {
            if (!active || com.xiyunmn.puredupan.hook.runtime.ModuleLifetime.isRetiring) return
            mainHandler.removeCallbacks(refreshRunnable)
            refreshSummary()
            if (forceNextTick || SettingsDexKitState.shouldContinueStatusRefresh(context)) {
                mainHandler.postDelayed(refreshRunnable, DEXKIT_SUMMARY_REFRESH_MS)
            }
        }

        scheduleRefresh()

        return DexKitSummaryRefreshBinding(
            requestRefresh = { scheduleRefresh(forceNextTick = true) },
            unregister = { active = false; mainHandler.removeCallbacks(refreshRunnable) },
        )
    }

    private fun dexKitStatusBadgeText(summary: String): String {
        val parts = summary.split("/")
        val formatted = if (parts.size == 2) {
            "${parts[0].trim()} / ${parts[1].trim()}"
        } else {
            summary
        }
        return "${UiText.Settings.DEXKIT_STATUS_BADGE_PREFIX}: $formatted"
    }

    private fun topLevelDefaultValues(settingsSession: SettingsRuntimeSession): TopLevelSettingsDefaultValues {
        val prefs = settingsSession.prefs
        return TopLevelSettingsDefaultValues(
            popupBlock = PageCustomizeSettingsItemsBuilder.hasEnabledPopupBlockOption(
                isFeatureVisible = settingsSession::isFeatureVisible,
                isChecked = { key -> SettingsUserState.popupBoolean(prefs, key) },
            ),
            homeCustomize = PageCustomizeSettingsItemsBuilder.hasEnabledHomeCustomizeOption(
                prefs = prefs,
                isFeatureVisible = settingsSession::isFeatureVisible,
            ),
            filePageCustomize = PageCustomizeSettingsItemsBuilder.hasEnabledFilePageCustomizeOption(
                isFeatureVisible = settingsSession::isFeatureVisible,
                isChecked = { key -> prefs.getBoolean(key, false) },
            ),
            downloadPageCustomize = PageCustomizeSettingsItemsBuilder.hasEnabledDownloadPageCustomizeOption(
                isFeatureVisible = settingsSession::isFeatureVisible,
                isChecked = { key -> prefs.getBoolean(key, false) },
            ),
            searchPageCustomize = PageCustomizeSettingsItemsBuilder.hasEnabledSearchPageCustomizeOption(
                isFeatureVisible = settingsSession::isFeatureVisible,
                isChecked = { key -> prefs.getBoolean(key, false) },
            ),
            myPageCustomize = PageCustomizeSettingsItemsBuilder.hasEnabledMyPageCustomizeOption(
                isFeatureVisible = settingsSession::isFeatureVisible,
                isChecked = { key -> prefs.getBoolean(key, false) },
            ),
            memberCardCustomize = MemberCardSettingsItemsBuilder.hasEnabledMemberCardCustomizeOption(
                prefs = prefs,
                memberCardLayoutMode = settingsSession.memberCardLayoutMode,
                isFeatureVisible = settingsSession::isFeatureVisible,
            ),
            bottomBarCustomize = BottomBarSettingsItemsBuilder.hasEnabledBottomBarCustomizeOption(
                prefs = prefs,
                isFeatureVisible = settingsSession::isFeatureVisible,
            ),
            performanceOptimize = PerformanceSettingsItemsBuilder.hasEnabledPerformanceOptimizeOption(
                prefs = prefs,
                isFeatureVisible = settingsSession::isFeatureVisible,
            ),
            storageRedirect = prefs.getBoolean(SettingsUserState.KEY_STORAGE_REDIRECT_ENABLED, false),
        )
    }

    private fun resolveSwitchRuntimeSupport(item: SwitchItem): SwitchRuntimeSupport {
        return SwitchRuntimeSupport(
            supported = item.supported,
            partial = false,
            note = null,
        )
    }

    private fun bindDeviceFingerprintVisibilityRefresh(
        prefs: SharedPreferences,
        refresh: () -> Unit,
    ): () -> Unit {
        val mainHandler = Handler(Looper.getMainLooper())
        var active = true
        val refreshRunnable = Runnable {
            if (active && !com.xiyunmn.puredupan.hook.runtime.ModuleLifetime.isRetiring) refresh()
        }
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (active && !com.xiyunmn.puredupan.hook.runtime.ModuleLifetime.isRetiring && key == SettingsUserState.KEY_SHOW_DEVICE_FINGERPRINT) {
                mainHandler.post(refreshRunnable)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        refresh()

        return {
            active = false
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
            mainHandler.removeCallbacks(refreshRunnable)
        }
    }

}
