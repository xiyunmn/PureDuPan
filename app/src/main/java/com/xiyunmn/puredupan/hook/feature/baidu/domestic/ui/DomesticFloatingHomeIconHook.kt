package com.xiyunmn.puredupan.hook.feature.baidu.domestic.ui

import android.graphics.drawable.Drawable
import android.view.View
import android.widget.ImageView
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.runtime.BaiduFeatureRuntime
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar.FloatingBottomBarHook
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduBottomBarHookPoints as Points
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/** 国内系启动后会再次广播皮肤刷新。同一首页图标先还原普通图、再异步加载选中图会出现空帧。 */
internal object DomesticFloatingHomeIconHook {
    private val installed = mutableSetOf<Method>()
    private var refreshingHome: View? = null

    fun hook(cl: ClassLoader) {
        val mod = XposedCompat.module ?: return
        val main = BaiduFeatureRuntime.currentMainActivityClassName()
            ?.let { XposedCompat.findClassOrNull(it, cl) } ?: return
        val button = XposedCompat.findClassOrNull(Points.LOTTIE_RADIO_BUTTON, cl) ?: return
        val lastFrame = XposedCompat.findMethodOrNull(button, Points.SHOW_LAST_FRAME,
            String::class.java, String::class.java) ?: return
        val refresh = main.getDeclaredMethod(Points.REFRESH_TAB_VIEW_TEXT_METHOD, button)
        val normal = main.getDeclaredMethod(
            Points.SET_NORMAL_TAB_IMAGE, IntArray::class.java, IntArray::class.java, Integer.TYPE, button,
        )
        val image = button.getDeclaredMethod(Points.GET_IMAGE_VIEW)
        val lottie = image.returnType
        val name = XposedCompat.findField(lottie, Points.ANIMATION_NAME)
        val drawable = XposedCompat.findField(lottie, Points.LOTTIE_DRAWABLE)
        val composition = lottie.getMethod(Points.GET_COMPOSITION)
        val folder = lottie.getMethod(Points.GET_IMAGE_ASSETS_FOLDER)
        val progress = lottie.getMethod(Points.GET_PROGRESS)
        val finish = lottie.getMethod(Points.SET_PROGRESS, Float::class.javaPrimitiveType)
        require(ImageView::class.java.isAssignableFrom(lottie))
        require(name.type == String::class.java && Drawable::class.java.isAssignableFrom(drawable.type))
        require(!Modifier.isStatic(name.modifiers) && !Modifier.isStatic(drawable.modifiers))
        require(listOf(lastFrame, refresh, normal, finish).all { it.returnType == Void.TYPE })
        require(!composition.returnType.isPrimitive && folder.returnType == String::class.java)
        require(progress.returnType == Float::class.javaPrimitiveType)
        require(listOf(lastFrame, refresh, normal, image, composition, folder, progress, finish).none {
            Modifier.isStatic(it.modifiers)
        })

        fun existingHome(tab: View, directory: String? = null, asset: String? = null): Boolean {
            if (!FloatingBottomBarHook.ownsSelectedHome(tab)) return false
            return runCatching {
                val view = image.invoke(tab) as? ImageView ?: return false
                if (view.drawable == null || view.drawable !== drawable.get(view) || composition.invoke(view) == null) {
                    return false
                }
                val current = name.get(view) as? String ?: return false
                if (current != Points.HOME_ANIMATION && current != Points.DARK_HOME_ANIMATION) return false
                if (asset == null) return true
                if (current != asset || directory.isNullOrBlank() ||
                    (folder.invoke(view) as? String)?.trimEnd('/') != directory.trimEnd('/')
                ) return false
                if ((progress.invoke(view) as Float) < 1f) finish.invoke(view, 1f)
                true
            }.getOrDefault(false)
        }

        if (lastFrame !in installed) {
            mod.hook(lastFrame).setId("FloatingHomeIcon:showLastFrame").intercept { chain ->
                val tab = chain.thisObject as? View
                val asset = chain.args[1] as? String
                if (tab != null && asset != null && existingHome(tab, chain.args[0] as? String, asset)) null
                else chain.proceed()
            }
            installed += lastFrame
        }
        if (normal !in installed) {
            normal.isAccessible = true
            mod.hook(normal).setId("FloatingHomeIcon:normal").intercept { chain ->
                val home = refreshingHome
                if (home != null && chain.args[3] === home) null else chain.proceed()
            }
            installed += normal
        }
        if (refresh !in installed) {
            refresh.isAccessible = true
            mod.hook(refresh).setId("FloatingHomeIcon:refresh").intercept { chain ->
                val previous = refreshingHome
                // 本次目标必须仍为首页。切到其他标签时宿主需要真正恢复首页的未选中图。
                refreshingHome = (chain.args[0] as? View)?.takeIf { existingHome(it) }
                try {
                    chain.proceed()
                } finally {
                    refreshingHome = previous
                }
            }
            installed += refresh
        }
    }
}
