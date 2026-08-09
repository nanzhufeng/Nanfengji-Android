package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nanzhufeng.expensecapture.R
import com.nanzhufeng.expensecapture.data.ai.ScreenshotAiUsageController
import com.nanzhufeng.expensecapture.data.ai.SecureScreenshotAiSettings
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiInputMode
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPresets
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult
import com.nanzhufeng.expensecapture.ui.common.GlassCard
import com.nanzhufeng.expensecapture.ui.common.ModalWindowBlurBehindEffect
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 主页面只展示服务状态和调用记录；完整配置只在独立弹窗中修改。
 * 这样模型、密钥和高级接口不会与日常状态信息混排。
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
    val scope = rememberCoroutineScope()
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var editingProviderName by rememberSaveable { mutableStateOf<String?>(null) }
    val editingProviderId = editingProviderName
        ?.let { name -> ScreenshotAiModelPresets.configurableProviderIds.firstOrNull { it.name == name } }
    val lastBalances = usageRows
        .asSequence()
        .mapNotNull { row -> row.balance?.let { row.providerId to it } }
        .distinctBy { (providerId, _) -> providerId }
        .toMap()

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 28.dp, bottom = SettingsBottomContentInset),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) {
                Text("‹ 返回设置")
            }
            Text("南枫 AI", style = MaterialTheme.typography.headlineSmall)
        }
        message?.let { text ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
        item {
            AiProviderOverviewCard(
                configs = configs,
                hasApiKey = settings::hasApiKey,
                onConfigure = { providerId -> editingProviderName = providerId.name }
            )
        }
        item { AiUsageLedgerHeader(count = usageRows.size) }
        itemsIndexed(
            items = usageRows,
            key = { _, row -> row.id }
        ) { index, row ->
            AiUsageLedgerRow(row = row, alternateSurface = index % 2 != 0)
        }
    }
    editingProviderId?.let { providerId ->
        AiProviderConfigDialog(
            config = configs.getValue(providerId),
            savedApiKey = settings.apiKey(providerId).orEmpty(),
            balance = lastBalances[providerId],
            onDismiss = { editingProviderName = null },
            onSave = { updated, key ->
                settings.update(updated)
                key.takeIf(String::isNotBlank)?.let { settings.saveApiKey(providerId, it) }
                message = "${providerId.displayName} 已保存"
                editingProviderName = null
            },
            onRefreshBalance = {
                scope.launch {
                    message = "正在查询 ${providerId.displayName} 余额…"
                    message = when (val result = usageController.refreshBalance(providerId)) {
                        is ScreenshotAiProviderResult.Success -> result.usage.balance
                            ?.let { "${providerId.displayName} 余额：$it ${result.usage.currency}" }
                            ?: "${providerId.displayName} 未返回可读取余额"
                        is ScreenshotAiProviderResult.NotConfigured -> result.message
                        is ScreenshotAiProviderResult.UnsupportedInput -> result.message
                        is ScreenshotAiProviderResult.Failure -> "查询失败：${result.message}"
                    }
                }
            }
        )
    }
}

