package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.MessageQueue
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.runtime.HotReloadFailures
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHomeCardHookPoints
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy
import java.util.LinkedHashMap

/** Home25 与 Home26 共享的转存历史账号解析、IdleHandler 调度与 LiveData 观察客户端。 */
internal object HomeSavedHistoryClient {
    const val IDLE_FALLBACK_DELAY_MS = 6_000L
    const val IDLE_REFRESH_COOLDOWN_MS = 30_000L
    private const val OBSERVER_TIMEOUT_MS = 15_000L

    data class AccountCredentials(val uid: String, val bduss: String)
    class SavedHistoryNotReadyException(message: String) : IllegalStateException(message)

    private val mainHandler = Handler(Looper.getMainLooper())
    private val idleHandlers = mutableSetOf<MessageQueue.IdleHandler>()
    private val observers = LinkedHashMap<Any, Pair<Any, Method>>()

    fun disposeForReload(failures: HotReloadFailures) {
        mainHandler.removeCallbacksAndMessages(null)
        synchronized(idleHandlers) {
            idleHandlers.toList().forEach { handler ->
                failures.run("home-cache: remove idle handler") {
                    Looper.getMainLooper().queue.removeIdleHandler(handler)
                }
            }
            idleHandlers.clear()
        }
        val activeObservers = synchronized(observers) {
            observers.toMap().also { observers.clear() }
        }
        activeObservers.forEach { (observer, owner) ->
            failures.run("home-cache: remove observer ${owner.second.declaringClass.name}") {
                owner.second.invoke(owner.first, observer)
            }
        }
    }

    fun resolveUid(cl: ClassLoader): String {
        val accountClass = XposedCompat.findClassOrNull(BaiduHomeCardHookPoints.EXTERNAL_ACCOUNT_UTILS, cl)
            ?: error("AccountUtils unavailable")
        val account = accountClass.getDeclaredConstructor().newInstance()
        return readAccountString(accountClass, account, "getUid") {
            it.isNotEmpty() && it.all(Char::isDigit)
        } ?: throw SavedHistoryNotReadyException("uid unavailable")
    }

    fun resolveAccountCredentials(cl: ClassLoader): AccountCredentials {
        val accountClass = XposedCompat.findClassOrNull(BaiduHomeCardHookPoints.EXTERNAL_ACCOUNT_UTILS, cl)
            ?: error("AccountUtils unavailable")
        val account = accountClass.getDeclaredConstructor().newInstance()
        val uid = readAccountString(accountClass, account, "getUid") {
            it.isNotEmpty() && it.all(Char::isDigit)
        } ?: throw SavedHistoryNotReadyException("uid unavailable")
        val bduss = readAccountString(accountClass, account, "getBduss") { it.length >= 32 }
            ?: throw SavedHistoryNotReadyException("bduss unavailable")
        return AccountCredentials(uid, bduss)
    }

    fun requestSavedHistoryLiveData(cl: ClassLoader, expectedUid: String): Any? {
        val credentials = resolveAccountCredentials(cl)
        if (credentials.uid != expectedUid) return null
        val context = HookSettings.appContext()?.applicationContext
            ?: throw SavedHistoryNotReadyException("host application context unavailable")
        val evidenceClass = XposedCompat.findClassOrNull(BaiduHomeCardHookPoints.EVIDENCE, cl)
            ?: error("Evidence unavailable")
        val evidence = evidenceClass.getDeclaredConstructor(String::class.java, String::class.java)
            .newInstance(credentials.uid, credentials.bduss)
        val service = createTransferSavedService(context, cl)
        val fetchMethod = (service.javaClass.methods.asSequence() +
            service.javaClass.declaredMethods.asSequence()).firstOrNull { method ->
            method.parameterTypes.size == 4 &&
                method.parameterTypes[0] == evidenceClass &&
                method.parameterTypes.drop(1).all { it == Int::class.javaPrimitiveType }
        }?.apply { isAccessible = true } ?: error("fetchSavedList unavailable")
        return fetchMethod.invoke(service, evidence, 1, SavedHistorySnapshotRules.MAX_ITEMS, 0)
            ?: error("saved history LiveData unavailable")
    }

    fun scheduleIdleAttempt(delayMillis: Long, runAttempt: () -> Unit) {
        if (ModuleLifetime.isRetiring) return
        val trigger = Runnable {
            if (!ModuleLifetime.isRetiring) runAttempt()
        }
        if (delayMillis > 0L) {
            mainHandler.postDelayed(trigger, delayMillis)
            return
        }
        val registerOnMain = Runnable {
            if (ModuleLifetime.isRetiring) return@Runnable
            var fired = false
            lateinit var idleHandler: MessageQueue.IdleHandler
            val fallback = Runnable {
                if (fired) return@Runnable
                fired = true
                unregisterIdleHandler(idleHandler)
                trigger.run()
            }
            idleHandler = MessageQueue.IdleHandler {
                synchronized(idleHandlers) { idleHandlers.remove(idleHandler) }
                if (!fired) {
                    fired = true
                    mainHandler.removeCallbacks(fallback)
                    trigger.run()
                }
                false
            }
            val registered = synchronized(idleHandlers) {
                if (ModuleLifetime.isRetiring) {
                    false
                } else {
                    idleHandlers += idleHandler
                    true
                }
            }
            if (!registered) return@Runnable
            Looper.getMainLooper().queue.addIdleHandler(idleHandler)
            mainHandler.postDelayed(fallback, IDLE_FALLBACK_DELAY_MS)
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            registerOnMain.run()
        } else {
            mainHandler.post(registerOnMain)
        }
    }

