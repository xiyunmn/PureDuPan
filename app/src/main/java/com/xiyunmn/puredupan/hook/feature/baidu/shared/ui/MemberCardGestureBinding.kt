package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui

import android.view.View
import com.xiyunmn.puredupan.hook.config.SettingsSnapshot
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import java.lang.ref.WeakReference
import java.util.WeakHashMap

/** 独立管理点击拦截与长按预览，关闭时安全归还宿主原有监听器并防止递归转发。 */
internal object MemberCardGestureBinding {
    private data class Binding(
        val role: String,
        val originalClick: View.OnClickListener?,
        val originalLongClick: View.OnLongClickListener?,
        val originallyClickable: Boolean,
        val originallyLongClickable: Boolean,
        val click: View.OnClickListener,
        val longClick: View.OnLongClickListener,
    )

    private val bindings = WeakHashMap<View, Binding>()
    private val forwardingClick = ThreadLocal<Boolean>()
    private val forwardingLongClick = ThreadLocal<Boolean>()

    fun apply(view: View, snapshot: SettingsSnapshot, role: String, openImage: (View) -> Unit) {
        if (ModuleLifetime.isRetiring) {
            restore(view)
            return
        }
        restore(view)
        val removeClick = snapshot.isMemberCardCustomizeEnabled && snapshot.isMemberCardClickRemoved
        val preview = snapshot.isMemberCardCustomizeEnabled && snapshot.isMemberCardBackgroundViewedOnClick &&
            !snapshot.memberCardBackgroundUri.isNullOrBlank()
        if (!removeClick && !preview) return
        val listenerInfo = XposedCompat.getObjectField(view, "mListenerInfo")
        val originalClick = listenerInfo?.let {
            XposedCompat.getObjectField(it, "mOnClickListener") as? View.OnClickListener
        }
        val originalLongClick = listenerInfo?.let {
            XposedCompat.getObjectField(it, "mOnLongClickListener") as? View.OnLongClickListener
        }
        lateinit var binding: Binding
        binding = Binding(
            role, originalClick, originalLongClick, view.isClickable, view.isLongClickable,
            View.OnClickListener { target ->
                val current = HookSettings.memberCardSnapshot()
                if (ModuleLifetime.isRetiring || !current.isMemberCardCustomizeEnabled || !current.isMemberCardClickRemoved) {
                    val detached = restore(target, expectedClick = binding.click)
                    if (!ModuleLifetime.isRetiring) apply(target, current, role, openImage)
                    if (detached && forwardingClick.get() != true) {
                        forwardingClick.set(true)
                        try {
                            target.performClick()
                        } finally {
                            forwardingClick.remove()
                        }
                    }
                }
            },
            View.OnLongClickListener { target ->
                val current = HookSettings.memberCardSnapshot()
                if (!ModuleLifetime.isRetiring &&
                    current.isMemberCardCustomizeEnabled &&
                    current.isMemberCardBackgroundViewedOnClick &&
                    !current.memberCardBackgroundUri.isNullOrBlank()
                ) {
                    openImage(target)
                    true
                } else {
                    val detached = restore(target, expectedLongClick = binding.longClick)
                    if (!ModuleLifetime.isRetiring) apply(target, current, role, openImage)
                    if (detached && forwardingLongClick.get() != true) {
                        forwardingLongClick.set(true)
                        try {
                            target.performLongClick()
                        } finally {
                            forwardingLongClick.remove()
                        }
                    } else {
                        false
                    }
                }
            },
        )
        synchronized(bindings) { bindings[view] = binding }
        if (removeClick) view.setOnClickListener(binding.click)
        if (preview) view.setOnLongClickListener(binding.longClick)
    }

    fun detachAll(): ArrayList<Array<Any?>> {
        val targets = ArrayList<Array<Any?>>()
        val snapshot = synchronized(bindings) { bindings.entries.toList() }
        snapshot.forEach { (view, binding) ->
            targets.add(arrayOf(binding.role, WeakReference(view)))
            restore(view)
        }
        return targets
    }

    private fun restore(
        view: View,
        expectedClick: View.OnClickListener? = null,
        expectedLongClick: View.OnLongClickListener? = null,
    ): Boolean {
        val binding = synchronized(bindings) { bindings.remove(view) } ?: return false
        val info = XposedCompat.getObjectField(view, "mListenerInfo")
        var restoredClick = false
        var restoredLongClick = false

        if (info != null) {
            if (XposedCompat.getObjectField(info, "mOnClickListener") === binding.click) {
                view.setOnClickListener(binding.originalClick)
                view.isClickable = binding.originallyClickable
                restoredClick = true
            }
            if (XposedCompat.getObjectField(info, "mOnLongClickListener") === binding.longClick) {
                view.setOnLongClickListener(binding.originalLongClick)
                view.isLongClickable = binding.originallyLongClickable
                restoredLongClick = true
            }
        } else {
            // 反射获取 mListenerInfo 失败时，若当前正由本代监听器触发，仍强制还原以避免自递归。
            if (expectedClick === binding.click) {
                view.setOnClickListener(binding.originalClick)
                view.isClickable = binding.originallyClickable
                restoredClick = true
            }
            if (expectedLongClick === binding.longClick) {
                view.setOnLongClickListener(binding.originalLongClick)
                view.isLongClickable = binding.originallyLongClickable
                restoredLongClick = true
            }
        }
        return when {
            expectedClick != null -> restoredClick
            expectedLongClick != null -> restoredLongClick
            else -> restoredClick || restoredLongClick
        }
    }
}