@Composable
private fun AiProviderOverviewCard(
    configs: Map<ScreenshotAiProviderId, ScreenshotAiProviderConfig>,
    hasApiKey: (ScreenshotAiProviderId) -> Boolean,
    onConfigure: (ScreenshotAiProviderId) -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("模型服务", style = MaterialTheme.typography.titleMedium)
            ScreenshotAiModelPresets.configurableProviderIds.forEach { providerId ->
                val config = configs.getValue(providerId)
                val status = when {
                    config.enabled && hasApiKey(providerId) -> "已启用"
                    config.enabled -> "待填写密钥"
                    else -> "未启用"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { onConfigure(providerId) }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(providerId.displayName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${ScreenshotAiModelPresets.displayModel(config)} · $status",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        if (config.enabled) "管理" else "配置",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun AiProviderConfigDialog(
    config: ScreenshotAiProviderConfig,
    savedApiKey: String,
    balance: Double?,
    onDismiss: () -> Unit,
    onSave: (ScreenshotAiProviderConfig, String) -> Unit,
    onRefreshBalance: () -> Unit
) {
    var enabled by remember(config) { mutableStateOf(config.enabled) }
    var baseUrl by remember(config) { mutableStateOf(config.baseUrl) }
    var model by remember(config) { mutableStateOf(config.model) }
    val presets = remember(config.providerId) { ScreenshotAiModelPresets.forProvider(config.providerId) }
    var selectedPresetId by remember(config) {
        mutableStateOf(ScreenshotAiModelPresets.selectedPresetId(config))
    }
    var balanceEndpoint by remember(config) { mutableStateOf(config.balanceEndpoint.orEmpty()) }
    var inputMode by remember(config) { mutableStateOf(config.inputMode) }
    var apiKey by remember(config.providerId, savedApiKey) { mutableStateOf(savedApiKey) }
    var revealApiKey by remember(config.providerId) { mutableStateOf(false) }
    var showAdvanced by remember(config) { mutableStateOf(false) }
    var showModelPicker by remember(config) { mutableStateOf(false) }
    var showInputPicker by remember(config) { mutableStateOf(false) }
    val selectedPreset = presets.firstOrNull { it.id == selectedPresetId }
    val selectedModelLabel = selectedPreset?.label ?: when (selectedPresetId) {
        ScreenshotAiModelPresets.CUSTOM_ID -> "自定义模型"
        else -> ScreenshotAiModelPresets.displayModel(config)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ModalWindowBlurBehindEffect(progress = 0.35f)
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 640.dp).fillMaxHeight(0.86f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 18.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, top = 18.dp, end = 10.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("配置 ${config.providerId.displayName}", style = MaterialTheme.typography.titleLarge)
                    }
                    TextButton(onClick = onDismiss) { Text("关闭") }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AiSettingsSection(
                        title = "连接状态"
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (enabled) "已参与智能识别" else "当前未启用",
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(checked = enabled, onCheckedChange = { enabled = it })
                        }
                    }
                    AiSettingsSection(
                        title = "模型能力"
                    ) {
                        AiConfigSelectionRow(
                            label = "当前模型",
                            value = selectedModelLabel,
                            onClick = { showModelPicker = true }
                        )
                        if (selectedPresetId == ScreenshotAiModelPresets.CUSTOM_ID) {
                            OutlinedTextField(
                                value = model,
                                onValueChange = { model = it },
                                label = { Text("自定义模型") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                )
                            )
                            OutlinedTextField(
                                value = baseUrl,
                                onValueChange = { baseUrl = it },
                                label = { Text("自定义接口地址") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                )
                            )
                        }
                        if (config.providerId.supportsImage) {
                            AiConfigSelectionRow(
                                label = "输入内容",
                                value = if (inputMode == ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE) "文本 + 图片" else "仅文本",
                                onClick = { showInputPicker = true }
                            )
                            Text(
                                "选择“文本 + 图片”时，当前待识别截图会发送给该服务。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    AiSettingsSection(
                        title = "访问凭据"
                    ) {
                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = { apiKey = it },
                            label = { Text("API Key") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            visualTransformation = if (revealApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { revealApiKey = !revealApiKey }) {
                                    Icon(
                                        painter = painterResource(
                                            if (revealApiKey) R.drawable.ic_visibility_off
                                            else R.drawable.ic_visibility
                                        ),
                                        contentDescription = if (revealApiKey) "隐藏 API Key" else "显示 API Key"
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                    }
                    AiSettingsSection(
                        title = "高级选项"
                    ) {
                        TextButton(
                            onClick = { showAdvanced = !showAdvanced },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(if (showAdvanced) "收起余额接口" else "设置余额接口")
                        }
                        if (showAdvanced) {
                            OutlinedTextField(
                                value = balanceEndpoint,
                                onValueChange = { balanceEndpoint = it },
                                label = { Text("余额接口（可选）") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                )
                            )
                            OutlinedButton(onClick = onRefreshBalance, modifier = Modifier.fillMaxWidth()) {
                                Text(balance?.let { "查询余额：$it" } ?: "查询余额")
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消") }
                    Button(
                        onClick = {
                            onSave(
                                config.copy(
                                    enabled = enabled,
                                    baseUrl = baseUrl,
                                    model = model,
                                    inputMode = inputMode.takeIf { config.providerId.supportsImage }
                                        ?: ScreenshotAiInputMode.OCR_TEXT_ONLY,
                                    balanceEndpoint = balanceEndpoint.ifBlank { null }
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
    if (showModelPicker) {
        AiOptionPickerDialog(
            title = "选择模型",
            options = presets.map { preset ->
                AiPickerOption(id = preset.id, label = preset.label, summary = preset.summary)
            } + AiPickerOption(
                id = ScreenshotAiModelPresets.CUSTOM_ID,
                label = "自定义模型",
                summary = "手动填写模型和兼容接口地址"
            ),
            selectedId = selectedPresetId,
            onDismiss = { showModelPicker = false },
            onSelect = { option ->
                selectedPresetId = option.id
                presets.firstOrNull { it.id == option.id }?.let { preset ->
                    model = preset.model
                    baseUrl = preset.baseUrl
                    inputMode = preset.inputMode
                }
                showModelPicker = false
            }
        )
    }
    if (showInputPicker) {
        AiOptionPickerDialog(
            title = "选择输入内容",
            options = listOf(
                AiPickerOption(
                    id = ScreenshotAiInputMode.OCR_TEXT_ONLY.name,
                    label = "仅文本",
                    summary = "只发送本地 OCR 文字"
                ),
                AiPickerOption(
                    id = ScreenshotAiInputMode.OCR_TEXT_AND_IMAGE.name,
                    label = "文本+图片",
                    summary = "同时发送当前待识别截图"
                )
            ),
            selectedId = inputMode.name,
            onDismiss = { showInputPicker = false },
            onSelect = { option ->
                inputMode = ScreenshotAiInputMode.valueOf(option.id)
                showInputPicker = false
            }
        )
    }
}

@Composable
private fun AiConfigSelectionRow(
    label: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
        Text("更改", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun AiSettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.055f),
        tonalElevation = 0.dp,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun AiOptionPickerDialog(
    title: String,
    options: List<AiPickerOption>,
    selectedId: String,
    onDismiss: () -> Unit,
    onSelect: (AiPickerOption) -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.90f).widthIn(max = 560.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 14.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("关闭") }
                }
                options.forEach { option ->
                    val selected = option.id == selectedId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                else MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelect(option) }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(option.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                option.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            Text(
                                "当前使用",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class AiPickerOption(
    val id: String,
    val label: String,
    val summary: String
)

@Composable
private fun AiUsageLedgerHeader(count: Int) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("调用记录", style = MaterialTheme.typography.titleMedium)
            Text(
                if (count == 0) "尚无模型调用记录" else "完整历史 · 共 $count 条",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AiUsageLedgerRow(
    row: com.nanzhufeng.expensecapture.data.db.AiUsageEntity,
    alternateSurface: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val surfaceColor = if (alternateSurface) {
        colors.primary.copy(alpha = 0.055f)
    } else {
        colors.surfaceVariant.copy(alpha = 0.52f)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(surfaceColor, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${row.providerId.displayName} · ${row.model.ifBlank { "未选模型" }}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                row.status.toUserFacingAiStatus(),
                style = MaterialTheme.typography.labelLarge,
                color = row.status.toAiUsageStatusColor()
            )
        }
        Text(
            "${row.applicationId.toUserFacingAiApplication()} · ${row.taskType.toUserFacingAiTask()} · ${row.createdAt.toAiUsageTime()}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant
        )
        Text(
            row.toAiUsageMeteringText(),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface
        )
        row.errorMessage.takeIf(String::isNotBlank)?.let { error ->
            Text(
                error,
                style = MaterialTheme.typography.bodySmall,
                color = colors.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun Long.toAiUsageTime(): String =
    Instant.ofEpochMilli(this)
        .atZone(ZoneId.systemDefault())
        .format(AI_USAGE_TIME_FORMATTER)

private fun com.nanzhufeng.expensecapture.data.db.AiUsageEntity.toAiUsageMeteringText(): String = buildList {
    add("输入 ${inputTokens ?: 0} · 输出 ${outputTokens ?: 0} tokens")
    costAmount?.let { cost -> add("费用 $cost ${providerCurrency.orEmpty()}") }
    balance?.let { currentBalance -> add("余额 $currentBalance ${providerCurrency.orEmpty()}") }
}.joinToString(" · ")

private fun String.toUserFacingAiApplication(): String = when (this) {
    "nanfengji-android" -> "南枫记"
    else -> this
}

private fun String.toUserFacingAiTask(): String = when (this) {
    "screenshot_order_enrichment" -> "截图订单识别"
    "screenshot_capture" -> "截图订单识别"
    "balance_query" -> "余额查询"
    else -> this
}

@Composable
private fun String.toAiUsageStatusColor() = when (this) {
    "SUCCESS" -> MaterialTheme.colorScheme.primary
    "FAILURE" -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.tertiary
}

private val AI_USAGE_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

private fun String.toUserFacingAiStatus(): String = when (this) {
    "SUCCESS" -> "已得到模型结果"
    "FAILURE" -> "调用失败"
    "NOT_CONFIGURED" -> "未配置"
    "UNSUPPORTED_INPUT" -> "输入不支持"
    else -> "状态未知"
}
