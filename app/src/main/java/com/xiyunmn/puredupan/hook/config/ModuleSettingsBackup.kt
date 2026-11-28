package com.xiyunmn.puredupan.hook.config

import android.content.Context
import com.xiyunmn.puredupan.hook.BuildConfig
import com.xiyunmn.puredupan.hook.config.model.FeatureKeys
import com.xiyunmn.puredupan.hook.host.HostRegistry
import com.xiyunmn.puredupan.hook.host.HostRuntimeState
import java.io.InputStream
import java.io.OutputStream

/** 跨宿主备份用户选项，排除本地资源和运行状态。 */
internal object ModuleSettingsBackup {
    private val localKeys = setOf(
        FeatureKeys.KEY_STORAGE_DOWNLOAD_TREE_URI,
        FeatureKeys.KEY_REPLACE_MEMBER_CARD_BACKGROUND,
        FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_URI,
        FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_MIRROR,
        FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_BLUR_RADIUS,
        FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_SCALE_PERCENT,
        FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_ROTATION_DEGREES,
        FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_OFFSET_X_PERMILLE,
        FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_OFFSET_Y_PERMILLE,
        FeatureKeys.KEY_MEMBER_CARD_DEFAULT_WIDTH_PX,
        FeatureKeys.KEY_MEMBER_CARD_DEFAULT_HEIGHT_PX,
        FeatureKeys.KEY_MEMBER_CARD_DEFAULT_SIZE_SIGNATURE,
    )
    data class ImportPreview(
        val sourcePackage: String,
        val keys: Set<String>,
        val values: Map<String, Any>,
        val skippedCount: Int,
    )

    private fun portableKeys(packageName: String): Set<String> =
        HostRuntimeState.featureStatusMapForPackage(packageName)
            .filterValues { it.isSupported() }.keys - localKeys

    fun write(context: Context, output: OutputStream) {
        SettingsBackupCodec.write(
            context.packageName, BuildConfig.VERSION_CODE, portableKeys(context.packageName).sorted(),
            ConfigManager.getPrefs(context).all, output,
        )
    }

    fun read(context: Context, input: InputStream): ImportPreview {
        val document = SettingsBackupCodec.read(input, HostRegistry.supportedFeatureKeys, HostRegistry.supportedPackageNames)
        return prepareImport(context.packageName, ConfigManager.getPrefs(context).all, document)
    }

    internal fun prepareImport(
        targetPackage: String,
        current: Map<String, *>,
        document: SettingsBackupCodec.Document,
    ): ImportPreview {
        val targetKeys = portableKeys(targetPackage)
        val eligible = document.scope intersect portableKeys(document.sourcePackage) intersect targetKeys
        if (eligible.isEmpty()) {
            return ImportPreview(document.sourcePackage, emptySet(), emptyMap(), document.scope.size)
        }
        val imported = document.values.filterKeys { it in eligible }
        val supportedKeys = HostRuntimeState.featureStatusMapForPackage(targetPackage)
            .filterValues { it.isSupported() }.keys
        val values = normalizeImport(current, imported, eligible, targetKeys, supportedKeys)
        return ImportPreview(document.sourcePackage, eligible, values, document.scope.size - eligible.size)
    }

    /** 以导入后的目标设置迁移，避免已清除的旧子项或来源独占项误开总开关，且不把无关目标默认键计入导入范围。 */
    private fun normalizeImport(
        current: Map<String, *>,
        imported: Map<String, Any>,
        eligible: Set<String>,
        portableKeys: Set<String>,
        supportedKeys: Set<String>,
    ): Map<String, Any> {
        val effective = current.filterKeys { it !in portableKeys } + imported
        val normalized = UserSettingsMigration.normalize(effective, supportedKeys)
            .filterKeys { it in portableKeys }
        val result = linkedMapOf<String, Any>()
        result.putAll(imported)
        normalized.forEach { (key, value) ->
            if (key in result) return@forEach
            val keepMigratedValue = when (key) {
                FeatureKeys.KEY_HOME_LINK_ITEM_LIMIT ->
                    FeatureKeys.KEY_HOME_SAVE_ITEM_LIMIT in imported && key !in eligible
                FeatureKeys.KEY_BLOCK_POPUP_COUPON_GIFT_V3 ->
                    value == true
                else ->
                    value == true
            }
            if (keepMigratedValue) {
                result[key] = value
            }
        }
        return result
    }

    fun restore(context: Context, preview: ImportPreview): Boolean {
        val editor = ConfigManager.getPrefs(context).edit()
        // 整体替换可迁移选项，清除备份中缺失的旧值。
        portableKeys(context.packageName).forEach(editor::remove)
        preview.values.forEach { (key, value) ->
            when (value) {
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is String -> editor.putString(key, value)
            }
        }
        return editor.commit()
    }
}
