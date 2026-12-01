package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home26

import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.errorSummary
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.findFieldInHierarchy
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.invokeNoArg
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeSaveCardBindingResolver
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeSavedHistoryCache
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeSavedHistoryClient
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.SavedHistoryRetryState
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.SavedHistorySnapshotRules
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHome26HookPoints
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.Collections
import java.util.WeakHashMap

internal object Home26SaveCardData {
    private val subscriptionItemsForCall = ThreadLocal<Pair<Class<*>, List<*>>?>()
    private val publishingSavedHistory = ThreadLocal<Any?>()
    private val saveHistorySessions = Collections.synchronizedMap(WeakHashMap<Any, SavedHistorySession>())
    private val subscriptionObserverUids = Collections.synchronizedMap(WeakHashMap<Any, String>())

    private class SavedHistorySession(val uid: String, val itemClass: Class<*>) {
        var request = SavedHistoryRetryState()
        var items: List<Any>? = HomeSavedHistoryCache.readMemory(uid, itemClass)
        var diskLoadStarted = items != null
        var linkDiskLoadStarted = false
        var nativeItems: List<Any> = emptyList()
        var nativeRevision = 0
        var lastRefreshAtMs = 0L
    }

    fun disposeForReload() {
        saveHistorySessions.clear()
        subscriptionObserverUids.clear()
        subscriptionItemsForCall.remove()
        publishingSavedHistory.remove()
    }

    fun hook(mod: XposedModule, cl: ClassLoader): Int {
        // 未隐藏卡片时，始终启用转存与订阅的永久缓存秒开 + 空闲刷新；未开启条数自定义时严守宿主原生行数。
        var count = hookSubscriptionCacheAndLimit(mod, cl)
        count += hookSavedHistoryCacheAndIdleRefresh(mod, cl)
        return count
    }

    private fun hookSubscriptionCacheAndLimit(
        mod: XposedModule,
        cl: ClassLoader,
    ): Int {
        var count = 0
        val stateClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_SAVE_CARD_UI_STATE, cl)
            ?: return 0
        val copyMethod = findHome26UiStateCopyMethod(stateClass) ?: return 0

        mod.hook(copyMethod).setId("$HOME26_TAG:saveUiState:copy").intercept { chain ->
            if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
            val rewritten = runCatching {
                val args = chain.args.toTypedArray()
                var modified = false
                val batch = subscriptionItemsForCall.get()
                val state = args.firstOrNull() as? Enum<*>
                if (batch?.first == stateClass && state?.name == "LINK_UPDATE_DATA") {
                    args[2] = batch.second
                    modified = true
                }
                // 只要已有转存或订阅缓存数据，立即标记对应 Finished=true，避免宿主 showPagePending 白等网络返回。
                if (!isRecentSaveCardHidden()) {
                    val saveList = args.getOrNull(1) as? List<*>
                    if (!saveList.isNullOrEmpty()) {
                        if (args[5] != true) {
                            args[5] = true
                            modified = true
                        }
                        if (args[7] != false) {
                            args[7] = false
                            modified = true
                        }
                    }
                    val updateList = args.getOrNull(2) as? List<*>
                    if (!updateList.isNullOrEmpty()) {
                        if (args[6] != true) {
                            args[6] = true
                            modified = true
                        }
                        if (args[8] != false) {
                            args[8] = false
                            modified = true
                        }
                    }
                }
                if (modified) args else null
            }.getOrNull()
            if (rewritten != null) chain.proceed(rewritten) else chain.proceed()
        }
        count++

