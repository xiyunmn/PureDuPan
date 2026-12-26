package com.xiyunmn.puredupan.hook.symbols.baidu.shared

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.xiyunmn.puredupan.hook.core.XposedCompat
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/** 三种字幕面板共用播放器入口，字号和颜色分别校验，缺失一组时保留另一组。 */
internal class BaiduSubtitleHookPoints(cl: ClassLoader, sizeEnabled: Boolean, colorEnabled: Boolean) {
    private val panel = cl.loadClass("com.baidu.netdisk.video.logic.layer.area.operation.right.panel.subtitle.SubtitlePanel")
    private val player = cl.loadClass("com.baidu.netdisk.video.sdk.netdisk.NetdiskVideoPlayerView")
    private val vast = cl.loadClass("com.baidu.vast.VastView")

    val initPanel = panel.getDeclaredConstructor(Context::class.java, AttributeSet::class.java)
    val initPlayer = player.getDeclaredConstructor(Context::class.java, AttributeSet::class.java, Integer.TYPE, Integer.TYPE)
    val getVast = player.instanceMethod("getVastView", vast)
    val demo = player.instanceField("subtitleDemoTextView", TextView::class.java)

    init {
        require(ViewGroup::class.java.isAssignableFrom(panel))
        require(ViewGroup::class.java.isAssignableFrom(player) && View::class.java.isAssignableFrom(vast))
    }

    // 各版回调序号不同。只在字幕面板内按完整签名取唯一非桥接实现。
    val size: Size?
    val color: Color?

    init {
        val callbacks = panel.declaredMethods.filter { Modifier.isStatic(it.modifiers) && !it.isSynthetic }
        size = if (sizeEnabled) resolvePart("size") { Size(panel, vast, callbacks) } else null
        color = if (colorEnabled) resolvePart("color") { Color(panel, vast, callbacks) } else null
    }

    class Size(panel: Class<*>, vast: Class<*>, callbacks: List<Method>) {
        val click = callbacks.single {
            it.returnType == Void.TYPE &&
                it.parameterTypes.contentEquals(arrayOf(List::class.java, TextView::class.java, panel, View::class.java))
        }
        val select = panel.instanceMethod("setSubtitleSizeClickTextColor", Void.TYPE, Integer.TYPE)
        val unselect = panel.instanceMethod("setSubtitleSizeUnclickTextColor", Void.TYPE, Integer.TYPE)
        val initSubtitle = vast.instanceMethod("initSubtitle", Void.TYPE)
        val display = vast.instanceField("mSubtitleDisplay", TextView::class.java)
        val nativeSize = vast.instanceField("mSubtitleTextSize", Integer.TYPE)
        val setSize = vast.instanceMethod("setSubtitleTextSize", Void.TYPE, Integer.TYPE)
        val ass = runCatching { Ass(vast) }.getOrNull()
    }

    /** 国际版没有独立的 ASS 渲染器。 */
    class Ass(vast: Class<*>) {
        val scale = vast.instanceMethod("setAssFontScale", Void.TYPE, java.lang.Float.TYPE)
        val init = vast.instanceMethod("initAssSubtitle", Void.TYPE, java.lang.Boolean.TYPE)
        val fontScale = vast.instanceField("mAssFontScale", java.lang.Float.TYPE)
        val view = XposedCompat.findField(vast, "mAssSubtitleView").also {
            require(!Modifier.isStatic(it.modifiers) && View::class.java.isAssignableFrom(it.type))
        }
    }

    class Color(panel: Class<*>, vast: Class<*>, callbacks: List<Method>) {
        val click = callbacks.single {
            it.returnType.name == "kotlin.Unit" && it.parameterTypes.contentEquals(arrayOf(panel, Integer.TYPE))
        }
        val nativeColor = vast.instanceField("mSubtitleTextColor", Integer.TYPE)
        val setColor = vast.instanceMethod("setSubtitleTextColor", Void.TYPE, Integer.TYPE)
        val adapter = XposedCompat.findField(panel, "colorAdapter").also {
            require(!Modifier.isStatic(it.modifiers) && it.type.name == "com.baidu.netdisk.video.ui.adapter.ColorAdapter")
            require(it.type.superclass?.name == BaiduFilePageHookPoints.RECYCLER_VIEW_ADAPTER)
        }
        val update = adapter.type.declaredMethods.single {
            Modifier.isPublic(it.modifiers) && !it.isSynthetic && !Modifier.isStatic(it.modifiers) &&
                it.returnType == Void.TYPE && it.parameterTypes.contentEquals(arrayOf(Integer.TYPE))
        }.apply { isAccessible = true }
    }

    companion object {
        private fun Class<*>.instanceField(name: String, expected: Class<*>): Field =
            XposedCompat.findField(this, name).also {
                require(!Modifier.isStatic(it.modifiers) && it.type == expected) { "Invalid field: $name" }
            }

        private fun Class<*>.instanceMethod(name: String, result: Class<*>, vararg args: Class<*>): Method =
            getDeclaredMethod(name, *args).apply {
                require(!Modifier.isStatic(modifiers) && returnType == result) { "Invalid method: $name" }
                isAccessible = true
            }

        private fun <T> resolvePart(name: String, resolve: () -> T): T? =
            runCatching(resolve).onFailure {
                XposedCompat.logW("[VideoSubtitle] $name unavailable: ${it.javaClass.simpleName} ${it.message}")
            }.getOrNull()
    }
}
