package com.nanzhufeng.expensecapture.ui.capture

import android.util.Log
import android.content.Context
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.nanzhufeng.expensecapture.data.repository.ManagedCategoryGroup
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ExpenseEditorDraft
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.model.displayLabel
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.common.AppHapticEvent
import com.nanzhufeng.expensecapture.ui.common.AppAlertDialog
import com.nanzhufeng.expensecapture.ui.common.accessibleContentColor
import com.nanzhufeng.expensecapture.ui.common.AppDatePickerHost
import com.nanzhufeng.expensecapture.ui.common.appDatePickerColors
import com.nanzhufeng.expensecapture.ui.common.rememberAppDatePickerState
import com.nanzhufeng.expensecapture.ui.theme.LocalAppIconScale
import com.nanzhufeng.expensecapture.ui.common.rememberAppHapticFeedback
import com.nanzhufeng.expensecapture.ui.common.showAppDatePicker
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.ui.common.NativeFormTextField
import com.nanzhufeng.expensecapture.ui.common.WarmChip
import com.nanzhufeng.expensecapture.ui.common.categoryAccent
import com.nanzhufeng.expensecapture.ui.common.categoryMark
import com.nanzhufeng.expensecapture.ui.common.regionAccent
import com.nanzhufeng.expensecapture.ui.common.softLayerShadow
import com.nanzhufeng.expensecapture.ui.common.sourceAccent
import com.nanzhufeng.expensecapture.ui.common.sourceMark
import com.nanzhufeng.expensecapture.ui.common.ExpandedEditFieldColumnCount
import com.nanzhufeng.expensecapture.ui.common.ExpandedNumberPadMaxWidth
import com.nanzhufeng.expensecapture.ui.common.editFieldColumnCountFor
import com.nanzhufeng.expensecapture.ui.common.readingMaxWidthFor
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseEditScreen(
    draft: ExpenseEditorDraft,
    onBack: () -> Unit,
    onSave: suspend (ExpenseEditorDraft) -> LedgerMutationResult,
    onSaved: () -> Unit,
    categoryGroups: List<ManagedCategoryGroup> = emptyList(),
    onManageCategories: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val haptics = rememberAppHapticFeedback()
    val draftKey = draft.expenseId ?: -1L
    var amountText by rememberSaveable(draftKey) { mutableStateOf(ExpenseAmountInputPolicy.format(draft.amount)) }
    var note by rememberSaveable(draftKey, draft.userRemark) { mutableStateOf(draft.userRemark) }
    var category by rememberSaveable(draftKey) { mutableStateOf(draft.l1Category) }
    var l2Category by rememberSaveable(draftKey) {
        mutableStateOf(draft.l2Category.ifBlank { CategoryCatalog.defaultL2(draft.l1Category) })
    }
    var incomeGroup by rememberSaveable(draftKey) {
        mutableStateOf(CategoryCatalog.incomeGroupFor(draft.l2Category))
    }
    var region by rememberSaveable(draftKey) { mutableStateOf(draft.region) }
    var source by rememberSaveable(draftKey) { mutableStateOf(draft.source) }
    var selectedDate by rememberSaveable(draftKey) {
        mutableStateOf(LedgerEditDateTime.format(draft.timestamp))
    }
    var entryType by rememberSaveable(draftKey) { mutableStateOf(draft.eventType.toEditEntryType()) }
    var activeSheet by rememberSaveable(draftKey) { mutableStateOf<EditSheet?>(null) }
    var saveInProgress by rememberSaveable(draftKey) { mutableStateOf(false) }
    var saveError by rememberSaveable(draftKey) { mutableStateOf<String?>(null) }
    var hiddenFromDefaultViews by rememberSaveable(draftKey) { mutableStateOf(draft.hiddenFromDefaultViews) }
    var overflowMenuVisible by rememberSaveable(draftKey) { mutableStateOf(false) }
    var removeFromListConfirmationVisible by rememberSaveable(draftKey) { mutableStateOf(false) }
    var sheetBackdropVisible by rememberSaveable(draftKey) { mutableStateOf(false) }
    val sheetBackdropProgress by animateFloatAsState(
        targetValue = if (sheetBackdropVisible) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (sheetBackdropVisible) 210 else 140,
            easing = if (sheetBackdropVisible) {
                CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
            } else {
                CubicBezierEasing(0.40f, 0f, 1f, 1f)
            }
        ),
        label = "entry-sheet-backdrop"
    )
    val sheetBackdropBlur = 1.dp * sheetBackdropProgress
    val sheetScope = rememberCoroutineScope()
    val isNew = draft.expenseId == null
    var amountPadVisible by rememberSaveable(draftKey) { mutableStateOf(isNew || draft.amount == 0.0) }
    val managedGroups = categoryGroups.ifEmpty { fallbackManagedCategoryGroups() }
    fun defaultL2For(l1: L1Category): String =
        managedGroups.firstOrNull { it.l1 == l1 }?.defaultL2Name()
            .takeUnless { it.isNullOrBlank() }
            ?: CategoryCatalog.defaultL2(l1)
    val effectiveCategory = if (entryType == EditEntryType.INCOME) L1Category.INCOME else category
    val effectiveL2 = l2Category.ifBlank {
        if (entryType == EditEntryType.INCOME) {
            CategoryCatalog.incomeGroups[incomeGroup]?.firstOrNull().orEmpty()
        } else {
            defaultL2For(effectiveCategory)
        }
    }
    val categorySummary = if (entryType == EditEntryType.INCOME) {
        effectiveL2
    } else {
        listOf(effectiveCategory.label, effectiveL2)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
    }
    val accent = categoryAccent(effectiveCategory)
    val entryAccent = entryType.accentColor(accent)
    val canSave = ExpenseEditInteractionPolicy.canSave(amountText)

    fun saveCurrentDraft() {
        // 保存按钮可能来自仍持有上一轮组合闭包的节点；这里必须在点击瞬间读取可保存状态，
        // 不能复用上方仅供展示的 effectiveCategory / effectiveL2 快照。
        val saveEntryType = entryType
        val saveCategory = if (saveEntryType == EditEntryType.INCOME) L1Category.INCOME else category
        val saveL2Category = l2Category.ifBlank {
            if (saveEntryType == EditEntryType.INCOME) {
                CategoryCatalog.incomeGroups[incomeGroup]?.firstOrNull().orEmpty()
            } else {
                defaultL2For(saveCategory)
            }
        }
        val amount = ExpenseAmountInputPolicy.evaluate(amountText)
        val eventType = saveEntryType.eventType
        // 商户来自原始自动识别；手动账单则以备注作为唯一可编辑项目文本，避免重复输入栏。
        val savedMerchant = draft.merchant.trim()
            .takeIf { draft.expenseId != null && it.isNotBlank() }
            ?: note.trim().ifBlank { saveL2Category }.ifBlank { saveEntryType.defaultMerchant }
        val saveTimestamp = LedgerEditDateTime.parseEditedOrOriginal(selectedDate, draft.timestamp)
        val updatedDraft = draft.copy(
            amount = amount,
            merchant = savedMerchant,
            userRemark = note,
            l1Category = saveCategory,
            l2Category = saveL2Category,
            region = region,
            source = source,
            eventType = eventType,
            hiddenFromDefaultViews = hiddenFromDefaultViews,
            timestamp = saveTimestamp
        )
        runCatching {
            Log.i(
                "NZF_SAVE",
                "B draft id=${updatedDraft.expenseId} l1=${updatedDraft.l1Category} l2=${updatedDraft.l2Category}"
            )
        }
        sheetScope.launch {
            saveInProgress = true
            saveError = null
            runCatching { onSave(updatedDraft) }
                .onSuccess { result ->
                    val failure = ExpenseEditInteractionPolicy.saveFailure(result)
                    if (failure == null) {
                        haptics.perform(AppHapticEvent.CONFIRM)
                        onSaved()
                    } else {
                        saveError = failure
                    }
                }
                .onFailure { error ->
                    saveError = error.message
                        ?.takeIf(String::isNotBlank)
                        ?.let { "保存失败：$it" }
                        ?: "保存失败，请稍后重试"
                }
            saveInProgress = false
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        val fieldColumnCount = editFieldColumnCountFor(maxWidth)
        val readingMaxWidth = readingMaxWidthFor(maxWidth)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .blur(
                    radius = sheetBackdropBlur,
                    edgeTreatment = BlurredEdgeTreatment.Unbounded
                ),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .then(readingMaxWidth?.let { Modifier.widthIn(max = it) } ?: Modifier)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "‹",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.clickable(onClick = onBack)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNew) "记一笔" else "编辑流水",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = ExpenseEditInteractionPolicy.description(entryType.eventType),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                        Box {
                            IconButton(onClick = { overflowMenuVisible = true }) {
                                Text("⋮", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                            }
                            DropdownMenu(
                                expanded = overflowMenuVisible,
                                onDismissRequest = { overflowMenuVisible = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (hiddenFromDefaultViews) "恢复到列表" else "从列表移除") },
                                    onClick = {
                                        overflowMenuVisible = false
                                        if (hiddenFromDefaultViews) {
                                            hiddenFromDefaultViews = false
                                            if (!saveInProgress && canSave) saveCurrentDraft()
                                        } else {
                                            removeFromListConfirmationVisible = true
                                        }
                                    }
                                )
                            }
                        }
                    }

                    EntryTypeTabs(
                selected = entryType,
                onSelect = {
                    if (entryType != it) haptics.perform(AppHapticEvent.SELECTION)
                    entryType = it
                    if (it == EditEntryType.INCOME) {
                        category = L1Category.FOOD
                        l2Category = CategoryCatalog.incomeGroups[incomeGroup]?.firstOrNull().orEmpty()
                    } else if (category == L1Category.INCOME) {
                        category = L1Category.FOOD
                        l2Category = defaultL2For(L1Category.FOOD)
                    }
                }
                    )

                    AmountInputField(
                value = amountText,
                focused = amountPadVisible,
                onFocus = { amountPadVisible = true },
                accent = entryAccent,
                    )

                    EditFields(
                        columnCount = fieldColumnCount,
                        categorySummary = categorySummary,
                        categoryAccent = accent,
                        categoryMark = categoryMark(effectiveCategory),
                        categoryIcon = iconKindForCategorySummary(effectiveCategory, effectiveL2),
                        source = source,
                        region = region,
                        selectedDate = selectedDate,
                        onCategory = {
                            amountPadVisible = false
                            activeSheet = EditSheet.CATEGORY
                        },
                        onSource = {
                            amountPadVisible = false
                            activeSheet = EditSheet.SOURCE
                        },
                        onRegion = {
                            amountPadVisible = false
                            activeSheet = EditSheet.REGION
                        },
                        onDate = {
                            amountPadVisible = false
                            activeSheet = EditSheet.DATE
                        }
                    )

                    InlineNoteField(
                value = note,
                onValueChange = { note = it },
                label = "备注",
                accent = entryAccent,
                onFocusChange = { if (it) amountPadVisible = false }
                    )

                    Button(
                onClick = ::saveCurrentDraft,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                enabled = canSave && !saveInProgress,
                colors = ButtonDefaults.buttonColors(
                    containerColor = entryAccent,
                    disabledContainerColor = colors.outline.copy(alpha = 0.32f),
                    disabledContentColor = colors.textSecondary
                )
                    ) {
                        Text(
                            if (saveInProgress) "正在保存…" else "保存",
                            color = if (canSave && !saveInProgress) {
                                accessibleContentColor(
                                    background = entryAccent,
                                    lightCandidate = colors.textOnHeavy,
                                    darkCandidate = colors.textPrimary
                                )
                            } else {
                                colors.textSecondary
                            }
                        )
                    }

                    saveError?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = SuishoujiColors.DustyRed,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                }
            }

            if (amountPadVisible) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    AmountNumberPad(
                        value = amountText,
                        accent = entryAccent,
                        onValueChange = { amountText = it },
                        onDone = {
                            amountText = ExpenseAmountInputPolicy.format(ExpenseAmountInputPolicy.evaluate(amountText))
                            amountPadVisible = false
                        },
                        modifier = Modifier
                            .then(readingMaxWidth?.let { Modifier.widthIn(max = ExpandedNumberPadMaxWidth) } ?: Modifier)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 6.dp)
                    )
                }
            }
        }
    }

    activeSheet?.let { sheet ->
        LaunchedEffect(sheet) { sheetBackdropVisible = true }
        val closeSheet: () -> Unit = {
            if (sheetBackdropVisible) {
                sheetBackdropVisible = false
                sheetScope.launch {
                    delay(140)
                    activeSheet = null
                }
            }
        }
        Popup(
            alignment = Alignment.TopStart,
            onDismissRequest = closeSheet,
            properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = false)
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(colors.scrim.copy(alpha = 0.38f * sheetBackdropProgress))
                    .clickable(onClick = closeSheet)
            ) {
                AnimatedVisibility(
                    visible = sheetBackdropVisible,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = slideInVertically(
                        initialOffsetY = { it },
                        animationSpec = tween(210, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                    ) + fadeIn(animationSpec = tween(170)),
                    exit = slideOutVertically(
                        targetOffsetY = { it },
                        animationSpec = tween(140, easing = CubicBezierEasing(0.40f, 0f, 1f, 1f))
                    ) + fadeOut(animationSpec = tween(140, easing = CubicBezierEasing(0.40f, 0f, 1f, 1f)))
                ) {
                    val sheetShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
                    val consumeClick = remember { MutableInteractionSource() }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(if (sheet == EditSheet.DATE) 0.58f else 0.74f)
                            .navigationBarsPadding()
                            .clickable(
                                interactionSource = consumeClick,
                                indication = null,
                                onClick = {}
                            ),
                        shape = sheetShape,
                        color = colors.modalSurface,
                        tonalElevation = 0.dp,
                        shadowElevation = 20.dp
                    ) {
                        Column(Modifier.fillMaxSize()) {
                            Box(
                                Modifier
                                    .padding(top = 10.dp, bottom = 2.dp)
                                    .size(width = 44.dp, height = 4.dp)
                                    .align(Alignment.CenterHorizontally)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(colors.outline.copy(alpha = 0.46f))
                            )
                            Box(Modifier.weight(1f)) {
            when (sheet) {
                EditSheet.CATEGORY -> if (entryType == EditEntryType.INCOME) {
                    IncomeCategoryPicker(
                        group = incomeGroup,
                        selectedL2 = effectiveL2,
                        onGroup = {
                            if (incomeGroup != it) haptics.perform(AppHapticEvent.SELECTION)
                            incomeGroup = it
                            l2Category = CategoryCatalog.incomeGroups[it]?.firstOrNull().orEmpty()
                        },
                        onL2 = {
                            runCatching {
                                Log.i(
                                    "NZF_SAVE",
                                    "A pick id=${draft.expenseId} l1=$category l2=$it"
                                )
                            }
                            haptics.perform(AppHapticEvent.CONFIRM)
                            l2Category = it
                            closeSheet()
                        }
                    )
                } else {
                    ExpenseCategoryPicker(
                        category = category,
                        selectedL2 = effectiveL2,
                        categoryGroups = managedGroups,
                        onCategory = {
                            runCatching {
                                Log.i("NZF_SAVE", "A l1 id=${draft.expenseId} l1=$it")
                            }
                            if (category != it) haptics.perform(AppHapticEvent.SELECTION)
                            category = it
                            val availableOptions = managedGroups
                                .firstOrNull { group -> group.l1 == it }
                                ?.l2Options
                                .orEmpty()
                                .filter { option -> option.enabled }
                                .map { option -> option.name }
                            l2Category = ExpenseEditInteractionPolicy.recommendedL2(
                                l1 = it,
                                availableOptions = availableOptions,
                                merchant = draft.merchant,
                                note = note
                            )
                            // 切换一级分类后保留当前弹层，让用户直接选择对应的二级分类。
                        },
                        onL2 = {
                            haptics.perform(AppHapticEvent.CONFIRM)
                            l2Category = it
                            closeSheet()
                        },
                        onManageCategories = onManageCategories
                    )
                }
                EditSheet.SOURCE -> SourcePicker(
                    source = source,
                    onSource = {
                        haptics.perform(AppHapticEvent.CONFIRM)
                        source = it
                        closeSheet()
                    }
                )
                EditSheet.REGION -> RegionPicker(
                    region = region,
                    onRegion = {
                        haptics.perform(AppHapticEvent.CONFIRM)
                        region = it
                        closeSheet()
                    }
                )
                EditSheet.DATE -> DatePickerSheet(
                    value = selectedDate,
                    accent = SuishoujiColors.MistBlue,
                    onValueChange = {
                        haptics.perform(AppHapticEvent.CONFIRM)
                        selectedDate = it
                        closeSheet()
                    },
                    onTimeValueChange = {
                        selectedDate = it
                    }
                )
            }
                            }
                        }
                    }
                }
            }
        }
    }
    if (removeFromListConfirmationVisible) {
        AppAlertDialog(
            onDismissRequest = { removeFromListConfirmationVisible = false },
            containerColor = colors.modalSurface,
            title = { Text("从列表移除？") },
            text = {},
            confirmButton = {
                TextButton(onClick = {
                    hiddenFromDefaultViews = true
                    removeFromListConfirmationVisible = false
                    if (!saveInProgress && canSave) saveCurrentDraft()
                }) { Text("移除") }
            },
            dismissButton = {
                TextButton(onClick = { removeFromListConfirmationVisible = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun AmountInputField(
    value: String,
    focused: Boolean,
    onFocus: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val context = LocalContext.current
    val view = LocalView.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clickable {
                    val inputMethodManager = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                    inputMethodManager.hideSoftInputFromWindow(view.windowToken, 0)
                    onFocus()
                }
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            Text(
                text = value.ifBlank { "0.00" },
                style = MaterialTheme.typography.displaySmall,
                color = if (value.isBlank()) colors.textSecondary.copy(alpha = 0.45f) else colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(accent.copy(alpha = if (focused) 0.72f else 0.42f))
        )
    }
}

@Composable
private fun AmountNumberPad(
    value: String,
    accent: Color,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val haptics = rememberAppHapticFeedback()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(colors.entryBackground)
            .border(1.dp, colors.outline.copy(alpha = 0.42f), RoundedCornerShape(22.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(
            listOf("7", "8", "9", "+"),
            listOf("4", "5", "6", "-"),
            listOf("1", "2", "3", "⌫"),
            listOf(".", "0", "清空", "完成")
        ).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { key ->
                    NumberPadKey(
                        label = key,
                        accent = accent,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (key == "完成") {
                                haptics.perform(AppHapticEvent.CONFIRM)
                                onDone()
                            } else {
                                val nextValue = when (key) {
                                    "⌫" -> value.dropLast(1)
                                    "清空" -> ""
                                    else -> ExpenseAmountInputPolicy.append(value, key)
                                }
                                if (nextValue != value) {
                                    haptics.perform(AppHapticEvent.KEY_PRESS)
                                    onValueChange(nextValue)
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NumberPadKey(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    val isDone = label == "完成"
    val isOperator = label == "+" || label == "-"
    val isClear = label == "清空"
    val isBackspace = label == "⌫"
    val background = when {
        isDone -> accent
        else -> colors.entrySurface
    }
    val contentColor = when {
        isDone -> colors.textOnHeavy
        isClear -> colors.error
        isOperator || isBackspace -> colors.textSecondary
        else -> colors.textPrimary
    }
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun KeyboardEditText(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    inputType: Int,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    autoFocus: Boolean = false,
    accent: Color = SuishoujiColors.WarmOrange,
    onFocusChange: (Boolean) -> Unit = {}
) {
    val colors = LocalAppSkinTokens.current
    val currentOnValueChange = rememberUpdatedState(onValueChange)
    var focused by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = if (focused) accent else colors.textSecondary)
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (minLines > 1) 108.dp else 54.dp)
                .softLayerShadow(RoundedCornerShape(14.dp), elevation = if (focused) 6.dp else 4.dp, ambientAlpha = 0x08, spotAlpha = 0x12)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.entrySurface)
                .border(1.dp, if (focused) accent else colors.outline, RoundedCornerShape(14.dp)),
            factory = { context ->
                EditText(context).apply {
                    background = null
                    setTextColor(colors.textPrimary.toArgb())
                    setHintTextColor(colors.textSecondary.toArgb())
                    textSize = 15f
                    setPadding(16.dpToPx(context), 0, 16.dpToPx(context), 0)
                    this.inputType = inputType
                    this.minLines = minLines
                    this.maxLines = if (singleLine) 1 else 4
                    setSingleLine(singleLine)
                    gravity = if (singleLine) Gravity.CENTER_VERTICAL else Gravity.TOP
                    addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                            currentOnValueChange.value(s?.toString().orEmpty())
                        }
                        override fun afterTextChanged(s: Editable?) = Unit
                    })
                    setOnFocusChangeListener { view, hasFocus ->
                        focused = hasFocus
                        onFocusChange(hasFocus)
                        if (hasFocus) {
                            val inputMethodManager = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                            view.post { inputMethodManager.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT) }
                        }
                    }
                    if (autoFocus) {
                        postDelayed({
                            requestFocus()
                            val inputMethodManager = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                            inputMethodManager.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
                        }, 250)
                    }
                }
            },
            update = { editText ->
                if (editText.text.toString() != value) {
                    editText.setText(value)
                    editText.setSelection(editText.text.length)
                }
                editText.inputType = inputType
                editText.setTextColor(colors.textPrimary.toArgb())
                editText.setHintTextColor(colors.textSecondary.toArgb())
            }
        )
    }
}

private fun Int.dpToPx(context: Context): Int =
    (this * context.resources.displayMetrics.density).toInt()

internal const val EntryTypeTabsWidthFraction = 0.85f
internal val EntryTypeTabsFontSize = 12.5.sp

private fun regionMark(region: Region): String = when (region) {
    Region.CN -> "¥"
    Region.US -> "\$"
    Region.HK -> "HK"
}

private enum class EditSheet {
    CATEGORY,
    SOURCE,
    REGION,
    DATE
}

private enum class EditEntryType(val label: String, val eventType: EventType, val defaultMerchant: String) {
    EXPENSE("支出", EventType.EXPENSE, "手动消费"),
    INCOME("收入", EventType.INCOME, "手动收入"),
    BALANCE("余额", EventType.TRANSFER, "余额调整"),
    REFUND("退款", EventType.REFUND, "手动退款")
}

private fun EventType.toEditEntryType(): EditEntryType = when (this) {
    EventType.INCOME -> EditEntryType.INCOME
    EventType.TRANSFER, EventType.REPAYMENT -> EditEntryType.BALANCE
    EventType.REFUND -> EditEntryType.REFUND
    else -> EditEntryType.EXPENSE
}

private fun fallbackManagedCategoryGroups(): List<ManagedCategoryGroup> =
    CategoryCatalog.expenseL1Categories.map { l1 ->
        ManagedCategoryGroup(
            l1 = l1,
            label = l1.label,
            l2Options = CategoryCatalog.l2OptionsFor(l1).mapIndexed { index, name ->
                com.nanzhufeng.expensecapture.data.repository.ManagedL2Category(
                    key = "${l1.name}:$index",
                    name = name,
                    builtIn = true,
                    enabled = true
                )
            }
        )
    }

@Composable
private fun EntryTypeTabs(
    selected: EditEntryType,
    onSelect: (EditEntryType) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .fillMaxWidth(EntryTypeTabsWidthFraction)
                .clip(RoundedCornerShape(15.dp))
                .background(colors.entrySurface)
                .border(1.dp, colors.outline.copy(alpha = 0.70f), RoundedCornerShape(15.dp))
                .padding(2.dp)
        ) {
            EditEntryType.entries.forEach { type ->
            val active = selected == type
            val accent = type.accentColor(SuishoujiColors.WarmOrange)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(29.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) accent.copy(alpha = 0.15f) else Color.Transparent)
                    .border(1.dp, if (active) accent.copy(alpha = 0.28f) else Color.Transparent, RoundedCornerShape(14.dp))
                    .clickable { onSelect(type) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    type.label,
                    color = if (active) accent else colors.textSecondary.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = EntryTypeTabsFontSize,
                        lineHeight = 16.sp
                    ),
                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                )
            }
            }
        }
    }
}

