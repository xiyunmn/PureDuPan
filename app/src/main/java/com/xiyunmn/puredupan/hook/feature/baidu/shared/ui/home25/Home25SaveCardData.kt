package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home25

import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.runtime.BaiduFeatureRuntime
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.errorSummary
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.invokeNoArg
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeSaveCardBindingResolver
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeSavedHistoryCache
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeSavedHistoryClient
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.SavedHistoryRetryState
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.SavedHistorySnapshotRules
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.Collections
import java.util.WeakHashMap

/** 管理转存与订阅的数据请求、快照、扩展及宿主状态写回。 */
internal object Home25SaveCardData {
    private const val TAG = "HomeCustomizeHook"
    private val subscriptionItemsForCall = ThreadLocal<Pair<Class<*>, List<*>>?>()
    private val publishingSavedHistory = ThreadLocal<Any?>()
    private val saveHistorySessions =
        Collections.synchronizedMap(WeakHashMap<Any, SavedHistorySession>())
    private val subscriptionObserverUids =
        Collections.synchronizedMap(WeakHashMap<Any, String>())

    private class SavedHistorySession(val uid: String, val itemClass: Class<*>) {
        var request = SavedHistoryRetryState()
        var items: List<Any>? = HomeSavedHistoryCache.readMemory(uid, itemClass)
        var diskLoadStarted = items != null
        var linkDiskLoadStarted = false
        var nativeItems: List<Any> = emptyList()
        var nativeRevision = 0
        var lastRefreshAtMs = 0L
    }

    fun hookExpansion(mod: XposedModule, cl: ClassLoader, viewModelClassNames: List<String>): Int {
        return hookSaveCardUpdateObservers(mod, cl, viewModelClassNames) +
            hookSavedHistoryLoading(mod, cl, viewModelClassNames)
    }

    fun disposeForReload() {
        saveHistorySessions.clear()
        subscriptionObserverUids.clear()
        subscriptionItemsForCall.remove()
        publishingSavedHistory.remove()
    }

    fun hookSaveCardViewModel(cl: ClassLoader): Int {
        if (!HookSettings.isHomeSaveSectionHidden) return 0
        val mod = XposedCompat.module ?: return 0
        val points = BaiduFeatureRuntime.currentHomeCustomizeHookPoints()
        val classNames = points.saveCardViewModelClassNames.distinct()
        if (classNames.isEmpty()) {
            XposedCompat.log("[$TAG] save card view model host capability missing")
            return 0
        }

        var count = 0
        classNames.forEach { className ->
            val clazz = XposedCompat.findClassOrNull(className, cl) ?: run {
                XposedCompat.logD("[$TAG] $className not found for save card hook")
                return@forEach
            }
            val hookedMethods = mutableSetOf<Method>()
            count += hookSaveCardViewModelMethods(
                mod = mod,
                clazz = clazz,
                methodNames = points.saveCardNoArgBlockedMethodNames,
                label = "save card no-arg data method",
                hookedMethods = hookedMethods,
                matcher = ::isSaveCardNoArgVoidMethod,
            )
            count += hookSaveCardViewModelMethods(
                mod = mod,
                clazz = clazz,
                methodNames = listOfNotNull(HomeSaveCardBindingResolver.listWriter(clazz)?.name),
                label = "save card set list method",
                hookedMethods = hookedMethods,
                matcher = ::isSaveCardSetListMethod,
            )
            count += hookSaveCardViewModelMethods(
                mod = mod,
                clazz = clazz,
                methodNames = listOfNotNull(
                    clazz.declaredMethods.singleOrNull(::isSaveCardSetRecommendMethod)?.name,
                ),
                label = "save card recommend method",
                hookedMethods = hookedMethods,
                matcher = ::isSaveCardSetRecommendMethod,
            )
            count += hookSaveCardViewModelMethods(
                mod = mod,
                clazz = clazz,
                methodNames = points.saveCardRedPotMethodNames,
                label = "save card red pot method",
                hookedMethods = hookedMethods,
                matcher = ::isSaveCardRedPotMethod,
            )
        }
        if (count == 0) {
            XposedCompat.log("[$TAG] save card view model methods NOT FOUND")
        }
        return count
    }

