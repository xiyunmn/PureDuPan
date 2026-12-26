package com.xiyunmn.puredupan.hook.feature.baidu.domestic.performance

import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.IBinder
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.HookState
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.symbols.baidu.domestic.BaiduDomesticHookPoints
import java.lang.reflect.Modifier

/** 在广告 SDK 下载服务初始化大型代理对象前拦截。 */
object DomesticAdSdkInitBlockHook {
    private val hookState = HookState()

    /** 广告 SDK 的包名中段会变，按当前宿主清单中的唯一私有服务定位。 */
    @Suppress("DEPRECATION")
    private fun resolveByaztService(): String? {
        val context = HookSettings.appContext() ?: return null
        val services = try {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SERVICES).services
        } catch (error: Exception) {
            XposedCompat.logW("[DomesticAdSdkInitBlockHook] service lookup failed: ${error.javaClass.simpleName}")
            return null
        }
        return services?.singleOrNull { service ->
            !service.exported && service.packageName == context.packageName &&
                service.name.startsWith(BaiduDomesticHookPoints.BYAZT_PACKAGE_PREFIX) &&
                service.name.endsWith(BaiduDomesticHookPoints.BYAZT_DOWNLOAD_SERVICE_SUFFIX)
        }?.name
    }

    internal fun hook(cl: ClassLoader) {
        if (!isEnabled()) {
            XposedCompat.log("[DomesticAdSdkInitBlockHook] skipped: config disabled")
            return
        }
        val mod = XposedCompat.module ?: return
        if (!hookState.markInstalled()) return

        try {
            var installedCount = 0
            val byazt = resolveByaztService()
            val services = BaiduDomesticHookPoints.AD_SDK_DOWNLOAD_SERVICE_CLASSES + listOfNotNull(byazt)
            for (className in services) {
                val clazz = XposedCompat.findClassOrNull(className, cl) ?: run {
                    XposedCompat.log("[DomesticAdSdkInitBlockHook] $className NOT FOUND")
                    continue
                }

                if (!Service::class.java.isAssignableFrom(clazz)) continue
                val create = XposedCompat.findMethodOrNull(clazz, BaiduDomesticHookPoints.AD_SDK_SERVICE_ON_CREATE_METHOD)
                    ?.takeIf { !Modifier.isStatic(it.modifiers) && it.returnType == Void.TYPE }
                val start = XposedCompat.findMethodOrNull(
                    clazz, BaiduDomesticHookPoints.AD_SDK_SERVICE_ON_START_COMMAND_METHOD,
                    Intent::class.java, Integer.TYPE, Integer.TYPE,
                )?.takeIf { !Modifier.isStatic(it.modifiers) && it.returnType == Integer.TYPE }
                val bind = XposedCompat.findMethodOrNull(
                    clazz, BaiduDomesticHookPoints.AD_SDK_SERVICE_ON_BIND_METHOD, Intent::class.java,
                )?.takeIf { !Modifier.isStatic(it.modifiers) && IBinder::class.java.isAssignableFrom(it.returnType) }
                if (className == byazt && (create == null || start == null || bind == null)) {
                    XposedCompat.logW("[DomesticAdSdkInitBlockHook] incompatible service: $className")
                    continue
                }

                create?.let { method ->
                    mod.hook(method).setId("DomesticAdSdkInitBlockHook:hook:method").intercept { chain ->
                        if (isEnabled()) {
                            stopSelfQuietly(chain.thisObject)
                            XposedCompat.logD(
                                "[DomesticAdSdkInitBlockHook] ${chain.thisObject.javaClass.name}.onCreate blocked",
                            )
                            null
                        } else {
                            chain.proceed()
                        }
                    }
                    installedCount += 1
                } ?: XposedCompat.log("[DomesticAdSdkInitBlockHook] $className.onCreate NOT FOUND")

                // 部分服务只声明 onCreate 和 onBind，不能向上查找系统 Service 的实现。
                start?.let { method ->
                    mod.hook(method).setId("DomesticAdSdkInitBlockHook:hook:method:2").intercept { chain ->
                        if (isEnabled()) {
                            val startId = chain.args.getOrNull(2) as? Int
                            stopSelfQuietly(chain.thisObject, startId)
                            XposedCompat.logD(
                                "[DomesticAdSdkInitBlockHook] ${chain.thisObject.javaClass.name}.onStartCommand blocked",
                            )
                            Service.START_NOT_STICKY
                        } else {
                            chain.proceed()
                        }
                    }
                    installedCount += 1
                }

                bind?.let { method ->
                    mod.hook(method).setId("DomesticAdSdkInitBlockHook:hook:method:3").intercept { chain ->
                        if (isEnabled()) {
                            stopSelfQuietly(chain.thisObject)
                            XposedCompat.logD(
                                "[DomesticAdSdkInitBlockHook] ${chain.thisObject.javaClass.name}.onBind blocked",
                            )
                            null
                        } else {
                            chain.proceed()
                        }
                    }
                    installedCount += 1
                } ?: XposedCompat.log("[DomesticAdSdkInitBlockHook] $className.onBind NOT FOUND")
            }

            if (installedCount == 0) {
                XposedCompat.log("[DomesticAdSdkInitBlockHook] no hooks installed")
                hookState.reset()
                return
            }

            XposedCompat.log("[DomesticAdSdkInitBlockHook] hooks INSTALLED: count=$installedCount")
        } catch (e: ReflectiveOperationException) {
            hookState.reset()
            XposedCompat.log("[DomesticAdSdkInitBlockHook] FAILED (reflection): ${e.javaClass.simpleName}: ${e.message}")
            XposedCompat.log(e)
        } catch (e: Exception) {
            hookState.reset()
            XposedCompat.log("[DomesticAdSdkInitBlockHook] FAILED: ${e.message}")
            XposedCompat.log(e)
        }
    }

    private fun stopSelfQuietly(service: Any?, startId: Int? = null) {
        if (service !is Service) return
        try {
            if (startId != null) service.stopSelf(startId) else service.stopSelf()
        } catch (e: Exception) {
            XposedCompat.logD("[DomesticAdSdkInitBlockHook] stopSelf ignored: ${e.message}")
        }
    }

    private fun isEnabled(): Boolean =
        HookSettings.isPerformanceOptimizeEnabled && HookSettings.isAdSdkInitDisabled
}
