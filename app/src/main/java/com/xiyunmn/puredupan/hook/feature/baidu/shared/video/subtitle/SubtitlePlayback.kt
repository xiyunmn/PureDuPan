package com.xiyunmn.puredupan.hook.feature.baidu.shared.video.subtitle

import android.view.View
import android.widget.TextView
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduSubtitleHookPoints
import java.lang.ref.WeakReference

/** 一台播放器对应实际字幕和设置时显示的样例字幕。宿主切换视频时可能重建文本控件。 */
internal class SubtitlePlayback(
    private val points: BaiduSubtitleHookPoints,
    player: View,
    vast: View,
) : Runnable {
    val owner = WeakReference(player)
    private val surface = WeakReference(vast)
    private val demo = WeakReference(points.demo.get(player) as TextView)
    private val originalScale = points.size?.ass?.fontScale?.getFloat(vast)
    private var customSizeApplied = false
    private var scaledAss = false
    private var pending = false
    private var dragging = false
    var nativeColor = points.color?.nativeColor?.getInt(vast) ?: 0
    val nativeSize: Int get() = surface.get()?.let { points.size?.nativeSize?.getInt(it) } ?: 0

    /** 宿主会在 VastView 的 setter 返回后覆盖样例，合并同一轮的样式写入。 */
    fun afterHostUpdate() {
        val style = HookSettings.settingsSnapshot()
        if (style.subtitleSizeTenths == 0 && style.subtitleTextColor == 0 && !customSizeApplied) return
        if (pending) return
        val player = owner.get() ?: return
        pending = player.post(this)
    }

    override fun run() {
        pending = false
        val style = HookSettings.settingsSnapshot()
        if (!dragging && (style.subtitleSizeTenths != 0 || customSizeApplied)) {
            applySize(style.subtitleSizeTenths)
        }
        if (points.color != null && style.subtitleTextColor != 0) demo.get()?.setTextColor(style.subtitleTextColor)
    }

    fun previewSize(tenths: Int, tracking: Boolean) {
        dragging = tracking
        applySize(tenths)
    }

    private fun applySize(tenths: Int) {
        val vast = surface.get() ?: return
        val api = points.size ?: return
        val size = if (tenths > 0) tenths / 10f else nativeSize.toFloat()
        if (size <= 0) return
        // 直接写入浮点 sp，避开宿主四档枚举与取整。保留其原始字号供预设和复位使用。
        (api.display.get(vast) as? TextView)?.textSize = size
        demo.get()?.textSize = size
        customSizeApplied = tenths > 0
        val ass = api.ass ?: return
        if (originalScale != null && ass.view.get(vast) != null && (tenths > 0 || scaledAss)) {
            val scale = if (tenths > 0) originalScale * size / 16f else originalScale
            runCatching { ass.scale.invoke(vast, scale) }.onSuccess { scaledAss = tenths > 0 }
        }
    }

    fun applyColor(color: Int) {
        val vast = surface.get() ?: return
        val api = points.color ?: return
        val previous = nativeColor
        try {
            // 通过播放器同步普通字幕和 ASS 字幕，避免将本次覆盖记录为宿主原色。
            api.setColor.invoke(vast, color)
            demo.get()?.setTextColor(color)
        } finally {
            nativeColor = previous
        }
    }

    fun close() {
        owner.get()?.removeCallbacks(this)
        if (dragging || customSizeApplied || scaledAss) applySize(0)
        val vast = surface.get() ?: return
        val color = points.color ?: return
        if (color.nativeColor.getInt(vast) != nativeColor) applyColor(nativeColor)
    }
}
