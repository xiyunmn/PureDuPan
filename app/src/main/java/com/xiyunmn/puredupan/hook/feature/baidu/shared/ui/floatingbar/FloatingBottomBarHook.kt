package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar

import android.app.Activity
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.runtime.BaiduFeatureRuntime
import com.xiyunmn.puredupan.hook.runtime.HotReloadFailures
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduBottomBarHookPoints as Points
import java.lang.ref.WeakReference
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.WeakHashMap

internal object FloatingBottomBarHook {
    private const val TARGET = "floating-bottom-bar"
    private val installed = mutableSetOf<Method>()
    private val sessions = WeakHashMap<Activity, WeakReference<FloatingBarSession>>()
    private var handles: Handles? = null

    private class Handles(main: Class<*>, cl: ClassLoader) {
        val root = XposedCompat.findField(main, Points.TAB_ROOT_FIELD)
        val tabs = XposedCompat.findField(main, Points.TAB_CONTAINER_FIELD)
        val content = XposedCompat.findField(main, Points.CONTENT_VIEW_FIELD)
        val index = XposedCompat.findField(main, Points.CHILD_INDEX_FIELD)
        val button = Class.forName(Points.LOTTIE_RADIO_BUTTON, false, cl)

        init {
            require(Activity::class.java.isAssignableFrom(main) && View::class.java.isAssignableFrom(button))
            require(FrameLayout::class.java.isAssignableFrom(root.type))
            require(LinearLayout::class.java.isAssignableFrom(tabs.type))
            require(ViewGroup::class.java.isAssignableFrom(content.type))
            require(index.type == Int::class.javaPrimitiveType)
            require(listOf(root, tabs, content, index).none { Modifier.isStatic(it.modifiers) })
        }
    }

    fun ownsSelectedHome(tab: View): Boolean {
        if (ModuleLifetime.isRetiring || !tab.isAttachedToWindow || tab.visibility != View.VISIBLE) return false
        val settings = HookSettings.settingsSnapshot()
        return settings.isFloatingBottomBarEnabled && settings.isBottomBarCustomEnabled &&
            sessions.values.any { it.get()?.selectedHome === tab }
    }

    fun hook(cl: ClassLoader) {
        val mod = XposedCompat.module ?: return
        val name = BaiduFeatureRuntime.currentMainActivityClassName() ?: return
        val main = XposedCompat.findClassOrNull(name, cl) ?: return
        val fields = handles ?: Handles(main, cl)
        val init = main.getDeclaredMethod(Points.INIT_TABS_METHOD, Intent::class.java)
        val click = main.getDeclaredMethod("onClick", View::class.java)
        val skin = main.getDeclaredMethod(Points.INIT_TABS_SKIN_METHOD)
        val destroy = main.getDeclaredMethod("onDestroy")

        require(listOf(init, click, skin, destroy).all {
            !Modifier.isStatic(it.modifiers) && it.returnType == Void.TYPE
        })

        fun after(method: Method, action: (Activity) -> Unit) {
            if (method in installed) return
            method.isAccessible = true
            mod.hook(method).setId("FloatingBottomBar:${method.name}").intercept { chain ->
                val result = chain.proceed()
                val activity = chain.thisObject as? Activity
                if (activity != null && !ModuleLifetime.isRetiring) {
                    runCatching { action(activity) }.onFailure { error ->
                        sessions.remove(activity)?.get()?.close()
                        XposedCompat.logW("[FloatingBottomBar] ${method.name}: ${error.message}")
                    }
                }
                result
            }
            installed += method
        }
        after(destroy) { sessions.remove(it)?.get()?.close() }
        after(skin) { sessions[it]?.get()?.refreshSkin() }
        after(click) { sessions[it]?.get()?.select(fields.index.getInt(it)) }
        after(init) { bind(it, fields) }
        handles = fields

        // 旧版视频和 Lottie 只在已接管该入口的主界面停播。
        for (method in main.declaredMethods) {
            val matches = when (method.name) {
                Points.AI_AFX_ANIMATION, Points.AI_GREET_ANIMATION -> method.parameterCount == 0
                Points.AI_WINK_ANIMATION -> method.parameterTypes.contentEquals(arrayOf(Int::class.javaPrimitiveType))
                else -> false
            }
            if (!matches || Modifier.isStatic(method.modifiers) || method.returnType != Void.TYPE || method in installed) continue
            method.isAccessible = true
            mod.hook(method).setId("FloatingBottomBar:${method.name}").intercept { chain ->
                val activity = chain.thisObject as? Activity
                if (!ModuleLifetime.isRetiring && sessions[activity]?.get()?.hasAiSlot == true) null
                else chain.proceed()
            }
            installed += method
        }
    }

    private fun bind(activity: Activity, fields: Handles) {
        if (activity.isFinishing || activity.isDestroyed) return
        val settings = HookSettings.settingsSnapshot()
        if (!settings.isBottomBarCustomEnabled || !settings.isFloatingBottomBarEnabled) {
            sessions.remove(activity)?.get()?.close()
            return
        }
        val root = fields.root.get(activity) as? FrameLayout ?: return
        val tabs = fields.tabs.get(activity) as? LinearLayout ?: return
        val parent = fields.content.get(activity) as? FrameLayout ?: return
        val index = fields.index.getInt(activity)
        val previous = sessions[activity]?.get()
        if (previous?.tabs === tabs) {
            previous.select(index)
            return
        }
        sessions.remove(activity)?.get()?.close()
        if (root.parent !== parent || tabs.parent !== root || root.layoutParams !is FrameLayout.LayoutParams ||
            tabs.orientation != LinearLayout.HORIZONTAL || (0 until tabs.childCount).none {
                fields.button.isInstance(tabs.getChildAt(it))
            }
        ) {
            XposedCompat.logW("[FloatingBottomBar] unsupported tab layout")
            return
        }
        val session = FloatingBarSession(parent, root, tabs, fields.button, settings)
        try {
            session.attach(index)
            sessions[activity] = WeakReference(session)
        } catch (error: Throwable) {
            session.close()
            throw error
        }
    }

    fun exportState(): List<Array<Any?>> = sessions.keys.map { arrayOf(TARGET, WeakReference(it)) }

    fun restoreState(targets: List<Array<Any?>>) {
        val fields = handles ?: return
        for (target in targets) {
            if (target.firstOrNull() != TARGET) continue
            val activity = (target[1] as? WeakReference<*>)?.get() as? Activity ?: continue
            bind(activity, fields)
        }
    }

    fun disposeForReload(failures: HotReloadFailures) {
        sessions.values.forEach { ref -> failures.run(TARGET) { ref.get()?.close() } }
        sessions.clear()
    }
}
