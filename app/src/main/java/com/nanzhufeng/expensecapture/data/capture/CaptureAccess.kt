package com.nanzhufeng.expensecapture.data.capture

import android.content.ComponentName
import android.content.Context
import android.provider.Settings

/** Preserve the user's saved gesture target; only the worker's authorization identity moves. */
internal object CaptureComponents {
    fun shortcut(context: Context) = ComponentName(context.packageName,
        "com.nanzhufeng.expensecapture.data.capture.ScreenCaptureAccessibilityService")
    fun service(context: Context) = ComponentName(context, CaptureWorkerAccessibilityService::class.java)
}

internal data class CaptureSystemAccess(
    val gesture: Boolean?,
    val volumeKeys: Boolean?,
    val serviceEnabled: Boolean? = null,
    val workerGesture: Boolean? = false,
    val sharedGesture: Boolean = false
) {
    val shortcutAssigned: Boolean? get() = when {
        gesture == true || volumeKeys == true -> true
        gesture == false && volumeKeys == false -> false
        else -> null
    }
}

/** UI, shortcut dispatch and diagnostic history consume the same read-only system facts. */
internal fun readCaptureSystemAccess(context: Context): CaptureSystemAccess {
    fun targets(key: String): Set<String>? = runCatching {
        Settings.Secure.getString(context.contentResolver, key).orEmpty().split(':')
            .filter(String::isNotBlank)
            .mapTo(mutableSetOf()) { ComponentName.unflattenFromString(it)?.flattenToString() ?: it }
    }.getOrNull()
    val worker = CaptureComponents.service(context).flattenToString()
    val shortcut = CaptureComponents.shortcut(context).flattenToString()
    val gestureTargets = targets("accessibility_gesture_targets")
    val selected = targets(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)?.contains(worker)
    val master = runCatching {
        Settings.Secure.getInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 1
    }.getOrNull()
    val authorized = when {
        selected == false || master == false -> false
        selected == true && master == true -> true
        else -> null
    }
    return CaptureSystemAccess(
        gesture = gestureTargets?.contains(shortcut),
        volumeKeys = targets("accessibility_shortcut_target_service")?.contains(shortcut),
        serviceEnabled = authorized,
        workerGesture = gestureTargets?.contains(worker),
        sharedGesture = gestureTargets?.let { shortcut in it && it.size > 1 } == true
    )
}

internal enum class CaptureAvailability(val title: String, val detail: String) {
    UNSUPPORTED("暂不支持", "需要 Android 14 或更高版本。"),
    OFF("已关闭", "手势与按键不会采集。"),
    AUTHORIZATION_REQUIRED("待授权", "请开启系统里的“南枫记一键采集”服务；快捷启用只设置触发方式，不代表服务已授权。"),
    UNKNOWN("状态待确认", "暂时无法读取系统授权，请进入系统设置核对。"),
    DISCONNECTED("服务未连接", "系统授权已开，但采集服务尚未连接，当前不能采集。"),
    GESTURE_CONFLICT("双指手势设置冲突",
        "在“南枫记一键采集”中取消双指手势勾选，保持服务开启。双指手势请选择“南枫记采集快捷方式”。"),
    GESTURE_SHARED("双指手势有多个目标",
        "与其他服务共用双指手势时，系统可能先显示选择器。若想一划直接采集，可在系统设置中只给双指手势保留“南枫记采集快捷方式”。"),
    SHORTCUT_REQUIRED("待设置触发方式", "服务已就绪，请选择双指上划或音量键，目标为“南枫记采集快捷方式”。"),
    READY("已开启", "通过已设置的手势或按键采集当前页面。")
}

internal fun captureAvailability(state: ShortcutProbeState, access: CaptureSystemAccess): CaptureAvailability = when {
    !state.supported -> CaptureAvailability.UNSUPPORTED
    !state.enabled || !state.consentAccepted -> CaptureAvailability.OFF
    access.serviceEnabled == false -> CaptureAvailability.AUTHORIZATION_REQUIRED
    access.serviceEnabled == null -> CaptureAvailability.UNKNOWN
    !state.connected -> CaptureAvailability.DISCONNECTED
    access.workerGesture == true -> CaptureAvailability.GESTURE_CONFLICT
    access.sharedGesture -> CaptureAvailability.GESTURE_SHARED
    access.shortcutAssigned == false -> CaptureAvailability.SHORTCUT_REQUIRED
    access.shortcutAssigned == null -> CaptureAvailability.UNKNOWN
    else -> CaptureAvailability.READY
}

/** Explicit user OFF is authoritative even if the system takes time to unbind the worker. */
internal fun disableCapture(probe: ShortcutProbe) {
    probe.disable()
    CaptureShortcutConnection.stop()
}
