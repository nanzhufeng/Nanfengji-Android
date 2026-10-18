package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.layout.statusBarsPadding

import com.nanzhufeng.expensecapture.ui.common.SecondaryPageHeader
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import com.nanzhufeng.expensecapture.ui.common.AppButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.nanzhufeng.expensecapture.ui.common.SelectionPopupPosition
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.nanzhufeng.expensecapture.R
import com.nanzhufeng.expensecapture.data.ai.ScreenshotAiUsageController
import com.nanzhufeng.expensecapture.data.ai.SecureScreenshotAiSettings
import com.nanzhufeng.expensecapture.data.ai.LedgerLearningStatus
import com.nanzhufeng.expensecapture.data.db.AiUsageEntity
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.ui.theme.AppIcon
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPreset
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPresets
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiVisionModelPolicy
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderRouting
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelSelection
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiCostEstimator
import com.nanzhufeng.expensecapture.domain.ai.cnyText
import com.nanzhufeng.expensecapture.domain.ai.toCnyAmount
import com.nanzhufeng.expensecapture.domain.ai.usdMicrosToCnyText
import java.math.BigDecimal
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.common.whiteCardShadow
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * 南枫 AI 同源的设置结构：服务菜单，以及模型设置、费用与用量两个二级页面。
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
    val modelCatalogs by settings.modelCatalogs.collectAsState()
    val learningStatus by settings.ledgerLearningStatus.collectAsState()
    var destination by rememberSaveable { mutableStateOf(AiServiceDestination.MENU) }
    BackHandler(enabled = destination != AiServiceDestination.MENU) {
        destination = AiServiceDestination.MENU
    }

    when (destination) {
        AiServiceDestination.MENU -> {
            val usageCount by usageController.usageCount.collectAsState(initial = 0)
            AiServiceMenu(
            modifier = modifier.fillMaxSize(),
            configs = configs,
            usageCount = usageCount,
            onBack = onBack,
            onOpenSettings = { destination = AiServiceDestination.MODEL_SETTINGS },
            onOpenHistory = { destination = AiServiceDestination.USAGE_HISTORY }
        )
        }
        AiServiceDestination.MODEL_SETTINGS -> AiModelSettingsPage(
            modifier = modifier.fillMaxSize(),
            configs = configs,
            modelCatalogs = modelCatalogs,
            apiKeyFor = settings::apiKey,
            learningEnabled = settings.isLedgerLearningEnabled(),
            personalMemoryEnabled = settings.isPersonalCategoryMemoryEnabled(),
            learningStatus = learningStatus,
            onBack = { destination = AiServiceDestination.MENU },
            onSaveProvider = { config, apiKey ->
                settings.update(config)
                settings.saveApiKey(config.providerId, apiKey)
            },
            onRefreshModels = settings::refreshModelCatalog,
            onLearningEnabledChange = settings::setLedgerLearningEnabled,
            onPersonalMemoryEnabledChange = settings::setPersonalCategoryMemoryEnabled
        )
        AiServiceDestination.USAGE_HISTORY -> {
            val usageRows by usageController.usageHistory.collectAsState(initial = emptyList())
            val learningEvents by (usageController.correctionLearningHistory ?: flowOf(emptyList())).collectAsState(initial = emptyList())
            AiUsageHistoryPage(
            modifier = modifier.fillMaxSize(),
            rows = usageRows,
            learningEvents = learningEvents,
            onBack = { destination = AiServiceDestination.MENU }
        )
        }
    }
}

private enum class AiServiceDestination { MENU, MODEL_SETTINGS, USAGE_HISTORY }

