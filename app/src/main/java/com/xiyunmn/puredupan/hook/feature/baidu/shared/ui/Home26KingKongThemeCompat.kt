package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHome26HookPoints
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduThemeHookPoints
import java.lang.ref.WeakReference
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.WeakHashMap

/** 换肤后同步刷新 Home26 金刚位（工具栏）图标，补齐宿主仅在 onResume 才切图标的缺口。 */
internal object Home26KingKongThemeCompat {
    private const val TAG = "Home26KingKongThemeCompat"
    private const val TARGET_KIND = "home26-kingkong"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val fragments = WeakHashMap<Any, Boolean>()
    private val restoredFragments = WeakHashMap<Any, Boolean>()
    private val installedMethods = mutableSetOf<Method>()

    private var fragmentClassRef: Class<*>? = null
    private var changeSkinModeMethod: Method? = null
    private var changeTopStyleMethod: Method? = null
    private var isDefaultSkinMethod: Method? = null
    private var getViewMethod: Method? = null
    private var isAddedMethod: Method? = null
    private var getActivityMethod: Method? = null
    private var skinHooked = false

    fun exportState(): ArrayList<Array<Any?>> = synchronized(fragments) {
        ArrayList(fragments.keys.map { fragment ->
            arrayOf<Any?>(TARGET_KIND, WeakReference(fragment))
        })
    }

    fun restoreTarget(fragment: Any) {
        synchronized(fragments) {
            val clazz = fragmentClassRef
            if (clazz == null) restoredFragments[fragment] = true
            else if (clazz.isInstance(fragment)) fragments[fragment] = true
        }
    }

    fun disposeForReload() {
        mainHandler.removeCallbacksAndMessages(null)
        synchronized(fragments) {
            fragments.clear()
            restoredFragments.clear()
        }
        synchronized(this) {
            installedMethods.clear()
            fragmentClassRef = null
            changeSkinModeMethod = null
            changeTopStyleMethod = null
            isDefaultSkinMethod = null
            getViewMethod = null
            isAddedMethod = null
            getActivityMethod = null
            skinHooked = false
        }
    }

    private val refresh = Runnable {
        if (ModuleLifetime.isRetiring) return@Runnable
        if (HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeToolbarHidden) return@Runnable
        val targets = synchronized(fragments) { fragments.keys.toList() }
        if (targets.isEmpty()) {
            XposedCompat.logD("[$TAG] refresh skipped: no tracked fragments")
            return@Runnable
        }

        val changeSkin = changeSkinModeMethod
        val changeTopStyle = changeTopStyleMethod
        val isDefaultSkin = isDefaultSkinMethod
        val getView = getViewMethod
        val isAdded = isAddedMethod
        val getActivity = getActivityMethod

        var refreshed = 0
        targets.forEach { fragment ->
            runCatching {
                if (isAdded != null && isAdded.invoke(fragment) != true) return@runCatching
                val view = if (getView != null) {
                    getView.invoke(fragment) as? View ?: return@runCatching
                } else {
                    null
                }
                val activity = if (getActivity != null) {
                    val hostActivity = getActivity.invoke(fragment) as? Activity ?: return@runCatching
                    if (hostActivity.isFinishing || hostActivity.isDestroyed) return@runCatching
                    hostActivity
                } else {
                    null
                }

                if (changeSkin != null) {
                    changeSkin.invoke(fragment)
                    refreshed++
                } else if (changeTopStyle != null && isDefaultSkin != null) {
                    val ctx = HookSettings.appContext()
                        ?: activity?.applicationContext
                        ?: view?.context?.applicationContext
                        ?: return@runCatching
                    val isWhite = isDefaultSkin.invoke(null, ctx) as? Boolean ?: return@runCatching
                    changeTopStyle.invoke(fragment, isWhite)
                    refreshed++
                }
            }.onFailure { error ->
                XposedCompat.logW("[$TAG] refresh failed: ${HomeHostViewAccess.errorSummary(error)}")
            }
        }
        if (refreshed > 0) {
            XposedCompat.logD("[$TAG] kingkong icons refreshed for theme change: count=$refreshed")
        }
    }

