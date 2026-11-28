package com.xiyunmn.puredupan.hook.feature.baidu.domestic.ui.membercard

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import com.xiyunmn.puredupan.hook.config.SettingsSnapshot
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.HookState
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.domestic.ui.aboutme.AboutMeTopHeteromoResolver
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.MemberCardBackgroundLayout
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.MemberCardGestureBinding
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.membercard.MemberCardBackgroundRenderer
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.membercard.MemberCardBackgroundViewer
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import java.util.Collections
import java.util.WeakHashMap

/** 定制国内系 AboutMeTopFragmentHeteromo 会员卡区域。 */
internal object DomesticMemberCardCustomizeHook {
    private const val TAG = "MemberCardCustomizeHook"
    private const val MEMBER_CARD_ACTIVITY_CONTAINER_ID = "about_me_top"
    private const val MEMBER_CARD_ROOT_ID = "cl_aboutme_top"
    private const val MEMBER_CARD_BACKGROUND_ID = "iv_bg"
    private const val MEMBER_CARD_BENEFIT_ID = "cl_fifth_card"
    private const val MEMBER_CARD_FIRST_BENEFIT_ID = "cl_first_card"
    private const val MEMBER_CARD_SECOND_BENEFIT_ID = "cl_second_card"
    private const val MEMBER_CARD_THIRD_BENEFIT_ID = "cl_third_card"
    private const val MEMBER_CARD_BENEFIT_DIVIDER_ID = "view_line"
    private const val MEMBER_CARD_BENEFIT_BAR_ID = "ll_root"
    private const val MEMBER_CARD_SVIP_LEVEL_ROOT_ID = "rl_root"
    private const val MEMBER_CARD_SVIP_STATUS_ID = "tv_duration_content"
    private const val MEMBER_CARD_RENEW_BUTTON_ID = "tv_enter"
    private const val MEMBER_CARD_RENEW_DIVIDER_ID = "enter_line"

    private val hookState = HookState()
    private data class OriginalSize(
        val width: Int,
        val height: Int,
    )

    private val backgroundRenderer = MemberCardBackgroundRenderer(TAG)
    private val originalSizes = Collections.synchronizedMap(WeakHashMap<View, OriginalSize>())
    private val getViewMethods = Collections.synchronizedMap(WeakHashMap<Class<*>, java.lang.reflect.Method?>())

    internal fun disposeForReload() {
        backgroundRenderer.disposeForReload()
        getViewMethods.clear()
    }

    internal fun hook(cl: ClassLoader) {
        val snapshot = HookSettings.memberCardSnapshot()
        if (!hasEnabledOption(snapshot)) {
            XposedCompat.log("[MemberCardCustomizeHook] skipped: config disabled")
            return
        }
        if (XposedCompat.module == null) return
        if (!hookState.markInstalled()) return

        try {
            val fragmentClass = AboutMeTopHeteromoResolver.resolve(cl) ?: run {
                XposedCompat.log("[MemberCardCustomizeHook] AboutMeTopFragmentHeteromo NOT RESOLVED")
                hookState.reset()
                return
            }

            hookOperationLogicGate(fragmentClass)
            hookInitialRenderEntry(fragmentClass)
            hookCardRenderEntry(fragmentClass)

            XposedCompat.log("[MemberCardCustomizeHook] hook INSTALLED")
        } catch (e: Exception) {
            hookState.reset()
            XposedCompat.log("[MemberCardCustomizeHook] FAILED: ${e.message}")
            XposedCompat.log(e)
        }
    }

    /** 让 myCardHasOperation 返回 false，由宿主隐藏会员卡运营位及背景。 */
    private fun hookOperationLogicGate(fragmentClass: Class<*>) {
        val mod = XposedCompat.module ?: return
        if (!HookSettings.memberCardSnapshot().isMemberCardOperationHidden) return

        val method = AboutMeTopHeteromoResolver.findMyCardHasOperationMethod(fragmentClass) ?: run {
            XposedCompat.log("[MemberCardCustomizeHook] operation gate: myCardHasOperation NOT FOUND")
            return
        }
        mod.hook(method).setId("member-domestic:operation-gate").intercept { chain ->
            if (HookSettings.memberCardSnapshot().isMemberCardOperationHidden) {
                XposedCompat.logD("[MemberCardCustomizeHook] member card operation blocked at logic gate")
                false
            } else {
                chain.proceed()
            }
        }
        XposedCompat.log(
            "[MemberCardCustomizeHook] operation logic gate INSTALLED: " +
                "${method.declaringClass.name}.${method.name}",
        )
    }

