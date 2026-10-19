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
import com.nanzhufeng.expensecapture.data.capture.CaptureSettingsNavigation
import com.nanzhufeng.expensecapture.ui.common.AppAlertDialog
import com.nanzhufeng.expensecapture.ui.common.AppButton as Button
import com.nanzhufeng.expensecapture.ui.common.readingMaxWidthFor
import com.nanzhufeng.expensecapture.ui.common.whiteCardShadow
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

@Composable
internal fun OneShotCaptureSettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val probe = remember(context) { (context.applicationContext as ExpenseCaptureApplication).shortcutProbe }
    val state by probe.state.collectAsState()
    val bindings by rememberCaptureShortcutBindings()
    val navigation by CaptureSettingsNavigation.result.collectAsState()
    val colors = LocalAppSkinTokens.current
    var showConsent by rememberSaveable { mutableStateOf(false) }
    var pendingShortcuts by rememberSaveable { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(22.dp)

    fun openRequestedSettings() {
        if (pendingShortcuts) openCaptureShortcutSettings(context)
        else openCaptureAccessibilitySettings(context)
    }
    fun requestSettings(shortcuts: Boolean) {
        pendingShortcuts = shortcuts
        if (!state.consentAccepted) showConsent = true
        else {
            if (!state.enabled) probe.acceptAndEnable()
            openRequestedSettings()
        }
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
                            Button(onClick = { requestSettings(false) }, modifier = Modifier.fillMaxWidth(),
                                enabled = state.supported && navigation != CaptureSettingsNavigation.Result.OPENING) {
                                Text(captureServiceButtonLabel(state, bindings))
                            }
                            AppSecondaryButton(onClick = { requestSettings(true) }, modifier = Modifier.fillMaxWidth(),
                                enabled = state.supported && navigation != CaptureSettingsNavigation.Result.OPENING) {
                                Text("手势与按键")
                            }
                        }
                    }
                }
                item {
                    Card(modifier = Modifier.fillMaxWidth().whiteCardShadow(cardShape), shape = cardShape,
                        colors = CardDefaults.cardColors(containerColor = colors.calendarSurface)) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("采集方式", style = MaterialTheme.typography.titleMedium,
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
        }) { Text("同意并启用") } },
        dismissButton = { TextButton(onClick = { showConsent = false }) { Text("取消") } }
    )
}