@Composable
private fun AiServiceMenu(
    modifier: Modifier = Modifier,
    configs: Map<ScreenshotAiProviderId, ScreenshotAiProviderConfig>,
    usageCount: Int,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit
) {
    Column(modifier = modifier.statusBarsPadding()) {
        AiSettingsPageHeader(title = "AI 模型服务", onBack = onBack)
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            SettingsActionGroup(
                items = listOf(
                    SettingsActionItem(
                        key = "ai-model-settings",
                        title = "模型设置",
                        supportingText = "已配置 ${configs.values.count { it.enabled }} / ${ScreenshotAiModelPresets.configurableProviderIds.size} 个服务",
                        accent = AiControlOrange,
                        icon = {
                            AppIcon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = AiControlOrange,
                                modifier = Modifier.size(30.dp)
                            )
                        },
                        onClick = onOpenSettings
                    ),
                    SettingsActionItem(
                        key = "ai-usage-history",
                        title = "调用记录",
                        supportingText = if (usageCount == 0) "暂无记录" else "最近 $usageCount 条",
                        accent = AiControlOrange,
                        icon = {
                            AppIcon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = AiControlOrange,
                                modifier = Modifier.size(30.dp)
                            )
                        },
                        onClick = onOpenHistory
                    )
                ),
                modifier = Modifier.widthIn(max = 720.dp).padding(horizontal = 28.dp)
            )
        }
    }
}

@Composable
private fun AiSettingsPageHeader(title: String, onBack: () -> Unit) {
    SecondaryPageHeader(
        title = title,
        onBack = onBack,
        modifier = Modifier.padding(horizontal = 20.dp)
    )
}

