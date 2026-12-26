package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar

import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View

/** Respect both the system and the host view's haptic preferences. */
internal class GlassHaptics(private val view: View) {
    var enabled = true
    private var lastTickAt = -1L

    fun tick() {
        if (!enabled) return
        val now = SystemClock.uptimeMillis()
        if (lastTickAt >= 0 && now - lastTickAt < 40L) return
        val effect = if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_TICK
            else HapticFeedbackConstants.CLOCK_TICK
        if (view.performHapticFeedback(effect)) lastTickAt = now
    }

    // A confirmed drop is independent of the most recent crossing, including a return trip.
    fun confirm() {
        if (!enabled) return
        val effect = if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
            else HapticFeedbackConstants.VIRTUAL_KEY
        view.performHapticFeedback(effect)
    }
}
