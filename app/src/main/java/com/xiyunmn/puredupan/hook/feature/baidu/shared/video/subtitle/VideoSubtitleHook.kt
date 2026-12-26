package com.xiyunmn.puredupan.hook.feature.baidu.shared.video.subtitle

import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.runtime.HotReloadFailures
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduSubtitleHookPoints
import java.lang.ref.WeakReference
import java.lang.reflect.Executable
import java.lang.reflect.Method
import java.util.WeakHashMap

internal object VideoSubtitleHook {
    private const val PLAYER = "subtitle-player"
    private const val PANEL = "subtitle-panel"
    private val installed = mutableSetOf<Executable>()
    private val players = WeakHashMap<View, SubtitlePlayback>()
    private val panels = WeakHashMap<ViewGroup, WeakReference<SubtitleControls>>()
    @Volatile private var points: BaiduSubtitleHookPoints? = null

    @Synchronized
    fun hook(cl: ClassLoader) {
        val module = XposedCompat.module ?: return
        val settings = HookSettings.settingsSnapshot()
        if (!settings.isVideoSubtitleSizeEnabled && !settings.isVideoSubtitleColorEnabled) return
        val api = points ?: BaiduSubtitleHookPoints(
            cl, settings.isVideoSubtitleSizeEnabled, settings.isVideoSubtitleColorEnabled,
        ).also { points = it }
        if (api.size == null && api.color == null) return

        fun install(target: Executable, role: String, bind: (String) -> Unit) {
            if (target in installed) return
            target.isAccessible = true
            bind("VideoSubtitle:$role")
            installed += target
        }

        fun after(method: Executable, role: String, action: (View) -> Unit) {
            install(method, role) { id ->
                module.hook(method).setId(id).intercept { chain ->
                    val result = chain.proceed()
                    val view = chain.thisObject as? View
                    if (view != null && !ModuleLifetime.isRetiring) {
                        runCatching { action(view) }.onFailure {
                            XposedCompat.logW("[VideoSubtitle] $role: ${it.javaClass.simpleName}")
                        }
                    }
                    result
                }
            }
        }

        // 只在用户点预设时交回宿主，播放器自动恢复字幕也会调用 setter。
        fun preset(method: Method, role: String, panelIndex: Int, size: Boolean, color: Boolean) {
            install(method, role) { id ->
                module.hook(method).setId(id).intercept { chain ->
                    val panel = chain.args[panelIndex] as? ViewGroup
                    val controls = panels[panel]?.get()
                    if (controls != null && !ModuleLifetime.isRetiring) {
                        controls.clearCustom(size, color)
                    }
                    chain.proceed()
                }
            }
        }

        api.size?.let { size ->
            preset(size.click, "preset-size", 2, size = true, color = false)
            install(size.select, "selected-size") { id ->
                module.hook(size.select).setId(id).intercept { chain ->
                    val panel = chain.thisObject as? ViewGroup
                    if (panels[panel]?.get()?.hasCustomSize == true) {
                        size.unselect.invoke(panel, chain.args[0])
                    } else chain.proceed()
                }
            }
            after(size.setSize, "size") { players[it]?.afterHostUpdate() }
            after(size.initSubtitle, "display") { players[it]?.afterHostUpdate() }
            size.ass?.let { ass -> after(ass.init, "ass") { players[it]?.afterHostUpdate() } }
        }
        api.color?.let { palette ->
            preset(palette.click, "preset-color", 0, size = false, color = true)
            install(palette.update, "selected-color") { id ->
                module.hook(palette.update).setId(id).intercept { chain ->
                    if (HookSettings.settingsSnapshot().subtitleTextColor != 0 &&
                        panels.values.any { it.get()?.adapter === chain.thisObject }
                    ) chain.proceed(arrayOf(0)) else chain.proceed()
                }
            }
            install(palette.setColor, "color") { id ->
                module.hook(palette.setColor).setId(id).intercept { chain ->
                    val target = players[chain.thisObject as? View] ?: return@intercept chain.proceed()
                    target.nativeColor = chain.args[0] as Int
                    val color = HookSettings.settingsSnapshot().subtitleTextColor
                    if (color == 0 || ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed(arrayOf(color))
                    target.afterHostUpdate()
                    result
                }
            }
        }
        after(api.initPlayer, PLAYER) { bindPlayer(it, api) }
        after(api.initPanel, PANEL) { bindPanel(it as ViewGroup, api) }
    }

    private fun bindPlayer(player: View, api: BaiduSubtitleHookPoints) {
        val surface = api.getVast.invoke(player) as? View ?: return
        if (surface in players) return
        val playback = SubtitlePlayback(api, player, surface)
        players[surface] = playback
        val color = HookSettings.settingsSnapshot().subtitleTextColor
        if (color != 0) playback.applyColor(color)
        playback.afterHostUpdate()
    }

    private fun bindPanel(panel: ViewGroup, api: BaiduSubtitleHookPoints) {
        if (panels[panel]?.get() != null) return
        val controls = SubtitleControls(panel, api) { currentPlayer(panel) }
        panels[panel] = WeakReference(controls)
        try {
            controls.attach()
        } catch (error: Throwable) {
            panels.remove(panel)
            controls.close()
            throw error
        }
    }

    // 竖屏可能预加载相邻视频，手势开始时只选同一窗口中可见面积最大的播放器。
    private fun currentPlayer(panel: View): SubtitlePlayback? {
        val bounds = Rect()
        var active: SubtitlePlayback? = null
        var area = 0
        for ((surface, playback) in players) {
            if (surface.rootView !== panel.rootView || !surface.isShown || !surface.getGlobalVisibleRect(bounds)) continue
            val visible = bounds.width() * bounds.height()
            if (visible > area) {
                active = playback
                area = visible
            }
        }
        return active
    }

    fun exportState(): List<Array<Any?>> = buildList {
        players.values.forEach { add(arrayOf(PLAYER, it.owner)) }
        panels.keys.forEach { add(arrayOf(PANEL, WeakReference(it))) }
    }

    fun restoreState(targets: List<Array<Any?>>) {
        val api = points ?: return
        for (target in targets) {
            val view = (target.getOrNull(1) as? WeakReference<*>)?.get() as? ViewGroup ?: continue
            when (target.firstOrNull()) {
                PLAYER -> bindPlayer(view, api)
                PANEL -> bindPanel(view, api)
            }
        }
    }

    /** 总开关或子项改变时，已打开的播放器也要撤销覆盖并按新快照重绑。 */
    fun refreshBindings() {
        if (points == null || ModuleLifetime.isRetiring) return
        ModuleLifetime.postResult(Handler(Looper.getMainLooper())) {
            if (players.isEmpty() && panels.isEmpty()) return@postResult
            val targets = exportState()
            val failures = HotReloadFailures { stage, error ->
                XposedCompat.logW("[VideoSubtitle] refresh $stage: ${error.message}")
            }
            clearBindings(failures)
            failures.run("restore") { restoreState(targets) }
        }
    }

    fun disposeForReload(failures: HotReloadFailures) {
        points = null
        clearBindings(failures)
    }

    private fun clearBindings(failures: HotReloadFailures) {
        panels.values.toList().forEach { ref -> failures.run(PANEL) { ref.get()?.close() } }
        panels.clear()
        val retiring = players.values.toList()
        players.clear()
        retiring.forEach { player -> failures.run(PLAYER) { player.close() } }
    }
}