    /** 开启等级隐藏时，在会员卡数据渲染前隐藏默认标题，避免首帧闪现。 */
    private fun hookInitialRenderEntry(fragmentClass: Class<*>) {
        val mod = XposedCompat.module ?: return
        if (!hasInitialRenderOption(HookSettings.memberCardSnapshot())) return

        val method = XposedCompat.findMethodOrNull(
            fragmentClass,
            "onCreateView",
            LayoutInflater::class.java,
            ViewGroup::class.java,
            Bundle::class.java,
        ) ?: run {
            XposedCompat.log("[MemberCardCustomizeHook] initial render entry: onCreateView NOT FOUND")
            return
        }

        mod.hook(method).setId("member-domestic:initial-render").intercept { chain ->
            val result = chain.proceed()
            applyInitialMemberCardPlaceholders(result as? View)
            result
        }
        XposedCompat.log(
            "[MemberCardCustomizeHook] initial render entry INSTALLED: " +
                "${method.declaringClass.name}.${method.name}",
        )
    }

    /** 宿主渲染后应用隐藏、尺寸和点击设置；背景等待布局完成后按实际尺寸裁剪。 */
    private fun hookCardRenderEntry(fragmentClass: Class<*>) {
        val mod = XposedCompat.module ?: return
        if (!hasViewRenderOption(HookSettings.memberCardSnapshot())) return

        val method = AboutMeTopHeteromoResolver.findSetCardUiMethod(fragmentClass) ?: run {
            XposedCompat.log("[MemberCardCustomizeHook] render entry: setCardUi NOT FOUND")
            return
        }
        mod.hook(method).setId("member-domestic:card-render").intercept { chain ->
            val result = chain.proceed()
            try {
                val fragment = chain.thisObject
                val root = fragment?.let(::invokeGetView)
                if (root != null) {
                    applyMemberCardCustomization(root)
                }
            } catch (e: Exception) {
                XposedCompat.logD("[MemberCardCustomizeHook] render entry apply failed: ${e.message}")
            }
            result
        }
        XposedCompat.log(
            "[MemberCardCustomizeHook] card render entry INSTALLED: " +
                "${method.declaringClass.name}.${method.name}",
        )
    }

