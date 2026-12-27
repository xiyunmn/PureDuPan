package com.xiyunmn.puredupan.hook.ui.settings

import com.xiyunmn.puredupan.hook.settings.registry.SettingsUserState
import com.xiyunmn.puredupan.hook.ui.UiText

internal data class FilePageCustomizeSwitchSpec(
    val key: String,
    val label: String,
    val description: String,
)

internal object FilePageCustomizeSettingsRegistry {
    private val fileList = listOf(
        FilePageCustomizeSwitchSpec(
            SettingsUserState.KEY_SHOW_FOLDER_SIZE,
            UiText.Settings.SHOW_FOLDER_SIZE_LABEL,
            UiText.Settings.SHOW_FOLDER_SIZE_DESC,
        ),
        FilePageCustomizeSwitchSpec(
            SettingsUserState.KEY_FOLDER_FOLLOW_FILE_SORT,
            UiText.Settings.FOLDER_FOLLOW_FILE_SORT_LABEL,
            UiText.Settings.FOLDER_FOLLOW_FILE_SORT_DESC,
        ),
        FilePageCustomizeSwitchSpec(
            SettingsUserState.KEY_FIX_FILE_PAGE_ICONS,
            UiText.Settings.FIX_FILE_PAGE_ICONS_LABEL,
            UiText.Settings.FIX_FILE_PAGE_ICONS_DESC,
        ),
    )
    private val prompts = listOf(
        FilePageCustomizeSwitchSpec(
            SettingsUserState.KEY_HIDE_FILE_PAGE_BOTTOM_SAFETY_TIP,
            UiText.Settings.HIDE_FILE_PAGE_BOTTOM_SAFETY_TIP_LABEL,
            UiText.Settings.HIDE_FILE_PAGE_BOTTOM_SAFETY_TIP_DESC,
        ),
        FilePageCustomizeSwitchSpec(
            SettingsUserState.KEY_BLOCK_ALBUM_BACKUP_BAR,
            UiText.Settings.BLOCK_ALBUM_BACKUP_BAR_LABEL,
            UiText.Settings.BLOCK_ALBUM_BACKUP_BAR_DESC,
        ),
        FilePageCustomizeSwitchSpec(
            SettingsUserState.KEY_BLOCK_TRANSFER_SVIP_CARD,
            UiText.Settings.BLOCK_TRANSFER_SVIP_CARD_LABEL,
            UiText.Settings.BLOCK_TRANSFER_SVIP_CARD_DESC,
        ),
    )

    val specs = fileList + prompts

    fun sectionTitle(key: String): String =
        if (fileList.any { it.key == key }) UiText.Settings.FILE_LIST_SECTION_TITLE
        else UiText.Settings.FILE_PROMPTS_SECTION_TITLE
}
