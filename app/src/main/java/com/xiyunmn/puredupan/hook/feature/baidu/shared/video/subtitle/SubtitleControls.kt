package com.xiyunmn.puredupan.hook.feature.baidu.shared.video.subtitle

import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.xiyunmn.puredupan.hook.config.model.SubtitleStyle
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduSubtitleHookPoints
import kotlin.math.roundToInt

internal class SubtitleControls(
    private val panel: ViewGroup,
    private val api: BaiduSubtitleHookPoints,
    private val currentPlayer: () -> SubtitlePlayback?,
) : AutoCloseable {
    private val context = panel.context
    private val density = panel.resources.displayMetrics.density
    private fun dp(value: Int) = (density * value).roundToInt()
    private val accent = 0xff3297ff.toInt()
    private val cleanup = mutableListOf<() -> Unit>()
    private var slider: SeekBar? = null
    private var sizeValue: TextView? = null
    private var custom: TextView? = null
    private var picker: Dialog? = null
    private var tracking = false
    private var preview: SubtitlePlayback? = null
    private var closed = false
    val adapter = api.color?.adapter?.get(panel)
    val hasCustomSize get() = slider != null && (tracking || HookSettings.settingsSnapshot().subtitleSizeTenths > 0)

    private fun child(name: String): View? {
        val id = panel.resources.getIdentifier(name, "id", context.packageName)
        return if (id != 0) panel.findViewById(id) else null
    }

    fun attach() {
        val settings = HookSettings.settingsSnapshot()
        if (settings.isVideoSubtitleSizeEnabled && api.size != null) {
            val presets = child("subtitle_size_continent") as? LinearLayout
            val title = child("subtitle_size_text") as? TextView
            if (presets != null && title?.parent is LinearLayout && presets.parent === title.parent) {
                attachSize(title, presets)
            }
        }
        if (settings.isVideoSubtitleColorEnabled && adapter != null) {
            val title = child("subtitle_colors_text") as? TextView
            if (title?.parent is LinearLayout) attachColor(title)
        }
        if (slider != null || custom != null) bindResetButton()
    }

    /** 只代理本面板的恢复默认按钮，保留原点击逻辑及宿主后续替换的监听。 */
    private fun bindResetButton() {
        val button = child("subtitle_setting_reset_to_default") ?: return
        fun listener(): View.OnClickListener? = runCatching {
            val info = XposedCompat.getObjectField(button, "mListenerInfo") ?: return@runCatching null
            XposedCompat.getObjectField(info, "mOnClickListener") as? View.OnClickListener
        }.getOrNull()
        val original = listener() ?: return XposedCompat.logW("[VideoSubtitle] reset listener unavailable")
        val wrapper = View.OnClickListener { view ->
            if (!closed && !ModuleLifetime.isRetiring) clearCustom(size = true, color = true)
            original.onClick(view)
        }
        button.setOnClickListener(wrapper)
        cleanup += {
            if (listener() === wrapper) button.setOnClickListener(original)
        }
    }

    /** 只给原有标题添加右侧控件，预设行和颜色列表仍由宿主处理。 */
    private fun addHeader(title: TextView, right: TextView) {
        val parent = title.parent as LinearLayout
        val index = parent.indexOfChild(title)
        val original = title.layoutParams
        val header = object : LinearLayout(context) {
            override fun onVisibilityChanged(changedView: View, visibility: Int) {
                super.onVisibilityChanged(changedView, visibility)
                if (visibility == VISIBLE && isShown) scheduleSync()
            }

            override fun onAttachedToWindow() {
                super.onAttachedToWindow()
                scheduleSync()
            }

            override fun onDetachedFromWindow() {
                picker?.dismiss()
                super.onDetachedFromWindow()
            }
        }
        header.gravity = Gravity.CENTER_VERTICAL
        parent.removeView(title)
        header.addView(title, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        header.addView(right)
        parent.addView(header, index, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        cleanup += {
            if (header.parent === parent) {
                val at = parent.indexOfChild(header)
                parent.removeView(header)
                header.removeView(title)
                parent.addView(title, at, original)
            }
        }
    }

    private fun attachSize(title: TextView, presets: LinearLayout) {
        val parent = presets.parent as LinearLayout
        val readout = TextView(context).apply {
            textSize = 14f
            setTextColor(accent)
            gravity = Gravity.END
        }
        sizeValue = readout
        addHeader(title, readout)
        val bar = SeekBar(context).apply {
            min = SubtitleStyle.SIZE_RANGE.first
            max = SubtitleStyle.SIZE_RANGE.last
            keyProgressIncrement = 1
            contentDescription = title.text
            progressTintList = ColorStateList.valueOf(accent)
            thumbTintList = ColorStateList.valueOf(accent)
            setPadding(dp(10), 0, dp(10), 0)
        }
        slider = bar
        parent.addView(bar, parent.indexOfChild(presets), LinearLayout.LayoutParams(MATCH_PARENT, dp(40)))
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onStartTrackingTouch(seekBar: SeekBar) {
                tracking = true
                preview = currentPlayer()
                clearSelection(presets)
            }

            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (!fromUser || closed) return
                showSize(progress)
                if (!tracking) {
                    // 键盘和无障碍操作没有触摸结束事件。
                    clearSelection(presets)
                    HookSettings.saveSubtitleStyle(context, sizeTenths = progress)
                }
                (preview ?: currentPlayer())?.previewSize(progress, tracking)
            }

            override fun onStopTrackingTouch(seekBar: SeekBar) {
                if (closed) return
                tracking = false
                HookSettings.saveSubtitleStyle(context, sizeTenths = seekBar.progress)
                preview?.previewSize(seekBar.progress, false)
                preview = null
            }
        })
        cleanup += {
            bar.setOnSeekBarChangeListener(null)
            parent.removeView(bar)
        }
    }

    private fun clearSelection(presets: LinearLayout) {
        val size = api.size ?: return
        for (index in 0 until presets.childCount) size.unselect.invoke(panel, index)
    }

    private fun showSize(value: Int) {
        sizeValue?.text = if (value % 10 == 0) "${value / 10} sp" else "${value / 10}.${value % 10} sp"
    }

    private fun attachColor(title: TextView) {
        val button = TextView(context).apply {
            text = "自定义  ›"
            textSize = 14f
            gravity = Gravity.CENTER_VERTICAL
            minHeight = dp(40)
            setPadding(dp(12), 0, dp(3), 0)
            setTextColor(accent)
            compoundDrawablePadding = dp(7)
            setOnClickListener {
                if (closed || picker?.isShowing == true) return@setOnClickListener
                val style = HookSettings.settingsSnapshot()
                val initial = style.subtitleTextColor.takeIf { it != 0 } ?: currentPlayer()?.nativeColor ?: Color.WHITE
                picker = SubtitleColorDialog.show(context, initial) { color ->
                    if (closed || ModuleLifetime.isRetiring || !HookSettings.settingsSnapshot().isVideoSubtitleColorEnabled) {
                        return@show
                    }
                    HookSettings.saveSubtitleStyle(context, color = color)
                    currentPlayer()?.applyColor(color)
                    api.color?.update?.invoke(adapter, 0)
                    paintSwatch(color)
                }.also { dialog ->
                    dialog.setOnDismissListener { if (picker === dialog) picker = null }
                }
            }
        }
        custom = button
        addHeader(title, button)
        paintSwatch(HookSettings.settingsSnapshot().subtitleTextColor)
    }

    private fun paintSwatch(color: Int) {
        val dot = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            if (color != 0) {
                setColor(color)
                setStroke(dp(1), 0x80999da6.toInt())
            } else {
                gradientType = GradientDrawable.SWEEP_GRADIENT
                colors = SubtitleColorDialog.spectrum
            }
            setBounds(0, 0, dp(16), dp(16))
        }
        custom?.setCompoundDrawablesRelative(dot, null, null, null)
    }

    fun clearCustom(size: Boolean, color: Boolean) {
        val settings = HookSettings.settingsSnapshot()
        val clearSize = size && slider != null && settings.subtitleSizeTenths != 0
        val clearColor = color && custom != null && settings.subtitleTextColor != 0
        if (clearSize || clearColor) {
            HookSettings.saveSubtitleStyle(
                context,
                sizeTenths = if (clearSize) 0 else null,
                color = if (clearColor) 0 else null,
            )
        }
        scheduleSync()
    }

    private fun scheduleSync() {
        if (closed) return
        panel.removeCallbacks(sync)
        panel.post(sync)
    }

    private val sync = Runnable {
        if (closed || !panel.isShown) return@Runnable
        val style = HookSettings.settingsSnapshot()
        slider?.let { bar ->
            if (!tracking) {
                val size = style.subtitleSizeTenths.takeIf { it > 0 }
                    ?: currentPlayer()?.nativeSize?.takeIf { it > 0 }?.times(10) ?: 160
                bar.progress = size.coerceIn(SubtitleStyle.SIZE_RANGE)
                showSize(bar.progress)
                if (hasCustomSize) (child("subtitle_size_continent") as? LinearLayout)?.let(::clearSelection)
            }
        }
        if (custom != null) {
            paintSwatch(style.subtitleTextColor)
            if (style.subtitleTextColor != 0) api.color?.update?.invoke(adapter, 0)
        }
    }

    override fun close() {
        closed = true
        panel.removeCallbacks(sync)
        picker?.dismiss()
        picker = null
        cleanup.asReversed().forEach { it() }
        cleanup.clear()
    }
}
