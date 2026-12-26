package com.xiyunmn.puredupan.hook.ui.settings

import android.app.AlertDialog
import android.content.Context
import com.xiyunmn.puredupan.hook.settings.registry.SettingsUserState
import com.xiyunmn.puredupan.hook.settings.runtime.SettingsRuntimeSession
import com.xiyunmn.puredupan.hook.ui.UiText.Settings as Text

internal object VideoOptionsSettingsDialog {
    private val playback = listOf(
        SettingsUserState.KEY_UNLOCK_VIDEO_SPEED,
        SettingsUserState.KEY_UNLOCK_VIDEO_QUALITY,
        SettingsUserState.KEY_UNLOCK_VIDEO_SOUND_EFFECT,
    )
    private val subtitles = listOf(
        SettingsUserState.KEY_VIDEO_SUBTITLE_SIZE,
        SettingsUserState.KEY_VIDEO_SUBTITLE_COLOR,
    )

    fun show(context: Context, session: SettingsRuntimeSession, texts: SettingsTextResolver) {
        if (!session.isFeatureVisible(SettingsUserState.KEY_UNLOCK_VIDEO_RESTRICTIONS)) return
        val density = context.resources.displayMetrics.density
        val padding = (16 * density).toInt()
        val root = PageCustomizeSettingsRows.createDialogRoot(context, padding)
        fun section(title: String, keys: List<String>) {
            val rows = keys.filter(session::isFeatureVisible).map { key ->
                val item = texts[key]
                val row = SettingsSwitchRows.create(
                    context, session.prefs, item.label, item.description, key, padding,
                )
                val toggle = SettingsSwitchRows.findSwitchView(row)
                row.setOnClickListener { toggle?.toggle() }
                row
            }
            SettingsDialogLayout.addTitledSection(
                root, context, padding, SettingsDialogLayout.createSectionTitle(context, padding, title),
                rows, addDividerBefore = root.childCount > 0,
            )
        }
        section(Text.VIDEO_PLAYBACK, playback)
        section(Text.VIDEO_SUBTITLES, subtitles)
        val dialog = AlertDialog.Builder(context, SettingsDialogWindows.themeFor(context))
            .setTitle(Text.VIDEO_OPTIONS)
            .setView(SettingsDialogLayout.createDialogScrollContainer(context, root))
            .setPositiveButton(Text.DONE, null)
            .create()
        SettingsDialogWindows.showStableSubDialog(dialog, density, "[VideoOptionsSettingsDialog]")
    }
}
