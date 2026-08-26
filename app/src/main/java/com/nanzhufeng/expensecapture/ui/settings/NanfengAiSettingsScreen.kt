package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.nanzhufeng.expensecapture.R
import com.nanzhufeng.expensecapture.data.ai.ScreenshotAiUsageController
import com.nanzhufeng.expensecapture.data.ai.SecureScreenshotAiSettings
import com.nanzhufeng.expensecapture.data.ai.LedgerLearningStatus
import com.nanzhufeng.expensecapture.data.db.AiUsageEntity
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPreset
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPresets
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderRouting
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelSelection
import com.nanzhufeng.expensecapture.ui.common.ModalWindowBlurBehindEffect
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.common.whiteCardShadow
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.flowOf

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
    val learningEvents by (usageController.correctionLearningHistory ?: flowOf(emptyList())).collectAsState(initial = emptyList())
    val learningStatus by settings.ledgerLearningStatus.collectAsState()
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
            modelSelection = settings.modelSelection(),
            learningEnabled = settings.isLedgerLearningEnabled(),
            personalMemoryEnabled = settings.isPersonalCategoryMemoryEnabled(),
            learningStatus = learningStatus,
            onDismiss = { settingsVisible = false },
            onSaveProvider = { config, apiKey ->
                settings.update(config)
                settings.saveApiKey(config.providerId, apiKey)
            },
            onModelSelectionChange = settings::setModelSelection,
            onLearningEnabledChange = { enabled ->
                settings.setLedgerLearningEnabled(enabled)
            },
            onPersonalMemoryEnabledChange = settings::setPersonalCategoryMemoryEnabled
        )
    }
    if (historyVisible) {
        AiUsageHistoryDialog(rows = usageRows, learningEvents = learningEvents, onDismiss = { historyVisible = false })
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
    val colors = LocalAppSkinTokens.current
    val shape = RoundedCornerShape(percent = 50)
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .whiteCardShadow(shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = colors.calendarSurface),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.72f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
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
    modelSelection: ScreenshotAiModelSelection,
    learningEnabled: Boolean,
    personalMemoryEnabled: Boolean,
    learningStatus: LedgerLearningStatus,
    onDismiss: () -> Unit,
    onSaveProvider: (ScreenshotAiProviderConfig, String) -> Unit,
    onModelSelectionChange: (ScreenshotAiModelSelection) -> Unit,
    onLearningEnabledChange: (Boolean) -> Unit,
    onPersonalMemoryEnabledChange: (Boolean) -> Unit
) {
    var visibleSelection by remember(modelSelection) { mutableStateOf(modelSelection) }
    var modelPickerExpanded by rememberSaveable { mutableStateOf(false) }
    var credentialProviderName by rememberSaveable { mutableStateOf<String?>(null) }
    val credentialProvider = credentialProviderName
        ?.let { raw -> ScreenshotAiProviderId.entries.firstOrNull { it.name == raw } }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ModalWindowBlurBehindEffect()
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.90f).widthIn(max = 640.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 18.dp
        ) {
            Column(
                Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("AI 模型设置", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "关闭 AI 模型设置",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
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
                                Text("模型选择", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    ScreenshotAiProviderRouting.displayName(visibleSelection),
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
                    if (modelPickerExpanded) {
                        AiGlobalModelPickerPopup(
                            onDismiss = { modelPickerExpanded = false },
                            onSelect = { selection ->
                                visibleSelection = selection
                                modelPickerExpanded = false
                            }
                        )
                    }
                }
                AiServiceCredentialSection(
                    configs = configs,
                    apiKeyFor = apiKeyFor,
                    expandedProvider = credentialProvider,
                    onExpand = { provider -> credentialProviderName = provider?.name },
                    onSave = onSaveProvider
                )
                AiLedgerLearningSection(
                    enabled = learningEnabled,
                    personalMemoryEnabled = personalMemoryEnabled,
                    status = learningStatus,
                    onEnabledChange = onLearningEnabledChange,
                    onPersonalMemoryEnabledChange = onPersonalMemoryEnabledChange
                )
                AiModelRoutingGuidance()
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消") }
                    Button(
                        onClick = {
                            onModelSelectionChange(visibleSelection)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("完成") }
                }
            }
        }
    }
}

