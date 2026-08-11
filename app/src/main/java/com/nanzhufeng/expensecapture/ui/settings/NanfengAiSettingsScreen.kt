package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nanzhufeng.expensecapture.R
import com.nanzhufeng.expensecapture.data.ai.ScreenshotAiUsageController
import com.nanzhufeng.expensecapture.data.ai.SecureScreenshotAiSettings
import com.nanzhufeng.expensecapture.data.db.AiUsageEntity
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPreset
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPresets
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import com.nanzhufeng.expensecapture.ui.common.ModalWindowBlurBehindEffect
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 南枫八字 AI 模型服务的同源设置结构：服务菜单、模型配置弹窗与调用记录弹窗。
 * 截图识别和修正学习只复用其配置外观，仍保留南枫记自己的数据与隐私合同。
 */
@Composable
internal fun NanfengAiSettingsScreen(
    settings: SecureScreenshotAiSettings,
    usageController: ScreenshotAiUsageController,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val configs by settings.configs.collectAsState()
    val usageRows by usageController.usageHistory.collectAsState(initial = emptyList())
    var settingsVisible by rememberSaveable { mutableStateOf(false) }
    var historyVisible by rememberSaveable { mutableStateOf(false) }

    AiServiceMenu(
        modifier = modifier.fillMaxSize(),
        configs = configs,
        usageCount = usageRows.size,
        onBack = onBack,
        onOpenSettings = { settingsVisible = true },
        onOpenHistory = { historyVisible = true }
    )
    if (settingsVisible) {
        AiModelSettingsDialog(
            configs = configs,
            apiKeyFor = settings::apiKey,
            learningEnabled = settings.isLedgerLearningEnabled(),
            learningProviders = configs.values
                .filter { it.enabled && settings.hasApiKey(it.providerId) }
                .map(ScreenshotAiProviderConfig::providerId),
            selectedLearningProvider = settings.ledgerLearningProviderId(),
            onDismiss = { settingsVisible = false },
            onSave = { config, apiKey ->
                settings.update(config)
                settings.saveApiKey(config.providerId, apiKey)
                settingsVisible = false
            },
            onLearningEnabledChange = { enabled ->
                settings.setLedgerLearningEnabled(enabled)
            },
            onLearningProviderChange = settings::setLedgerLearningProviderId
        )
    }
    if (historyVisible) {
        AiUsageHistoryDialog(rows = usageRows, onDismiss = { historyVisible = false })
    }
}

@Composable
private fun AiServiceMenu(
    modifier: Modifier = Modifier,
    configs: Map<ScreenshotAiProviderId, ScreenshotAiProviderConfig>,
    usageCount: Int,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Filled.ArrowBack,
                    contentDescription = "返回设置",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                "AI 模型服务",
                modifier = Modifier.padding(start = 10.dp),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp).padding(horizontal = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                AiServiceMenuEntry(
                    title = "模型设置",
                    description = "已配置 ${configs.values.count { it.enabled }} / ${ScreenshotAiModelPresets.configurableProviderIds.size} 个服务",
                    icon = Icons.Filled.Settings,
                    iconBackground = BaziGold.copy(alpha = 0.14f),
                    iconTint = BaziGold,
                    onClick = onOpenSettings
                )
                AiServiceMenuEntry(
                    title = "调用记录",
                    description = if (usageCount == 0) "暂无记录" else "最近 $usageCount 条",
                    icon = Icons.Filled.FormatListBulleted,
                    iconBackground = BaziGreen.copy(alpha = 0.12f),
                    iconTint = BaziGreen,
                    onClick = onOpenHistory
                )
            }
        }
    }
}