    private fun applyMemberCardCustomization(root: View) {
        if (ModuleLifetime.isRetiring) return
        val snapshot = HookSettings.memberCardSnapshot()
        val resources = root.resources ?: return
        val packageName = root.context?.packageName ?: return
        val hostRoot = root.rootView ?: root
        val cardRoot = findViewByEntryName(root, resources, packageName, MEMBER_CARD_ROOT_ID) ?: root
        val activityCardRoot = findViewByEntryName(
            hostRoot,
            resources,
            packageName,
            MEMBER_CARD_ACTIVITY_CONTAINER_ID,
        )?.takeIf { isAncestorOf(it, cardRoot) }
        applyCardClickBehavior(cardRoot, snapshot)

        val background = findViewByEntryName(root, resources, packageName, MEMBER_CARD_BACKGROUND_ID)
        if (!hasEnabledOption(snapshot)) {
            activityCardRoot?.let { applyCardSizeIfTracked(it, snapshot) }
            applyCardSizeIfTracked(cardRoot, snapshot)
            background?.let { bg ->
                applyCardSizeIfTracked(bg, snapshot)
                if (bg is ImageView) MemberCardBackgroundLayout.applyDimmingIfBound(bg, snapshot)
            }
            return
        }

        activityCardRoot?.let {
            applyCardSize(it, snapshot, recordDefault = true)
        }
        applyCardSize(cardRoot, snapshot, recordDefault = activityCardRoot == null)

        if (background != null) {
            applyCardSize(background, snapshot)
            if (background is ImageView) {
                if (hasBackgroundOption(snapshot)) {
                    MemberCardBackgroundLayout.apply(background, "background-domestic", backgroundRenderer::render)
                } else {
                    MemberCardBackgroundLayout.applyDimmingIfBound(background, snapshot)
                }
            }
        }

        if (snapshot.isMemberCardBenefitHidden) {
            val benefit = findViewByEntryName(root, resources, packageName, MEMBER_CARD_BENEFIT_ID)
            if (benefit != null && benefit.visibility != View.GONE) {
                benefit.visibility = View.GONE
                XposedCompat.logD("[MemberCardCustomizeHook] member card benefit hidden")
            }
            val divider = findViewByEntryName(root, resources, packageName, MEMBER_CARD_BENEFIT_DIVIDER_ID)
            if (divider != null && divider.visibility != View.GONE) {
                divider.visibility = View.GONE
            }
        }

        if (snapshot.isMemberCardFirstBenefitHidden) {
            hideByEntryName(root, resources, packageName, MEMBER_CARD_FIRST_BENEFIT_ID) {
                XposedCompat.logD("[MemberCardCustomizeHook] member card first benefit hidden")
            }
        }

        if (snapshot.isMemberCardSecondBenefitHidden) {
            hideByEntryName(root, resources, packageName, MEMBER_CARD_SECOND_BENEFIT_ID) {
                XposedCompat.logD("[MemberCardCustomizeHook] member card second benefit hidden")
            }
        }

        if (snapshot.isMemberCardThirdBenefitHidden) {
            hideByEntryName(root, resources, packageName, MEMBER_CARD_THIRD_BENEFIT_ID) {
                XposedCompat.logD("[MemberCardCustomizeHook] member card third benefit hidden")
            }
        }

        if (
            snapshot.isMemberCardSecondBenefitHidden &&
            snapshot.isMemberCardThirdBenefitHidden
        ) {
            hideByEntryName(root, resources, packageName, MEMBER_CARD_BENEFIT_DIVIDER_ID) {
                XposedCompat.logD("[MemberCardCustomizeHook] member card benefit divider hidden")
            }
        }

        if (snapshot.isMemberCardBenefitBarHidden) {
            hideByEntryName(root, resources, packageName, MEMBER_CARD_BENEFIT_BAR_ID) {
                XposedCompat.logD("[MemberCardCustomizeHook] member card benefit bar hidden")
            }
        }

        if (snapshot.isMemberCardSvipLevelHidden) {
            hideByEntryName(root, resources, packageName, MEMBER_CARD_SVIP_LEVEL_ROOT_ID) {
                XposedCompat.logD("[MemberCardCustomizeHook] member card svip title root hidden")
            }
        }

        if (snapshot.isMemberCardSvipStatusHidden) {
            hideByEntryName(root, resources, packageName, MEMBER_CARD_SVIP_STATUS_ID) {
                XposedCompat.logD("[MemberCardCustomizeHook] member card svip status hidden")
            }
        }

        if (snapshot.isMemberCardRenewButtonHidden) {
            val renewButton = findViewByEntryName(root, resources, packageName, MEMBER_CARD_RENEW_BUTTON_ID)
            if (renewButton != null && renewButton.visibility != View.GONE) {
                renewButton.visibility = View.GONE
                XposedCompat.logD("[MemberCardCustomizeHook] member card renew button hidden")
            }
            val divider = findViewByEntryName(root, resources, packageName, MEMBER_CARD_RENEW_DIVIDER_ID)
            if (divider != null && divider.visibility != View.GONE) {
                divider.visibility = View.GONE
            }
        }
    }

    private fun applyInitialMemberCardPlaceholders(root: View?) {
        if (root == null) return
        val snapshot = HookSettings.memberCardSnapshot()
        if (!hasInitialRenderOption(snapshot)) return

        val resources = root.resources ?: return
        val packageName = root.context?.packageName ?: return
        hideByEntryName(root, resources, packageName, MEMBER_CARD_SVIP_LEVEL_ROOT_ID) {
            XposedCompat.logD("[MemberCardCustomizeHook] initial svip title root hidden")
        }
    }

