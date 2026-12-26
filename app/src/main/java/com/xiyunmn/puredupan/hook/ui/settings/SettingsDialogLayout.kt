package com.xiyunmn.puredupan.hook.ui.settings

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.xiyunmn.puredupan.hook.ui.UiStyle
import com.xiyunmn.puredupan.hook.ui.UiText

internal object SettingsDialogLayout {
    fun addVisibleRows(
        root: LinearLayout,
        rows: List<View>,
    ) {
        rows.forEach(root::addView)
    }

    fun addTitledSection(
        root: LinearLayout,
        context: Context,
        padding: Int,
        titleView: View,
        rows: List<View>,
        addDividerBefore: Boolean = false,
    ) {
        if (rows.isEmpty()) return
        if (addDividerBefore) {
            root.addView(createDivider(context, padding))
        }
        root.addView(titleView)
        addVisibleRows(root, rows)
    }

    fun createDialogScrollContainer(context: Context, content: View): ScrollView {
        return ScrollView(context).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            clipToPadding = false
            addView(
                content,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
    }

    fun createHomeExtendedFeaturesSectionTitle(context: Context, padding: Int): TextView {
        return createSectionTitle(context, padding, UiText.Settings.HOME_EXTENDED_FEATURES_SECTION_TITLE)
    }

    fun createCustomHideWidgetSectionTitle(context: Context, padding: Int): TextView {
        return createSectionTitle(context, padding, UiText.Settings.CUSTOM_HIDE_WIDGET_SECTION_TITLE)
    }

    fun createCustomHideTextWidgetSectionTitle(context: Context, padding: Int): TextView {
        return createSectionTitle(context, padding, UiText.Settings.CUSTOM_HIDE_TEXT_WIDGET_SECTION_TITLE)
    }

    fun createCustomHideSectionSectionTitle(context: Context, padding: Int): TextView {
        return createSectionTitle(context, padding, UiText.Settings.CUSTOM_HIDE_SECTION_SECTION_TITLE)
    }

    fun createCustomSectionDisplaySectionTitle(context: Context, padding: Int): TextView {
        return createSectionTitle(context, padding, UiText.Settings.CUSTOM_SECTION_DISPLAY_SECTION_TITLE)
    }

    fun createMyPageContentPositionSectionTitle(context: Context, padding: Int): TextView {
        return createSectionTitle(context, padding, UiText.Settings.MY_PAGE_CONTENT_POSITION_SECTION_TITLE)
    }

    fun createPerformanceSectionTitle(
        context: Context,
        padding: Int,
        text: String,
    ): TextView {
        return createSectionTitle(context, padding, text)
    }

    fun createDivider(context: Context, padding: Int): View {
        val density = context.resources.displayMetrics.density
        val divider = View(context)
        UiStyle.bindTheme(divider) { tokens -> setBackgroundColor(tokens.divider) }
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            (0.8f * density).toInt().coerceAtLeast(1),
        )
        lp.setMargins(
            0,
            (padding * 0.4f).toInt(),
            0,
            (padding * 0.4f).toInt(),
        )
        divider.layoutParams = lp
        return divider
    }

    /** 首页顶栏形态与悬浮底栏分组共用高亮选项。 */
    fun <T> createHighlightSelectorRow(
        context: Context,
        padding: Int,
        options: List<Pair<String, T>>,
        initialValue: T,
        onSelected: (T) -> Unit,
    ): LinearLayout {
        val density = context.resources.displayMetrics.density
        // 可见边框上下各收 4dp，保留原来的 44dp 点击区。
        val inset = (4 * density).toInt()
        var currentValue = initialValue
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, padding / 8)
        }

        val buttons = mutableListOf<Pair<T, TextView>>()
        fun styleOption(view: TextView, selected: Boolean, tokens: UiStyle.Tokens) {
            view.isSelected = selected
            val strokePx = ((if (selected) 1f else 0.75f) * density).toInt().coerceAtLeast(1)
            val shape = GradientDrawable().apply {
                cornerRadius = 8f * density
                setColor(if (selected) tokens.accentSoft else tokens.surfaceAlt)
                setStroke(strokePx, if (selected) tokens.accent else tokens.divider)
            }
            view.background = InsetDrawable(shape, 0, inset, 0, inset)
            view.setTextColor(if (selected) tokens.accent else tokens.textSecondary)
            view.typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

        fun repaintAll() {
            val tokens = UiStyle.tokens(context)
            buttons.forEach { (value, button) ->
                styleOption(button, value == currentValue, tokens)
            }
        }

        options.forEachIndexed { index, (label, value) ->
            val optionView = TextView(context).apply {
                text = label
                textSize = 13f
                minimumHeight = (44 * density).toInt()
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
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (index > 0) marginStart = (8 * density).toInt()
                },
            )
        }
        return row
    }

    fun createSectionTitle(
        context: Context,
        padding: Int,
        title: String,
    ): TextView {
        return TextView(context).apply {
            text = title
            textSize = 12.5f
            letterSpacing = 0.04f
            UiStyle.bindTheme(this) { tokens -> setTextColor(tokens.accent) }
            typeface = Typeface.DEFAULT_BOLD
            includeFontPadding = false
            setPadding(0, (padding * 0.45f).toInt(), 0, (padding * 0.2f).toInt())
        }
    }
}
