package com.xiyunmn.puredupan.hook.feature.baidu.intl.ui.membercard

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import com.xiyunmn.puredupan.hook.config.SettingsSnapshot
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.HookState
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.MemberCardBackgroundLayout
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.MemberCardGestureBinding
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.membercard.MemberCardBackgroundRenderer
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.membercard.MemberCardBackgroundViewer
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.intl.BaiduIntlMemberCardHookPoints
import java.util.Collections
import java.util.WeakHashMap

/** 在国际版会员卡渲染后按资源名应用隐藏、尺寸和点击设置，背景在布局完成后更新。 */
internal object IntlMemberCardCustomizeHook {
    private const val TAG = "IntlMemberCardCustomizeHook"
    private const val MEMBER_CARD_ACTIVITY_CONTAINER_ID = "about_me_top"
    private const val MEMBER_CARD_ROOT_ID = "cl_aboutme_top"
    private const val MEMBER_CARD_USER_CENTER_ROOT_ID = "cl_aboutme_user_center"
    private const val MEMBER_CARD_BACKGROUND_ID = "iv_bg"
    private const val MEMBER_CARD_USER_CENTER_BACKGROUND_ID = "iv_user_center_bg"
    private const val MEMBER_CARD_OPERATION_ID = "operation_layout"
    private const val MEMBER_CARD_OPERATION_BACKGROUND_ID = "iv_bg_operation"
    private val MEMBER_CARD_OPERATION_CHILD_IDS = listOf(
        "card_operation_cover",
        "card_operation_cover_arrow",
        "card_operation_title",
        "card_operation_subtitle",
        "tv_tip",
    )
    private const val MEMBER_CARD_BENEFIT_ID = "cl_fifth_card"
    private const val MEMBER_CARD_FIRST_BENEFIT_ID = "cl_first_card"
    private const val MEMBER_CARD_SECOND_BENEFIT_ID = "cl_second_card"
    private const val MEMBER_CARD_THIRD_BENEFIT_ID = "cl_third_card"
    private const val MEMBER_CARD_BENEFIT_DIVIDER_ID = "view_line"
    private const val MEMBER_CARD_BENEFIT_BAR_ID = "ll_root"
    private const val MEMBER_CARD_USER_CENTER_BENEFIT_BAR_ID = "ll_card_root"
    private const val MEMBER_CARD_SVIP_LEVEL_ID = "iv_vip_image"
    private const val MEMBER_CARD_SVIP_NUMBER_ID = "tv_vip_number"
    private const val MEMBER_CARD_SVIP_TITLE_ID = "tv_title"
    private const val MEMBER_CARD_UNLOCK_SVIP_ROOT_ID = "rl_root"
    private const val MEMBER_CARD_SVIP_STATUS_ID = "tv_duration_content"
    private const val MEMBER_CARD_RENEW_BUTTON_ID = "tv_enter"
    private const val MEMBER_CARD_USER_CENTER_RENEW_BUTTON_ID = "tv_enter_user_center"
    private const val MEMBER_CARD_RENEW_TIP_ID = "tv_tip"
    private const val MEMBER_CARD_RENEW_DIVIDER_ID = "enter_line"
    private val MEMBER_CARD_ROOT_IDS = listOf(
        MEMBER_CARD_ROOT_ID,
        MEMBER_CARD_USER_CENTER_ROOT_ID,
    )
    private val MEMBER_CARD_BACKGROUND_IDS = listOf(
        MEMBER_CARD_BACKGROUND_ID,
        MEMBER_CARD_USER_CENTER_BACKGROUND_ID,
    )
    private val MEMBER_CARD_BENEFIT_BAR_IDS = listOf(
        MEMBER_CARD_BENEFIT_BAR_ID,
        MEMBER_CARD_USER_CENTER_BENEFIT_BAR_ID,
    )
    private val MEMBER_CARD_RENEW_BUTTON_IDS = listOf(
        MEMBER_CARD_RENEW_BUTTON_ID,
        MEMBER_CARD_USER_CENTER_RENEW_BUTTON_ID,
    )
    private val MEMBER_CARD_CLICK_TARGET_IDS = listOf(
        MEMBER_CARD_ACTIVITY_CONTAINER_ID,
        MEMBER_CARD_ROOT_ID,
        MEMBER_CARD_USER_CENTER_ROOT_ID,
        MEMBER_CARD_FIRST_BENEFIT_ID,
        MEMBER_CARD_SECOND_BENEFIT_ID,
        MEMBER_CARD_THIRD_BENEFIT_ID,
        MEMBER_CARD_USER_CENTER_BENEFIT_BAR_ID,
        MEMBER_CARD_UNLOCK_SVIP_ROOT_ID,
        MEMBER_CARD_RENEW_BUTTON_ID,
        MEMBER_CARD_USER_CENTER_RENEW_BUTTON_ID,
    )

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

