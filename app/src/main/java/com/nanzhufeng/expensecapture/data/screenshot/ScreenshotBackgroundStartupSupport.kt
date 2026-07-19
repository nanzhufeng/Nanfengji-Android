package com.nanzhufeng.expensecapture.data.screenshot

import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * 截图后台冷启动的设备侧前置条件。
 *
 * Android 的截图监听、前台服务和 JobScheduler 只能保证 App 进程存活或系统允许冷启动时继续工作；
 * OPPO/OnePlus/realme 的系统自启动开关关闭时，ColorOS 会在进程被回收后拦截 JobService。
 * 该权限没有公开可读/可写 API，因此产品不能把“已授权读图”误报为“后台已稳定”。
 */
internal object ScreenshotBackgroundStartupSupport {
    internal enum class SettingsDestination {
        VENDOR_AUTOSTART,
        APP_DETAILS,
        APP_LIST,
        SYSTEM_SETTINGS
    }

    internal data class Guidance(
        val required: Boolean,
        val title: String,
        val message: String,
        val actionLabel: String
    )

    internal data class SettingsFallback(
        val destination: SettingsDestination,
        val action: String,
        val packageScoped: Boolean
    )

    fun guidance(manufacturer: String): Guidance {
        val vendor = manufacturer.trim().lowercase()
        val required = vendor in COLOR_OS_MANUFACTURERS
        return if (required) {
            Guidance(
                required = true,
                title = "后台冷启动保障",
                message = "OPPO/ColorOS 必须允许南枫记自启动和后台运行；否则进程被回收后，截图会等到打开 App 才处理。按钮会优先打开自启动页；若系统限制直达，则打开南枫记应用详情，请进入“耗电管理”允许后台运行。",
                actionLabel = "打开系统位置"
            )
        } else {
            Guidance(
                required = false,
                title = "后台冷启动保障",
                message = "保持截图读取、通知和后台运行权限，南枫记才能在未打开 App 时处理新截图。",
                actionLabel = "打开系统位置"
            )
        }
    }

    fun openSystemSettings(context: Context): SettingsDestination {
        val vendorTargets = vendorAutostartTargets(android.os.Build.MANUFACTURER)
        vendorTargets.forEach { target ->
            val opened = runCatching {
                context.startActivity(
                    Intent().setComponent(ComponentName(target.packageName, target.className))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.isSuccess
            if (opened) return SettingsDestination.VENDOR_AUTOSTART
        }
        fallbackSettings().forEach { fallback ->
            val intent = Intent(
                fallback.action,
                Uri.parse("package:${context.packageName}").takeIf { fallback.packageScoped }
            )
            if (runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) {
                return fallback.destination
            }
        }
        return SettingsDestination.SYSTEM_SETTINGS
    }

    internal fun fallbackSettings(): List<SettingsFallback> = listOf(
        SettingsFallback(
            SettingsDestination.APP_DETAILS,
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            packageScoped = true
        ),
        SettingsFallback(
            SettingsDestination.APP_LIST,
            Settings.ACTION_APPLICATION_SETTINGS,
            packageScoped = false
        ),
        SettingsFallback(
            SettingsDestination.SYSTEM_SETTINGS,
            Settings.ACTION_SETTINGS,
            packageScoped = false
        )
    )

    internal data class SettingsTarget(val packageName: String, val className: String)

    internal fun vendorAutostartTargets(manufacturer: String): List<SettingsTarget> =
        when (manufacturer.trim().lowercase()) {
            "oppo", "oneplus", "realme", "oplus" -> listOf(
                SettingsTarget("com.oplus.battery", "com.oplus.startupapp.view.StartupAppListActivity"),
                SettingsTarget("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                SettingsTarget("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity")
            )
            "xiaomi", "redmi" -> listOf(
                SettingsTarget("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
            )
            "vivo", "iqoo" -> listOf(
                SettingsTarget("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity")
            )
            "huawei" -> listOf(
                SettingsTarget("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")
            )
            "honor" -> listOf(
                SettingsTarget("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity")
            )
            else -> emptyList()
        }

    private val COLOR_OS_MANUFACTURERS = setOf("oppo", "oneplus", "realme", "oplus")
}
