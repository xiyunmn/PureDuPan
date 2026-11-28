package com.xiyunmn.puredupan.hook.ui.settings

import android.content.Context
import android.content.SharedPreferences
import com.xiyunmn.puredupan.hook.settings.runtime.SettingsRuntimeSession

internal object PageCustomizeSettingsDialogs {
    internal const val LOG_TAG = "[PageCustomizeSettingsDialogs]"

    fun showFilePage(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
    ) = BasicPageCustomizeSettingsDialogs.showFilePage(context, prefs, settingsSession, texts)

    fun showDownloadPage(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
    ) = BasicPageCustomizeSettingsDialogs.showDownloadPage(context, prefs, settingsSession, texts)

    fun showPopupBlock(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
    ) = PopupBlockSettingsDialog.show(context, prefs, settingsSession, texts)

    fun showSearchPage(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
    ) = BasicPageCustomizeSettingsDialogs.showSearchPage(context, prefs, settingsSession, texts)

    fun showHome(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
    ) = HomeCustomizeSettingsDialog.show(context, prefs, settingsSession, texts)

    fun showMyPage(
        context: Context,
        prefs: SharedPreferences,
        settingsSession: SettingsRuntimeSession,
        texts: SettingsTextResolver,
    ) = MyPageCustomizeSettingsDialog.show(context, prefs, settingsSession, texts)
}
