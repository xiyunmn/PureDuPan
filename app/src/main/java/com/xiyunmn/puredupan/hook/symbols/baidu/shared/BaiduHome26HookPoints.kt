package com.xiyunmn.puredupan.hook.symbols.baidu.shared

/** 百度网盘 Home26（home26ai）独立首页符号表。 */
internal object BaiduHome26HookPoints {
    const val HOME_ACTIVITY = "com.baidu.netdisk.homepage.HomeActivity"
    const val HOME26_FRAGMENT = "com.baidu.netdisk.home26ai.Home26Fragment"
    const val HOME26_SEARCHBOX_FRAGMENT = "com.baidu.netdisk.home26ai.fragment.HomeSearchboxFragment"
    const val HOME26_KINGKONG_FRAGMENT = "com.baidu.netdisk.home26ai.fragment.Home26KingKongFragment"
    const val HOME26_KINGKONG_CONTENT_LAYOUT_ID = "home26ai_kingkong_content_layout"
    const val HOME26_TOP_BANNER_HELPER = "com.baidu.netdisk.home26ai.helper.OpHomeTopBannerHelper"
    const val HOME26_TOP_IMG_VIEW = "com.baidu.netdisk.home26ai.view.HomeTopImgView"
    const val HOME26_COLLAPSE_SEARCHBOX_LAYOUT = "com.baidu.netdisk.home26ai.view.CollapseSearchboxLayout"
    const val HOME26_COMBO_SCROLL_LAYOUT = "com.baidu.netdisk.home26ai.view.ComboScrollLayout"
    const val HOME26AI_CONTEXT_COMPANION =
        "rubik.generate.context.bd_netdisk_com_baidu_netdisk_home26ai.Home26aiContext\$Companion"
    const val HOME26AI_LOAD_HOME_BANNER_METHOD = "loadHomeBanner"

    const val HOME26_FEED_FRAGMENT =
        "com.baidu.netdisk.home26ai.feedhome.ui.view.fragment.FHFeedFragment"
    const val HOME26_FEED_VIEW_MODEL =
        "com.baidu.netdisk.home26ai.feedhome.ui.viewmodels.FHFeedViewModel"
    const val HOME26_TITLE_VIEW_MODEL =
        "com.baidu.netdisk.home26ai.feedhome.ui.viewmodels.FHHomeTitleViewModel"
    const val HOME26_SEARCH_CONTENT_HELPER =
        "com.baidu.netdisk.home26ai.feedhome.logic.util.SearchDefaultContentHelper"

    const val HOME26_RECENT_CARD_VIEW_MODEL =
        "com.baidu.netdisk.home26ai.feedhome.ui.viewmodels.NewHomeRecentCardViewModel"
    const val HOME26_SAVE_CARD_VIEW_MODEL =
        "com.baidu.netdisk.home26ai.feedhome.ui.viewmodels.NewHomeSaveCardViewModel"
    const val HOME26_SAVE_CARD_VIEW =
        "com.baidu.netdisk.home26ai.feedhome.ui.view.fragment.NewHomeSaveCardView"
    const val HOME26_SAVE_CARD_UI_STATE =
        "com.baidu.netdisk.home26ai.feedhome.ui.viewmodels.SaveCardUiState"
    const val HOME26_SAVED_DATA_INFO =
        "com.baidu.netdisk.home26ai.feedhome.logic.model.SavedDataInfo"
    const val HOME26_UPDATED_DATA_INFO =
        "com.baidu.netdisk.home26ai.feedhome.logic.model.UpdatedDataInfo"
    const val HOME26_HEIGHT_PAGER_VIEW =
        "com.baidu.netdisk.home26ai.feedhome.ui.view.view.HeightPagerView"
    const val HOME26_HINT_SWIPE_VIEW =
        "com.baidu.netdisk.home26ai.feedhome.ui.view.view.HintSwipeView"

    const val HOME26_INSPIRATION_CARD_VIEW =
        "com.baidu.netdisk.home26ai.feedhome.ui.view.fragment.NewHomeInspirationCardView"
    const val HOME26_INSPIRATION_VIEW_MODEL =
        "com.baidu.netdisk.home26ai.feedhome.ui.viewmodels.FHInspirationViewModel"
    const val HOME26_PULL_UP_CONTROLLER =
        "com.baidu.netdisk.home26ai.feedhome.ui.view.view.PullUpFollowController"
    const val HOME26_REFRESH_LAYOUT =
        "com.baidu.netdisk.home26ai.feedhome.ui.view.view.HomeRefreshLayout"
    const val NESTED_REFRESH_LOAD_MORE_LAYOUT =
        "com.baidu.netdisk.ui.widget.nestedrefresh.NestedRefreshLoadMoreLayout"
}