    fun observeLiveData(
        liveData: Any,
        cl: ClassLoader,
        logTag: String,
        toStringTag: String,
        onTimeout: () -> Unit,
        onChanged: (result: Any?, detach: () -> Unit) -> Unit,
    ): Boolean {
        if (ModuleLifetime.isRetiring) return false
        val observerClass = XposedCompat.findClassOrNull(BaiduHomeCardHookPoints.ANDROIDX_OBSERVER, cl)
            ?: return false
        val observeForever = liveData.javaClass.methods.firstOrNull {
            it.name == "observeForever" && it.parameterTypes.contentEquals(arrayOf(observerClass))
        } ?: return false
        val removeObserver = liveData.javaClass.methods.firstOrNull {
            it.name == "removeObserver" && it.parameterTypes.contentEquals(arrayOf(observerClass))
        } ?: return false

        lateinit var observer: Any
        var detached = false
        val timeout = Runnable {
            if (detached) return@Runnable
            detached = true
            try {
                runCatching { removeObserver.invoke(liveData, observer) }
            } finally {
                synchronized(observers) { observers.remove(observer) }
            }
            onTimeout()
        }
        fun detach() {
            if (detached) return
            detached = true
            mainHandler.removeCallbacks(timeout)
            try {
                runCatching { removeObserver.invoke(liveData, observer) }
                    .onFailure { XposedCompat.logD("[$logTag] removeObserver failed: ${HomeHostViewAccess.errorSummary(it)}") }
            } finally {
                synchronized(observers) { observers.remove(observer) }
            }
        }
        val handler = InvocationHandler { proxy, method, args ->
            when (method.name) {
                "onChanged" -> {
                    runCatching {
                        onChanged(args?.firstOrNull(), ::detach)
                    }.onFailure { error ->
                        detach()
                        XposedCompat.logW("[$logTag] saved history observer error: ${HomeHostViewAccess.errorSummary(error)}")
                    }
                    null
                }
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> toStringTag
                else -> null
            }
        }
        observer = Proxy.newProxyInstance(observerClass.classLoader, arrayOf(observerClass), handler)
        val registered = synchronized(observers) {
            if (ModuleLifetime.isRetiring) {
                false
            } else {
                observers[observer] = liveData to removeObserver
                true
            }
        }
        if (!registered) return false
        mainHandler.postDelayed(timeout, OBSERVER_TIMEOUT_MS)
        try {
            observeForever.invoke(liveData, observer)
        } catch (error: Throwable) {
            detach()
            throw error
        }
        return true
    }

    private fun unregisterIdleHandler(handler: MessageQueue.IdleHandler) {
        synchronized(idleHandlers) { idleHandlers.remove(handler) }
        runCatching { Looper.getMainLooper().queue.removeIdleHandler(handler) }
    }

    private fun readAccountString(
        accountClass: Class<*>,
        account: Any,
        methodName: String,
        predicate: (String) -> Boolean,
    ): String? {
        val getter = XposedCompat.findMethodOrNull(accountClass, methodName) ?: return null
        if (Modifier.isStatic(getter.modifiers) || getter.returnType != String::class.java) return null
        return runCatching { getter.invoke(account) as? String }.getOrNull()?.takeIf(predicate)
    }

    private fun createTransferSavedService(context: Context, cl: ClassLoader): Any {
        XposedCompat.findClassOrNull(BaiduHomeCardHookPoints.TRANSFER_SAVED_SERVICE_KT, cl)
            ?.declaredMethods
            ?.firstOrNull { method ->
                Modifier.isStatic(method.modifiers) &&
                    method.parameterTypes.size == 1 &&
                    Context::class.java.isAssignableFrom(method.parameterTypes[0])
            }
            ?.let { factory ->
                factory.isAccessible = true
                factory.invoke(null, context)?.let { return it }
            }
        val managerClass = XposedCompat.findClassOrNull(BaiduHomeCardHookPoints.TRANSFER_SAVED_MANAGER, cl)
            ?: error("TransferSavedManager unavailable")
        val constructor = managerClass.declaredConstructors.firstOrNull { constructor ->
            constructor.parameterTypes.size == 2 &&
                Context::class.java.isAssignableFrom(constructor.parameterTypes[0])
        }?.apply { isAccessible = true } ?: error("transfer saved constructor unavailable")
        val executorType = constructor.parameterTypes[1]
        val handlableClass = XposedCompat.findClassOrNull(BaiduHomeCardHookPoints.HANDLABLE_MANAGER, cl)
            ?: error("HandlableManager unavailable")
        val executor = handlableClass.declaredMethods.firstNotNullOfOrNull { method ->
            if (!Modifier.isStatic(method.modifiers) || method.parameterTypes.isNotEmpty() ||
                !executorType.isAssignableFrom(method.returnType)
            ) return@firstNotNullOfOrNull null
            method.isAccessible = true
            runCatching { method.invoke(null) }.getOrNull()
        } ?: error("transfer saved executor unavailable")
        return constructor.newInstance(context, executor)
            ?: error("transfer saved service unavailable")
    }
}