@Composable
private fun EditFields(
    columnCount: Int,
    categorySummary: String,
    categoryAccent: Color,
    categoryMark: String,
    categoryIcon: FlatIconKind,
    source: SourceType,
    region: Region,
    selectedDate: String,
    onCategory: () -> Unit,
    onSource: () -> Unit,
    onRegion: () -> Unit,
    onDate: () -> Unit
) {
    @Composable
    fun CategoryField(modifier: Modifier = Modifier) {
        EditFieldRow(
            label = "分类",
            value = categorySummary,
            accent = categoryAccent,
            mark = categoryMark,
            iconKind = categoryIcon,
            onClick = onCategory,
            modifier = modifier
        )
    }

    @Composable
    fun SourceField(modifier: Modifier = Modifier) {
        EditFieldRow(
            label = "平台",
            value = source.displayLabel(),
            accent = sourceAccent(source),
            mark = sourceMark(source),
            iconKind = iconKindForSource(source),
            onClick = onSource,
            modifier = modifier
        )
    }

    @Composable
    fun RegionField(modifier: Modifier = Modifier) {
        EditFieldRow(
            label = "币种",
            value = regionDisplayName(region),
            accent = regionAccent(region),
            mark = regionMark(region),
            iconKind = iconKindForRegion(region),
            onClick = onRegion,
            modifier = modifier
        )
    }

    @Composable
    fun DateField(modifier: Modifier = Modifier) {
        EditFieldRow(
            label = "日期",
            value = selectedDate,
            accent = SuishoujiColors.MistBlue,
            mark = "日",
            iconKind = FlatIconKind.CALENDAR,
            onClick = onDate,
            modifier = modifier
        )
    }

    if (columnCount == ExpandedEditFieldColumnCount) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CategoryField(Modifier.weight(1f))
            SourceField(Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RegionField(Modifier.weight(1f))
            DateField(Modifier.weight(1f))
        }
    } else {
        CategoryField()
        SourceField()
        RegionField()
        DateField()
    }
}