    private fun findNoArgMethodInHierarchy(clazz: Class<*>, name: String): Method? {
        var current: Class<*>? = clazz
        while (current != null && current != Any::class.java) {
            current.declaredMethods.firstOrNull { method ->
                method.name == name &&
                    !Modifier.isStatic(method.modifiers) &&
                    !method.isBridge &&
                    method.parameterTypes.isEmpty()
            }?.let { return it.apply { isAccessible = true } }
            current = current.superclass
        }
        return null
    }

    @Synchronized
    fun hook(cl: ClassLoader) {
        val mod = XposedCompat.module ?: return
        runCatching {
            val fragmentClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_KINGKONG_FRAGMENT, cl)
                ?: return
            val changeSkin = fragmentClass.declaredMethods.firstOrNull { method ->
                method.name == "changeKingKongSkinMode" &&
                    !Modifier.isStatic(method.modifiers) &&
                    method.parameterTypes.isEmpty() &&
                    method.returnType == Void.TYPE
            }?.apply { isAccessible = true }
            val changeTopStyle = XposedCompat.findMethodOrNull(
                fragmentClass, "onChangeTopShowStyle", Boolean::class.javaPrimitiveType!!,
            )?.takeIf { !Modifier.isStatic(it.modifiers) && it.returnType == Void.TYPE }
            if (changeSkin == null && changeTopStyle == null) return

            val isDefaultSkin = XposedCompat.findClassOrNull(BaiduThemeHookPoints.SKIN_CONFIG, cl)
                ?.let { XposedCompat.findMethodOrNull(it, "isDefaultSkin", Context::class.java) }
                ?.takeIf { Modifier.isStatic(it.modifiers) }
            val skinManager = XposedCompat.findClassOrNull(BaiduThemeHookPoints.SKIN_MANAGER, cl) ?: return
            val skinUpdate = skinManager.getDeclaredMethod("notifySkinUpdate")
                .takeIf { it.returnType == Void.TYPE && !Modifier.isStatic(it.modifiers) } ?: return

            fragmentClassRef = fragmentClass
            changeSkinModeMethod = changeSkin
            changeTopStyleMethod = changeTopStyle
            isDefaultSkinMethod = isDefaultSkin
            getViewMethod = findNoArgMethodInHierarchy(fragmentClass, "getView")
            isAddedMethod = findNoArgMethodInHierarchy(fragmentClass, "isAdded")
            getActivityMethod = findNoArgMethodInHierarchy(fragmentClass, "getActivity")

            synchronized(fragments) {
                restoredFragments.keys.toList().forEach { fragment ->
                    if (fragmentClass.isInstance(fragment)) fragments[fragment] = true
                }
                restoredFragments.clear()
            }

            if (!skinHooked) {
                mod.hook(skinUpdate).setId("$TAG:skinUpdate:${skinUpdate.declaringClass.name}").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    // 等 SkinManager 通知结束后在主线程合并刷新，避免布局/换肤中途重复重绑。
                    mainHandler.removeCallbacks(refresh)
                    mainHandler.post(refresh)
                    result
                }
                skinHooked = true
            }

            val onViewCreated = fragmentClass.declaredMethods.firstOrNull { method ->
                method.name == "onViewCreated" &&
                    !Modifier.isStatic(method.modifiers) &&
                    method.parameterTypes.contentEquals(arrayOf(View::class.java, Bundle::class.java))
            }?.apply { isAccessible = true }
            val onResume = fragmentClass.declaredMethods.firstOrNull { method ->
                method.name == "onResume" &&
                    !Modifier.isStatic(method.modifiers) &&
                    method.parameterTypes.isEmpty()
            }?.apply { isAccessible = true }

            listOfNotNull(onViewCreated, onResume).forEach { method ->
                if (!installedMethods.add(method)) return@forEach
                mod.hook(method).setId("$TAG:track:${method.name}").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    chain.thisObject?.let { fragment ->
                        synchronized(fragments) { fragments[fragment] = true }
                    }
                    result
                }
            }
            XposedCompat.log("[$TAG] hooks INSTALLED")
        }.onFailure { error ->
            XposedCompat.logW("[$TAG] install failed: ${HomeHostViewAccess.errorSummary(error)}")
        }
    }
}