    private fun hasEnabledOption(snapshot: SettingsSnapshot): Boolean {
        return snapshot.isMemberCardCustomizeEnabled &&
            (
                snapshot.isMemberCardBackgroundReplaced ||
                    snapshot.memberCardBackgroundDimLightPercent > 0 ||
                    snapshot.memberCardBackgroundDimDarkPercent > 0 ||
                    snapshot.isMemberCardSizeAdjusted ||
                    snapshot.isMemberCardOperationHidden ||
                    snapshot.isMemberCardBenefitHidden ||
                    snapshot.isMemberCardFirstBenefitHidden ||
                    snapshot.isMemberCardSecondBenefitHidden ||
                    snapshot.isMemberCardThirdBenefitHidden ||
                    snapshot.isMemberCardBenefitBarHidden ||
                    snapshot.isMemberCardSvipLevelHidden ||
                    snapshot.isMemberCardSvipStatusHidden ||
                    snapshot.isMemberCardRenewButtonHidden ||
                    snapshot.isMemberCardClickRemoved ||
                    snapshot.isMemberCardBackgroundViewedOnClick
            )
    }

    /** 判断是否需要隐藏首帧占位内容。 */
    private fun hasInitialRenderOption(snapshot: SettingsSnapshot): Boolean {
        return snapshot.isMemberCardCustomizeEnabled &&
            snapshot.isMemberCardSvipLevelHidden
    }

    /** 判断是否需要调整会员卡视图；运营位由数据层开关处理。 */
    private fun hasViewRenderOption(snapshot: SettingsSnapshot): Boolean {
        return snapshot.isMemberCardCustomizeEnabled &&
            (
                snapshot.isMemberCardBackgroundReplaced ||
                    snapshot.memberCardBackgroundDimLightPercent > 0 ||
                    snapshot.memberCardBackgroundDimDarkPercent > 0 ||
                    snapshot.isMemberCardSizeAdjusted ||
                    snapshot.isMemberCardBenefitHidden ||
                    snapshot.isMemberCardFirstBenefitHidden ||
                    snapshot.isMemberCardSecondBenefitHidden ||
                    snapshot.isMemberCardThirdBenefitHidden ||
                    snapshot.isMemberCardBenefitBarHidden ||
                    snapshot.isMemberCardSvipLevelHidden ||
                    snapshot.isMemberCardSvipStatusHidden ||
                    snapshot.isMemberCardRenewButtonHidden ||
                    snapshot.isMemberCardClickRemoved ||
                    snapshot.isMemberCardBackgroundViewedOnClick
            )
    }

    private fun applyCardClickBehavior(cardRoot: View, snapshot: SettingsSnapshot) {
        MemberCardGestureBinding.apply(cardRoot, snapshot, "member-domestic", ::openCustomBackgroundImage)
    }

    internal fun detachSizes(): ArrayList<Array<Any?>> = synchronized(originalSizes) {
        val targets = ArrayList<Array<Any?>>()
        originalSizes.forEach { (view, size) ->
            targets.add(arrayOf("member-size-domestic", java.lang.ref.WeakReference(view), size.width, size.height))
        }
        originalSizes.clear()
        targets
    }

    internal fun restoreOriginalSize(view: View, width: Int, height: Int) {
        if (ModuleLifetime.isRetiring) return
        originalSizes[view] = OriginalSize(width, height)
    }

    internal fun rebindSize(view: View) {
        if (ModuleLifetime.isRetiring) return
        applyCardSize(view, HookSettings.memberCardSnapshot(), recordDefault = false)
    }

    internal fun rebindGesture(view: View) {
        MemberCardGestureBinding.apply(view, HookSettings.memberCardSnapshot(), "member-domestic", ::openCustomBackgroundImage)
    }

    internal fun rebindBackground(view: ImageView) {
        if (ModuleLifetime.isRetiring) return
        val snapshot = HookSettings.memberCardSnapshot()
        if (hasBackgroundOption(snapshot)) {
            MemberCardBackgroundLayout.apply(view, "background-domestic", backgroundRenderer::render)
        }
    }