        val observerClassName =
            "${BaiduHome26HookPoints.HOME26_SAVE_CARD_VIEW_MODEL}\$updateCardInfo\$\$inlined\$observerOnlyOnce\$1"
        val observerClass = XposedCompat.findClassOrNull(observerClassName, cl) ?: return count
        observerClass.declaredConstructors.forEach { ctor ->
            ctor.isAccessible = true
            mod.hook(ctor).setId("$HOME26_TAG:saveVm:updateCardInfoObserverCtor").intercept { chain ->
                val result = chain.proceed()
                if (!ModuleLifetime.isRetiring) {
                    chain.thisObject?.let { observer ->
                        runCatching { HomeSavedHistoryClient.resolveUid(cl) }.getOrNull()?.let { uid ->
                            subscriptionObserverUids[observer] = uid
                        }
                    }
                }
                result
            }
            count++
        }
        observerClass.declaredMethods.filter { method ->
            method.name == "onChanged" &&
                !method.isBridge &&
                method.returnType == Void.TYPE &&
                method.parameterTypes.size == 1
        }.forEach { method ->
            method.isAccessible = true
            mod.hook(method).setId("$HOME26_TAG:saveVm:updateCardInfoObserver").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val previous = subscriptionItemsForCall.get()
                val requestUid = chain.thisObject?.let { subscriptionObserverUids.remove(it) }
                val items = if (!isRecentSaveCardHidden()) {
                    readAndPersistSubscriptionResponse(chain.args.firstOrNull(), cl, requestUid)
                } else null
                subscriptionItemsForCall.set(items?.let { stateClass to it })
                try {
                    chain.proceed()
                } finally {
                    if (previous == null) subscriptionItemsForCall.remove()
                    else subscriptionItemsForCall.set(previous)
                }
            }
            count++
        }
        return count
    }

    private fun readAndPersistSubscriptionResponse(
        result: Any?,
        cl: ClassLoader,
        requestUid: String?,
    ): List<*>? {
        if (result == null) return null
        return runCatching {
            val currentUid = runCatching { HomeSavedHistoryClient.resolveUid(cl) }.getOrNull()
            // 请求发起账号与回调时当前账号不一致时，丢弃旧账号响应以免污染新账号缓存与界面。
            if (requestUid != null && currentUid != requestUid) return null
            val response = invokeNoArg(result, "getData") ?: return null
            val info = invokeNoArg(response, "getData") ?: return null
            val source = invokeNoArg(info, "getData") as? List<*> ?: return null
            val valid = source.filterNotNull().filter { item ->
                val status = invokeNoArg(item, "getStatus") as? Number
                status?.toInt() == 0
            }.take(SavedHistorySnapshotRules.MAX_ITEMS)
            if (requestUid != null && requestUid == currentUid) {
                runCatching {
                    if (valid.isNotEmpty()) {
                        HomeSavedHistoryCache.writeSubscriptions(requestUid, valid.first().javaClass, valid)
                    } else {
                        XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_UPDATED_DATA_INFO, cl)?.let {
                            HomeSavedHistoryCache.clearSubscriptions(requestUid, it)
                        }
                    }
                }
            }
            valid.take(effectiveLinkLimit())
        }.getOrNull()
    }

    private fun hookSavedHistoryCacheAndIdleRefresh(
        mod: XposedModule,
        cl: ClassLoader,
    ): Int {
        var count = 0
        val vmClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_SAVE_CARD_VIEW_MODEL, cl)
            ?: return 0
        runCatching { vmClass.getDeclaredConstructor().apply { isAccessible = true } }.getOrNull()?.let { ctor ->
            mod.hook(ctor).setId("$HOME26_TAG:saveVm:ctorPreload").intercept { chain ->
                val result = chain.proceed()
                val vm = chain.thisObject
                if (!ModuleLifetime.isRetiring && vm != null && !isRecentSaveCardHidden()) {
                    runCatching {
                        val session = savedHistorySession(vm, cl)
                        ensureSavedCachePreloaded(vm, cl, session)
                        preloadSubscriptionCache(vm, cl)
                    }
                }
                result
            }
            count++
        }
        val setList = HomeSaveCardBindingResolver.listWriter(vmClass) ?: return count
        mod.hook(setList).setId("$HOME26_TAG:saveVm:setListData").intercept { chain ->
            if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
            val viewModel = chain.thisObject ?: return@intercept chain.proceed()
            if (publishingSavedHistory.get() === viewModel) return@intercept chain.proceed()
            val nativeItems = chain.args.getOrNull(1) as? List<*> ?: return@intercept chain.proceed()
            val expanded = if (!isRecentSaveCardHidden()) {
                runCatching { prepareSavedList(viewModel, cl, nativeItems) }.getOrNull()
            } else null
            val result = if (expanded != null) {
                chain.proceed(chain.args.toTypedArray().apply { this[1] = expanded })
            } else {
                chain.proceed()
            }
            startSavedHistory(viewModel, cl)
            result
        }
        count++

        listOf("cacheHomeSaveCard", "homeSaveCardInfo", "updateCardInfo").forEach { methodName ->
            val method = XposedCompat.findMethodOrNull(vmClass, methodName) ?: return@forEach
            mod.hook(method).setId("$HOME26_TAG:saveVm:$methodName").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                val vm = chain.thisObject
                if (vm != null && !isRecentSaveCardHidden()) {
                    if (methodName == "cacheHomeSaveCard" || methodName == "updateCardInfo") {
                        preloadSubscriptionCache(vm, cl)
                    }
                    if (methodName != "updateCardInfo") {
                        startSavedHistory(vm, cl, refresh = methodName == "homeSaveCardInfo")
                    }
                }
                result
            }
            count++
        }
        return count
    }

    private fun preloadSubscriptionCache(viewModel: Any, cl: ClassLoader) {
        runCatching {
            val session = savedHistorySession(viewModel, cl)
            val linkItemClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_UPDATED_DATA_INFO, cl)
                ?: return
            val mem = HomeSavedHistoryCache.readSubscriptionsMemory(session.uid, linkItemClass)
            if (!mem.isNullOrEmpty()) {
                publishCachedSubscriptions(viewModel, mem.take(effectiveLinkLimit()))
                return
            }
            val shouldLoad = synchronized(session) {
                if (session.linkDiskLoadStarted) {
                    false
                } else {
                    session.linkDiskLoadStarted = true
                    true
                }
            }
            if (!shouldLoad) return
            val vmRef = WeakReference(viewModel)
            HomeSavedHistoryCache.readSubscriptionsAsync(session.uid, linkItemClass) { loaded ->
                val vm = vmRef.get() ?: return@readSubscriptionsAsync
                val currentUid = runCatching { HomeSavedHistoryClient.resolveUid(cl) }.getOrNull()
                if (loaded.isNullOrEmpty() || isRecentSaveCardHidden() ||
                    saveHistorySessions[vm] !== session || currentUid != session.uid
                ) {
                    return@readSubscriptionsAsync
                }
                publishCachedSubscriptions(vm, loaded.take(effectiveLinkLimit()))
            }
        }.onFailure {
            XposedCompat.logD("[$HOME26_TAG] early subscription cache unavailable: ${it.javaClass.simpleName}")
        }
    }

    private fun publishCachedSubscriptions(viewModel: Any, items: List<Any>) {
        if (items.isEmpty()) return
        runCatching {
            val stateFlow = findFieldInHierarchy(viewModel.javaClass) { it.name == "_uiState" }?.get(viewModel)
                ?: return
            val current = invokeNoArg(stateFlow, "getValue") ?: return
            val existing = invokeNoArg(current, "getUpdateList") as? List<*>
            if (!existing.isNullOrEmpty()) return
            val copy = findHome26UiStateCopyMethod(current.javaClass) ?: return
            val linkState = copy.parameterTypes[0].enumConstants
                ?.firstOrNull { (it as? Enum<*>)?.name == "LINK_UPDATE_DATA" } ?: return
            val saveList = invokeNoArg(current, "getSaveList") as? List<*> ?: emptyList<Any>()
            val hasMore = invokeNoArg(current, "getHasMore") as? Boolean ?: false
            val extra = invokeNoArg(current, "getExtraInfoOfShareLink")
            val saveFinished = saveList.isNotEmpty() || (invokeNoArg(current, "getSaveListFinished") as? Boolean ?: false)
            val saveNoNet = if (saveList.isNotEmpty()) false else (invokeNoArg(current, "getSaveListNoNet") as? Boolean ?: false)
            val nextState = copy.invoke(
                current, linkState, saveList, items, hasMore, extra,
                saveFinished, true, saveNoNet, false,
            ) ?: return
            val setValue = stateFlow.javaClass.methods.firstOrNull {
                it.name == "setValue" && it.parameterTypes.size == 1
            } ?: return
            setValue.invoke(stateFlow, nextState)
        }.onFailure { error ->
            XposedCompat.logD("[$HOME26_TAG] publish cached subscriptions failed: ${errorSummary(error)}")
        }
    }

    private fun findHome26UiStateCopyMethod(stateClass: Class<*>): Method? {
        val boolType = Boolean::class.javaPrimitiveType
        return stateClass.declaredMethods.singleOrNull { method ->
            !Modifier.isStatic(method.modifiers) &&
                method.name == "copy" &&
                method.returnType == stateClass &&
                method.parameterTypes.size == 9 &&
                method.parameterTypes[0].isEnum &&
                List::class.java.isAssignableFrom(method.parameterTypes[1]) &&
                List::class.java.isAssignableFrom(method.parameterTypes[2]) &&
                method.parameterTypes[3] == boolType &&
                method.parameterTypes[5] == boolType &&
                method.parameterTypes[6] == boolType &&
                method.parameterTypes[7] == boolType &&
                method.parameterTypes[8] == boolType
        }?.apply { isAccessible = true }
    }

    private fun savedHistorySession(viewModel: Any, cl: ClassLoader): SavedHistorySession {
        val uid = HomeSavedHistoryClient.resolveUid(cl)
        return synchronized(saveHistorySessions) {
            saveHistorySessions[viewModel]?.takeIf { it.uid == uid } ?: run {
                val itemClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_SAVED_DATA_INFO, cl)
                    ?: throw HomeSavedHistoryClient.SavedHistoryNotReadyException("saved item class unavailable")
                SavedHistorySession(uid, itemClass).also { saveHistorySessions[viewModel] = it }
            }
        }
    }

    private fun prepareSavedList(viewModel: Any, cl: ClassLoader, source: List<*>): List<Any>? {
        val session = savedHistorySession(viewModel, cl)
        if (source.any { !session.itemClass.isInstance(it) }) return null
        val native = source.filterNotNull().take(SavedHistorySnapshotRules.MAX_ITEMS)
        val limit = effectiveSaveLimit()
        return synchronized(session) {
            if (session.nativeItems != native) session.nativeRevision++
            session.nativeItems = native
            val expanded = session.items?.let {
                HomeSavedHistoryCache.extend(session.nativeItems, it, limit)
            }
            if (expanded == null && session.request.phase == SavedHistoryRetryState.Phase.COMPLETE) {
                session.request = SavedHistoryRetryState()
            }
            expanded
        }
    }

    private fun startSavedHistory(viewModel: Any, cl: ClassLoader, refresh: Boolean = false) {
        if (ModuleLifetime.isRetiring || isRecentSaveCardHidden()) return
        runCatching {
            val session = savedHistorySession(viewModel, cl)
            ensureSavedCachePreloaded(viewModel, cl, session)
            val now = System.currentTimeMillis()
            val (requestState, delayMillis) = synchronized(session) {
                if (refresh && now - session.lastRefreshAtMs >= HomeSavedHistoryClient.IDLE_REFRESH_COOLDOWN_MS && (
                        session.request.phase == SavedHistoryRetryState.Phase.COMPLETE ||
                            session.request.phase == SavedHistoryRetryState.Phase.TERMINAL
                        )
                ) {
                    session.request = SavedHistoryRetryState()
                }
                val state = session.request
                val delay = synchronized(state) { state.scheduleNext() }
                state to delay
            }
            if (delayMillis != null) {
                postSavedHistoryAttempt(viewModel, cl, session, requestState, delayMillis)
            }
        }.onFailure {
            XposedCompat.logD("[$HOME26_TAG] early saved history unavailable: ${it.javaClass.simpleName}")
        }
    }

    private fun ensureSavedCachePreloaded(viewModel: Any, cl: ClassLoader, session: SavedHistorySession) {
        var shouldReadDisk = false
        val immediate = synchronized(session) {
            if (session.diskLoadStarted) {
                val cached = session.items
                if (!cached.isNullOrEmpty() && session.nativeItems.isEmpty()) cached else null
            } else {
                session.diskLoadStarted = true
                shouldReadDisk = session.items == null
                null
            }
        }
        if (immediate != null) {
            publishSavedHistory(viewModel, immediate.take(effectiveSaveLimit()))
            return
        }
        if (!shouldReadDisk) return
        val vmRef = WeakReference(viewModel)
        HomeSavedHistoryCache.readAsync(session.uid, session.itemClass) { loaded ->
            val vm = vmRef.get() ?: return@readAsync
            val currentUid = runCatching { HomeSavedHistoryClient.resolveUid(cl) }.getOrNull()
            if (loaded.isNullOrEmpty() || isRecentSaveCardHidden() ||
                saveHistorySessions[vm] !== session || currentUid != session.uid
            ) {
                return@readAsync
            }
            val expanded = synchronized(session) {
                if (session.items != null) return@synchronized null
                session.items = loaded
                HomeSavedHistoryCache.extend(session.nativeItems, loaded, effectiveSaveLimit())
            }
            if (expanded != null) publishSavedHistory(vm, expanded)
        }
    }

    private fun postSavedHistoryAttempt(
        viewModel: Any,
        cl: ClassLoader,
        session: SavedHistorySession,
        requestState: SavedHistoryRetryState,
        delayMillis: Long,
    ) {
        val reference = WeakReference(viewModel)
        HomeSavedHistoryClient.scheduleIdleAttempt(delayMillis) {
            val model = reference.get() ?: return@scheduleIdleAttempt
            val canProceed = !isRecentSaveCardHidden() &&
                saveHistorySessions[model] === session &&
                synchronized(session) {
                    if (session.request !== requestState) {
                        false
                    } else if (!synchronized(requestState) { requestState.beginScheduledAttempt() }) {
                        false
                    } else {
                        session.lastRefreshAtMs = System.currentTimeMillis()
                        true
                    }
                }
            if (canProceed) {
                requestSavedHistory(model, cl, session, requestState)
            }
        }
    }

    private fun requestSavedHistory(
        viewModel: Any,
        cl: ClassLoader,
        session: SavedHistorySession,
        requestState: SavedHistoryRetryState,
    ) {
        runCatching {
            val liveData = HomeSavedHistoryClient.requestSavedHistoryLiveData(cl, session.uid)
            if (liveData == null) {
                synchronized(requestState) { requestState.markTerminal() }
                return
            }
            val nativeRevision = synchronized(session) { session.nativeRevision }
            synchronized(requestState) { requestState.markObserving() }
            val reference = WeakReference(viewModel)
            val attached = HomeSavedHistoryClient.observeLiveData(
                liveData = liveData,
                cl = cl,
                logTag = HOME26_TAG,
                toStringTag = "PureDuPanHome26SavedHistoryObserver",
                onTimeout = { synchronized(requestState) { requestState.markTerminal() } },
            ) { result, detach ->
                val model = reference.get()
                val currentAccount = runCatching { HomeSavedHistoryClient.resolveUid(cl) }.getOrNull()
                val sessionActive = model != null &&
                    saveHistorySessions[model] === session &&
                    synchronized(session) { session.request === requestState }
                if (ModuleLifetime.isRetiring || isRecentSaveCardHidden() || !sessionActive ||
                    currentAccount != session.uid
                ) {
                    detach()
                    synchronized(requestState) { requestState.markTerminal() }
                    return@observeLiveData
                }
                val response = result?.let { invokeNoArg(it, "getData") }
                val info = response?.let { invokeNoArg(it, "getData") }
                val history = info?.let { invokeNoArg(it, "getTransferList") } as? List<*>
                if (history == null) {
                    val resultName = result?.javaClass?.simpleName.orEmpty()
                    if (resultName != "Operating" && resultName.isNotEmpty()) {
                        detach()
                        synchronized(requestState) { requestState.markTerminal() }
                    }
                    return@observeLiveData
                }
                detach()
                runCatching {
                    val source = history.take(SavedHistorySnapshotRules.MAX_ITEMS)
                    val mapped = source.mapNotNull { item ->
                        item?.let { HomeSavedHistoryCache.convert(it, session.itemClass) }
                    }
                    if (mapped.size != source.size) return@runCatching
                    val expanded = synchronized(session) {
                        session.items = mapped
                        if (mapped.isEmpty()) {
                            HomeSavedHistoryCache.clear(session.uid, session.itemClass)
                        } else {
                            HomeSavedHistoryCache.write(session.uid, session.itemClass, mapped)
                        }
                        HomeSavedHistoryCache.refreshed(
                            session.nativeItems,
                            mapped,
                            effectiveSaveLimit(),
                            session.nativeRevision == nativeRevision,
                        )
                    }
                    if (expanded != null) {
                        publishSavedHistory(model, expanded, allowEmpty = true)
                    }
                }.onFailure {
                    XposedCompat.logW("[$HOME26_TAG] saved history apply failed: ${errorSummary(it)}")
                }
                synchronized(requestState) { requestState.markComplete() }
            }
            if (!attached) error("saved history observer unavailable")
            XposedCompat.logD("[$HOME26_TAG] idle saved history requested: attempt=${requestState.attemptCount}")
        }.onFailure { error ->
            if (error is HomeSavedHistoryClient.SavedHistoryNotReadyException) {
                val retryDelay = synchronized(requestState) { requestState.markRetryableFailure() }
                if (retryDelay != null) {
                    postSavedHistoryAttempt(viewModel, cl, session, requestState, retryDelay)
                } else {
                    synchronized(requestState) { requestState.markTerminal() }
                }
            } else {
                synchronized(requestState) { requestState.markTerminal() }
                XposedCompat.logW("[$HOME26_TAG] idle saved history request failed: ${errorSummary(error)}")
            }
        }
    }

    private fun publishSavedHistory(
        viewModel: Any,
        saveList: List<Any>,
        allowEmpty: Boolean = false,
    ) {
        if (saveList.isEmpty() && !allowEmpty) return
        runCatching {
            val stateFlow = invokeNoArg(viewModel, "getUiState") ?: return
            val current = invokeNoArg(stateFlow, "getValue") ?: return
            val currentSaveList = invokeNoArg(current, "getSaveList") as? List<*>
            if (currentSaveList == saveList) return
            val hasMore = if (saveList.isEmpty()) false else (invokeNoArg(current, "getHasMore") as? Boolean ?: false)
            val setList = HomeSaveCardBindingResolver.listWriter(viewModel.javaClass) ?: return
            val previous = publishingSavedHistory.get()
            publishingSavedHistory.set(viewModel)
            try {
                setList.invoke(viewModel, hasMore, saveList)
            } finally {
                if (previous == null) publishingSavedHistory.remove()
                else publishingSavedHistory.set(previous)
            }
        }.onFailure { error ->
            XposedCompat.logW("[$HOME26_TAG] publish saved history failed: ${errorSummary(error)}")
        }
    }
}