@Composable
private fun AiServiceMenuEntry(
    title: String,
    description: String,
    icon: ImageVector,
    iconBackground: Color,
    iconTint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 5.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.52f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(16.dp),
                color = iconBackground
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(29.dp))
                }
            }
            Column(modifier = Modifier.weight(1f).padding(start = 18.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AiModelSettingsDialog(
    configs: Map<ScreenshotAiProviderId, ScreenshotAiProviderConfig>,
    apiKeyFor: (ScreenshotAiProviderId) -> String?,
    learningEnabled: Boolean,
    learningProviders: List<ScreenshotAiProviderId>,
    selectedLearningProvider: ScreenshotAiProviderId?,
    onDismiss: () -> Unit,
    onSave: (ScreenshotAiProviderConfig, String) -> Unit,
    onLearningEnabledChange: (Boolean) -> Unit,
    onLearningProviderChange: (ScreenshotAiProviderId) -> Unit
) {
    var providerName by rememberSaveable { mutableStateOf(ScreenshotAiProviderId.OPEN_ROUTER.name) }
    val providerId = ScreenshotAiModelPresets.configurableProviderIds
        .firstOrNull { it.name == providerName }
        ?: ScreenshotAiProviderId.OPEN_ROUTER
    val stored = configs.getValue(providerId)
    val presets = remember(providerId) { ScreenshotAiModelPresets.forProvider(providerId) }
    var enabled by remember(providerId, stored) { mutableStateOf(stored.enabled) }
    var model by remember(providerId, stored) {
        mutableStateOf(presets.firstOrNull { it.model == stored.model }?.model ?: presets.first().model)
    }
    var apiKey by remember(providerId, configs) { mutableStateOf(apiKeyFor(providerId).orEmpty()) }
    var modelPickerExpanded by remember(providerId) { mutableStateOf(false) }
    var revealApiKey by remember(providerId) { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ModalWindowBlurBehindEffect()
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).widthIn(max = 640.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 18.dp
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("AI 模型设置", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            "API Key 由 Android Keystore 加密，仅保存在本机",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "关闭 AI 模型设置",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScreenshotAiModelPresets.configurableProviderIds.forEach { candidate ->
                        Surface(
                            onClick = { providerName = candidate.name },
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            color = if (providerId == candidate) BaziGold.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Box(Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                                Text(candidate.displayName, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("启用 ${providerId.displayName}")
                        Text(
                            if (apiKeyFor(providerId).isNullOrBlank()) "尚未保存密钥" else "已保存密钥",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Box(Modifier.fillMaxWidth()) {
                    Surface(
                        onClick = { modelPickerExpanded = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("模型", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    presets.firstOrNull { it.model == model }?.label ?: presets.first().label,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "选择模型",
                                tint = BaziGold
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = modelPickerExpanded,
                        onDismissRequest = { modelPickerExpanded = false },
                        modifier = Modifier.widthIn(min = 280.dp, max = 360.dp)
                    ) {
                        presets.forEach { preset ->
                            val style = aiModelVendorStyle(preset)
                            DropdownMenuItem(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                text = {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = style.container,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp, horizontal = 10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier.widthIn(min = 4.dp, max = 4.dp)
                                                    .height(34.dp)
                                                    .background(style.accent, RoundedCornerShape(4.dp))
                                            )
                                            Column(Modifier.weight(1f)) {
                                                Text(preset.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = style.title)
                                                Text(preset.summary, style = MaterialTheme.typography.bodySmall, color = style.summary)
                                            }
                                        }
                                    }
                                },
                                onClick = {
                                    model = preset.model
                                    modelPickerExpanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("API Key") },
                    singleLine = true,
                    visualTransformation = if (revealApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { revealApiKey = !revealApiKey }) {
                            Icon(
                                painter = painterResource(if (revealApiKey) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                                contentDescription = if (revealApiKey) "隐藏 API Key" else "显示 API Key"
                            )
                        }
                    }
                )
                AiLedgerLearningSection(
                    enabled = learningEnabled,
                    providers = learningProviders,
                    selectedProvider = selectedLearningProvider,
                    onEnabledChange = onLearningEnabledChange,
                    onProviderChange = onLearningProviderChange
                )
                Text(
                    "应用不会把密钥写入账本、备份、日志或诊断包。截图识别默认只发送本地 OCR 文字，调用可能产生费用。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消") }
                    Button(
                        onClick = {
                            val preset = presets.firstOrNull { it.model == model } ?: presets.first()
                            onSave(
                                stored.copy(
                                    enabled = enabled,
                                    model = preset.model,
                                    baseUrl = preset.baseUrl,
                                    inputMode = preset.inputMode
                                ),
                                apiKey
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("保存并关闭") }
                }
            }
        }
    }
}

@Composable
private fun AiLedgerLearningSection(
    enabled: Boolean,
    providers: List<ScreenshotAiProviderId>,
    selectedProvider: ScreenshotAiProviderId?,
    onEnabledChange: (Boolean) -> Unit,
    onProviderChange: (ScreenshotAiProviderId) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("修正学习", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        "仅处理开启后保存的自动截图修正；只外发商户与过滤后的商品语义，不含姓名、地址、截图、订单号、金额或完整备注。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = enabled, onCheckedChange = onEnabledChange)
            }
            if (providers.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    providers.forEach { provider ->
                        Surface(
                            onClick = { onProviderChange(provider) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (provider == selectedProvider) BaziGold.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surface
                        ) {
                            Text(
                                provider.displayName,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiUsageHistoryDialog(rows: List<AiUsageEntity>, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ModalWindowBlurBehindEffect()
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.84f).widthIn(max = 720.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 16.dp
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("调用记录", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text("仅记录模型、用量和运行状态", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = onDismiss) { Text("返回") }
                }
                HorizontalDivider()
                if (rows.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("暂无 AI 调用记录", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rows.forEach { row -> AiUsageRecordCard(row) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiUsageRecordCard(row: AiUsageEntity) {
    val time = remember(row.createdAt) {
        Instant.ofEpochMilli(row.createdAt).atZone(ZoneId.systemDefault()).format(AI_USAGE_TIME_FORMATTER)
    }
    val succeeded = row.status == "SUCCESS"
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (succeeded) "成功" else row.status.toAiUsageStatus(),
                    color = if (succeeded) BaziGreen else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.weight(1f))
                Text(time, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("${row.providerId.displayName} · ${row.model.ifBlank { "未选模型" }}", style = MaterialTheme.typography.bodyMedium)
            Text(
                buildString {
                    append("${row.taskType.toUserFacingTask()} · 输入 ${row.inputTokens ?: "-"} / 输出 ${row.outputTokens ?: "-"} tokens")
                    row.costAmount?.let { append(" · 费用 $it ${row.providerCurrency.orEmpty()}") }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            row.errorMessage.takeIf(String::isNotBlank)?.let { error ->
                Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private data class AiModelVendorStyle(
    val container: Color,
    val accent: Color,
    val title: Color,
    val summary: Color
)

private fun aiModelVendorStyle(preset: ScreenshotAiModelPreset): AiModelVendorStyle {
    val base = when {
        preset.model.startsWith("openai/") -> SuishoujiColors.NanfengAiOpenAi
        preset.model.startsWith("anthropic/") -> SuishoujiColors.NanfengAiClaude
        preset.model.startsWith("deepseek/") -> SuishoujiColors.NanfengAiDeepSeek
        preset.model.startsWith("qwen/") -> SuishoujiColors.NanfengAiQwen
        else -> BaziGold
    }
    return AiModelVendorStyle(
        container = base.copy(alpha = 0.10f),
        accent = base,
        title = base.copy(alpha = 0.96f),
        summary = base.copy(alpha = 0.76f)
    )
}

private fun String.toAiUsageStatus(): String = when (this) {
    "NOT_CONFIGURED" -> "未配置"
    "UNSUPPORTED_INPUT" -> "输入不支持"
    else -> "调用失败"
}

private fun String.toUserFacingTask(): String = when (this) {
    "screenshot_order_enrichment", "screenshot_capture" -> "截图订单识别"
    "balance_query" -> "余额查询"
    else -> this
}

private val BaziGreen = SuishoujiColors.NanfengAiGreen
private val BaziGold = SuishoujiColors.NanfengAiGold
private val AI_USAGE_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