@Composable
private fun InlineNoteField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    accent: Color,
    onFocusChange: (Boolean) -> Unit = {}
) {
    NativeFormTextField(
        label = label,
        value = value,
        onValueChange = onValueChange,
        accent = accent,
        labelWidth = 48.dp,
        onFocusChange = onFocusChange
    )
}

@Composable
private fun EditFieldRow(
    label: String,
    value: String,
    accent: Color,
    mark: String,
    iconKind: FlatIconKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            label,
            modifier = Modifier.width(48.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .softLayerShadow(RoundedCornerShape(14.dp), elevation = 3.dp, ambientAlpha = 0x05, spotAlpha = 0x0F)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.entrySurface)
                .border(1.dp, colors.outline.copy(alpha = 0.82f), RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            FlatIcon(kind = iconKind, color = accent, modifier = Modifier.size(28.dp))
            Text(
                value,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text("›", style = MaterialTheme.typography.titleMedium, color = colors.textSecondary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpenseCategoryPicker(
    category: L1Category,
    selectedL2: String,
    categoryGroups: List<ManagedCategoryGroup>,
    onCategory: (L1Category) -> Unit,
    onL2: (String) -> Unit,
    onManageCategories: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    val availableGroups = categoryGroups.ifEmpty { fallbackManagedCategoryGroups() }
    val availableL1 = availableGroups.map { it.l1 }
    val l2Options = availableGroups.firstOrNull { it.l1 == category }?.l2Options.orEmpty()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .background(colors.entryBackground)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                "支出分类",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onManageCategories) {
                Text("管理分类", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CategoryRail(
                items = availableL1,
                selected = category,
                label = { it.label },
                mark = { categoryMark(it) },
                accent = { categoryAccent(it) },
                onSelect = onCategory
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategorySelectionHeader(category = category, selectedL2 = selectedL2)
                CategoryOptionGrid(
                    items = l2Options.map { option ->
                        val item = option.name
                        val kind = iconKindForOption(item, item)
                        IconTileSpec(
                            label = item,
                            mark = l2Mark(item),
                            accent = iconPrimaryColor(kind, categoryAccent(category)),
                            selected = selectedL2 == item,
                            iconKind = kind,
                            onClick = { onL2(item) }
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun CategorySelectionHeader(category: L1Category, selectedL2: String) {
    val colors = LocalAppSkinTokens.current
    val accent = categoryAccent(category)
    val iconKind = iconKindForOption(category.label, categoryMark(category))
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .softLayerShadow(shape, elevation = 3.dp, ambientAlpha = 0x03, spotAlpha = 0x08)
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.98f),
                        accent.copy(alpha = 0.045f)
                    )
                ),
                shape = shape
            )
            .border(1.dp, Color.White.copy(alpha = 0.72f), shape)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.11f))
                .border(1.dp, Color.White.copy(alpha = 0.72f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            FlatIcon(kind = iconKind, color = accent, modifier = Modifier.size(18.dp))
        }
        Text(
            "${category.label} · $selectedL2",
            modifier = Modifier.weight(1f),
            fontSize = 12.sp,
            color = colors.textSecondary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class IconTileSpec(
    val label: String,
    val mark: String,
    val accent: Color,
    val selected: Boolean,
    val iconKind: FlatIconKind,
    val onClick: () -> Unit
)

@Composable
private fun FourColumnIconGrid(items: List<IconTileSpec>, columns: Int = 4) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items.chunked(columns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { item ->
                    IconOptionTile(
                        label = item.label,
                        mark = item.mark,
                        accent = item.accent,
                        selected = item.selected,
                        iconKind = item.iconKind,
                        modifier = Modifier.weight(1f),
                        onClick = item.onClick
                    )
                }
                repeat(columns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * 二级分类固定三列，一级导航更小、二级选项更醒目；短中文始终保持单行。
 */
@Composable
private fun CategoryOptionGrid(items: List<IconTileSpec>) {
    val columns = categoryGridColumnsFor(LocalDensity.current.fontScale)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.chunked(columns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems.forEach { item ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CategoryOptionTile(item = item)
                    }
                }
                repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CategoryOptionTile(item: IconTileSpec, modifier: Modifier = Modifier) {
    val colors = LocalAppSkinTokens.current
    val shape = RoundedCornerShape(14.dp)
    val accent = item.accent
    Column(
        modifier = modifier
            .size(82.dp)
            .softLayerShadow(
                shape,
                elevation = if (item.selected) 5.dp else 2.dp,
                ambientAlpha = if (item.selected) 0x04 else 0x02,
                spotAlpha = if (item.selected) 0x0C else 0x05
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.White.copy(alpha = 0.99f),
                        0.54f to colors.entrySurface,
                        1.00f to if (item.selected) accent.copy(alpha = 0.105f) else colors.entrySurface
                    )
                )
            )
            .border(
                1.dp,
                if (item.selected) accent.copy(alpha = 0.34f) else colors.outline.copy(alpha = 0.22f),
                shape
            )
            .clickable(onClick = item.onClick)
            .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .softLayerShadow(RoundedCornerShape(10.dp), elevation = 2.dp, ambientAlpha = 0x02, spotAlpha = 0x05)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.98f),
                            accent.copy(alpha = if (item.selected) 0.22f else 0.13f)
                        )
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.82f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            FlatIcon(kind = item.iconKind, color = accent, modifier = Modifier.size(21.dp))
        }
        Text(
            item.label,
            modifier = Modifier.fillMaxWidth(),
            fontSize = 12.sp,
            color = if (item.selected) accent else colors.textPrimary,
            fontWeight = if (item.selected) FontWeight.Bold else FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IncomeCategoryPicker(
    group: String,
    selectedL2: String,
    onGroup: (String) -> Unit,
    onL2: (String) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("收入分类", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategoryRail(
                items = CategoryCatalog.incomeGroups.keys.toList(),
                selected = group,
                label = { it },
                mark = { "收" },
                accent = { categoryAccent(L1Category.INCOME) },
                onSelect = onGroup
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                CategoryCatalog.incomeGroups[group].orEmpty().forEach { item ->
                    IconOptionTile(
                        label = item,
                        mark = l2Mark(item),
                        accent = categoryAccent(L1Category.INCOME),
                        selected = selectedL2 == item,
                        iconKind = iconKindForIncome(item),
                        onClick = { onL2(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SourcePicker(
    source: SourceType,
    onSource: (SourceType) -> Unit
) {
    val options = listOf(
        SourceType.MANUAL,
        SourceType.WECHAT_PAY,
        SourceType.ALIPAY,
        SourceType.BANK_CARD,
        SourceType.CREDIT_CARD,
        SourceType.JD_BAITIAO,
        SourceType.MEITUAN_MONTHLY_PAY,
        SourceType.TAOBAO,
        SourceType.PINDUODUO,
        SourceType.CSV,
        SourceType.IMAGE
    )
    IconTileSheetGrid(
        title = "平台",
        items = options.map { item ->
            IconTileSpec(
                label = item.displayLabel(),
                mark = sourceMark(item),
                accent = sourceAccent(item),
                selected = source == item,
                iconKind = iconKindForSource(item),
                onClick = { onSource(item) }
            )
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RegionPicker(
    region: Region,
    onRegion: (Region) -> Unit
) {
    SheetOptionGrid(title = "币种") {
        Region.entries.forEach { item ->
            IconOptionTile(
                label = regionDisplayName(item),
                mark = regionMark(item),
                accent = regionAccent(item),
                selected = region == item,
                iconKind = iconKindForRegion(item),
                onClick = { onRegion(item) }
            )
        }
    }
}

@Composable
private fun DatePickerSheet(
    value: String,
    accent: Color,
    onValueChange: (String) -> Unit,
    onTimeValueChange: (String) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    val datePickerColors = appDatePickerColors()
    val datePickerState = rememberAppDatePickerState()
    val selectedDateTime = LedgerEditDateTime.parseDisplay(value)
    val selected = selectedDateTime?.toLocalDate() ?: LocalDate.now()
    val selectedTime = selectedDateTime?.toLocalTime() ?: LocalTime.now().withSecond(0).withNano(0)
    AppDatePickerHost(datePickerState, datePickerColors)
    fun openSystemPicker() {
        datePickerState.showAppDatePicker(selected) { year, month, day ->
            onValueChange(LedgerEditDateTime.withDatePreservingTime(value, LocalDate.of(year, month + 1, day)))
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("日期", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(accent.copy(alpha = 0.10f))
                .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FlatIcon(kind = FlatIconKind.CALENDAR, color = accent, modifier = Modifier.size(24.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(value, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                Text("${selected.year}年${selected.monthValue}月${selected.dayOfMonth}日 ${selectedTime.format(DateTimeFormatter.ofPattern("HH:mm:ss"))}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
        }
        TimeWheelPicker(
            time = selectedTime,
            accent = accent,
            onTimeChange = { nextTime ->
                val formatted = nextTime.format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                LedgerEditDateTime.withTimePreservingDate(value, formatted)?.let(onTimeValueChange)
            }
        )
        val today = LocalDate.now()
        FourColumnIconGrid(
            items = listOf(
                "今天" to today,
                "昨天" to today.minusDays(1),
                "前天" to today.minusDays(2),
                "本月1日" to today.withDayOfMonth(1)
            ).map { (label, date) ->
                val text = LedgerEditDateTime.withDatePreservingTime(value, date)
                IconTileSpec(
                    label = label,
                    mark = "日",
                    accent = accent,
                    selected = value == text,
                    iconKind = FlatIconKind.CALENDAR,
                    onClick = { onValueChange(text) }
                )
            }
        )
        Button(
            onClick = { openSystemPicker() },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent)
        ) {
            Text(
                "打开完整日期选择",
                color = accessibleContentColor(
                    background = accent,
                    lightCandidate = colors.textOnHeavy,
                    darkCandidate = colors.textPrimary
                ),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
internal fun TimeWheelPicker(
    time: LocalTime,
    accent: Color,
    onTimeChange: (LocalTime) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "时间",
            style = MaterialTheme.typography.labelLarge,
            color = colors.textSecondary,
            fontWeight = FontWeight.SemiBold
        )
        val wheelShape = RoundedCornerShape(20.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(TimeWheelViewportHeight)
                .clip(wheelShape)
                .background(colors.entrySurface)
                .border(1.dp, colors.textPrimary.copy(alpha = 0.08f), wheelShape)
        ) {
            TimeWheelSelectionBand(
                accent = accent,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TimeWheelColumn(
                    label = "时",
                    value = time.hour,
                    range = 0..23,
                    textColor = colors.textPrimary,
                    secondaryTextColor = colors.textSecondary,
                    accent = accent,
                    onValueChange = { onTimeChange(time.withHour(it)) },
                    modifier = Modifier.weight(1f)
                )
                TimeWheelColumn(
                    label = "分",
                    value = time.minute,
                    range = 0..59,
                    textColor = colors.textPrimary,
                    secondaryTextColor = colors.textSecondary,
                    accent = accent,
                    onValueChange = { onTimeChange(time.withMinute(it)) },
                    modifier = Modifier.weight(1f)
                )
                TimeWheelColumn(
                    label = "秒",
                    value = time.second,
                    range = 0..59,
                    textColor = colors.textPrimary,
                    secondaryTextColor = colors.textSecondary,
                    accent = accent,
                    onValueChange = { onTimeChange(time.withSecond(it)) },
                    modifier = Modifier.weight(1f)
                )
            }
            TimeWheelEdgeFade(
                surface = colors.entrySurface,
                top = true,
                modifier = Modifier.align(Alignment.TopCenter)
            )
            TimeWheelEdgeFade(
                surface = colors.entrySurface,
                top = false,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun TimeWheelSelectionBand(
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(TimeWheelItemHeight)
            .clip(RoundedCornerShape(13.dp))
            .background(accent.copy(alpha = 0.075f))
            .border(1.dp, accent.copy(alpha = 0.14f), RoundedCornerShape(13.dp))
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimeWheelColumn(
    label: String,
    value: Int,
    range: IntRange,
    textColor: Color,
    secondaryTextColor: Color,
    accent: Color,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val itemCount = range.count()
    val initialValue = remember(range.first, range.last) { value }
    val initialIndex = remember(range.first, range.last, initialValue) {
        val middle = TimeWheelVirtualItemCount / 2
        middle - middle % itemCount + (initialValue - range.first)
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val haptics = rememberAppHapticFeedback()
    var lastCenteredIndex by remember { mutableStateOf(initialIndex) }

    LaunchedEffect(listState, range.first, range.last) {
        snapshotFlow { listState.isScrollInProgress to listState.centeredTimeWheelIndex() }
            .distinctUntilChanged()
            .collect { (isScrolling, centeredIndex) ->
                if (centeredIndex == null) return@collect
                if (!isScrolling) {
                    lastCenteredIndex = centeredIndex
                    return@collect
                }
                if (centeredIndex != lastCenteredIndex) {
                    lastCenteredIndex = centeredIndex
                    val nextValue = range.first + centeredIndex % itemCount
                    if (nextValue != currentValue) {
                        haptics.perform(AppHapticEvent.SNAP)
                        currentOnValueChange(nextValue)
                    }
                }
            }
    }

    LazyColumn(
        state = listState,
        flingBehavior = flingBehavior,
        contentPadding = PaddingValues(vertical = TimeWheelContentPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .height(TimeWheelViewportHeight)
            .semantics { stateDescription = "$label ${value.toString().padStart(2, '0')}" }
    ) {
        items(count = TimeWheelVirtualItemCount) { index ->
            val itemInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
            val viewportCenter = (
                listState.layoutInfo.viewportStartOffset + listState.layoutInfo.viewportEndOffset
                ) / 2f
            val distance = itemInfo?.let { info ->
                abs(info.offset + info.size / 2f - viewportCenter) / info.size.coerceAtLeast(1)
            } ?: 2f
            val proximity = (1f - distance).coerceIn(0f, 1f)
            val selected = proximity > 0.62f
            val itemAlpha = 0.24f + 0.76f * proximity
            val itemScale = 0.86f + 0.14f * proximity
            val displayedValue = range.first + index % itemCount

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(TimeWheelItemHeight)
                    .graphicsLayer {
                        alpha = itemAlpha
                        scaleX = itemScale
                        scaleY = itemScale
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayedValue.toString().padStart(2, '0'),
                    color = if (selected) textColor else secondaryTextColor,
                    fontSize = if (selected) 21.sp else 16.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                )
                if (selected) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = label,
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeWheelEdgeFade(
    surface: Color,
    top: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = if (top) {
        listOf(surface, surface.copy(alpha = 0f))
    } else {
        listOf(surface.copy(alpha = 0f), surface)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .background(Brush.verticalGradient(colors))
    )
}

private fun androidx.compose.foundation.lazy.LazyListState.centeredTimeWheelIndex(): Int? {
    val info = layoutInfo
    val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2f
    return info.visibleItemsInfo.minByOrNull { item ->
        abs(item.offset + item.size / 2f - viewportCenter)
    }?.index
}

private const val TimeWheelVirtualItemCount = 120_000
private val TimeWheelViewportHeight = 138.dp
private val TimeWheelItemHeight = 44.dp
private val TimeWheelContentPadding = (TimeWheelViewportHeight - TimeWheelItemHeight) / 2

enum class FlatIconKind {
    FOOD,
    BREAKFAST,
    MEAL,
    DRINK,
    FRUIT,
    GROUP_MEAL,
    TRANSPORT,
    CAR,
    TRAIN,
    PLANE,
    FUEL,
    BIKE,
    HOME,
    WATER,
    REPAIR,
    SOFA,
    SHOPPING_BAG,
    DEVICE,
    BOTTLE,
    BOX,
    MEMBERSHIP,
    AI_KNOT,
    CHATGPT,
    CLAUDE,
    APPLE,
    MUSIC,
    PLANET,
    JD_BAG,
    ENTERTAINMENT,
    GAME,
    MOVIE,
    TRAVEL,
    BOOK,
    COURSE,
    CERTIFICATE,
    REFERENCE,
    STUDY_TOOL,
    TOOL,
    SOCIAL,
    GIFT,
    HEALTH,
    MEDICINE,
    SHIELD,
    DONATION,
    INCOME_WORK,
    INCOME_INVEST,
    INCOME_INTEREST,
    LUCK,
    MANUAL_PEN,
    WECHAT,
    ALIPAY,
    BANK_CARD,
    CREDIT_CARD,
    MEITUAN,
    TAOBAO,
    PINDUODUO,
    TABLE_FILE,
    CURRENCY_CNY,
    CURRENCY_USD,
    CURRENCY_HKD,
    CALENDAR,
    STATS_ALL,
    STATS_TODAY,
    STATS_WEEK,
    STATS_YEAR,
    OTHER
}

enum class SelectionIconKey {
    ALL,
    TODAY,
    WEEK,
    MONTH,
    YEAR,
    QUARTER,
    DAY,
    CUSTOM,
    CATEGORY,
    MERCHANT,
    PLATFORM,
    CURRENCY,
    PIE,
    BAR
}

fun iconKindForSelection(key: SelectionIconKey): FlatIconKind = when (key) {
    SelectionIconKey.ALL -> FlatIconKind.STATS_ALL
    SelectionIconKey.TODAY, SelectionIconKey.DAY -> FlatIconKind.STATS_TODAY
    SelectionIconKey.WEEK -> FlatIconKind.STATS_WEEK
    SelectionIconKey.MONTH, SelectionIconKey.CUSTOM -> FlatIconKind.CALENDAR
    SelectionIconKey.YEAR -> FlatIconKind.STATS_YEAR
    SelectionIconKey.QUARTER, SelectionIconKey.PIE -> FlatIconKind.STATS_YEAR
    SelectionIconKey.CATEGORY -> FlatIconKind.BOX
    SelectionIconKey.MERCHANT -> FlatIconKind.SHOPPING_BAG
    SelectionIconKey.PLATFORM -> FlatIconKind.AI_KNOT
    SelectionIconKey.CURRENCY -> FlatIconKind.CURRENCY_CNY
    SelectionIconKey.BAR -> FlatIconKind.STATS_WEEK
}

@Composable
fun FlatIcon(
    kind: FlatIconKind,
    color: Color,
    modifier: Modifier = Modifier,
    useIntrinsicPalette: Boolean = true
) {
    val iconScale = LocalAppIconScale.current
    Canvas(
        modifier = modifier.graphicsLayer {
            scaleX = iconScale
            scaleY = iconScale
        }
    ) {
        val unit = size.minDimension
        val sw = (unit * 0.085f).coerceAtLeast(1.3f)
        val thin = (unit * 0.055f).coerceAtLeast(1f)
        val c = center
        val color = if (useIntrinsicPalette) iconPrimaryColor(kind, color) else color
        val secondary = if (useIntrinsicPalette) iconSecondaryColor(kind, color) else color.copy(alpha = 0.72f)
        val soft = secondary.copy(alpha = 0.24f)
        val pale = color.copy(alpha = 0.10f)

        fun roundedRect(left: Float, top: Float, width: Float, height: Float, radius: Float, fill: Color = pale) {
            drawRoundRect(
                color = fill,
                topLeft = Offset(left, top),
                size = Size(width, height),
                cornerRadius = CornerRadius(radius, radius)
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(width, height),
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(width = thin)
            )
        }

        fun sparkle(cx: Float, cy: Float, r: Float) {
            drawLine(color, Offset(cx, cy - r), Offset(cx, cy + r), strokeWidth = thin, cap = StrokeCap.Round)
            drawLine(color, Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = thin, cap = StrokeCap.Round)
        }

        drawCircle(secondary.copy(alpha = 0.12f), unit * 0.18f, Offset(unit * 0.68f, unit * 0.31f))
        when (kind) {
            FlatIconKind.FOOD -> {
                drawCircle(soft, unit * 0.33f, c)
                drawArc(color, 20f, 140f, false, Offset(unit * 0.18f, unit * 0.25f), Size(unit * 0.64f, unit * 0.55f), style = Stroke(sw, cap = StrokeCap.Round))
                drawLine(color, Offset(unit * 0.25f, unit * 0.74f), Offset(unit * 0.75f, unit * 0.74f), sw, cap = StrokeCap.Round)
            }
            FlatIconKind.BREAKFAST -> {
                drawCircle(soft, unit * 0.15f, Offset(unit * 0.35f, unit * 0.32f))
                repeat(6) { i ->
                    val rad = Math.toRadians((i * 60).toDouble())
                    drawLine(
                        color,
                        Offset(unit * 0.35f + kotlin.math.cos(rad).toFloat() * unit * 0.19f, unit * 0.32f + kotlin.math.sin(rad).toFloat() * unit * 0.19f),
                        Offset(unit * 0.35f + kotlin.math.cos(rad).toFloat() * unit * 0.25f, unit * 0.32f + kotlin.math.sin(rad).toFloat() * unit * 0.25f),
                        thin,
                        cap = StrokeCap.Round
                    )
                }
                roundedRect(unit * 0.32f, unit * 0.56f, unit * 0.42f, unit * 0.16f, unit * 0.08f)
            }
            FlatIconKind.MEAL -> {
                drawCircle(soft, unit * 0.22f, c)
                drawCircle(color, unit * 0.24f, c, style = Stroke(thin))
                drawLine(color, Offset(unit * 0.24f, unit * 0.24f), Offset(unit * 0.24f, unit * 0.78f), thin, cap = StrokeCap.Round)
                drawLine(color, Offset(unit * 0.76f, unit * 0.24f), Offset(unit * 0.76f, unit * 0.78f), thin, cap = StrokeCap.Round)
                drawLine(color, Offset(unit * 0.20f, unit * 0.34f), Offset(unit * 0.28f, unit * 0.34f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.DRINK -> {
                roundedRect(unit * 0.30f, unit * 0.34f, unit * 0.38f, unit * 0.44f, unit * 0.09f)
                drawLine(color, Offset(unit * 0.58f, unit * 0.30f), Offset(unit * 0.72f, unit * 0.18f), thin, cap = StrokeCap.Round)
                drawLine(color.copy(alpha = 0.55f), Offset(unit * 0.36f, unit * 0.50f), Offset(unit * 0.62f, unit * 0.50f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.FRUIT -> {
                drawCircle(soft, unit * 0.18f, Offset(unit * 0.42f, unit * 0.58f))
                drawCircle(soft, unit * 0.18f, Offset(unit * 0.60f, unit * 0.58f))
                drawCircle(color.copy(alpha = 0.25f), unit * 0.08f, Offset(unit * 0.55f, unit * 0.36f))
                drawLine(color, Offset(unit * 0.51f, unit * 0.42f), Offset(unit * 0.57f, unit * 0.30f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.GROUP_MEAL -> {
                roundedRect(unit * 0.26f, unit * 0.42f, unit * 0.48f, unit * 0.24f, unit * 0.10f)
                drawCircle(soft, unit * 0.08f, Offset(unit * 0.27f, unit * 0.30f))
                drawCircle(soft, unit * 0.08f, Offset(unit * 0.73f, unit * 0.30f))
                drawCircle(soft, unit * 0.08f, Offset(unit * 0.50f, unit * 0.26f))
            }
            FlatIconKind.TRANSPORT, FlatIconKind.CAR -> {
                roundedRect(unit * 0.20f, unit * 0.42f, unit * 0.60f, unit * 0.24f, unit * 0.10f)
                drawLine(color, Offset(unit * 0.33f, unit * 0.42f), Offset(unit * 0.42f, unit * 0.28f), thin, cap = StrokeCap.Round)
                drawLine(color, Offset(unit * 0.42f, unit * 0.28f), Offset(unit * 0.62f, unit * 0.28f), thin, cap = StrokeCap.Round)
                drawCircle(color, unit * 0.055f, Offset(unit * 0.34f, unit * 0.70f))
                drawCircle(color, unit * 0.055f, Offset(unit * 0.66f, unit * 0.70f))
            }
            FlatIconKind.TRAIN -> {
                roundedRect(unit * 0.28f, unit * 0.20f, unit * 0.44f, unit * 0.56f, unit * 0.10f)
                drawLine(color, Offset(unit * 0.36f, unit * 0.38f), Offset(unit * 0.64f, unit * 0.38f), thin, cap = StrokeCap.Round)
                drawLine(color, Offset(unit * 0.40f, unit * 0.84f), Offset(unit * 0.50f, unit * 0.74f), thin, cap = StrokeCap.Round)
                drawLine(color, Offset(unit * 0.60f, unit * 0.84f), Offset(unit * 0.50f, unit * 0.74f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.PLANE -> {
                val path = Path().apply {
                    moveTo(unit * 0.18f, unit * 0.56f)
                    lineTo(unit * 0.82f, unit * 0.28f)
                    lineTo(unit * 0.64f, unit * 0.62f)
                    lineTo(unit * 0.74f, unit * 0.78f)
                    lineTo(unit * 0.50f, unit * 0.66f)
                    lineTo(unit * 0.30f, unit * 0.78f)
                    close()
                }
                drawPath(path, soft)
                drawPath(path, color, style = Stroke(thin, cap = StrokeCap.Round))
            }
            FlatIconKind.FUEL -> {
                roundedRect(unit * 0.28f, unit * 0.24f, unit * 0.32f, unit * 0.52f, unit * 0.08f)
                drawLine(color, Offset(unit * 0.60f, unit * 0.34f), Offset(unit * 0.76f, unit * 0.46f), thin, cap = StrokeCap.Round)
                drawLine(color, Offset(unit * 0.76f, unit * 0.46f), Offset(unit * 0.76f, unit * 0.72f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.BIKE -> {
                drawCircle(color, unit * 0.14f, Offset(unit * 0.32f, unit * 0.66f), style = Stroke(thin))
                drawCircle(color, unit * 0.14f, Offset(unit * 0.70f, unit * 0.66f), style = Stroke(thin))
                drawLine(color, Offset(unit * 0.32f, unit * 0.66f), Offset(unit * 0.48f, unit * 0.46f), thin)
                drawLine(color, Offset(unit * 0.48f, unit * 0.46f), Offset(unit * 0.70f, unit * 0.66f), thin)
                drawLine(color, Offset(unit * 0.48f, unit * 0.46f), Offset(unit * 0.58f, unit * 0.66f), thin)
            }
            FlatIconKind.HOME -> {
                val roof = Path().apply {
                    moveTo(unit * 0.18f, unit * 0.48f)
                    lineTo(unit * 0.50f, unit * 0.20f)
                    lineTo(unit * 0.82f, unit * 0.48f)
                }
                drawPath(roof, color, style = Stroke(sw, cap = StrokeCap.Round))
                roundedRect(unit * 0.30f, unit * 0.46f, unit * 0.40f, unit * 0.32f, unit * 0.06f)
            }
            FlatIconKind.WATER -> {
                val drop = Path().apply {
                    moveTo(unit * 0.50f, unit * 0.18f)
                    cubicTo(unit * 0.25f, unit * 0.48f, unit * 0.28f, unit * 0.78f, unit * 0.50f, unit * 0.82f)
                    cubicTo(unit * 0.72f, unit * 0.78f, unit * 0.75f, unit * 0.48f, unit * 0.50f, unit * 0.18f)
                }
                drawPath(drop, soft)
                drawPath(drop, color, style = Stroke(thin))
            }
            FlatIconKind.REPAIR -> {
                drawLine(color, Offset(unit * 0.25f, unit * 0.75f), Offset(unit * 0.72f, unit * 0.28f), sw, cap = StrokeCap.Round)
                drawCircle(soft, unit * 0.12f, Offset(unit * 0.72f, unit * 0.28f))
            }
            FlatIconKind.SOFA -> {
                roundedRect(unit * 0.22f, unit * 0.46f, unit * 0.56f, unit * 0.22f, unit * 0.10f)
                drawLine(color, Offset(unit * 0.30f, unit * 0.72f), Offset(unit * 0.30f, unit * 0.80f), thin)
                drawLine(color, Offset(unit * 0.70f, unit * 0.72f), Offset(unit * 0.70f, unit * 0.80f), thin)
            }
            FlatIconKind.SHOPPING_BAG, FlatIconKind.JD_BAG -> {
                roundedRect(unit * 0.28f, unit * 0.34f, unit * 0.44f, unit * 0.46f, unit * 0.08f)
                drawArc(color, 200f, 140f, false, Offset(unit * 0.36f, unit * 0.18f), Size(unit * 0.28f, unit * 0.28f), style = Stroke(thin, cap = StrokeCap.Round))
                if (kind == FlatIconKind.JD_BAG) drawLine(color, Offset(unit * 0.40f, unit * 0.58f), Offset(unit * 0.60f, unit * 0.58f), sw, cap = StrokeCap.Round)
            }
            FlatIconKind.DEVICE -> {
                roundedRect(unit * 0.30f, unit * 0.18f, unit * 0.40f, unit * 0.64f, unit * 0.08f)
                drawLine(color.copy(alpha = 0.60f), Offset(unit * 0.42f, unit * 0.72f), Offset(unit * 0.58f, unit * 0.72f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.BOTTLE -> {
                roundedRect(unit * 0.38f, unit * 0.26f, unit * 0.24f, unit * 0.54f, unit * 0.08f)
                drawLine(color, Offset(unit * 0.42f, unit * 0.22f), Offset(unit * 0.58f, unit * 0.22f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.BOX -> {
                val path = Path().apply {
                    moveTo(unit * 0.50f, unit * 0.18f)
                    lineTo(unit * 0.78f, unit * 0.34f)
                    lineTo(unit * 0.78f, unit * 0.66f)
                    lineTo(unit * 0.50f, unit * 0.82f)
                    lineTo(unit * 0.22f, unit * 0.66f)
                    lineTo(unit * 0.22f, unit * 0.34f)
                    close()
                }
                drawPath(path, soft)
                drawPath(path, color, style = Stroke(thin))
                drawLine(color, Offset(unit * 0.50f, unit * 0.18f), Offset(unit * 0.50f, unit * 0.50f), thin)
            }
            FlatIconKind.MEMBERSHIP, FlatIconKind.AI_KNOT -> {
                listOf(
                    Offset(unit * 0.50f, unit * 0.20f),
                    Offset(unit * 0.76f, unit * 0.50f),
                    Offset(unit * 0.50f, unit * 0.80f),
                    Offset(unit * 0.24f, unit * 0.50f)
                ).forEach { node ->
                    drawLine(color.copy(alpha = 0.75f), c, node, thin, cap = StrokeCap.Round)
                    drawCircle(soft, unit * 0.10f, node)
                    drawCircle(color, unit * 0.035f, node)
                }
                drawCircle(color.copy(alpha = 0.22f), unit * 0.10f, c)
            }
            FlatIconKind.CHATGPT -> {
                val nodes = listOf(0f, 60f, 120f, 180f, 240f, 300f).map { deg ->
                    val rad = Math.toRadians(deg.toDouble())
                    Offset(c.x + kotlin.math.cos(rad).toFloat() * unit * 0.24f, c.y + kotlin.math.sin(rad).toFloat() * unit * 0.24f)
                }
                nodes.forEachIndexed { index, node ->
                    drawLine(color.copy(alpha = 0.72f), node, nodes[(index + 1) % nodes.size], thin, cap = StrokeCap.Round)
                    drawCircle(soft, unit * 0.085f, node)
                }
                drawCircle(color, unit * 0.055f, c)
            }
            FlatIconKind.CLAUDE -> {
                drawCircle(soft, unit * 0.17f, c)
                repeat(8) { i ->
                    val rad = Math.toRadians((i * 45).toDouble())
                    drawLine(
                        color,
                        Offset(c.x + kotlin.math.cos(rad).toFloat() * unit * 0.24f, c.y + kotlin.math.sin(rad).toFloat() * unit * 0.24f),
                        Offset(c.x + kotlin.math.cos(rad).toFloat() * unit * 0.36f, c.y + kotlin.math.sin(rad).toFloat() * unit * 0.36f),
                        thin,
                        cap = StrokeCap.Round
                    )
                }
            }
            FlatIconKind.APPLE -> {
                drawCircle(color.copy(alpha = 0.24f), unit * 0.22f, Offset(unit * 0.46f, unit * 0.58f))
                drawCircle(color.copy(alpha = 0.30f), unit * 0.20f, Offset(unit * 0.60f, unit * 0.58f))
                drawCircle(Color.White.copy(alpha = 0.96f), unit * 0.085f, Offset(unit * 0.72f, unit * 0.47f))
                drawArc(color, 210f, 125f, false, Offset(unit * 0.50f, unit * 0.22f), Size(unit * 0.22f, unit * 0.18f), style = Stroke(thin, cap = StrokeCap.Round))
                drawCircle(secondary.copy(alpha = 0.44f), unit * 0.06f, Offset(unit * 0.47f, unit * 0.42f))
            }
            FlatIconKind.MUSIC -> {
                drawLine(color, Offset(unit * 0.62f, unit * 0.20f), Offset(unit * 0.62f, unit * 0.64f), sw, cap = StrokeCap.Round)
                drawLine(color, Offset(unit * 0.62f, unit * 0.20f), Offset(unit * 0.76f, unit * 0.28f), sw, cap = StrokeCap.Round)
                drawCircle(soft, unit * 0.13f, Offset(unit * 0.44f, unit * 0.68f))
            }
            FlatIconKind.PLANET -> {
                drawCircle(soft, unit * 0.20f, c)
                drawArc(color, 160f, 220f, false, Offset(unit * 0.18f, unit * 0.36f), Size(unit * 0.64f, unit * 0.32f), style = Stroke(thin, cap = StrokeCap.Round))
                sparkle(unit * 0.74f, unit * 0.28f, unit * 0.07f)
            }
            FlatIconKind.ENTERTAINMENT -> {
                drawCircle(soft, unit * 0.23f, c)
                drawCircle(color, unit * 0.035f, Offset(unit * 0.40f, unit * 0.45f))
                drawCircle(color, unit * 0.035f, Offset(unit * 0.60f, unit * 0.45f))
                drawArc(color, 25f, 130f, false, Offset(unit * 0.35f, unit * 0.45f), Size(unit * 0.30f, unit * 0.25f), style = Stroke(thin, cap = StrokeCap.Round))
            }
            FlatIconKind.GAME -> {
                roundedRect(unit * 0.22f, unit * 0.40f, unit * 0.56f, unit * 0.28f, unit * 0.13f)
                drawLine(color, Offset(unit * 0.34f, unit * 0.54f), Offset(unit * 0.46f, unit * 0.54f), thin, cap = StrokeCap.Round)
                drawLine(color, Offset(unit * 0.40f, unit * 0.48f), Offset(unit * 0.40f, unit * 0.60f), thin, cap = StrokeCap.Round)
                drawCircle(color, unit * 0.035f, Offset(unit * 0.63f, unit * 0.50f))
                drawCircle(color, unit * 0.035f, Offset(unit * 0.70f, unit * 0.58f))
            }
            FlatIconKind.MOVIE -> {
                roundedRect(unit * 0.23f, unit * 0.28f, unit * 0.54f, unit * 0.44f, unit * 0.08f)
                repeat(3) { i -> drawLine(color, Offset(unit * (0.30f + i * 0.16f), unit * 0.28f), Offset(unit * (0.38f + i * 0.16f), unit * 0.42f), thin) }
            }
            FlatIconKind.TRAVEL -> {
                roundedRect(unit * 0.30f, unit * 0.34f, unit * 0.40f, unit * 0.42f, unit * 0.08f)
                drawArc(color, 190f, 160f, false, Offset(unit * 0.38f, unit * 0.18f), Size(unit * 0.24f, unit * 0.24f), style = Stroke(thin, cap = StrokeCap.Round))
            }
            FlatIconKind.BOOK -> {
                roundedRect(unit * 0.24f, unit * 0.24f, unit * 0.24f, unit * 0.52f, unit * 0.05f)
                roundedRect(unit * 0.52f, unit * 0.24f, unit * 0.24f, unit * 0.52f, unit * 0.05f)
            }
            FlatIconKind.COURSE -> {
                roundedRect(unit * 0.20f, unit * 0.34f, unit * 0.60f, unit * 0.38f, unit * 0.07f)
                drawPath(
                    Path().apply {
                        moveTo(unit * 0.50f, unit * 0.16f)
                        lineTo(unit * 0.80f, unit * 0.30f)
                        lineTo(unit * 0.50f, unit * 0.44f)
                        lineTo(unit * 0.20f, unit * 0.30f)
                        close()
                    },
                    color.copy(alpha = 0.25f)
                )
                drawLine(color, Offset(unit * 0.64f, unit * 0.36f), Offset(unit * 0.64f, unit * 0.70f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.CERTIFICATE -> {
                roundedRect(unit * 0.28f, unit * 0.20f, unit * 0.44f, unit * 0.56f, unit * 0.08f)
                drawCircle(color.copy(alpha = 0.26f), unit * 0.10f, Offset(unit * 0.50f, unit * 0.42f))
                drawLine(color, Offset(unit * 0.38f, unit * 0.62f), Offset(unit * 0.62f, unit * 0.62f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.REFERENCE -> {
                roundedRect(unit * 0.28f, unit * 0.18f, unit * 0.44f, unit * 0.64f, unit * 0.08f)
                drawLine(color, Offset(unit * 0.38f, unit * 0.38f), Offset(unit * 0.62f, unit * 0.38f), thin, cap = StrokeCap.Round)
                drawLine(color, Offset(unit * 0.38f, unit * 0.50f), Offset(unit * 0.62f, unit * 0.50f), thin, cap = StrokeCap.Round)
                sparkle(unit * 0.68f, unit * 0.68f, unit * 0.09f)
            }
            FlatIconKind.STUDY_TOOL -> {
                drawLine(color, Offset(unit * 0.28f, unit * 0.70f), Offset(unit * 0.68f, unit * 0.30f), sw, cap = StrokeCap.Round)
                drawLine(secondary, Offset(unit * 0.22f, unit * 0.78f), Offset(unit * 0.44f, unit * 0.78f), thin, cap = StrokeCap.Round)
                drawLine(secondary, Offset(unit * 0.70f, unit * 0.26f), Offset(unit * 0.78f, unit * 0.34f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.TOOL -> {
                drawLine(color, Offset(unit * 0.25f, unit * 0.72f), Offset(unit * 0.70f, unit * 0.27f), sw, cap = StrokeCap.Round)
                drawCircle(soft, unit * 0.12f, Offset(unit * 0.32f, unit * 0.65f))
            }
            FlatIconKind.SOCIAL -> {
                drawCircle(soft, unit * 0.13f, Offset(unit * 0.38f, unit * 0.42f))
                drawCircle(soft, unit * 0.13f, Offset(unit * 0.62f, unit * 0.42f))
                drawArc(color, 200f, 140f, false, Offset(unit * 0.30f, unit * 0.48f), Size(unit * 0.40f, unit * 0.32f), style = Stroke(thin, cap = StrokeCap.Round))
            }
            FlatIconKind.GIFT -> {
                roundedRect(unit * 0.24f, unit * 0.42f, unit * 0.52f, unit * 0.34f, unit * 0.06f)
                drawLine(color, Offset(unit * 0.50f, unit * 0.42f), Offset(unit * 0.50f, unit * 0.76f), thin)
                drawLine(color, Offset(unit * 0.24f, unit * 0.54f), Offset(unit * 0.76f, unit * 0.54f), thin)
                drawCircle(soft, unit * 0.08f, Offset(unit * 0.40f, unit * 0.34f))
                drawCircle(soft, unit * 0.08f, Offset(unit * 0.60f, unit * 0.34f))
            }
            FlatIconKind.HEALTH -> {
                drawLine(color, Offset(unit * 0.50f, unit * 0.24f), Offset(unit * 0.50f, unit * 0.76f), sw, cap = StrokeCap.Round)
                drawLine(color, Offset(unit * 0.24f, unit * 0.50f), Offset(unit * 0.76f, unit * 0.50f), sw, cap = StrokeCap.Round)
                drawCircle(soft, unit * 0.28f, c)
            }
            FlatIconKind.MEDICINE -> {
                drawRoundRect(color = soft, topLeft = Offset(unit * 0.25f, unit * 0.42f), size = Size(unit * 0.50f, unit * 0.20f), cornerRadius = CornerRadius(unit * 0.10f, unit * 0.10f))
                drawLine(color, Offset(unit * 0.32f, unit * 0.62f), Offset(unit * 0.68f, unit * 0.42f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.SHIELD -> {
                val path = Path().apply {
                    moveTo(unit * 0.50f, unit * 0.18f)
                    lineTo(unit * 0.76f, unit * 0.30f)
                    cubicTo(unit * 0.72f, unit * 0.62f, unit * 0.64f, unit * 0.76f, unit * 0.50f, unit * 0.84f)
                    cubicTo(unit * 0.36f, unit * 0.76f, unit * 0.28f, unit * 0.62f, unit * 0.24f, unit * 0.30f)
                    close()
                }
                drawPath(path, soft)
                drawPath(path, color, style = Stroke(thin))
            }
            FlatIconKind.DONATION -> {
                drawCircle(soft, unit * 0.15f, Offset(unit * 0.40f, unit * 0.45f))
                drawCircle(soft, unit * 0.15f, Offset(unit * 0.60f, unit * 0.45f))
                drawLine(color, Offset(unit * 0.30f, unit * 0.66f), Offset(unit * 0.70f, unit * 0.66f), sw, cap = StrokeCap.Round)
            }
            FlatIconKind.INCOME_WORK -> {
                roundedRect(unit * 0.24f, unit * 0.36f, unit * 0.52f, unit * 0.34f, unit * 0.07f)
                drawArc(color, 180f, 180f, false, Offset(unit * 0.40f, unit * 0.22f), Size(unit * 0.20f, unit * 0.18f), style = Stroke(thin))
            }
            FlatIconKind.INCOME_INVEST -> {
                drawLine(color, Offset(unit * 0.24f, unit * 0.72f), Offset(unit * 0.42f, unit * 0.56f), sw, cap = StrokeCap.Round)
                drawLine(color, Offset(unit * 0.42f, unit * 0.56f), Offset(unit * 0.55f, unit * 0.62f), sw, cap = StrokeCap.Round)
                drawLine(color, Offset(unit * 0.55f, unit * 0.62f), Offset(unit * 0.78f, unit * 0.34f), sw, cap = StrokeCap.Round)
            }
            FlatIconKind.INCOME_INTEREST -> {
                drawCircle(soft, unit * 0.22f, Offset(unit * 0.42f, unit * 0.48f))
                drawCircle(color, unit * 0.22f, Offset(unit * 0.58f, unit * 0.58f), style = Stroke(thin))
                drawLine(color, Offset(unit * 0.35f, unit * 0.65f), Offset(unit * 0.70f, unit * 0.30f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.LUCK -> {
                sparkle(unit * 0.50f, unit * 0.50f, unit * 0.28f)
                drawCircle(soft, unit * 0.18f, c)
            }
            FlatIconKind.MANUAL_PEN -> {
                drawLine(color, Offset(unit * 0.30f, unit * 0.74f), Offset(unit * 0.70f, unit * 0.34f), sw, cap = StrokeCap.Round)
                drawLine(color.copy(alpha = 0.45f), Offset(unit * 0.25f, unit * 0.78f), Offset(unit * 0.52f, unit * 0.78f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.WECHAT -> {
                drawCircle(soft, unit * 0.20f, Offset(unit * 0.42f, unit * 0.45f))
                drawCircle(color.copy(alpha = 0.16f), unit * 0.18f, Offset(unit * 0.62f, unit * 0.57f))
                drawCircle(color, unit * 0.025f, Offset(unit * 0.36f, unit * 0.42f))
                drawCircle(color, unit * 0.025f, Offset(unit * 0.48f, unit * 0.42f))
            }
            FlatIconKind.ALIPAY -> {
                roundedRect(unit * 0.24f, unit * 0.24f, unit * 0.52f, unit * 0.52f, unit * 0.12f)
                drawLine(color, Offset(unit * 0.34f, unit * 0.42f), Offset(unit * 0.66f, unit * 0.42f), thin, cap = StrokeCap.Round)
                drawLine(color, Offset(unit * 0.50f, unit * 0.30f), Offset(unit * 0.42f, unit * 0.66f), sw, cap = StrokeCap.Round)
                drawArc(color, 15f, 130f, false, Offset(unit * 0.34f, unit * 0.42f), Size(unit * 0.34f, unit * 0.24f), style = Stroke(thin, cap = StrokeCap.Round))
            }
            FlatIconKind.BANK_CARD, FlatIconKind.CREDIT_CARD -> {
                roundedRect(unit * 0.18f, unit * 0.32f, unit * 0.64f, unit * 0.42f, unit * 0.08f)
                drawLine(color, Offset(unit * 0.22f, unit * 0.44f), Offset(unit * 0.78f, unit * 0.44f), thin)
                if (kind == FlatIconKind.CREDIT_CARD) drawCircle(color.copy(alpha = 0.28f), unit * 0.075f, Offset(unit * 0.64f, unit * 0.60f))
            }
            FlatIconKind.MEITUAN -> {
                roundedRect(unit * 0.28f, unit * 0.32f, unit * 0.44f, unit * 0.40f, unit * 0.12f)
                drawArc(color, 205f, 130f, false, Offset(unit * 0.36f, unit * 0.18f), Size(unit * 0.28f, unit * 0.24f), style = Stroke(thin, cap = StrokeCap.Round))
                drawCircle(color.copy(alpha = 0.35f), unit * 0.035f, Offset(unit * 0.42f, unit * 0.52f))
                drawCircle(color.copy(alpha = 0.35f), unit * 0.035f, Offset(unit * 0.58f, unit * 0.52f))
            }
            FlatIconKind.TAOBAO -> {
                roundedRect(unit * 0.24f, unit * 0.40f, unit * 0.52f, unit * 0.34f, unit * 0.08f)
                drawLine(color, Offset(unit * 0.22f, unit * 0.38f), Offset(unit * 0.78f, unit * 0.38f), sw, cap = StrokeCap.Round)
                drawLine(color.copy(alpha = 0.55f), Offset(unit * 0.34f, unit * 0.52f), Offset(unit * 0.66f, unit * 0.52f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.PINDUODUO -> {
                drawCircle(soft, unit * 0.11f, Offset(unit * 0.40f, unit * 0.40f))
                drawCircle(soft, unit * 0.11f, Offset(unit * 0.60f, unit * 0.40f))
                drawCircle(soft, unit * 0.11f, Offset(unit * 0.40f, unit * 0.60f))
                drawCircle(soft, unit * 0.11f, Offset(unit * 0.60f, unit * 0.60f))
                drawLine(color, Offset(unit * 0.40f, unit * 0.40f), Offset(unit * 0.60f, unit * 0.60f), thin, cap = StrokeCap.Round)
                drawLine(color, Offset(unit * 0.60f, unit * 0.40f), Offset(unit * 0.40f, unit * 0.60f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.TABLE_FILE -> {
                roundedRect(unit * 0.24f, unit * 0.22f, unit * 0.52f, unit * 0.58f, unit * 0.08f)
                drawLine(color, Offset(unit * 0.24f, unit * 0.40f), Offset(unit * 0.76f, unit * 0.40f), thin)
                drawLine(color, Offset(unit * 0.42f, unit * 0.22f), Offset(unit * 0.42f, unit * 0.80f), thin)
                drawLine(color, Offset(unit * 0.58f, unit * 0.22f), Offset(unit * 0.58f, unit * 0.80f), thin)
            }
            FlatIconKind.CURRENCY_CNY -> {
                drawCircle(soft, unit * 0.30f, c)
                drawCircle(color.copy(alpha = 0.20f), unit * 0.16f, c)
                sparkle(unit * 0.40f, unit * 0.38f, unit * 0.08f)
                drawLine(color, Offset(unit * 0.42f, unit * 0.55f), Offset(unit * 0.66f, unit * 0.55f), thin, cap = StrokeCap.Round)
                drawLine(color, Offset(unit * 0.36f, unit * 0.66f), Offset(unit * 0.62f, unit * 0.66f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.CURRENCY_USD -> {
                drawCircle(soft, unit * 0.30f, c)
                roundedRect(unit * 0.28f, unit * 0.34f, unit * 0.44f, unit * 0.30f, unit * 0.07f, color.copy(alpha = 0.12f))
                drawLine(color, Offset(unit * 0.34f, unit * 0.44f), Offset(unit * 0.66f, unit * 0.44f), thin, cap = StrokeCap.Round)
                drawLine(color, Offset(unit * 0.34f, unit * 0.54f), Offset(unit * 0.66f, unit * 0.54f), thin, cap = StrokeCap.Round)
                drawCircle(color.copy(alpha = 0.35f), unit * 0.045f, Offset(unit * 0.50f, unit * 0.49f))
            }
            FlatIconKind.CURRENCY_HKD -> {
                drawCircle(soft, unit * 0.30f, c)
                repeat(5) { i ->
                    val rad = Math.toRadians((i * 72 - 90).toDouble())
                    val petal = Offset(c.x + kotlin.math.cos(rad).toFloat() * unit * 0.13f, c.y + kotlin.math.sin(rad).toFloat() * unit * 0.13f)
                    drawCircle(color.copy(alpha = 0.25f), unit * 0.085f, petal)
                }
                drawCircle(color, unit * 0.045f, c)
            }
            FlatIconKind.CALENDAR -> {
                roundedRect(unit * 0.24f, unit * 0.26f, unit * 0.52f, unit * 0.50f, unit * 0.09f)
                drawLine(color, Offset(unit * 0.24f, unit * 0.42f), Offset(unit * 0.76f, unit * 0.42f), thin)
                drawCircle(color.copy(alpha = 0.35f), unit * 0.045f, Offset(unit * 0.42f, unit * 0.58f))
                drawCircle(color.copy(alpha = 0.35f), unit * 0.045f, Offset(unit * 0.58f, unit * 0.58f))
            }
            FlatIconKind.STATS_ALL -> {
                repeat(3) { index ->
                    val y = unit * (0.30f + index * 0.20f)
                    drawCircle(secondary.copy(alpha = 0.45f), unit * 0.05f, Offset(unit * 0.28f, y))
                    drawLine(color, Offset(unit * 0.40f, y), Offset(unit * 0.74f, y), thin, cap = StrokeCap.Round)
                }
            }
            FlatIconKind.STATS_TODAY -> {
                drawCircle(soft, unit * 0.28f, c)
                drawCircle(color, unit * 0.26f, c, style = Stroke(thin))
                drawLine(color, c, Offset(unit * 0.50f, unit * 0.34f), thin, cap = StrokeCap.Round)
                drawLine(color, c, Offset(unit * 0.63f, unit * 0.56f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.STATS_WEEK -> {
                val bars = listOf(0.28f to 0.62f, 0.44f to 0.46f, 0.60f to 0.32f)
                bars.forEach { (x, top) ->
                    drawRoundRect(
                        color = color.copy(alpha = 0.22f),
                        topLeft = Offset(unit * x, unit * top),
                        size = Size(unit * 0.10f, unit * (0.76f - top)),
                        cornerRadius = CornerRadius(unit * 0.04f, unit * 0.04f)
                    )
                    drawLine(color, Offset(unit * (x + 0.05f), unit * top), Offset(unit * (x + 0.05f), unit * 0.76f), thin, cap = StrokeCap.Round)
                }
            }
            FlatIconKind.STATS_YEAR -> {
                drawCircle(soft, unit * 0.30f, c)
                drawArc(color, -90f, 230f, false, Offset(unit * 0.20f, unit * 0.20f), Size(unit * 0.60f, unit * 0.60f), style = Stroke(sw, cap = StrokeCap.Round))
                drawLine(secondary, c, Offset(unit * 0.68f, unit * 0.42f), thin, cap = StrokeCap.Round)
                drawLine(secondary, c, Offset(unit * 0.45f, unit * 0.72f), thin, cap = StrokeCap.Round)
            }
            FlatIconKind.OTHER -> {
                drawCircle(soft, unit * 0.22f, c)
                sparkle(unit * 0.50f, unit * 0.50f, unit * 0.17f)
            }
        }
    }
}

fun iconKindForCategorySummary(l1: L1Category, l2: String): FlatIconKind =
    if (l1 == L1Category.INCOME) iconKindForIncome(l2) else iconKindForOption(l2.ifBlank { l1.label }, categoryMark(l1))

private fun iconKindForIncome(label: String): FlatIconKind = when {
    label.contains("奖金") -> FlatIconKind.LUCK
    label.contains("外包") -> FlatIconKind.TOOL
    label.contains("工资") || label.contains("职业") -> FlatIconKind.INCOME_WORK
    label.contains("投资") -> FlatIconKind.INCOME_INVEST
    label.contains("利息") -> FlatIconKind.INCOME_INTEREST
    label.contains("礼金") -> FlatIconKind.GIFT
    label.contains("意外") -> FlatIconKind.LUCK
    else -> FlatIconKind.INCOME_WORK
}

fun iconKindForSource(source: SourceType): FlatIconKind = when (source) {
    SourceType.MANUAL -> FlatIconKind.MANUAL_PEN
    SourceType.WECHAT_PAY -> FlatIconKind.WECHAT
    SourceType.ALIPAY -> FlatIconKind.ALIPAY
    SourceType.BANK_CARD -> FlatIconKind.BANK_CARD
    SourceType.CREDIT_CARD -> FlatIconKind.CREDIT_CARD
    SourceType.JD_BAITIAO -> FlatIconKind.JD_BAG
    SourceType.MEITUAN_MONTHLY_PAY -> FlatIconKind.MEITUAN
    SourceType.TAOBAO -> FlatIconKind.TAOBAO
    SourceType.PINDUODUO -> FlatIconKind.PINDUODUO
    SourceType.CSV, SourceType.XLSX -> FlatIconKind.TABLE_FILE
    SourceType.IMAGE -> FlatIconKind.CALENDAR
    SourceType.SUBSCRIPTION_PLAN -> FlatIconKind.AI_KNOT
    SourceType.UNKNOWN -> FlatIconKind.OTHER
}

private fun iconKindForRegion(region: Region): FlatIconKind = when (region) {
    Region.CN -> FlatIconKind.CURRENCY_CNY
    Region.US -> FlatIconKind.CURRENCY_USD
    Region.HK -> FlatIconKind.CURRENCY_HKD
}

private fun iconKindForOption(label: String, mark: String = ""): FlatIconKind {
    val text = "$label $mark"
    return when {
        text.contains("职业收入") -> FlatIconKind.INCOME_WORK
        text.contains("其他收入") -> FlatIconKind.INCOME_INVEST
        text.contains("ChatGPT", ignoreCase = true) -> FlatIconKind.CHATGPT
        text.contains("Claude", ignoreCase = true) -> FlatIconKind.CLAUDE
        text.contains("Apple", ignoreCase = true) -> FlatIconKind.APPLE
        text.contains("酷狗") -> FlatIconKind.MUSIC
        text.contains("知识星球") -> FlatIconKind.PLANET
        text.contains("京东") -> FlatIconKind.JD_BAG
        text.contains("AI", ignoreCase = true) || text.contains("会员") || text.contains("订阅") -> FlatIconKind.AI_KNOT
        text.contains("早餐") -> FlatIconKind.BREAKFAST
        text.contains("正餐") || text.contains("饭") || text.contains("餐") -> FlatIconKind.MEAL
        text.contains("饮料") || text.contains("咖啡") || text.contains("茶") -> FlatIconKind.DRINK
        text.contains("零食") || text.contains("水果") -> FlatIconKind.FRUIT
        text.contains("外卖") || text.contains("聚餐") -> FlatIconKind.GROUP_MEAL
        text.contains("饮食") -> FlatIconKind.FOOD
        text.contains("公交") || text.contains("打车") || text.contains("出行交通") -> FlatIconKind.CAR
        text.contains("地铁") || text.contains("高铁") || text.contains("火车") -> FlatIconKind.TRAIN
        text.contains("飞机") -> FlatIconKind.PLANE
        text.contains("加油") || text.contains("停车") -> FlatIconKind.FUEL
        text.contains("共享") -> FlatIconKind.BIKE
        text.contains("房租") || text.contains("房贷") || text.contains("居住") -> FlatIconKind.HOME
        text.contains("水电") || text.contains("燃气") -> FlatIconKind.WATER
        text.contains("物业") || text.contains("维修") -> FlatIconKind.REPAIR
        text.contains("家居") || text.contains("家电") -> FlatIconKind.SOFA
        text.contains("衣物") || text.contains("电商") || text.contains("购物") -> FlatIconKind.SHOPPING_BAG
        text.contains("数码") || text.contains("硬件") -> FlatIconKind.DEVICE
        text.contains("个护") || text.contains("清洁") -> FlatIconKind.BOTTLE
        text.contains("日用") || text.contains("百货") -> FlatIconKind.BOX
        text.contains("娱乐") || text.contains("休闲") || text.contains("玩乐") -> FlatIconKind.ENTERTAINMENT
        text.contains("游戏") -> FlatIconKind.GAME
        text.contains("电影") || text.contains("演出") -> FlatIconKind.MOVIE
        text.contains("旅游") || text.contains("度假") -> FlatIconKind.TRAVEL
        text.contains("课程") -> FlatIconKind.COURSE
        text.contains("书籍") -> FlatIconKind.BOOK
        text.contains("考试") || text.contains("证书") -> FlatIconKind.CERTIFICATE
        text.contains("专业资料") || text.contains("资料") -> FlatIconKind.REFERENCE
        text.contains("学习工具") -> FlatIconKind.STUDY_TOOL
        text.contains("学习") -> FlatIconKind.COURSE
        text.contains("工具") -> FlatIconKind.TOOL
        text.contains("红包") || text.contains("礼金") || text.contains("礼物") -> FlatIconKind.GIFT
        text.contains("人情") || text.contains("社交") || text.contains("聚会") || text.contains("会费") -> FlatIconKind.SOCIAL
        text.contains("药") || text.contains("医疗") || text.contains("医院") || text.contains("健康") -> FlatIconKind.HEALTH
        text.contains("保险") -> FlatIconKind.SHIELD
        text.contains("捐") || text.contains("公益") -> FlatIconKind.DONATION
        text.contains("话费") || text.contains("通信") -> FlatIconKind.DEVICE
        text.contains("宽带") || text.contains("网络") -> FlatIconKind.PLANET
        text.contains("微信") -> FlatIconKind.WECHAT
        text.contains("支付宝") -> FlatIconKind.ALIPAY
        text.contains("银行卡") -> FlatIconKind.BANK_CARD
        text.contains("信用卡") -> FlatIconKind.CREDIT_CARD
        text.contains("美团") -> FlatIconKind.MEITUAN
        text.contains("淘宝") -> FlatIconKind.TAOBAO
        text.contains("拼多多") -> FlatIconKind.PINDUODUO
        text.contains("表格") || text.contains("CSV", ignoreCase = true) || text.contains("XLSX", ignoreCase = true) -> FlatIconKind.TABLE_FILE
        else -> FlatIconKind.OTHER
    }
}

private fun iconPrimaryColor(kind: FlatIconKind, fallback: Color): Color = when (kind) {
    FlatIconKind.FOOD -> Color(0xFFE47A42)
    FlatIconKind.BREAKFAST -> Color(0xFFD99A32)
    FlatIconKind.MEAL -> Color(0xFFC55F46)
    FlatIconKind.DRINK -> Color(0xFF329C9B)
    FlatIconKind.FRUIT -> Color(0xFF79A847)
    FlatIconKind.GROUP_MEAL -> Color(0xFFB56B52)
    FlatIconKind.TRANSPORT -> Color(0xFF4F8FD8)
    FlatIconKind.CAR -> Color(0xFF3D78B8)
    FlatIconKind.TRAIN -> Color(0xFF6879C7)
    FlatIconKind.PLANE -> Color(0xFF4C9CB7)
    FlatIconKind.FUEL -> Color(0xFFC17847)
    FlatIconKind.BIKE -> Color(0xFF4B9B72)
    FlatIconKind.HOME -> Color(0xFF51A974)
    FlatIconKind.WATER -> Color(0xFF3B9DBB)
    FlatIconKind.REPAIR -> Color(0xFFC58545)
    FlatIconKind.SOFA -> Color(0xFF8B7468)
    FlatIconKind.SHOPPING_BAG -> Color(0xFFD95F82)
    FlatIconKind.JD_BAG -> Color(0xFFC8525A)
    FlatIconKind.DEVICE -> Color(0xFF526FC2)
    FlatIconKind.BOTTLE -> Color(0xFF9A6BC0)
    FlatIconKind.BOX -> Color(0xFFC77A43)
    FlatIconKind.MEMBERSHIP, FlatIconKind.AI_KNOT -> Color(0xFFB45AE3)
    FlatIconKind.CHATGPT -> Color(0xFF20A67A)
    FlatIconKind.CLAUDE -> Color(0xFFE06B3C)
    FlatIconKind.APPLE -> Color(0xFF4A5362)
    FlatIconKind.MUSIC -> Color(0xFF8C58E8)
    FlatIconKind.PLANET -> Color(0xFF6B63D9)
    FlatIconKind.ENTERTAINMENT, FlatIconKind.GAME, FlatIconKind.MOVIE, FlatIconKind.TRAVEL -> Color(0xFF7E6BE8)
    FlatIconKind.BOOK -> Color(0xFF5C78DB)
    FlatIconKind.COURSE -> Color(0xFF428FC8)
    FlatIconKind.CERTIFICATE -> Color(0xFFB06AC9)
    FlatIconKind.REFERENCE -> Color(0xFF3E9F92)
    FlatIconKind.STUDY_TOOL, FlatIconKind.TOOL -> Color(0xFFE18B45)
    FlatIconKind.SOCIAL, FlatIconKind.GIFT -> Color(0xFFE39745)
    FlatIconKind.HEALTH, FlatIconKind.MEDICINE, FlatIconKind.SHIELD -> Color(0xFF39A991)
    FlatIconKind.DONATION -> Color(0xFFC47D4C)
    FlatIconKind.INCOME_WORK, FlatIconKind.INCOME_INVEST, FlatIconKind.INCOME_INTEREST, FlatIconKind.LUCK -> Color(0xFF43A965)
    FlatIconKind.MANUAL_PEN -> Color(0xFF43B9AC)
    FlatIconKind.WECHAT -> Color(0xFF39B66D)
    FlatIconKind.ALIPAY -> Color(0xFF3D8FEA)
    FlatIconKind.BANK_CARD -> Color(0xFF6D67D8)
    FlatIconKind.CREDIT_CARD -> Color(0xFFE65B71)
    FlatIconKind.MEITUAN -> Color(0xFFE5A13F)
    FlatIconKind.TAOBAO -> Color(0xFFE98234)
    FlatIconKind.PINDUODUO -> Color(0xFFE45865)
    FlatIconKind.TABLE_FILE -> Color(0xFFE08B3E)
    FlatIconKind.CURRENCY_CNY -> Color(0xFFE16C45)
    FlatIconKind.CURRENCY_USD -> Color(0xFF42A66B)
    FlatIconKind.CURRENCY_HKD -> Color(0xFFD55C95)
    FlatIconKind.CALENDAR -> Color(0xFF4F93DF)
    FlatIconKind.STATS_ALL -> Color(0xFF5B87D8)
    FlatIconKind.STATS_TODAY -> Color(0xFFE06A65)
    FlatIconKind.STATS_WEEK -> Color(0xFFE0953E)
    FlatIconKind.STATS_YEAR -> Color(0xFF45A978)
    FlatIconKind.OTHER -> fallback
}

private fun iconSecondaryColor(kind: FlatIconKind, primary: Color): Color = when (kind) {
    FlatIconKind.BREAKFAST -> Color(0xFFF2B64D)
    FlatIconKind.DRINK -> Color(0xFF70C7D8)
    FlatIconKind.FRUIT -> Color(0xFFFFB274)
    FlatIconKind.PLANE, FlatIconKind.TRAIN, FlatIconKind.CAR -> Color(0xFF7BC8F2)
    FlatIconKind.WATER -> Color(0xFF71CFE4)
    FlatIconKind.REPAIR, FlatIconKind.TOOL -> Color(0xFFE2A85A)
    FlatIconKind.JD_BAG, FlatIconKind.CREDIT_CARD, FlatIconKind.PINDUODUO -> Color(0xFFFFC2CC)
    FlatIconKind.CHATGPT -> Color(0xFF93E3C5)
    FlatIconKind.CLAUDE -> Color(0xFFFFC08D)
    FlatIconKind.APPLE -> Color(0xFFCBD2DE)
    FlatIconKind.MUSIC -> Color(0xFFF0A9DF)
    FlatIconKind.PLANET -> Color(0xFF93D3F5)
    FlatIconKind.GIFT, FlatIconKind.LUCK -> Color(0xFFF4C55D)
    FlatIconKind.HEALTH, FlatIconKind.MEDICINE -> Color(0xFF92DDCF)
    FlatIconKind.INCOME_INVEST -> Color(0xFFB8D66B)
    FlatIconKind.COURSE -> Color(0xFF85D4C8)
    FlatIconKind.BOOK -> Color(0xFFAEC3F5)
    FlatIconKind.CERTIFICATE -> Color(0xFFE7B3D9)
    FlatIconKind.REFERENCE -> Color(0xFF8ED7CE)
    FlatIconKind.STUDY_TOOL -> Color(0xFFF2BE79)
    FlatIconKind.STATS_ALL -> Color(0xFF9DB9F5)
    FlatIconKind.STATS_TODAY -> Color(0xFFFFB1A1)
    FlatIconKind.STATS_WEEK -> Color(0xFFF5CB83)
    FlatIconKind.STATS_YEAR -> Color(0xFFA5E0B9)
    FlatIconKind.CURRENCY_HKD -> Color(0xFFF1A6CA)
    else -> primary.copy(alpha = 0.72f)
}

private fun compactRailLabel(label: String): String = when (label) {
    "饮食消费" -> "饮食"
    "出行交通" -> "出行"
    "居住生活" -> "居住"
    "购物消费" -> "购物"
    "会员订阅" -> "会员"
    "娱乐休闲" -> "娱乐"
    "学习成长" -> "学习"
    "人情社交" -> "社交"
    "医疗健康" -> "医疗"
    "通信网络" -> "通信"
    "捐赠支出" -> "捐赠"
    "其他" -> "其他"
    "职业收入" -> "职业"
    "其他收入" -> "其他"
    else -> label.take(2)
}

private fun EditEntryType.accentColor(defaultAccent: Color): Color = when (this) {
    EditEntryType.EXPENSE -> SuishoujiColors.WarmOrange
    EditEntryType.INCOME -> SuishoujiColors.MossGreen
    EditEntryType.BALANCE -> SuishoujiColors.MistBlue
    EditEntryType.REFUND -> SuishoujiColors.Sage
}

@Composable
private fun <T> CategoryRail(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    mark: (T) -> String,
    accent: (T) -> Color,
    onSelect: (T) -> Unit
) {
    val colors = LocalAppSkinTokens.current
    Column(
        modifier = Modifier
            .width(58.dp)
            .fillMaxHeight()
            .softLayerShadow(RoundedCornerShape(20.dp), elevation = 5.dp, ambientAlpha = 0x04, spotAlpha = 0x0D)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(colors.background, colors.entryBackground)
                )
            )
            .border(1.dp, colors.outline.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
            .verticalScroll(rememberScrollState())
            .padding(start = 4.dp, top = 4.dp, end = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { item ->
            val active = selected == item
            val kind = iconKindForOption(label(item), mark(item))
            val color = iconPrimaryColor(kind, accent(item))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (active) Modifier.softLayerShadow(
                            RoundedCornerShape(14.dp),
                            elevation = 4.dp,
                            ambientAlpha = 0x03,
                            spotAlpha = 0x0B
                        ) else Modifier
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        brush = if (active) {
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.94f), color.copy(alpha = 0.13f))
                            )
                        } else {
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                        },
                        shape = RoundedCornerShape(14.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = if (active) Color.White.copy(alpha = 0.78f) else Color.Transparent,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable { onSelect(item) }
                    .padding(horizontal = 3.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(27.dp)
                        .softLayerShadow(RoundedCornerShape(9.dp), elevation = if (active) 3.dp else 1.dp, ambientAlpha = 0x02, spotAlpha = 0x07)
                        .clip(RoundedCornerShape(9.dp))
                        .background(color.copy(alpha = if (active) 0.20f else 0.09f))
                        .border(
                            1.dp,
                            Color.White.copy(alpha = if (active) 0.82f else 0.38f),
                            RoundedCornerShape(9.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    FlatIcon(
                        kind = kind,
                        color = color,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Text(
                    compactRailLabel(label(item)),
                    fontSize = 10.sp,
                    color = if (active) color else colors.textSecondary,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SheetOptionGrid(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            content()
        }
    }
}

@Composable
private fun IconTileSheetGrid(
    title: String,
    items: List<IconTileSpec>
) {
    val colors = LocalAppSkinTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
        FourColumnIconGrid(items)
    }
}

@Composable
private fun IconOptionTile(
    label: String,
    mark: String,
    accent: Color,
    selected: Boolean,
    iconKind: FlatIconKind = iconKindForOption(label, mark),
    modifier: Modifier = Modifier.width(76.dp),
    onClick: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .softLayerShadow(
                shape,
                elevation = if (selected) 7.dp else 2.dp,
                ambientAlpha = if (selected) 0x05 else 0x02,
                spotAlpha = if (selected) 0x11 else 0x08
            )
            .clip(shape)
            .background(
                brush = if (selected) {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.98f),
                            accent.copy(alpha = 0.12f)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(colors.entrySurface, colors.entrySurface)
                    )
                },
                shape = shape
            )
            .border(
                1.dp,
                if (selected) accent.copy(alpha = 0.30f) else colors.outline.copy(alpha = 0.28f),
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(accent.copy(alpha = if (selected) 0.18f else 0.10f))
                    .border(1.dp, Color.White.copy(alpha = 0.74f), RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center
            ) {
                FlatIcon(kind = iconKind, color = accent, modifier = Modifier.size(30.dp))
            }
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) accent else colors.textPrimary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 2
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(7.dp)
                    .background(accent, CircleShape)
            )
        }
    }
}

private fun l2Mark(label: String): String = when {
    label.contains("AI", ignoreCase = true) -> "AI"
    label.contains("ChatGPT", ignoreCase = true) -> "G"
    label.contains("Claude", ignoreCase = true) -> "C"
    label.contains("Apple", ignoreCase = true) -> "苹"
    label.contains("酷狗") -> "酷"
    label.contains("知识星球") -> "知"
    label.contains("京东") -> "京"
    label.contains("早餐") -> "早"
    label.contains("正餐") -> "餐"
    label.contains("饮料") || label.contains("咖啡") -> "饮"
    label.contains("零食") || label.contains("水果") -> "果"
    label.contains("外卖") || label.contains("聚餐") -> "聚"
    label.contains("打车") || label.contains("公交") -> "车"
    label.contains("地铁") || label.contains("高铁") -> "铁"
    label.contains("飞机") -> "机"
    label.contains("加油") || label.contains("停车") -> "油"
    label.contains("工资") -> "工"
    label.contains("奖金") -> "奖"
    label.contains("外包") -> "包"
    label.contains("投资") -> "投"
    label.contains("利息") -> "息"
    label.contains("礼金") -> "礼"
    else -> label.take(1)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceSection(title: String, content: @Composable () -> Unit) {
    val colors = LocalAppSkinTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            content()
        }
    }
}
