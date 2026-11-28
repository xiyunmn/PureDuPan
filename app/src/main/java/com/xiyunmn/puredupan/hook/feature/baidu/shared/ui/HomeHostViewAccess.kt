package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.xiyunmn.puredupan.hook.core.XposedCompat
import java.lang.reflect.Field
import java.lang.reflect.Modifier

/** Home25 与 Home26 共享的宿主视图折叠与反射访问工具。 */
internal object HomeHostViewAccess {
    private const val DEFAULT_SEARCH_PLACEHOLDER_FIELD = "titleBarSearchPlaceHolderText"
    private const val DEFAULT_TEXT_FLIPPER_TOKEN = "TextFlipper"

    fun collapseView(view: View?): Boolean {
        if (view == null) return false
        var changed = false
        if (view.visibility != View.GONE || view.alpha != 0f || view.isEnabled || view.isClickable) {
            view.animate()?.cancel()
            view.visibility = View.GONE
            view.alpha = 0f
            view.isEnabled = false
            view.isClickable = false
            changed = true
        }
        if (view.minimumHeight != 0) {
            view.minimumHeight = 0
            changed = true
        }
        if (view.paddingLeft != 0 || view.paddingTop != 0 || view.paddingRight != 0 || view.paddingBottom != 0) {
            view.setPadding(0, 0, 0, 0)
            changed = true
        }
        val params = view.layoutParams
        if (params != null) {
            if (params.height != 0) {
                params.height = 0
                changed = true
            }
            if (params is ViewGroup.MarginLayoutParams &&
                (params.leftMargin != 0 || params.topMargin != 0 || params.rightMargin != 0 || params.bottomMargin != 0)
            ) {
                params.setMargins(0, 0, 0, 0)
                changed = true
            }
            if (changed) view.layoutParams = params
        }
        if (changed) {
            view.requestLayout()
            (view.parent as? ViewGroup)?.requestLayout()
        }
        return changed
    }

    inline fun <reified T : View> findHostView(root: View, idName: String): T? {
        val res = root.resources ?: return null
        val pkg = root.context?.packageName ?: return null
        val id = res.getIdentifier(idName, "id", pkg)
        if (id == 0) return null
        return root.findViewById(id) as? T
    }

    fun findFieldInHierarchy(clazz: Class<*>, predicate: (Field) -> Boolean): Field? {
        var current: Class<*>? = clazz
        while (current != null) {
            current.declaredFields.firstOrNull(predicate)?.let { field ->
                field.isAccessible = true
                return field
            }
            current = current.superclass
        }
        return null
    }

    fun invokeNoArg(instance: Any, methodName: String): Any? {
        val method = (instance.javaClass.methods.asSequence() +
            instance.javaClass.declaredMethods.asSequence()).firstOrNull { candidate ->
            candidate.name == methodName &&
                !Modifier.isStatic(candidate.modifiers) &&
                !candidate.isBridge &&
                candidate.parameterTypes.isEmpty()
        } ?: return null
        method.isAccessible = true
        return method.invoke(instance)
    }

    fun fragmentContext(fragment: Any?): Context? {
        if (fragment == null) return null
        return runCatching {
            XposedCompat.findMethodOrNull(fragment.javaClass, "requireContext")?.invoke(fragment) as? Context
                ?: XposedCompat.findMethodOrNull(fragment.javaClass, "getContext")?.invoke(fragment) as? Context
        }.getOrNull()
    }

    fun createCollapsedFrameLayout(context: Context): FrameLayout = FrameLayout(context).apply {
        visibility = View.GONE
        alpha = 0f
        isEnabled = false
        isClickable = false
        minimumHeight = 0
        setPadding(0, 0, 0, 0)
        layoutParams = ViewGroup.LayoutParams(0, 0)
    }

    fun hideSearchPlaceholderBindingView(
        fragment: Any?,
        placeholderFieldName: String = DEFAULT_SEARCH_PLACEHOLDER_FIELD,
        textFlipperToken: String = DEFAULT_TEXT_FLIPPER_TOKEN,
    ): Boolean {
        val binding = fragment?.let {
            runCatching { findFieldInHierarchy(it.javaClass) { f -> f.name == "binding" }?.get(it) }.getOrNull()
        } ?: return false
        val hidden = runCatching {
            val field = findFieldInHierarchy(binding.javaClass) { it.name == placeholderFieldName }
                ?: return@runCatching false
            collapseView(field.get(binding) as? View)
        }.getOrDefault(false)
        if (hidden) return true
        return runCatching {
            val field = findFieldInHierarchy(binding.javaClass) { f ->
                View::class.java.isAssignableFrom(f.type) && f.type.name.contains(textFlipperToken)
            } ?: return@runCatching false
            collapseView(field.get(binding) as? View)
        }.getOrDefault(false)
    }

    fun errorSummary(error: Throwable): String {
        val root = error.cause ?: error
        return "${root.javaClass.simpleName}: ${root.message}"
    }
}
