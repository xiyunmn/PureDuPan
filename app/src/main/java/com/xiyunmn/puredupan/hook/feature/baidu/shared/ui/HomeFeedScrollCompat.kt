package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui

import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHomeCardHookPoints
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/** 调整首页滚动范围，测量、惯性滚动和嵌套滚动继续交由宿主处理。 */
internal class HomeFeedScrollCompat private constructor(
    private val layoutClass: Class<*>,
    private val contentField: Field,
    private val offsetGetter: Method,
    private val scrollBy: Method,
) {
    private val frames = java.util.WeakHashMap<ContentFrame, Boolean>()
    private val roots = mutableListOf<java.lang.ref.WeakReference<View>>()

    fun exportRoots(): List<View> = roots.mapNotNull { it.get() }

    fun disposeForReload() {
        frames.keys.toList().forEach { it.restore() }
        frames.clear()
        roots.clear()
    }

    companion object {
        fun install(cl: ClassLoader): HomeFeedScrollCompat? {
            val mod = XposedCompat.module ?: return null
            return runCatching {
                val clazz = XposedCompat.findClassOrNull(BaiduHomeCardHookPoints.STICKY_NESTED_LAYOUT, cl)
                    ?: return null
                val content = clazz.getDeclaredField("contentView").apply { isAccessible = true }
                if (content.type != View::class.java) return null
                val offset = clazz.getDeclaredMethod("getStickyOffsetHeight").apply { isAccessible = true }
                if (offset.returnType != Int::class.javaPrimitiveType) return null
                val scroll = clazz.getDeclaredMethod(
                    "scrollByWithUnConsumed",
                    Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, IntArray::class.java,
                ).apply { isAccessible = true }
                if (scroll.returnType != Void.TYPE) return null
                val compat = HomeFeedScrollCompat(clazz, content, offset, scroll)
                mod.hook(offset).setId("HomeFeedScrollCompat:install:offset").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val original = chain.proceed() as Int
                    val frame = content.get(chain.thisObject) as? ContentFrame
                    frame?.stickyOffset(original) ?: original
                }
                compat
            }.getOrElse {
                XposedCompat.logW("[HomeFeedScrollCompat] native layout contract unavailable: ${it.message}")
                null
            }
        }
    }

    /** 国际版只显示头部卡片时，拖动、惯性滚动和布局回收都直接读取 maxScrollY。 */
    fun hookHeadOnlyScrollRange(): Int {
        val mod = XposedCompat.module ?: return 0
        val maxScroll = XposedCompat.findMethodOrNull(layoutClass, "maxScrollY") ?: return 0
        if (maxScroll.returnType != Int::class.javaPrimitiveType || Modifier.isStatic(maxScroll.modifiers)) return 0
        return runCatching {
            val headOnly = layoutClass.getDeclaredField("isHeadOnlyMode").apply { isAccessible = true }
            if (headOnly.type != Boolean::class.javaPrimitiveType || Modifier.isStatic(headOnly.modifiers)) return 0
            mod.hook(maxScroll).setId("HomeFeedScrollCompat:install:maxScrollY").intercept { chain ->
                if (ModuleLifetime.isRetiring || !headOnly.getBoolean(chain.thisObject)) {
                    return@intercept chain.proceed()
                }
                val frame = contentField.get(chain.thisObject) as? ContentFrame
                frame?.headOnlyMaxScrollY() ?: chain.proceed()
            }
            1
        }.getOrElse {
            XposedCompat.logW("[HomeFeedScrollCompat] head-only scroll hook failed: ${it.message}")
            0
        }
    }

    fun attach(root: View) {
        if (ModuleLifetime.isRetiring) return
        val layout = findView(root, "sticky_nested_layout") as? ViewGroup ?: return
        if (!layoutClass.isInstance(layout)) return
        runCatching {
            val content = contentField.get(layout) as? FrameLayout ?: return
            if (content is ContentFrame || content.parent !== layout) return
            // 确认 binding 对应原始容器，保留标识、可见性和 Fragment 关系。
            if (content !== findView(root, "stickyContentView")) return
            val head = findView(root, "stickyHeadView") ?: return
            if (head.parent !== layout) return
            val nav = findView(root, "stickyNavView")?.takeIf { it.parent === layout }
            val index = layout.indexOfChild(content)
            val params = content.layoutParams
            val frame = ContentFrame(layout, head, nav, content, index, params)
            frames[frame] = true
            layout.removeViewAt(index)
            frame.addView(content, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
            ))
            layout.addView(frame, index, params)
            contentField.set(layout, frame)
            roots.removeAll { it.get() == null }
            if (roots.none { it.get() === root }) roots += java.lang.ref.WeakReference(root)
        }.onFailure {
            XposedCompat.logW("[HomeFeedScrollCompat] attach failed: ${it.message}")
        }
    }

    private fun findView(root: View, name: String): View? {
        val id = root.resources.getIdentifier(name, "id", root.context.packageName)
        return if (id == 0) null else root.findViewById(id)
    }

    private inner class ContentFrame(
        private val layout: ViewGroup,
        private val head: View,
        private val nav: View?,
        private val content: View,
        private val originalIndex: Int,
        private val originalParams: ViewGroup.LayoutParams,
    ) : FrameLayout(layout.context) {
        fun restore() {
            if (content.parent === this) {
                removeView(content)
                if (parent === layout) layout.removeView(this)
                layout.addView(content, originalIndex.coerceAtMost(layout.childCount), originalParams)
            }
            if (contentField.get(layout) === this) contentField.set(layout, content)
        }
        private val visibleBounds = Rect()

        // 首页内容整体向下平移，容器的布局高度包含底部被父视图裁掉的部分。
        private fun visibleHeight(): Int? {
            if (!layout.getGlobalVisibleRect(visibleBounds)) return null
            return (visibleBounds.height() - layout.paddingTop - layout.paddingBottom).coerceAtLeast(0)
        }

        fun headOnlyMaxScrollY(): Int? {
            val viewport = visibleHeight() ?: return null
            val params = head.layoutParams as? ViewGroup.MarginLayoutParams ?: return null
            return (head.measuredHeight + params.topMargin + params.bottomMargin - viewport).coerceAtLeast(0)
        }

        fun stickyOffset(original: Int): Int {
            if (content.visibility == VISIBLE) return original
            val viewport = visibleHeight() ?: return original
            val navHeight = nav?.takeIf { it.visibility != GONE }?.height ?: 0
            return HomeCardLayoutRules.hiddenFeedStickyOffset(head.measuredHeight, viewport, navHeight)
        }

        override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
            super.onLayout(changed, left, top, right, bottom)
            // 标签切换、折叠或数据减少时，通过原生入口收回多余滚动距离。
            val offset = offsetGetter.invoke(layout) as Int
            if (layout.scrollY > (head.measuredHeight - offset).coerceAtLeast(0)) {
                scrollBy.invoke(layout, 0, 0, null)
            }
        }
    }
}