    private fun hookSaveCardViewModelMethods(
        mod: XposedModule,
        clazz: Class<*>,
        methodNames: List<String>,
        label: String,
        hookedMethods: MutableSet<Method>,
        matcher: (Method) -> Boolean,
    ): Int {
        var count = 0
        methodNames.forEach { methodName ->
            val methods = clazz.declaredMethods.filter { method ->
                method.name == methodName && matcher(method)
            }
            if (methods.isEmpty()) {
                XposedCompat.logD("[$TAG] $label not found: ${clazz.name}.$methodName")
                return@forEach
            }
            methods.forEach { method ->
                if (!hookedMethods.add(method)) return@forEach
                method.isAccessible = true
                mod.hook(method).setId("HomeCustomizeHook:hookSaveCardViewModelMethods:method").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeSaveSectionHidden) {
                        XposedCompat.logD("[$TAG] $label blocked: ${clazz.name}.${method.name}")
                        null
                    } else {
                        chain.proceed()
                    }
                }
                count += 1
            }
        }
        return count
    }

    private fun isSaveCardNoArgVoidMethod(method: Method): Boolean =
        method.returnType == Void.TYPE && method.parameterTypes.isEmpty()

    private fun isSaveCardSetListMethod(method: Method): Boolean =
        method.returnType == Void.TYPE &&
            method.parameterTypes.size == 2 &&
            method.parameterTypes[0] == Boolean::class.javaPrimitiveType &&
            java.util.List::class.java.isAssignableFrom(method.parameterTypes[1])

    private fun isSaveCardSetRecommendMethod(method: Method): Boolean =
        method.returnType == Void.TYPE &&
            method.parameterTypes.size == 2 &&
            method.parameterTypes[0] == Boolean::class.javaPrimitiveType &&
            method.parameterTypes[1].name.endsWith(".SaveCardState")

    private fun isSaveCardRedPotMethod(method: Method): Boolean =
        method.returnType == Void.TYPE &&
            method.parameterTypes.size == 1 &&
            method.parameterTypes[0] == Boolean::class.javaPrimitiveType

    private fun hookSaveCardUpdateObservers(
        mod: XposedModule,
        cl: ClassLoader,
        viewModelClassNames: List<String>,
    ): Int {
        var count = 0
        viewModelClassNames.distinct().forEach { viewModelClassName ->
            val cardName = deriveSiblingClassName(
                viewModelClassName,
                ".viewmodels.NewHomeSaveCardViewModel",
                ".view.fragment.NewHomeSaveCardView",
            ) ?: return@forEach
            val cardClass = XposedCompat.findClassOrNull(cardName, cl) ?: return@forEach
            val stateClass = cardClass.declaredMethods.filter(::isSaveCardStateRenderMethod)
                .map { it.parameterTypes[0] }.distinct().singleOrNull() ?: return@forEach
            val copy = stateClass.declaredMethods.singleOrNull { method ->
                !Modifier.isStatic(method.modifiers) && method.returnType == stateClass &&
                    method.parameterTypes.size == 5 && method.parameterTypes[0].isEnum &&
                    List::class.java.isAssignableFrom(method.parameterTypes[1]) &&
                    List::class.java.isAssignableFrom(method.parameterTypes[2]) &&
                    method.parameterTypes[3] == Boolean::class.javaPrimitiveType
            }?.apply { isAccessible = true } ?: return@forEach
            mod.hook(copy).setId("HomeCustomizeHook:hookSaveCardUpdateObservers:copy").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val batch = subscriptionItemsForCall.get()
                val state = chain.args[0] as? Enum<*>
                if (batch?.first == stateClass && state?.name == "LINK_UPDATE_DATA") {
                    val args = chain.args.toTypedArray()
                    args[2] = batch.second
                    chain.proceed(args)
                } else {
                    chain.proceed()
                }
            }
            count++
            val observerClassName =
                "$viewModelClassName\$updateCardInfo\$\$inlined\$observerOnlyOnce\$1"
            val observerClass = XposedCompat.findClassOrNull(observerClassName, cl) ?: run {
                XposedCompat.logD("[$TAG] save update observer not found: $observerClassName")
                return@forEach
            }
            val linkItemClass = deriveSiblingClassName(
                viewModelClassName,
                ".ui.viewmodels.NewHomeSaveCardViewModel",
                ".logic.model.UpdatedDataInfo",
            )?.let { XposedCompat.findClassOrNull(it, cl) }
            observerClass.declaredConstructors.forEach { ctor ->
                ctor.isAccessible = true
                mod.hook(ctor).setId("HomeCustomizeHook:hookSaveCardUpdateObservers:ctor:${observerClass.name}")
                    .intercept { chain ->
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
                mod.hook(method).setId("HomeCustomizeHook:hookSaveCardUpdateObservers:method").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val previous = subscriptionItemsForCall.get()
                    val requestUid = chain.thisObject?.let { subscriptionObserverUids.remove(it) }
                    val items = if (isSavedHistoryExpansionEnabled()) {
                        readSubscriptionResponse(chain.args.firstOrNull(), cl, linkItemClass, requestUid)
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
        }
        return count
    }

    private fun readSubscriptionResponse(
        result: Any?,
        cl: ClassLoader,
        linkItemClass: Class<*>?,
        requestUid: String?,
    ): List<*>? {
        if (result == null) return null
        return runCatching {
            val currentUid = runCatching { HomeSavedHistoryClient.resolveUid(cl) }.getOrNull()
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
                    } else if (linkItemClass != null) {
                        HomeSavedHistoryCache.clearSubscriptions(requestUid, linkItemClass)
                    }
                }
            }
            valid.takeIf { it.isNotEmpty() }?.take(effectiveLinkLimit())
        }.getOrNull()
    }

    private fun hookSavedHistoryLoading(
        mod: XposedModule,
        cl: ClassLoader,
        viewModelClassNames: List<String>,
    ): Int {
        var count = 0
        viewModelClassNames.distinct().forEach { name ->
            val clazz = XposedCompat.findClassOrNull(name, cl) ?: return@forEach
            val setList = HomeSaveCardBindingResolver.listWriter(clazz) ?: return@forEach
            mod.hook(setList).setId("HomeCustomizeHook:hookSavedHistoryLoading:setList").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val viewModel = chain.thisObject ?: return@intercept chain.proceed()
                if (publishingSavedHistory.get() === viewModel) return@intercept chain.proceed()
                val nativeItems = chain.args[1] as? List<*> ?: return@intercept chain.proceed()
                val expanded = if (isSavedHistoryExpansionEnabled()) {
                    runCatching { prepareSavedList(viewModel, cl, nativeItems) }.getOrNull()
                } else null
                val result = if (expanded != null) {
                    chain.proceed(chain.args.toTypedArray().apply { this[1] = expanded })
                } else chain.proceed()
                startSavedHistory(viewModel, cl)
                result
            }
            count++
            listOf("cacheHomeSaveCard", "homeSaveCardInfo", "updateCardInfo").forEach { methodName ->
                val method = XposedCompat.findMethodOrNull(clazz, methodName) ?: return@forEach
                mod.hook(method).setId("HomeCustomizeHook:hookSavedHistoryLoading:$methodName").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    chain.thisObject?.let { vm ->
                        if (methodName == "updateCardInfo" || methodName == "cacheHomeSaveCard") {
                            preloadSubscriptionCache(vm, cl)
                        }
                        if (methodName != "updateCardInfo") {
                            startSavedHistory(vm, cl, methodName == "homeSaveCardInfo")
                        }
                    }
                    result
                }
                count++
            }
        }
        return count
    }

    private fun preloadSubscriptionCache(viewModel: Any, cl: ClassLoader) {
        if (!isSavedHistoryExpansionEnabled()) return
        runCatching {
            val session = savedHistorySession(viewModel, cl)
            val linkClassName = deriveSiblingClassName(
                viewModel.javaClass.name,
                ".ui.viewmodels.NewHomeSaveCardViewModel",
                ".logic.model.UpdatedDataInfo",
            ) ?: return
            val itemClass = XposedCompat.findClassOrNull(linkClassName, cl) ?: return
            val mem = HomeSavedHistoryCache.readSubscriptionsMemory(session.uid, itemClass)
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
            HomeSavedHistoryCache.readSubscriptionsAsync(session.uid, itemClass) { cached ->
                val vm = vmRef.get() ?: return@readSubscriptionsAsync
                val currentUid = runCatching { HomeSavedHistoryClient.resolveUid(cl) }.getOrNull()
                if (cached.isNullOrEmpty() || !isSavedHistoryExpansionEnabled() ||
                    saveHistorySessions[vm] !== session || currentUid != session.uid
                ) {
                    return@readSubscriptionsAsync
                }
                publishCachedSubscriptions(vm, cached.take(effectiveLinkLimit()))
            }
        }.onFailure {
            XposedCompat.logD("[$TAG] early subscription cache unavailable: ${it.javaClass.simpleName}")
        }
    }

    private fun publishCachedSubscriptions(viewModel: Any, items: List<Any>) {
        runCatching {
            val stateFlow = findSaveCardStateFlow(viewModel) ?: return
            val compareAndSet = stateFlow.javaClass.methods.firstOrNull {
                it.name == "compareAndSet" && it.parameterTypes.size == 2
            }
            val setValue = stateFlow.javaClass.methods.firstOrNull {
                it.name == "setValue" && it.parameterTypes.size == 1
            }
            if (compareAndSet == null && setValue == null) return

            repeat(3) {
                val current = invokeNoArg(stateFlow, "getValue") ?: return
                if (!HomeSaveCardBindingResolver.isUiState(current.javaClass)) return
                val existing = readSaveCardStateListOrNull(current, ".UpdatedDataInfo") ?: return
                if (existing.isNotEmpty()) return
                val saveList = readSaveCardStateListOrNull(current, ".SavedDataInfo") ?: return
                val copy = current.javaClass.declaredMethods.singleOrNull { method ->
                    !Modifier.isStatic(method.modifiers) && method.returnType == current.javaClass &&
                        method.parameterTypes.size == 5 && method.parameterTypes[0].isEnum &&
                        List::class.java.isAssignableFrom(method.parameterTypes[1]) &&
                        List::class.java.isAssignableFrom(method.parameterTypes[2]) &&
                        method.parameterTypes[3] == Boolean::class.javaPrimitiveType
                }?.apply { isAccessible = true } ?: return
                val linkState = copy.parameterTypes[0].enumConstants
                    ?.firstOrNull { (it as? Enum<*>)?.name == "LINK_UPDATE_DATA" } ?: return
                val hasMore = readSaveCardHasMore(current) ?: return
                val extraType = copy.parameterTypes[4]
                val fields = current.javaClass.declaredFields.filter { !Modifier.isStatic(it.modifiers) }
                val extra = fields.firstOrNull { field ->
                    field.type == extraType &&
                        !field.type.isEnum &&
                        !List::class.java.isAssignableFrom(field.type) &&
                        field.type != Boolean::class.javaPrimitiveType
                }?.apply { isAccessible = true }?.get(current)
                val nextState = copy.invoke(current, linkState, saveList, items, hasMore, extra) ?: return
                if (compareAndSet != null) {
                    if (compareAndSet.invoke(stateFlow, current, nextState) == true) return
                } else {
                    setValue?.invoke(stateFlow, nextState)
                    return
                }
            }
        }.onFailure { error ->
            XposedCompat.logD("[$TAG] publish cached subscriptions failed: ${errorSummary(error)}")
        }
    }

    private fun savedHistorySession(viewModel: Any, cl: ClassLoader): SavedHistorySession {
        val uid = HomeSavedHistoryClient.resolveUid(cl)
        return synchronized(saveHistorySessions) {
            saveHistorySessions[viewModel]?.takeIf { it.uid == uid } ?: run {
                val itemClassName = deriveSiblingClassName(
                    viewModel.javaClass.name,
                    ".ui.viewmodels.NewHomeSaveCardViewModel",
                    ".logic.model.SavedDataInfo",
                ) ?: throw HomeSavedHistoryClient.SavedHistoryNotReadyException("saved item class path mismatch")
                val itemClass = XposedCompat.findClassOrNull(itemClassName, cl)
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
        if (ModuleLifetime.isRetiring || !isSavedHistoryExpansionEnabled()) return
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
            XposedCompat.logD("[$TAG] early saved history unavailable: ${it.javaClass.simpleName}")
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
            if (loaded.isNullOrEmpty() || !isSavedHistoryExpansionEnabled() ||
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
            val canProceed = isSavedHistoryExpansionEnabled() &&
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
                logTag = TAG,
                toStringTag = "PureDuPanSavedHistoryObserver",
                onTimeout = { synchronized(requestState) { requestState.markTerminal() } },
            ) { result, detach ->
                val model = reference.get()
                val currentAccount = runCatching { HomeSavedHistoryClient.resolveUid(cl) }.getOrNull()
                val sessionActive = model != null &&
                    saveHistorySessions[model] === session &&
                    synchronized(session) { session.request === requestState }
                if (ModuleLifetime.isRetiring || !isSavedHistoryExpansionEnabled() || !sessionActive ||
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
                        XposedCompat.logW("[$TAG] full saved history failed: state=$resultName")
                    }
                    return@observeLiveData
                }
                detach()
                runCatching {
                    val source = history.take(SavedHistorySnapshotRules.MAX_ITEMS)
                    val mapped = source.mapNotNull { item ->
                        item?.let { mapSavedHistoryItem(it, session.itemClass) }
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
                        publishSavedHistory(model, expanded)
                    }
                }.onFailure {
                    XposedCompat.logW("[$TAG] saved history apply failed: ${errorSummary(it)}")
                }
                synchronized(requestState) { requestState.markComplete() }
            }
            if (!attached) error("saved history observer unavailable")
            XposedCompat.logD("[$TAG] full saved history requested: attempt=${requestState.attemptCount}")
        }.onFailure { error ->
            if (error is HomeSavedHistoryClient.SavedHistoryNotReadyException) {
                val retryDelay = synchronized(requestState) { requestState.markRetryableFailure() }
                if (retryDelay != null) {
                    XposedCompat.logD(
                        "[$TAG] saved history not ready: ${error.message}; retry=${requestState.attemptCount + 1}",
                    )
                    postSavedHistoryAttempt(viewModel, cl, session, requestState, retryDelay)
                } else {
                    synchronized(requestState) { requestState.markTerminal() }
                    XposedCompat.logW("[$TAG] saved history readiness retries exhausted: ${error.message}")
                }
            } else {
                synchronized(requestState) { requestState.markTerminal() }
                XposedCompat.logW("[$TAG] full saved history request failed: ${errorSummary(error)}")
            }
        }
    }

    private fun mapSavedHistoryItem(source: Any, targetClass: Class<*>): Any? {
        HomeSavedHistoryCache.convert(source, targetClass)?.let { return it }
        return mapSavedHistoryBySerializedFields(source, targetClass)
    }

    private fun mapSavedHistoryBySerializedFields(source: Any, targetClass: Class<*>): Any? {
        val names = listOf(
            "category", "dlink", "fs_id", "isdir", "local_ctime", "local_mtime",
            "md5", "parent_path", "path", "server_ctime", "server_filename", "server_mtime",
            "size", "transfer_time", "isdelete", "thumbs", "extent_int8",
        )
        val constructor = targetClass.declaredConstructors.firstOrNull { constructor ->
            constructor.parameterTypes.size == names.size ||
                constructor.parameterTypes.size == names.size - 1
        }?.apply { isAccessible = true } ?: return null
        val argumentNames = if (constructor.parameterTypes.size == names.size) names else names.dropLast(1)
        val sourceFields = generateSequence(source.javaClass) { it.superclass }
            .flatMap { it.declaredFields.asSequence() }
            .filter { !Modifier.isStatic(it.modifiers) }
            .mapNotNull { field -> serializedFieldName(field)?.let { name -> name to field } }
            .toMap()
        val arguments = argumentNames.mapIndexed { index, name ->
            val value = sourceFields[name]?.let { field ->
                field.isAccessible = true
                runCatching { field.get(source) }.getOrNull()
            }
            coerceSavedHistoryValue(value, constructor.parameterTypes[index])
        }.toTypedArray()
        return runCatching { constructor.newInstance(*arguments) }.getOrNull()
    }

    private fun serializedFieldName(field: Field): String? {
        return field.declaredAnnotations.firstNotNullOfOrNull { annotation ->
            if (!annotation.annotationClass.java.name.endsWith(".SerializedName")) {
                return@firstNotNullOfOrNull null
            }
            runCatching {
                annotation.annotationClass.java.getMethod("value").invoke(annotation) as? String
            }.getOrNull()
        }
    }

    private fun coerceSavedHistoryValue(value: Any?, targetType: Class<*>): Any? {
        if (value != null && targetType.isInstance(value)) return value
        if (targetType == String::class.java) return value?.toString() ?: ""
        if (targetType == Int::class.javaPrimitiveType || targetType == Int::class.javaObjectType) {
            return when (value) {
                is Number -> value.toInt()
                is String -> value.toIntOrNull()
                else -> null
            } ?: 0
        }
        if (targetType == Long::class.javaPrimitiveType || targetType == Long::class.javaObjectType) {
            return when (value) {
                is Number -> value.toLong()
                is String -> value.toLongOrNull()
                else -> null
            } ?: 0L
        }
        if (targetType == Boolean::class.javaPrimitiveType || targetType == Boolean::class.javaObjectType) {
            return value as? Boolean ?: false
        }
        return null
    }

    private fun publishSavedHistory(viewModel: Any, saveList: List<Any>) {
        runCatching {
            val stateFlow = findSaveCardStateFlow(viewModel) ?: return
            val current = invokeNoArg(stateFlow, "getValue") ?: return
            if (!HomeSaveCardBindingResolver.isUiState(current.javaClass)) return
            val currentSaveList = readSaveCardStateListOrNull(current, ".SavedDataInfo")
            if (currentSaveList == saveList) return
            val hasMore = if (saveList.isEmpty()) false else (readSaveCardHasMore(current) ?: return)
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
            XposedCompat.logW("[$TAG] update full saved history state failed: ${errorSummary(error)}")
        }
    }

    private fun findSaveCardStateFlow(viewModel: Any): Any? {
        return viewModel.javaClass.declaredFields.firstNotNullOfOrNull { field ->
            field.isAccessible = true
            val value = field.get(viewModel) ?: return@firstNotNullOfOrNull null
            val current = runCatching { invokeNoArg(value, "getValue") }.getOrNull() ?: return@firstNotNullOfOrNull null
            value.takeIf { HomeSaveCardBindingResolver.isUiState(current.javaClass) }
        }
    }

    private fun deriveSiblingClassName(source: String, token: String, replacement: String): String? {
        if (!source.contains(token)) return null
        val derived = source.replace(token, replacement)
        return derived.takeIf { it != source }
    }
}