@Composable
private fun AiModelSettingsPage(
    configs: Map<ScreenshotAiProviderId, ScreenshotAiProviderConfig>,
    modelCatalogs: Map<ScreenshotAiProviderId, List<String>>,
    apiKeyFor: (ScreenshotAiProviderId) -> String?,
    learningEnabled: Boolean,
    personalMemoryEnabled: Boolean,
    learningStatus: LedgerLearningStatus,
    onBack: () -> Unit,
    onSaveProvider: (ScreenshotAiProviderConfig, String) -> Unit,
    onRefreshModels: suspend (ScreenshotAiProviderId) -> com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelCatalogResult,
    onLearningEnabledChange: (Boolean) -> Unit,
    onPersonalMemoryEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val providers = ScreenshotAiModelPresets.configurableProviderIds
    var selectedProviderName by rememberSaveable { mutableStateOf(ScreenshotAiProviderId.DEEPSEEK.name) }
    val selectedProvider = providers.firstOrNull { it.name == selectedProviderName } ?: ScreenshotAiProviderId.OPEN_ROUTER
    val stored = configs.getValue(selectedProvider)
    var model by remember(selectedProvider, stored.model) { mutableStateOf(stored.model) }
    var enabled by remember(selectedProvider, stored.enabled) { mutableStateOf(stored.enabled) }
    var credentialRevision by remember { mutableStateOf(0L) }
    val storedApiKey = remember(selectedProvider, stored, credentialRevision) { apiKeyFor(selectedProvider).orEmpty() }
    var apiKey by remember(selectedProvider, storedApiKey) { mutableStateOf(storedApiKey) }
    var revealApiKey by remember(selectedProvider) { mutableStateOf(false) }
    var modelPickerVisible by rememberSaveable(selectedProvider) { mutableStateOf(false) }
    var modelAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var pickerModelIds by rememberSaveable(selectedProvider) { mutableStateOf(emptyList<String>()) }
    var modelSyncing by rememberSaveable(selectedProvider) { mutableStateOf(false) }
    var saveNotice by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val colors = LocalAppSkinTokens.current
    val availableModels = ScreenshotAiVisionModelPolicy.filter(
        selectedProvider,
        (modelCatalogs[selectedProvider].orEmpty() + ScreenshotAiModelPresets.forProvider(selectedProvider).map { it.model } + stored.model).distinct()
    ).ifEmpty {
        ScreenshotAiVisionModelPolicy.filter(selectedProvider, listOf(stored.model))
    }

    LaunchedEffect(selectedProvider, storedApiKey) {
        if (storedApiKey.isBlank()) return@LaunchedEffect
        modelSyncing = true
        val result = onRefreshModels(selectedProvider)
        modelSyncing = false
    }

    Column(modifier = modifier.statusBarsPadding()) {
        AiSettingsPageHeader(title = "模型设置", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .widthIn(max = 720.dp)
                .padding(start = 28.dp, top = 8.dp, end = 28.dp, bottom = SettingsBottomContentInset),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AiProviderSegmentedControl(
                providers = providers,
                selected = selectedProvider,
                onSelect = { provider -> selectedProviderName = provider.name }
            )
            AiSectionDivider()
            Row(modifier = Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(selectedProvider.displayName, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                AiAccentSwitch(checked = enabled, onCheckedChange = { enabled = it })
            }
            AiSectionDivider()
            Column(modifier = Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (selectedProvider == ScreenshotAiProviderId.OPEN_ROUTER) "修正学习模型" else "当前模型", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                Button(
                    onClick = {
                        // 同步结果抵达时不得重排已打开的选择器，避免弹层闪动。
                        pickerModelIds = availableModels
                        modelPickerVisible = true
                    },
                    modifier = Modifier.fillMaxWidth().height(64.dp)
                        .onGloballyPositioned { modelAnchorBounds = it.boundsInWindow() },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.calendarSurface, contentColor = colors.textPrimary)
                ) {
                    Text(
                        ScreenshotAiVisionModelPolicy.displayName(selectedProvider, model),
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Start
                    )
                    AppIcon(Icons.Filled.KeyboardArrowDown, contentDescription = "选择已同步模型")
                }
                if (modelPickerVisible) {
                    AiProviderModelIdPickerPopup(
                        providerId = selectedProvider,
                        modelIds = pickerModelIds,
                        anchorBounds = modelAnchorBounds,
                        onDismiss = { modelPickerVisible = false },
                        onSelect = { selected ->
                            model = selected
                            modelPickerVisible = false
                        }
                    )
                }
                TextButton(
                    onClick = {
                        scope.launch {
                            modelSyncing = true
                            val result = onRefreshModels(selectedProvider)
                            modelSyncing = false
                        }
                    },
                    enabled = !modelSyncing && apiKey.isNotBlank()
                ) { Text(if (modelSyncing) "正在同步模型…" else "同步当前模型") }
            }
            AiSectionDivider()
            Column(modifier = Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("API Key", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("输入 ${selectedProvider.displayName} API Key") },
                    singleLine = true,
                    visualTransformation = if (revealApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { revealApiKey = !revealApiKey }) {
                            AppIcon(
                                painter = painterResource(if (revealApiKey) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                                contentDescription = if (revealApiKey) "隐藏 API Key" else "显示 API Key"
                            )
                        }
                    }
                )
                Button(
                    onClick = {
                        onSaveProvider(
                            stored.copy(
                                enabled = enabled,
                                model = model.trim()
                            ),
                            apiKey
                        )
                        credentialRevision++
                        saveNotice = "${selectedProvider.displayName} 已保存"
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AiControlOrange, contentColor = com.nanzhufeng.expensecapture.ui.common.accessibleContentColor(AiControlOrange, androidx.compose.ui.graphics.Color.White, androidx.compose.ui.graphics.Color.Black))
                ) { Text("保存") }
                saveNotice?.let { notice ->
                    Text(notice, style = MaterialTheme.typography.bodySmall, color = BaziGreen)
                }
            }
            AiSectionDivider()
            AiLedgerLearningSection(
                enabled = learningEnabled,
                personalMemoryEnabled = personalMemoryEnabled,
                status = learningStatus,
                onEnabledChange = onLearningEnabledChange,
                onPersonalMemoryEnabledChange = onPersonalMemoryEnabledChange
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AiProviderSegmentedControl(
    providers: List<ScreenshotAiProviderId>,
    selected: ScreenshotAiProviderId,
    onSelect: (ScreenshotAiProviderId) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    Surface(
        modifier = Modifier.fillMaxWidth().height(42.dp),
        shape = RoundedCornerShape(50.dp),
        color = colors.calendarSurface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.50f))
    ) {
        // 显式收紧高度：内层 40dp，白色外框只在上下各留 1dp。
        Row(modifier = Modifier.fillMaxSize().padding(1.dp)) {
            providers.forEach { provider ->
                val selectedProvider = provider == selected
                Surface(
                    onClick = { onSelect(provider) },
                    modifier = Modifier.weight(1f).fillMaxSize(),
                    shape = RoundedCornerShape(50.dp),
                    color = if (selectedProvider) AiControlOrange else Color.Transparent
                ) {
                    Text(
                        provider.displayName,
                        modifier = Modifier.padding(vertical = 11.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selectedProvider) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selectedProvider) Color.White else colors.textPrimary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun AiAccentSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = AiControlOrange,
            checkedBorderColor = AiControlOrange
        )
    )
}

/** 模型只能从刚刚由服务端返回的清单中选择，避免任意输入造成请求参数失效。 */
@Composable
private fun AiProviderModelIdPickerPopup(
    providerId: ScreenshotAiProviderId,
    modelIds: List<String>,
    anchorBounds: Rect?,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    NanfengWhiteSelectionPopup(anchorBounds = anchorBounds.takeIf { modelIds.size <= 3 }, onDismiss = onDismiss) {
        modelIds.forEach { modelId ->
            AiModelSelectionItem(
                title = ScreenshotAiVisionModelPolicy.displayName(providerId, modelId),
                style = aiModelChoiceStyle(providerId, modelId)
            ) { onSelect(modelId) }
        }
    }
}

@Composable
private fun AiProviderModelPickerPopup(
    presets: List<ScreenshotAiModelPreset>,
    onDismiss: () -> Unit,
    onSelect: (ScreenshotAiModelPreset) -> Unit
) {
    NanfengWhiteSelectionPopup(
        onDismiss = onDismiss
    ) {
        presets.forEach { preset ->
            val style = aiModelVendorStyle(preset)
            AiModelSelectionItem(preset.label, style) {
                onSelect(preset)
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
    val colors = LocalAppSkinTokens.current
    val displayStyle = if (colors.isDark && !style.keepLightSurface) style.copy(
        container = colors.surface,
        accent = colors.readableAccent(style.accent),
        title = colors.textPrimary,
        summary = colors.textSecondary
    ) else style
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), color = displayStyle.container, shape = RoundedCornerShape(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.widthIn(min = 4.dp, max = 4.dp).height(36.dp).background(displayStyle.accent, RoundedCornerShape(4.dp)))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = displayStyle.title)
            }
        }
    }
}

/** 南枫 AI 设置页所有选择列表的唯一弹层承载入口。 */
@Composable
private fun NanfengWhiteSelectionPopup(
    alignment: Alignment = Alignment.Center,
    offset: IntOffset = IntOffset.Zero,
    anchorBounds: Rect? = null,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    // 少量模型应按内容收紧；仅在 OpenRouter 这类长列表时才占用可滚动的屏幕高度。
    val maxPopupHeight = LocalConfiguration.current.screenHeightDp.dp * 0.82f
    val density = LocalDensity.current
    val edge = with(density) { 8.dp.roundToPx() }
    val gap = with(density) { 6.dp.roundToPx() }
    val shadow = with(density) { 18.dp.roundToPx() }
    val position = remember(anchorBounds, edge, gap, shadow, alignment, offset) {
        SelectionPopupPosition(anchorBounds, edge, gap, shadow, alignment, offset)
    }
    val popupWidth = minOf(360.dp, LocalConfiguration.current.screenWidthDp.dp - 52.dp)
    Popup(
        popupPositionProvider = position,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        // Popup 的窗口边界会裁切自身阴影；预留透明边距，让短列表底部阴影自然淡出。
        Box(modifier = Modifier.padding(18.dp)) {
            Surface(
                modifier = Modifier.widthIn(min = 280.dp, max = popupWidth).heightIn(max = maxPopupHeight),
                shape = RoundedCornerShape(20.dp),
                color = LocalAppSkinTokens.current.modalSurface,
                shadowElevation = 18.dp,
                border = BorderStroke(1.dp, LocalAppSkinTokens.current.outline)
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
private fun AiLedgerLearningSection(
    enabled: Boolean,
    personalMemoryEnabled: Boolean,
    status: LedgerLearningStatus,
    onEnabledChange: (Boolean) -> Unit,
    onPersonalMemoryEnabledChange: (Boolean) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("修正学习与记忆", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("个人分类记忆", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text("保存分类选择；外发样本由 AI 归纳授权控制", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
            AiAccentSwitch(checked = personalMemoryEnabled, onCheckedChange = onPersonalMemoryEnabledChange)
        }
        AiSectionDivider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("AI 归纳（外发）", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text("仅在你开启后，发送脱敏修正样本生成规则", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
            AiAccentSwitch(checked = enabled, onCheckedChange = onEnabledChange)
        }
        Text("运行状态 · ${status.userSummary()}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
    }
}

@Composable
private fun AiUsageHistoryPage(
    rows: List<AiUsageEntity>,
    learningEvents: List<CorrectionLearningEventEntity>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    var selectedTab by rememberSaveable { mutableStateOf(AiRecordTab.AI_CALLS) }
    val successfulRows = rows.count { it.status in setOf("SUCCESS", "INCOMPLETE", "FAILURE", "NO_APPLICABLE_RULE") }
    val actualCostsCny = rows.mapNotNull { row ->
        row.costAmount?.toCnyAmount(row.providerCurrency)
    }
    val actualCostCny = actualCostsCny.fold(BigDecimal.ZERO, BigDecimal::add)
    val localEstimates = rows.mapNotNull { row ->
        row.takeIf { it.costAmount == null }?.let {
            ScreenshotAiCostEstimator.estimate(it.model, it.inputTokens, it.outputTokens)
        }
    }
    val estimatedMicros = localEstimates.sumOf { it.amountMicros }
    val visibleLearningItems = remember(learningEvents) {
        CorrectionLearningRecordPresentation.visibleItems(learningEvents)
    }

    Column(modifier = modifier.statusBarsPadding()) {
        AiSettingsPageHeader(title = "费用与用量", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .widthIn(max = 720.dp)
                .padding(start = 28.dp, top = 8.dp, end = 28.dp, bottom = SettingsBottomContentInset)
        ) {
            AiRecordSegmentedControl(selectedTab = selectedTab, onSelect = { selectedTab = it })
            when (selectedTab) {
                AiRecordTab.AI_CALLS -> {
                    Spacer(Modifier.height(14.dp))
                    Text("本机累计", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (actualCostsCny.isNotEmpty()) {
                        Text(
                            "真实调用费用：¥${actualCostCny.cnyText()}",
                            color = BaziGold,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (localEstimates.isNotEmpty()) {
                        Text(
                            "金额估算：≈ ¥${estimatedMicros.usdMicrosToCnyText()}",
                            color = BaziGold,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text(
                        "真实模型调用 $successfulRows 次 · 共 ${rows.size} 条审计记录",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    AiSectionDivider(modifier = Modifier.padding(vertical = 14.dp))
                    Text("AI 调用记录（真实外发）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (rows.isEmpty()) {
                        Text(
                            "尚无真实模型调用",
                            modifier = Modifier.padding(vertical = 14.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    } else {
                        rows.forEachIndexed { index, row ->
                            AiUsageHistoryRow(row)
                            if (index < rows.lastIndex) AiSectionDivider()
                        }
                    }
                }
                AiRecordTab.CORRECTION_LEARNING -> {
                    Spacer(Modifier.height(14.dp))
                    Text("修正学习记录（本地）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (visibleLearningItems.isEmpty()) {
                        Text("尚无分类修改记录", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    } else {
                        visibleLearningItems.forEachIndexed { index, item ->
                            CorrectionLearningEventCard(item)
                            if (index < visibleLearningItems.lastIndex) AiSectionDivider()
                        }
                    }
                }
            }
        }
    }
}

private enum class AiRecordTab { AI_CALLS, CORRECTION_LEARNING }

@Composable
private fun AiRecordSegmentedControl(
    selectedTab: AiRecordTab,
    onSelect: (AiRecordTab) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    Surface(
        modifier = Modifier.fillMaxWidth().height(42.dp),
        shape = RoundedCornerShape(50.dp),
        color = colors.calendarSurface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.50f))
    ) {
        // 显式收紧高度：内层 40dp，白色外框只在上下各留 1dp。
        Row(modifier = Modifier.fillMaxSize().padding(1.dp)) {
            AiRecordSegment(
                label = "AI 调用记录",
                selected = selectedTab == AiRecordTab.AI_CALLS,
                onClick = { onSelect(AiRecordTab.AI_CALLS) }
            )
            AiRecordSegment(
                label = "修正学习记录",
                selected = selectedTab == AiRecordTab.CORRECTION_LEARNING,
                onClick = { onSelect(AiRecordTab.CORRECTION_LEARNING) }
            )
        }
    }
}

@Composable
private fun RowScope.AiRecordSegment(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalAppSkinTokens.current
    Surface(
        onClick = onClick,
        modifier = Modifier.weight(1f).fillMaxSize(),
        shape = RoundedCornerShape(50.dp),
        color = if (selected) AiControlOrange else Color.Transparent
    ) {
        Text(
            label,
            modifier = Modifier.padding(vertical = 11.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) Color.White else colors.textPrimary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun CorrectionLearningEventCard(item: CorrectionLearningRecordPresentation.Item) {
    val time = remember(item.event.createdAt) {
        Instant.ofEpochMilli(item.event.createdAt).atZone(ZoneId.systemDefault()).format(AI_USAGE_TIME_FORMATTER)
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                item.statusLabel,
                color = if (item.event.status == "ANALYZED") BaziGreen else BaziGold,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.weight(1f))
            Text(time, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(item.productText, style = MaterialTheme.typography.bodyMedium)
        Text(item.categoryText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        listOfNotNull(item.eventTypeText, item.platformText, item.currencyText, item.remarkText).forEach {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AiSectionDivider(modifier: Modifier = Modifier) {
    val colors = LocalAppSkinTokens.current
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = colors.outline.copy(alpha = 0.78f)
    )
}

@Composable
private fun AiUsageHistoryRow(row: AiUsageEntity) {
    val time = remember(row.createdAt) {
        Instant.ofEpochMilli(row.createdAt).atZone(ZoneId.systemDefault()).format(AI_USAGE_TIME_FORMATTER)
    }
    val succeeded = row.status == "SUCCESS"
    val noApplicableRule = row.status == "NO_APPLICABLE_RULE"
    val incomplete = row.status == "INCOMPLETE"
    val localEstimate = remember(row.model, row.inputTokens, row.outputTokens, row.costAmount) {
        row.takeIf { it.costAmount == null }?.let {
            ScreenshotAiCostEstimator.estimate(it.model, it.inputTokens, it.outputTokens)
        }
    }
    val actualCostCny = remember(row.costAmount, row.providerCurrency) {
        row.costAmount?.toCnyAmount(row.providerCurrency)
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    row.model.ifBlank { "未选模型" },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.weight(1f))
                Text(time, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            actualCostCny?.let { amount ->
                Text(
                    "实际金额：¥${amount.cnyText()}",
                    color = BaziGold,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }
            localEstimate?.let { estimate ->
                Text(
                    "金额估算：≈ ¥${estimate.amountMicros.usdMicrosToCnyText()}",
                    color = BaziGold,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                "${row.taskType.toUserFacingTask()} · 输入 ${row.inputTokens ?: "-"} · 输出 ${row.outputTokens ?: "-"} · ${row.providerId.displayName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "模型耗时 ${formatAiDuration(row.completedAt - row.createdAt)} · ${if (succeeded) "成功" else if (noApplicableRule) "等待更多学习样本" else row.status.toAiUsageStatus()}",
                style = MaterialTheme.typography.bodySmall,
                color = if (succeeded || noApplicableRule || incomplete) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
            )
            row.errorMessage.takeIf(String::isNotBlank)?.let { error ->
                Text(
                    error,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (noApplicableRule || incomplete) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
    }
}

internal data class AiModelVendorStyle(
    val container: Color,
    val accent: Color,
    val title: Color,
    val summary: Color,
    val keepLightSurface: Boolean = false
)

/** The approved OpenRouter choices have distinct pale surfaces and black text in every skin. */
internal fun aiModelChoiceStyle(providerId: ScreenshotAiProviderId, modelId: String): AiModelVendorStyle {
    if (providerId != ScreenshotAiProviderId.OPEN_ROUTER) return aiModelVendorStyle(providerId)
    val (surface, accent) = when (modelId) {
        "openai/gpt-6-luna" -> SuishoujiColors.NanfengAiOpenAiSurface to SuishoujiColors.NanfengAiOpenAi
        "anthropic/claude-haiku-5.5" -> SuishoujiColors.NanfengAiClaudeSurface to SuishoujiColors.NanfengAiClaude
        "anthropic/claude-sonnet-5.5" -> SuishoujiColors.NanfengAiQwenSurface to SuishoujiColors.NanfengAiQwen
        else -> return aiModelVendorStyle(providerId)
    }
    return AiModelVendorStyle(surface, accent, Color.Black, Color.Black, keepLightSurface = true)
}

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

/** 同一既定色板也用于服务端同步后的模型；色板归属由服务商决定，不由原始模型 ID 决定。 */
internal fun aiModelVendorStyle(providerId: ScreenshotAiProviderId): AiModelVendorStyle = when (providerId) {
    ScreenshotAiProviderId.DEEPSEEK -> AiModelVendorStyle(
        container = SuishoujiColors.NanfengAiDeepSeekSurface,
        accent = SuishoujiColors.NanfengAiDeepSeek,
        title = SuishoujiColors.NanfengAiDeepSeekText,
        summary = SuishoujiColors.NanfengAiDeepSeekSummary
    )
    ScreenshotAiProviderId.QWEN -> AiModelVendorStyle(
        container = SuishoujiColors.NanfengAiQwenSurface,
        accent = SuishoujiColors.NanfengAiQwen,
        title = SuishoujiColors.NanfengAiQwenText,
        summary = SuishoujiColors.NanfengAiQwenSummary
    )
    ScreenshotAiProviderId.OPEN_ROUTER -> AiModelVendorStyle(
        container = SuishoujiColors.NanfengAiFallbackSurface,
        accent = BaziGold,
        title = BaziGold.copy(alpha = 0.96f),
        summary = BaziGold.copy(alpha = 0.76f)
    )
    ScreenshotAiProviderId.NANFENG_AI -> AiModelVendorStyle(
        container = SuishoujiColors.NanfengAiFallbackSurface,
        accent = BaziGold,
        title = BaziGold,
        summary = BaziGold
    )
}

private fun String.toAiUsageStatus(): String = when (this) {
    "INCOMPLETE" -> "字段不完整，尝试备用模型"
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
private val AiControlOrange = SuishoujiColors.NanfengAiActionOrange
private val AI_USAGE_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
