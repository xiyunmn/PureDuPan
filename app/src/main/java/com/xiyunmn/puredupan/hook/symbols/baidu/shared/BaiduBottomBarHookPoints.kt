package com.xiyunmn.puredupan.hook.symbols.baidu.shared

internal object BaiduBottomBarHookPoints {
    const val LOTTIE_RADIO_BUTTON = "com.baidu.netdisk.ui.lottie.LottieRadioButton"
    const val RECYCLER_VIEW = "androidx.recyclerview.widget.RecyclerView"
    const val NESTED_SCROLL_VIEW = "androidx.core.widget.NestedScrollView"

    const val THEME_UPDATE_METHOD = "onThemeUpdate"
    const val INIT_TABS_METHOD = "initTabs"
    const val INIT_TABS_SKIN_METHOD = "initTabsSkin"
    const val AI_AFX_ANIMATION = "doAiCloudAfxAnim"
    const val AI_GREET_ANIMATION = "doAiCloudGreetAnim"
    const val AI_WINK_ANIMATION = "doAiCloudWinkAnim"
    const val REFRESH_TAB_VIEW_TEXT_METHOD = "refreshTabViewText"
    const val SET_NORMAL_TAB_IMAGE = "setNormalTabImg"
    const val SHOW_LAST_FRAME = "showLastFrame"
    const val GET_IMAGE_VIEW = "getImageView"
    const val ANIMATION_NAME = "animationName"
    const val LOTTIE_DRAWABLE = "lottieDrawable"
    const val GET_COMPOSITION = "getComposition"
    const val GET_IMAGE_ASSETS_FOLDER = "getImageAssetsFolder"
    const val GET_PROGRESS = "getProgress"
    const val SET_PROGRESS = "setProgress"
    const val HOME_ANIMATION = "home.json"
    const val DARK_HOME_ANIMATION = "home_dark.json"
    const val REFRESH_TAB_FOLDER_METHOD = "refreshTabFolder"
    const val GET_LOTTIE_ROOT_FOLDER_METHOD = "getLottieRootFolder"
    const val SHOW_HOME_TAB_METHOD = "showHomeTabAnim"
    const val SHOW_HOME_TOP_TAB_METHOD = "showHomeTabTopAnim"
    const val SHOW_FILE_TAB_METHOD = "showFileTabAnim"
    const val SHOW_SHARE_TAB_METHOD = "showShareTabAnim"
    const val SHOW_FIND_TAB_METHOD = "showFindTabAnim"
    const val SHOW_ABOUT_ME_TAB_METHOD = "showAboutMeAnim"

    const val CHILD_INDEX_FIELD = "mChildId"
    const val TAB_CONTAINER_FIELD = "mTab"
    const val TAB_ROOT_FIELD = "mTabRoot"
    const val CONTENT_VIEW_FIELD = "mContentView"
    const val SKIN_DATA_FIELD = "skinData"

    const val HOME_TAB_ID_NAME = "rb_home"
    const val FILE_TAB_ID_NAME = "rb_filelist"
    const val SHARE_TAB_ID_NAME = "rb_share"
    const val FIND_TAB_ID_NAME = "rb_findresoure"
    const val ABOUT_ME_TAB_ID_NAME = "rb_about_me"

    val HOME25_FOLDED_FIELDS = listOf("lastNewFHomeTopFolded", "lastFHomeTopFolded")

}