    private val hookState = HookState()

    internal fun hook(cl: ClassLoader) {
        val snapshot = HookSettings.memberCardSnapshot()
        if (!hasEnabledOption(snapshot)) {
            XposedCompat.log("[IntlMemberCardCustomizeHook] skipped: config disabled")
            return
        }
        if (XposedCompat.module == null) return
        hookUserCenterUpgrade(cl)
        if (!hookState.markInstalled()) return

        try {
            val method = IntlAboutMeTopFragmentDexKitResolver.resolve(cl) ?: run {
                XposedCompat.log("[IntlMemberCardCustomizeHook] AboutMeTopFragment.setCardUi NOT RESOLVED")
                hookState.reset()
                return
            }
            hookCardRenderEntry(method)
            hookTopCreateView(method.declaringClass)
            XposedCompat.log("[IntlMemberCardCustomizeHook] hook INSTALLED")
        } catch (e: Exception) {
            hookState.reset()
            XposedCompat.log("[IntlMemberCardCustomizeHook] FAILED: ${e.message}")
            XposedCompat.log(e)
        }
    }

    private val userCenterHookState = HookState()

    private fun hookUserCenterUpgrade(cl: ClassLoader) {
        if (!HookSettings.memberCardSnapshot().isIntlMemberCardUpgradeButtonHidden ||
            userCenterHookState.isInstalled()) return
        val mod = XposedCompat.module ?: return
        val owner = XposedCompat.findClassOrNull(BaiduIntlMemberCardHookPoints.USER_CENTER_FRAGMENT, cl)
            ?: return
        val response = XposedCompat.findClassOrNull(BaiduIntlMemberCardHookPoints.VIP_CENTER_CONFIG_RESPONSE, cl)
            ?: return
        val method = XposedCompat.findMethodOrNull(owner, BaiduIntlMemberCardHookPoints.SET_USER_CENTER_INFO, response)
            ?.takeIf { it.returnType == Void.TYPE } ?: return
        if (!userCenterHookState.markInstalled()) return
        try {
            mod.hook(method).setId("member-intl:upgrade").intercept { chain ->
                val result = chain.proceed()
                if (ModuleLifetime.isRetiring) return@intercept result
                try {
                    val options = HookSettings.memberCardSnapshot()
                    if (options.isMemberCardCustomizeEnabled && options.isIntlMemberCardUpgradeButtonHidden) {
                        val root = chain.thisObject?.let(::invokeGetView)
                        val resources = root?.resources
                        val packageName = root?.context?.packageName
                        if (root != null && resources != null && packageName != null) {
                            hideByEntryName(root, resources, packageName, MEMBER_CARD_USER_CENTER_RENEW_BUTTON_ID)
                        }
                    }
                } catch (e: Exception) {
                    XposedCompat.logD("[IntlMemberCardCustomizeHook] user center upgrade apply failed: ${e.message}")
                }
                result
            }
        } catch (e: Exception) {
            userCenterHookState.reset()
            XposedCompat.logW("[IntlMemberCardCustomizeHook] user center upgrade hook failed: ${e.message}")
        }
    }

