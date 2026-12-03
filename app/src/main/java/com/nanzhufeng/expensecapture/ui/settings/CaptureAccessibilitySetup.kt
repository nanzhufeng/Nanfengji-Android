package com.nanzhufeng.expensecapture.ui.settings

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Build
import android.provider.Settings
import com.nanzhufeng.expensecapture.data.capture.CaptureSettingsNavigation
import com.nanzhufeng.expensecapture.data.capture.*
import com.nanzhufeng.expensecapture.data.capture.ShortcutProbeState

internal data class CaptureSetupHint(val title: String, val instruction: String, val action: String)

internal data class CaptureMethodGuide(
    val title: String,
    val description: String,
    val requiresSystemSetup: Boolean
)

internal fun captureMethodGuides(): List<CaptureMethodGuide> = listOf(
    CaptureMethodGuide(
        title = "双指上划",
        description = "系统底部手势",
        requiresSystemSetup = true
    ),
    CaptureMethodGuide(
        title = "上下音量键",
        description = "同时按住",
        requiresSystemSetup = true
    )
)

internal fun captureSetupHint(state: ShortcutProbeState): CaptureSetupHint = when {
    !state.supported -> CaptureSetupHint("当前系统暂不支持", "需要 Android 14 或更高版本。", "暂不可用")
    !state.consentAccepted -> CaptureSetupHint("开启一键采集", "先确认图像与模型用途，再开启南枫记的系统服务。", "开始设置")
    !state.enabled -> CaptureSetupHint("一键采集已暂停", "继续后可调整系统服务和快捷手势。", "继续设置")
    !state.connected -> CaptureSetupHint("请开启系统服务", "", "开启服务")
    else -> CaptureSetupHint("启用采集", "", "")
}

internal enum class CaptureSettingsDestination { SERVICE, NAVIGATING, LIST, UNAVAILABLE }

internal typealias CaptureShortcutBindings = CaptureSystemAccess

internal fun captureServiceButtonLabel(state: ShortcutProbeState, bindings: CaptureShortcutBindings): String =
    "一键采集 · ${captureAvailability(state, bindings).title}"

internal fun captureConfigurationLabel(state: ShortcutProbeState, bindings: CaptureShortcutBindings): String =
    captureAvailability(state, bindings).title

internal fun readCaptureShortcutBindings(context: Context): CaptureShortcutBindings = readCaptureSystemAccess(context)

private fun settingsDisplayId(context: Context): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) runCatching { context.display?.displayId }.getOrNull() ?: 0
    else 0

/** Shortcut editing is distinct from service authorization. No silent list fallback. */
internal fun openCaptureShortcutSettings(
    context: Context,
    navigate: () -> Boolean = { CaptureSettingsNavigation.open(displayId = settingsDisplayId(context)) },
    launch: (Intent) -> Unit = { context.startActivity(it) }
): Boolean {
    val target = CaptureComponents.shortcut(context).flattenToString()
    val intent = Intent("android.settings.ACCESSIBILITY_SHORTCUT_SETTINGS")
        .putExtra(":settings:show_fragment_args", Bundle().apply { putStringArray("targets", arrayOf(target)) })
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching { launch(intent); true }.getOrElse { navigate() }
}

/** AOSP service-details action is optional on vendor systems. Never toggles a system permission. */
internal fun openCaptureAccessibilitySettings(
    context: Context,
    launch: (Intent) -> Unit = { context.startActivity(it) }
): CaptureSettingsDestination {
    val component = CaptureComponents.service(context)
    val details = Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
        .putExtra(Intent.EXTRA_COMPONENT_NAME, component.flattenToString())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { launch(details) }.isSuccess) return CaptureSettingsDestination.SERVICE
    if (CaptureSettingsNavigation.open(CaptureSettingsNavigation.Destination.SERVICE,
            settingsDisplayId(context))) return CaptureSettingsDestination.NAVIGATING
    val list = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return if (runCatching { launch(list) }.isSuccess) CaptureSettingsDestination.LIST
        else CaptureSettingsDestination.UNAVAILABLE
}
