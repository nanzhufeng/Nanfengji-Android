package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.layout.statusBarsPadding

import com.nanzhufeng.expensecapture.ui.common.SecondaryPageHeader
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import com.nanzhufeng.expensecapture.ui.common.AppSecondaryButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication
import com.nanzhufeng.expensecapture.data.capture.*
import com.nanzhufeng.expensecapture.ui.common.AppAlertDialog
import com.nanzhufeng.expensecapture.ui.common.AppButton as Button
import com.nanzhufeng.expensecapture.ui.common.readingMaxWidthFor
import com.nanzhufeng.expensecapture.ui.common.whiteCardShadow
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

@Composable
internal fun OneShotCaptureSettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val probe = remember(context) { (context.applicationContext as ShortcutProbeOwner).shortcutProbe }
    val state by probe.state.collectAsState()
    val bindings by rememberCaptureShortcutBindings()
    val navigation by CaptureSettingsNavigation.result.collectAsState()
    val availability = captureAvailability(state, bindings)
    val needsGestureReview = availability == CaptureAvailability.GESTURE_CONFLICT ||
        availability == CaptureAvailability.GESTURE_SHARED
    val colors = LocalAppSkinTokens.current
    var setupError by remember { mutableStateOf<String?>(null) }
    var showConsent by rememberSaveable { mutableStateOf(false) }
    var pendingShortcuts by rememberSaveable { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(22.dp)

    fun openRequestedSettings() {
        setupError = null
        // Re-read on the action, not only on the last composition / lifecycle notification.
        val access = readCaptureSystemAccess(context)
        if (access.serviceEnabled != true || !probe.state.value.connected) {
            if (openCaptureAccessibilitySettings(context) == CaptureSettingsDestination.UNAVAILABLE)
                setupError = "无法打开系统设置，请在系统无障碍中开启“南枫记一键采集”。"
        } else if (access.workerGesture == true) {
            if (openCaptureAccessibilitySettings(context) == CaptureSettingsDestination.UNAVAILABLE) {
                setupError = "请在系统无障碍里打开“南枫记一键采集”，取消双指手势勾选，保持服务开启。"
            }
        } else if (pendingShortcuts || access.sharedGesture || access.shortcutAssigned != true) {
            if (!openCaptureShortcutSettings(context))
                setupError = "无法打开快捷设置，请在系统无障碍中选择“南枫记采集快捷方式”。"
        }
    }
    fun requestSettings(shortcuts: Boolean) {
        pendingShortcuts = shortcuts
        if (!state.consentAccepted) showConsent = true
        else {
            if (!state.enabled) probe.acceptAndEnable()
            openRequestedSettings()
        }
    }
    fun turnOff() {
        setupError = null
        disableCapture(probe)
    }

    BoxWithConstraints(modifier.fillMaxSize().statusBarsPadding()) {
        val readingMaxWidth = readingMaxWidthFor(maxWidth)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.then(readingMaxWidth?.let { Modifier.widthIn(max = it) } ?: Modifier)
                    .fillMaxSize().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = SettingsBottomContentInset),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SecondaryPageHeader(title = "一键采集", onBack = onBack)
                }
                item {
                    Card(modifier = Modifier.fillMaxWidth().whiteCardShadow(cardShape), shape = cardShape,
                        colors = CardDefaults.cardColors(containerColor = colors.calendarSurface)) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("一键采集", style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Text(availability.title, color = colors.textPrimary,
                                style = MaterialTheme.typography.titleMedium)
                            Text(setupError ?: availability.detail, color = colors.textSecondary)
                            Button(onClick = {
                                if (availability == CaptureAvailability.READY) turnOff()
                                else requestSettings(false)
                            }, modifier = Modifier.fillMaxWidth(),
                                enabled = state.supported && navigation != CaptureSettingsNavigation.Result.OPENING) {
                                Text(when {
                                    availability == CaptureAvailability.READY -> "关闭一键采集"
                                    availability == CaptureAvailability.GESTURE_CONFLICT -> "修正双指手势"
                                    availability == CaptureAvailability.GESTURE_SHARED -> "查看手势设置"
                                    state.enabled -> "继续开启"
                                    else -> "开启一键采集"
                                })
                            }
                            if (state.enabled && availability != CaptureAvailability.READY) {
                                AppSecondaryButton(onClick = { turnOff() }, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (needsGestureReview) "关闭一键采集" else "取消开启")
                                }
                            }
                            if (availability == CaptureAvailability.READY) {
                                AppSecondaryButton(onClick = { requestSettings(true) }, modifier = Modifier.fillMaxWidth(),
                                    enabled = navigation != CaptureSettingsNavigation.Result.OPENING) {
                                    Text("更改触发方式")
                                }
                            }
                        }
                    }
                }
                item {
                    Card(modifier = Modifier.fillMaxWidth().whiteCardShadow(cardShape), shape = cardShape,
                        colors = CardDefaults.cardColors(containerColor = colors.calendarSurface)) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("触发方式", style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Text("双指上划\n从屏幕底部向上滑动。", color = colors.textSecondary)
                            Text("上下音量键\n同时按住音量加键和音量减键。", color = colors.textSecondary)
                        }
                    }
                }
            }
        }
    }
    if (showConsent) AppAlertDialog(
        onDismissRequest = { showConsent = false }, containerColor = colors.calendarSurface,
        title = { Text("启用一键采集") },
        text = { Text("仅在主动触发时截图，图像私有保存并发送给你配置的模型识别。识别失败留待核对，不修改系统相册。设置手势与按键时，只协助进入设置页，不代选权限。") },
        confirmButton = { TextButton(onClick = {
            probe.acceptAndEnable()
            showConsent = false
            openRequestedSettings()
        }) { Text("同意并继续") } },
        dismissButton = { TextButton(onClick = { showConsent = false }) { Text("取消") } }
    )
}