    private fun hasBackgroundOption(snapshot: SettingsSnapshot): Boolean {
        return snapshot.isMemberCardCustomizeEnabled && (
            snapshot.isMemberCardBackgroundReplaced ||
                snapshot.memberCardBackgroundDimLightPercent > 0 ||
                snapshot.memberCardBackgroundDimDarkPercent > 0
            )
    }

    private fun invokeGetView(fragment: Any): View? {
        val method = synchronized(getViewMethods) {
            if (getViewMethods.containsKey(fragment.javaClass)) {
                getViewMethods[fragment.javaClass]
            } else {
                runCatching { fragment.javaClass.getMethod("getView") }.getOrNull()
                    .also { getViewMethods[fragment.javaClass] = it }
            }
        } ?: return null
        return runCatching { method.invoke(fragment) as? View }.getOrNull()
    }

    private fun applyCardSizeIfTracked(view: View, snapshot: SettingsSnapshot) {
        if (originalSizes.containsKey(view)) {
            applyCardSize(view, snapshot, recordDefault = false)
        }
    }

    private fun openCustomBackgroundImage(view: View) {
        MemberCardBackgroundViewer.open(view, TAG)
    }

    private fun hideByEntryName(
        root: View,
        resources: android.content.res.Resources,
        packageName: String,
        idName: String,
        onHidden: (() -> Unit)? = null,
    ) {
        val view = findViewByEntryName(root, resources, packageName, idName) ?: return
        if (view.visibility == View.GONE && view.alpha == 0f && !view.isEnabled && !view.isClickable) return
        view.visibility = View.GONE
        view.alpha = 0f
        view.isEnabled = false
        view.isClickable = false
        onHidden?.invoke()
    }

    private fun applyCardSize(
        background: View,
        snapshot: SettingsSnapshot,
        recordDefault: Boolean = false,
    ) {
        val params = background.layoutParams ?: return
        val original = originalSizes.getOrPut(background) {
            OriginalSize(params.width, params.height)
        }
        if (recordDefault) {
            recordDefaultMemberCardBackgroundSize(background, original)
        }

        val density = background.resources?.displayMetrics?.density ?: return
        val sizeEnabled = snapshot.isMemberCardCustomizeEnabled && snapshot.isMemberCardSizeAdjusted
        val targetWidth = if (sizeEnabled && snapshot.memberCardWidthDp > 0) {
            dpToPx(snapshot.memberCardWidthDp, density)
        } else {
            original.width
        }
        val targetHeight = if (sizeEnabled && snapshot.memberCardHeightDp > 0) {
            dpToPx(snapshot.memberCardHeightDp, density)
        } else {
            original.height
        }

        if (params.width == targetWidth && params.height == targetHeight) return
        params.width = targetWidth
        params.height = targetHeight
        background.layoutParams = params
        background.requestLayout()
        XposedCompat.logD(
            "[MemberCardCustomizeHook] member card size applied: width=${targetWidth}, height=${targetHeight}"
        )
    }

    private fun recordDefaultMemberCardBackgroundSize(
        background: View,
        original: OriginalSize,
    ) {
        val context = background.context ?: return
        if (HookSettings.hasRecordedMemberCardDefaultSize(context)) return
        val width = original.width
            .takeIf { it > 0 }
            ?: background.width.takeIf { it > 0 }
            ?: return
        val height = original.height
            .takeIf { it > 0 }
            ?: background.height.takeIf { it > 0 }
            ?: return
        HookSettings.recordMemberCardDefaultSize(context, width, height)
        XposedCompat.logD(
            "[MemberCardCustomizeHook] default member card background size recorded: ${width}x${height}"
        )
    }

    private fun dpToPx(dp: Int, density: Float): Int {
        return (dp.coerceAtLeast(0) * density + 0.5f).toInt().coerceAtLeast(1)
    }

    private fun findViewByEntryName(
        root: View,
        resources: android.content.res.Resources,
        packageName: String,
        idName: String,
    ): View? {
        val id = resources.getIdentifier(idName, "id", packageName)
        if (id == 0) return null
        return root.findViewById(id)
    }

    private fun isAncestorOf(ancestor: View, child: View): Boolean {
        var current: View? = child
        while (current != null) {
            if (current === ancestor) return true
            current = current.parent as? View
        }
        return false
    }

}