    /** 宿主渲染完成后修改卡片控件，背景等待实际尺寸就绪再裁剪。 */
    private fun hookCardRenderEntry(method: java.lang.reflect.Method) {
        val mod = XposedCompat.module ?: return
        mod.hook(method).setId("member-intl:card-render").intercept { chain ->
            val result = chain.proceed()
            try {
                val fragment = chain.thisObject
                val root = fragment?.let(::invokeGetView)
                if (root != null) {
                    applyMemberCardCustomization(root)
                }
            } catch (e: Exception) {
                XposedCompat.logD("[IntlMemberCardCustomizeHook] render entry apply failed: ${e.message}")
            }
            result
        }
        XposedCompat.log(
            "[IntlMemberCardCustomizeHook] card render entry INSTALLED: " +
                "${method.declaringClass.name}.${method.name}",
        )
    }

    private fun hookTopCreateView(fragmentClass: Class<*>) {
        val mod = XposedCompat.module ?: return
        val method = XposedCompat.findMethodOrNull(
            fragmentClass,
            "onCreateView",
            LayoutInflater::class.java,
            ViewGroup::class.java,
            Bundle::class.java,
        ) ?: run {
            XposedCompat.logD("[IntlMemberCardCustomizeHook] top onCreateView not found")
            return
        }

        mod.hook(method).setId("member-intl:top-create").intercept { chain ->
            val result = chain.proceed()
            try {
                (result as? View)?.let(::hideTopSvipLevelBadge)
            } catch (e: Exception) {
                XposedCompat.logD("[IntlMemberCardCustomizeHook] top svip badge apply failed: ${e.message}")
            }
            result
        }
        XposedCompat.logD(
            "[IntlMemberCardCustomizeHook] top onCreateView hook installed: " +
                "${method.declaringClass.name}.${method.name}",
        )
    }

