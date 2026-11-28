package com.xiyunmn.puredupan.hook.ui.settings

import android.content.Context
import android.content.SharedPreferences
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Switch

internal object PageCustomizeSettingsRows {
    fun createDialogRoot(context: Context, padding: Int): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding, padding, 0)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }
    }

    fun createRowsByKey(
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

    fun collectSwitchesByKey(rowsByKey: Map<String, View>): LinkedHashMap<String, Switch?> {
        val switchesByKey = linkedMapOf<String, Switch?>()
        for ((key, row) in rowsByKey) {
            switchesByKey[key] = SettingsSwitchRows.findSwitchView(row)
        }
        return switchesByKey
    }

    fun List<KeyedSwitchItem>.visibleRows(rowsByKey: Map<String, View>): List<View> {
        return filter { it.item.visible }
            .mapNotNull { rowsByKey[it.key] }
    }
}