@Composable
private fun AiGlobalModelPickerPopup(
    onDismiss: () -> Unit,
    onSelect: (ScreenshotAiModelSelection) -> Unit
) {
    NanfengWhiteSelectionPopup(
        onDismiss = onDismiss
    ) {
        AiModelSelectionItem(
            title = "自动",
            style = AiModelVendorStyle(Color.White, BaziGold, MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.onSurfaceVariant),
            onClick = { onSelect(ScreenshotAiModelSelection.Automatic) }
        )
        ScreenshotAiModelPresets.selectableModels.forEach { preset ->
            val style = aiModelVendorStyle(preset)
            AiModelSelectionItem(preset.label, style) {
                onSelect(ScreenshotAiModelSelection.Specific(preset.id))
            }
        }
    }
}

@Composable
private fun AiModelSelectionItem(
    title: String,
    style: AiModelVendorStyle,
    onClick: () -> Unit
) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), color = style.container, shape = RoundedCornerShape(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.widthIn(min = 4.dp, max = 4.dp).height(36.dp).background(style.accent, RoundedCornerShape(4.dp)))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = style.title)
            }
        }
    }
}

/** 南枫 AI 设置页所有选择列表的唯一弹层承载入口。 */
@Composable
private fun NanfengWhiteSelectionPopup(
    alignment: Alignment = Alignment.Center,
    offset: IntOffset = IntOffset.Zero,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    // 少量模型应按内容收紧；仅在 OpenRouter 这类长列表时才占用可滚动的屏幕高度。
    val maxPopupHeight = LocalConfiguration.current.screenHeightDp.dp * 0.82f
    Popup(
        alignment = alignment,
        offset = offset,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        // Popup 的窗口边界会裁切自身阴影；预留透明边距，让短列表底部阴影自然淡出。
        Box(modifier = Modifier.padding(18.dp)) {
            Surface(
                modifier = Modifier.widthIn(min = 280.dp, max = 360.dp).heightIn(max = maxPopupHeight),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 18.dp,
                border = BorderStroke(1.dp, Color.White)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
private fun AiServiceCredentialSection(
    configs: Map<ScreenshotAiProviderId, ScreenshotAiProviderConfig>,
    apiKeyFor: (ScreenshotAiProviderId) -> String?,
    expandedProvider: ScreenshotAiProviderId?,
    onExpand: (ScreenshotAiProviderId?) -> Unit,
    onSave: (ScreenshotAiProviderConfig, String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("服务密钥", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            ScreenshotAiModelPresets.configurableProviderIds.forEach { providerId ->
                val config = configs.getValue(providerId)
                val expanded = expandedProvider == providerId
                Surface(
                    onClick = { onExpand(if (expanded) null else providerId) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.36f))
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(providerId.displayName, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    if (config.enabled && !apiKeyFor(providerId).isNullOrBlank()) "已启用 · 已保存密钥" else "未启用或尚未保存密钥",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (expanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowRight,
                                contentDescription = "配置${providerId.displayName}",
                                tint = BaziGold
                            )
                        }
                        if (expanded) {
                            AiProviderCredentialEditor(config, apiKeyFor(providerId), onSave)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiProviderCredentialEditor(
    stored: ScreenshotAiProviderConfig,
    initialApiKey: String?,
    onSave: (ScreenshotAiProviderConfig, String) -> Unit
) {
    var enabled by remember(stored) { mutableStateOf(stored.enabled) }
    var apiKey by remember(stored.providerId, initialApiKey) { mutableStateOf(initialApiKey.orEmpty()) }
    var revealApiKey by remember(stored.providerId) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("启用 ${stored.providerId.displayName}", modifier = Modifier.weight(1f))
        Switch(checked = enabled, onCheckedChange = { enabled = it })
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
    TextButton(onClick = { onSave(stored.copy(enabled = enabled), apiKey) }) { Text("保存 ${stored.providerId.displayName}") }
}

@Composable
private fun AiLedgerLearningSection(
    enabled: Boolean,
    personalMemoryEnabled: Boolean,
    status: LedgerLearningStatus,
    onEnabledChange: (Boolean) -> Unit,
    onPersonalMemoryEnabledChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("个人分类记忆", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text("仅在本机记住你的分类选择，不会外发", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = personalMemoryEnabled, onCheckedChange = onPersonalMemoryEnabledChange)
            }
            Text(
                "AI 归纳（外发）",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("仅在你允许后，将脱敏样本交给模型生成泛化规则", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Switch(checked = enabled, onCheckedChange = onEnabledChange)
            }
            Text(
                "运行状态 · ${status.userSummary()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AiModelRoutingGuidance() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("自动选择规则", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                "截图录入：千问 Plus → Terra\n\n修正学习推荐：\n1. 千问 3.7 Max：中文分类最稳；不足是速度较慢。\n2. DeepSeek V4 Pro：复杂语义分析强；不足是中文一致性略弱。\n3. GPT-5.6 Terra：疑难规则核对强；不足是经 OpenRouter、成本通常较高。\n\n手动选择具体模型时，截图录入和修正学习都会使用该模型。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AiUsageHistoryDialog(
    rows: List<AiUsageEntity>,
    learningEvents: List<CorrectionLearningEventEntity>,
    onDismiss: () -> Unit
) {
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
                        Text("学习与调用记录", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text("本地修正与真实模型调用分开记录；未外发不会伪装成调用", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = onDismiss) { Text("返回") }
                }
                HorizontalDivider()
                if (rows.isEmpty() && learningEvents.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("你还没有修改过自动录入的分类", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("修正学习记录（本地）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        if (learningEvents.isEmpty()) {
                            Text("尚无自动录入分类修正", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            learningEvents.forEach { event -> CorrectionLearningEventCard(event) }
                        }
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        Text("AI 调用记录（真实外发）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        if (rows.isEmpty()) {
                            Text("尚无真实模型调用", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            rows.forEach { row -> AiUsageRecordCard(row) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CorrectionLearningEventCard(event: CorrectionLearningEventEntity) {
    val time = remember(event.createdAt) {
        Instant.ofEpochMilli(event.createdAt).atZone(ZoneId.systemDefault()).format(AI_USAGE_TIME_FORMATTER)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(event.learningStatusLabel(), color = if (event.status == "ANALYZED") BaziGreen else BaziGold, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text(time, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("${event.originalL1.label}/${event.originalL2} → ${event.correctedL1.label}/${event.correctedL2}", style = MaterialTheme.typography.bodyMedium)
            Text(event.statusReason.ifBlank { "已保存本地修正" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun CorrectionLearningEventEntity.learningStatusLabel(): String = when (status) {
    "ANALYZED" -> "已生成规则"
    "QUEUED" -> "已本地记住 · 等待归纳"
    "BLOCKED_LEARNING_OFF" -> "已本地记住 · 未外发"
    "BLOCKED_NO_MODEL" -> "已本地记住 · 等待模型"
    "LOCAL_MEMORY_DISABLED" -> "已保存 · 本地记忆关闭"
    "BACKFILLED_LOCAL" -> "历史分类已建立本地记忆"
    "BACKFILLED_NEEDS_SEMANTIC" -> "历史修正已登记 · 语义不足"
    "RECOVERED_AFTER_SAVE" -> "修正学习已自动补回"
    "RECOVERED_NEEDS_SEMANTIC" -> "修正已补回 · 等待更多商品语义"
    "BLOCKED_NEEDS_SEMANTIC" -> "已保存 · 商品语义不足"
    "RETAINED_FOR_MORE_EVIDENCE" -> "样本已保留"
    "SUPERSEDED" -> "已被后续修正替代"
    else -> "修正已保存"
}

@Composable
private fun AiUsageRecordCard(row: AiUsageEntity) {
    val time = remember(row.createdAt) {
        Instant.ofEpochMilli(row.createdAt).atZone(ZoneId.systemDefault()).format(AI_USAGE_TIME_FORMATTER)
    }
    val succeeded = row.status == "SUCCESS"
    val noApplicableRule = row.status == "NO_APPLICABLE_RULE"
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        succeeded -> "成功"
                        noApplicableRule -> "未生成规则"
                        else -> row.status.toAiUsageStatus()
                    },
                    color = when {
                        succeeded -> BaziGreen
                        noApplicableRule -> BaziGold
                        else -> MaterialTheme.colorScheme.error
                    },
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
                    append(" · ${formatAiDuration(row.completedAt - row.createdAt)}")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            row.errorMessage.takeIf(String::isNotBlank)?.let { error ->
                Text(
                    error,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (noApplicableRule) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

internal data class AiModelVendorStyle(
    val container: Color,
    val accent: Color,
    val title: Color,
    val summary: Color
)

internal fun aiModelVendorStyle(preset: ScreenshotAiModelPreset): AiModelVendorStyle {
    // OpenRouter 的命名为 deepseek/...、qwen/...；直连服务则是 deepseek-...、qwen...。
    // 颜色必须由服务商语义识别，不能依赖某一种 URL/模型命名格式。
    val isOpenAi = preset.model.startsWith("openai/", ignoreCase = true)
    val isClaude = preset.model.startsWith("anthropic/", ignoreCase = true)
    val isDeepSeek = preset.model.startsWith("deepseek", ignoreCase = true)
    val isQwen = preset.model.startsWith("qwen", ignoreCase = true)
    val base = when {
        isOpenAi -> SuishoujiColors.NanfengAiOpenAi
        isClaude -> SuishoujiColors.NanfengAiClaude
        isDeepSeek -> SuishoujiColors.NanfengAiDeepSeek
        isQwen -> SuishoujiColors.NanfengAiQwen
        else -> BaziGold
    }
    // 卡片底色使用固定的高明度、低饱和度色板，而不是从品牌深色计算半透明色。
    // 这样无论弹窗主题或底层遮罩如何变化，底色都会明显浅于文字与左侧色条。
    val container = when {
        isOpenAi -> SuishoujiColors.NanfengAiOpenAiSurface
        isClaude -> SuishoujiColors.NanfengAiClaudeSurface
        isDeepSeek -> SuishoujiColors.NanfengAiDeepSeekSurface
        isQwen -> SuishoujiColors.NanfengAiQwenSurface
        else -> SuishoujiColors.NanfengAiFallbackSurface
    }
    // DeepSeek、千问的浅色卡需要更实的文字色，避免标题和说明在浅蓝/浅紫底上发灰。
    val title = when {
        isDeepSeek -> SuishoujiColors.NanfengAiDeepSeekText
        isQwen -> SuishoujiColors.NanfengAiQwenText
        else -> base.copy(alpha = 0.96f)
    }
    val summary = when {
        isDeepSeek -> SuishoujiColors.NanfengAiDeepSeekSummary
        isQwen -> SuishoujiColors.NanfengAiQwenSummary
        else -> base.copy(alpha = 0.76f)
    }
    return AiModelVendorStyle(
        container = container,
        accent = base,
        title = title,
        summary = summary
    )
}

private fun String.toAiUsageStatus(): String = when (this) {
    "NOT_CONFIGURED" -> "未配置"
    "UNSUPPORTED_INPUT" -> "输入不支持"
    else -> "调用失败"
}

private fun String.toUserFacingTask(): String = when (this) {
    "screenshot_order_enrichment", "screenshot_capture" -> "截图订单识别"
    "ledger_correction_learning" -> "修正学习"
    "balance_query" -> "余额查询"
    else -> this
}

private fun formatAiDuration(durationMillis: Long): String {
    val safeMillis = durationMillis.coerceAtLeast(0L)
    return if (safeMillis < 1_000L) {
        "${safeMillis}ms"
    } else {
        String.format(java.util.Locale.ROOT, "%.1f秒", safeMillis / 1_000.0)
    }
}

private val BaziGreen = SuishoujiColors.NanfengAiGreen
private val BaziGold = SuishoujiColors.NanfengAiGold
private val AI_USAGE_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