    private fun applyMemberCardCustomization(root: View) {
        if (ModuleLifetime.isRetiring) return
        val snapshot = HookSettings.memberCardSnapshot()
        val resources = root.resources ?: return
        val packageName = root.context?.packageName ?: return
        val hostRoot = root.rootView ?: root
        val cardRoot = findFirstViewByEntryNames(root, resources, packageName, MEMBER_CARD_ROOT_IDS) ?: root
        val activityCardRoot = findViewByEntryName(
            hostRoot,
            resources,
            packageName,
            MEMBER_CARD_ACTIVITY_CONTAINER_ID,
        )?.takeIf { isAncestorOf(it, cardRoot) }
        applyCardClickBehavior(
            searchRoot = cardRoot,
            resources = resources,
            packageName = packageName,
            snapshot = snapshot,
            primaryTargets = listOf(activityCardRoot, cardRoot),
        )
        val background = findFirstViewByEntryNames(root, resources, packageName, MEMBER_CARD_BACKGROUND_IDS)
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
                    MemberCardBackgroundLayout.apply(background, "background-intl", backgroundRenderer::render)
                } else {
                    MemberCardBackgroundLayout.applyDimmingIfBound(background, snapshot)
                }
            }
        }

        if (snapshot.isMemberCardOperationHidden) {
            val operation = findViewByEntryName(root, resources, packageName, MEMBER_CARD_OPERATION_ID)
            if (operation != null && operation.visibility != View.GONE) {
                operation.visibility = View.GONE
                XposedCompat.logD("[IntlMemberCardCustomizeHook] member card operation hidden")
            }
            val operationBackground = findViewByEntryName(
                root,
                resources,
                packageName,
                MEMBER_CARD_OPERATION_BACKGROUND_ID,
            )
            if (operationBackground != null && operationBackground.visibility != View.GONE) {
                operationBackground.visibility = View.GONE
            }
            for (idName in MEMBER_CARD_OPERATION_CHILD_IDS) {
                val child = findViewByEntryName(root, resources, packageName, idName)
                if (child != null && child.visibility != View.GONE) {
                    child.visibility = View.GONE
                }
            }
        }

        if (snapshot.isMemberCardBenefitHidden) {
            val benefit = findViewByEntryName(root, resources, packageName, MEMBER_CARD_BENEFIT_ID)
            if (benefit != null && benefit.visibility != View.GONE) {
                benefit.visibility = View.GONE
                XposedCompat.logD("[IntlMemberCardCustomizeHook] member card benefit hidden")
            }
            val divider = findViewByEntryName(root, resources, packageName, MEMBER_CARD_BENEFIT_DIVIDER_ID)
            if (divider != null && divider.visibility != View.GONE) {
                divider.visibility = View.GONE
            }
        }

        if (snapshot.isMemberCardFirstBenefitHidden) {
            hideByEntryName(root, resources, packageName, MEMBER_CARD_FIRST_BENEFIT_ID) {
                XposedCompat.logD("[IntlMemberCardCustomizeHook] member card first benefit hidden")
            }
        }

        if (snapshot.isMemberCardSecondBenefitHidden) {
            hideByEntryName(root, resources, packageName, MEMBER_CARD_SECOND_BENEFIT_ID) {
                XposedCompat.logD("[IntlMemberCardCustomizeHook] member card second benefit hidden")
            }
        }

        if (snapshot.isMemberCardThirdBenefitHidden) {
            hideByEntryName(root, resources, packageName, MEMBER_CARD_THIRD_BENEFIT_ID) {
                XposedCompat.logD("[IntlMemberCardCustomizeHook] member card third benefit hidden")
            }
        }

        if (
            snapshot.isMemberCardFirstBenefitHidden &&
            snapshot.isMemberCardSecondBenefitHidden &&
            snapshot.isMemberCardThirdBenefitHidden
        ) {
            hideByEntryName(root, resources, packageName, MEMBER_CARD_BENEFIT_DIVIDER_ID) {
                XposedCompat.logD("[IntlMemberCardCustomizeHook] member card benefit divider hidden")
            }
            hideByEntryNames(root, resources, packageName, MEMBER_CARD_BENEFIT_BAR_IDS) {
                XposedCompat.logD("[IntlMemberCardCustomizeHook] member card benefit container hidden")
            }
        }

        if (snapshot.isMemberCardBenefitBarHidden) {
            hideByEntryNames(root, resources, packageName, MEMBER_CARD_BENEFIT_BAR_IDS) {
                XposedCompat.logD("[IntlMemberCardCustomizeHook] member card benefit bar hidden")
            }
        }

        if (snapshot.isIntlMemberCardSvipLevelHidden) {
            hideTopSvipLevelBadge(root)
        }

        if (snapshot.isMemberCardSvipStatusHidden) {
            hideByEntryName(root, resources, packageName, MEMBER_CARD_SVIP_STATUS_ID) {
                XposedCompat.logD("[IntlMemberCardCustomizeHook] member card svip status hidden")
            }
        }

        if (snapshot.isIntlMemberCardUpgradeButtonHidden) {
            val renewButton = findFirstViewByEntryNames(root, resources, packageName, MEMBER_CARD_RENEW_BUTTON_IDS)
            if (renewButton != null && renewButton.visibility != View.GONE) {
                renewButton.visibility = View.GONE
                XposedCompat.logD("[IntlMemberCardCustomizeHook] intl upgrade button hidden")
            }
            hideByEntryName(root, resources, packageName, MEMBER_CARD_RENEW_TIP_ID) {
                XposedCompat.logD("[IntlMemberCardCustomizeHook] upgrade price tip hidden")
            }
            val divider = findViewByEntryName(root, resources, packageName, MEMBER_CARD_RENEW_DIVIDER_ID)
            if (divider != null && divider.visibility != View.GONE) {
                divider.visibility = View.GONE
            }
        }
    }

    private fun hideTopSvipLevelBadge(root: View) {
        val snapshot = HookSettings.memberCardSnapshot()
        if (!snapshot.isMemberCardCustomizeEnabled || !snapshot.isIntlMemberCardSvipLevelHidden) return
        val resources = root.resources ?: return
        val packageName = root.context?.packageName ?: return
        // rl_root 同时容纳升级按钮，分别隐藏等级及联网前的解锁标题。
        hideByEntryName(root, resources, packageName, MEMBER_CARD_SVIP_LEVEL_ID) {
            XposedCompat.logD("[IntlMemberCardCustomizeHook] intl top svip level badge hidden")
        }
        hideByEntryName(root, resources, packageName, MEMBER_CARD_SVIP_NUMBER_ID)
        hideByEntryName(root, resources, packageName, MEMBER_CARD_SVIP_TITLE_ID)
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
                    snapshot.isIntlMemberCardSvipLevelHidden ||
                    snapshot.isMemberCardSvipStatusHidden ||
                    snapshot.isIntlMemberCardUpgradeButtonHidden ||
                    snapshot.isMemberCardClickRemoved ||
                    snapshot.isMemberCardBackgroundViewedOnClick
            )
    }

    private fun applyCardClickBehavior(
        searchRoot: View,
        resources: android.content.res.Resources,
        packageName: String,
        snapshot: SettingsSnapshot,
        primaryTargets: List<View?>,
    ) {
        val clickTargets = linkedSetOf<View>()
        primaryTargets.filterNotNullTo(clickTargets)
        for (idName in MEMBER_CARD_CLICK_TARGET_IDS) {
            findViewByEntryName(searchRoot, resources, packageName, idName)?.let(clickTargets::add)
        }
        if (clickTargets.isEmpty()) return

        clickTargets.forEach { target ->
            MemberCardGestureBinding.apply(target, snapshot, "member-intl", ::openCustomBackgroundImage)
        }
    }

    internal fun detachSizes(): ArrayList<Array<Any?>> = synchronized(originalSizes) {
        val targets = ArrayList<Array<Any?>>()
        originalSizes.forEach { (view, size) ->
            targets.add(arrayOf("member-size-intl", java.lang.ref.WeakReference(view), size.width, size.height))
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
        MemberCardGestureBinding.apply(view, HookSettings.memberCardSnapshot(), "member-intl", ::openCustomBackgroundImage)
    }

    internal fun rebindBackground(view: ImageView) {
        if (ModuleLifetime.isRetiring) return
        val snapshot = HookSettings.memberCardSnapshot()
        if (hasBackgroundOption(snapshot)) {
            MemberCardBackgroundLayout.apply(view, "background-intl", backgroundRenderer::render)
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

    private fun hideByEntryNames(
        root: View,
        resources: android.content.res.Resources,
        packageName: String,
        idNames: List<String>,
        onHidden: (() -> Unit)? = null,
    ) {
        var hidden = false
        for (idName in idNames) {
            val view = findViewByEntryName(root, resources, packageName, idName) ?: continue
            if (view.visibility == View.GONE && view.alpha == 0f && !view.isEnabled && !view.isClickable) {
                continue
            }
            view.visibility = View.GONE
            view.alpha = 0f
            view.isEnabled = false
            view.isClickable = false
            hidden = true
        }
        if (hidden) onHidden?.invoke()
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
            "[IntlMemberCardCustomizeHook] member card size applied: width=${targetWidth}, height=${targetHeight}"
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
            "[IntlMemberCardCustomizeHook] default member card background size recorded: ${width}x${height}"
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

    private fun findFirstViewByEntryNames(
        root: View,
        resources: android.content.res.Resources,
        packageName: String,
        idNames: List<String>,
    ): View? {
        for (idName in idNames) {
            val view = findViewByEntryName(root, resources, packageName, idName)
            if (view != null) return view
        }
        return null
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
