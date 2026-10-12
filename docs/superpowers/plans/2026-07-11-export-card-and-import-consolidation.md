<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 导入入口收拢与记录导出卡片 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 移除设置页重复导入入口，让导入只保留在记录来源详情；将导出重组为响应式“记录导出”卡与全宽范围/格式面板，并收拢展开内屏底部导航两端标签、加长选中范围。

**Architecture:** 将当前混合的 `ImportExportActions` 拆成纯导出面板和独立数据维护卡；设置首页以一段响应式来源/导出入口区承载外屏上下、内屏并排的布局。来源详情继续复用现有表格、图片和手动记账回调，并接收原有导入进度以避免功能退化。`MainBottomBar` 通过同一 440dp 边界只改变内屏横向边距和选中项范围。

**Tech Stack:** Kotlin、Jetpack Compose、JUnit 4、现有 Activity Result launcher、CSV/XLSX/图片导出器。

## Global Constraints

- 表格导入、图片 OCR 导入、导入报告、导出格式与导出数据内容均不重写。
- L1 是生活行为、L2 是场景；不改分类、退款、TRANSFER 和原始数据保留规则。
- 通知接入、待首条验证和已验证的语义不改；三种其他记录方式不参与通知统计。
- 展开内屏的两列只用于“记录来源”和“记录导出”入口，两张入口卡共享 152dp 最小高度；导出配置面板始终全宽，禁止放大文案或按钮凑布局；底栏只收边，四个标签使用统一占位宽度，选中状态不得改变位置。
- 不卸载、清数据、重置 App 或默认运行 `connectedDebugAndroidTest`；安装只用 `adb install -r`。
- Windows 构建使用 Android Studio JBR、当前 Gradle Wrapper；映射盘 `Y:` 下使用 `--no-daemon`，不传 `-Pksp.incremental=false`。

---

## 文件结构

| 文件 | 职责 |
|---|---|
| `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt` | 设置首页来源/导出响应式入口、独立导出面板、数据维护卡、来源详情导入进度。 |
| `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt` | 展开内屏底栏的横向收边与选中项宽度。 |
| `app/src/test/java/com/nanzhufeng/expensecapture/ui/UiLayoutMetricsTest.kt` | 锁定 440dp 的来源/导出入口列数与来源详情列数。 |
| `docs/dev-handoff.md` | 记录入口收拢、导出卡和已完成的折叠屏布局边界。 |
| `docs/local-build-and-device-check.md` | 记录本轮 JVM、构建、覆盖安装与 Find N5 双屏检查。 |

## Task 1: 响应式入口列数的纯函数与回归

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/UiLayoutMetricsTest.kt`

**Interfaces:**
- Consumes: `Dp` 屏幕可用宽度。
- Produces: `internal fun recordEntryColumnsFor(width: Dp): Int`，供设置首页和记录来源详情共同决定单列/两列。

- [x] **Step 1: 写入失败测试，明确 440dp 是唯一响应式阈值**

在 `UiLayoutMetricsTest.kt` 中替换旧的 `sourceSettingsColumns_useTwoColumnsAtExpandedThreshold`：

```kotlin
@Test
fun recordEntryColumns_useTwoColumnsAtExpandedThreshold() {
    assertEquals(1, recordEntryColumnsFor(413.dp))
    assertEquals(1, recordEntryColumnsFor(439.dp))
    assertEquals(2, recordEntryColumnsFor(440.dp))
    assertEquals(2, recordEntryColumnsFor(509.dp))
}
```

把 import 改为：

```kotlin
import com.nanzhufeng.expensecapture.ui.settings.recordEntryColumnsFor
```

- [x] **Step 2: 运行测试，确认新函数尚不存在而失败**

Run:

```powershell
Push-Location Y:\
.\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.ui.UiLayoutMetricsTest.recordEntryColumns_useTwoColumnsAtExpandedThreshold --no-daemon
Pop-Location
```

Expected: FAIL，提示 `recordEntryColumnsFor` 未解析。

- [x] **Step 3: 用最小实现统一两个页面的列数判断**

在 `SettingsScreen.kt` 将旧函数替换为：

```kotlin
internal fun recordEntryColumnsFor(width: Dp): Int = if (width >= 440.dp) 2 else 1
```

把来源详情里的：

```kotlin
val columns = sourceSettingsColumnsFor(maxWidth)
```

替换为：

```kotlin
val columns = recordEntryColumnsFor(maxWidth)
```

暂时不改设置首页布局；本任务只建立无业务副作用的响应式度量边界。

- [x] **Step 4: 运行布局回归确认通过**

Run:

```powershell
Push-Location Y:\
.\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.ui.UiLayoutMetricsTest --no-daemon
Pop-Location
```

Expected: PASS。

- [x] **Step 5: 提交纯函数与测试**

```powershell
git add app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt app/src/test/java/com/nanzhufeng/expensecapture/ui/UiLayoutMetricsTest.kt
git commit -m "test: lock responsive record entry layout"
```

## Task 2: 展开内屏底栏收边与选中项范围

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/UiLayoutMetricsTest.kt`

**Interfaces:**
- Consumes: `Dp` 屏幕可用宽度与 `MainBottomBar` 的当前标签选择状态。
- Produces: `internal fun bottomBarHorizontalInsetFor(width: Dp): Dp` 和 `internal fun bottomBarItemHorizontalPaddingFor(width: Dp): Dp`。

- [x] **Step 1: 写入失败测试，锁定外屏与内屏的底栏比例**

在 `UiLayoutMetricsTest.kt` 中加入：

```kotlin
import com.nanzhufeng.expensecapture.bottomBarHorizontalInsetFor
import com.nanzhufeng.expensecapture.bottomBarItemHorizontalPaddingFor

@Test
fun expandedBottomBar_movesEdgeTabsInwardAndExtendsSelection() {
    assertEquals(18.dp, bottomBarHorizontalInsetFor(439.dp))
    assertEquals(44.dp, bottomBarHorizontalInsetFor(440.dp))
        assertEquals(18.dp, bottomBarItemHorizontalPaddingFor(413.dp))
        assertEquals(30.dp, bottomBarItemHorizontalPaddingFor(509.dp))
}
```

- [x] **Step 2: 运行测试，确认两个底栏度量函数尚不存在而失败**

Run:

```powershell
Push-Location Y:\
.\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.ui.UiLayoutMetricsTest.expandedBottomBar_movesEdgeTabsInwardAndExtendsSelection --no-daemon
Pop-Location
```

Expected: FAIL，提示 `bottomBarHorizontalInsetFor` 与 `bottomBarItemHorizontalPaddingFor` 未解析。

- [x] **Step 3: 以宽度函数重构底栏，不改导航行为**

在 `MainActivity.kt` 顶层定义：

```kotlin
internal fun bottomBarHorizontalInsetFor(width: Dp): Dp = if (width >= 440.dp) 44.dp else 18.dp

internal fun bottomBarItemHorizontalPaddingFor(width: Dp): Dp = if (width >= 440.dp) 30.dp else 18.dp
```

将 `MainBottomBar` 的最外层容器改为 `BoxWithConstraints`，并把现有 18dp 固定边距替换为：

```kotlin
val horizontalInset = bottomBarHorizontalInsetFor(maxWidth)
val itemHorizontalPadding = bottomBarItemHorizontalPaddingFor(maxWidth)

Box(
    modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .height(74.dp)
        .padding(horizontal = horizontalInset, vertical = 2.dp)
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.BottomCenter)
            .softLayerShadow(RoundedCornerShape(25.dp), elevation = 7.dp, ambientAlpha = 0x0A, spotAlpha = 0x16)
            .clip(RoundedCornerShape(25.dp))
            .background(Color(0xFF171928))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(25.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        BottomItem(MainTab.HOME, selectedTab, onSelect, itemHorizontalPadding)
        BottomItem(MainTab.LEDGER, selectedTab, onSelect, itemHorizontalPadding)
        Box(modifier = Modifier.size(58.dp))
        BottomItem(MainTab.REPORTS, selectedTab, onSelect, itemHorizontalPadding)
        BottomItem(MainTab.SETTINGS, selectedTab, onSelect, itemHorizontalPadding)
    }
    // 现有中央 + Box 保持在此 Box 内，继续使用 Alignment.TopCenter 与 -13.dp offset。
}
```

为 `BottomItem` 增加参数：

```kotlin
itemHorizontalPadding: Dp
```

并将固定 padding 改为：

```kotlin
.padding(
    horizontal = itemHorizontalPadding,
    vertical = 9.dp
)
```

四个 `BottomItem` 调用都传入同一个 `selectedHorizontalPadding`。不得改动 `onSelect`、`MainTab`、中央“+”或 `BackHandler`。

- [x] **Step 4: 运行底栏与既有布局回归确认通过**

Run:

```powershell
Push-Location Y:\
.\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.ui.UiLayoutMetricsTest --no-daemon
Pop-Location
```

Expected: PASS。

- [x] **Step 5: 提交底栏响应式适配**

```powershell
git add app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt app/src/test/java/com/nanzhufeng/expensecapture/ui/UiLayoutMetricsTest.kt
git commit -m "feat: tune expanded bottom navigation spacing"
```

## Task 3: 收拢导入入口并拆分导出与数据维护

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`

**Interfaces:**
- Consumes: 现有 `onImportData`、`onImportImage`、`onExportCsv`、`onExportXlsx`、`onExportImage`、`onClearData` 回调与 `importProgressMessage`。
- Produces: `RecordSourceAndExportSection`、`RecordExportEntryCard`、`ExportActionsPanel`、`DataMaintenanceCard`；`SourceSettingsScreen` 新增 `importProgressMessage: String?` 参数。

- [x] **Step 1: 写入设置首页的最小结构测试约束**（由 Task 1 的 413dp/440dp/509dp 回归覆盖同一唯一阈值。）

在 `UiLayoutMetricsTest.kt` 中新增对同一纯函数的外屏/内屏断言，避免引入第二个阈值或固定 Find N5 像素值：

```kotlin
@Test
fun recordEntryColumns_keepOuterAndInnerLayoutsConsistent() {
    assertEquals(1, recordEntryColumnsFor(413.dp))
    assertEquals(2, recordEntryColumnsFor(509.dp))
}
```

- [x] **Step 2: 运行测试，确认现有纯函数通过且可作为布局合同**

Run:

```powershell
Push-Location Y:\
.\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.ui.UiLayoutMetricsTest --no-daemon
Pop-Location
```

Expected: PASS。该步骤确认 Task 1 的列数合同可以安全支撑首页布局，而不是用截图坐标判断布局。

- [x] **Step 3: 以来源/导出组合段替换首页的两张旧卡**

在 `SettingsScreen` 的 `LazyColumn` 内，删除原来的单独 `SourceEntryCard` 项和“数据导入导出”`SettingCard` 项，改为一个：

```kotlin
item {
    RecordSourceAndExportSection(
        sourceSetups = notificationSourceSetups,
        onOpenSources = onOpenSources,
        onExportCsv = onExportCsv,
        onExportXlsx = onExportXlsx,
        onExportImage = onExportImage
    )
}
```

把标题说明更新为：

```kotlin
Text("权限、记录来源、记录导出和记账配置。", ...)
```

新增组合段，导出配置面板必须在两张入口卡之后：

```kotlin
@Composable
private fun RecordSourceAndExportSection(
    sourceSetups: List<NotificationSourceSetup>,
    onOpenSources: () -> Unit,
    onExportCsv: (ExportDateRange) -> Unit,
    onExportXlsx: (ExportDateRange) -> Unit,
    onExportImage: (ExportDateRange) -> Unit
) {
    BoxWithConstraints {
        val columns = recordEntryColumnsFor(maxWidth)
        var exportPanelVisible by rememberSaveable { mutableStateOf(false) }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (columns == 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    SourceEntryCard(sourceSetups, onOpenSources, Modifier.weight(1f))
                    RecordExportEntryCard(
                        onClick = { exportPanelVisible = !exportPanelVisible },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                SourceEntryCard(sourceSetups, onOpenSources, Modifier.fillMaxWidth())
                RecordExportEntryCard(
                    onClick = { exportPanelVisible = !exportPanelVisible },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (exportPanelVisible) {
                ExportActionsPanel(onExportCsv, onExportXlsx, onExportImage)
            }
        }
    }
}
```

为 `SourceEntryCard` 增加 `modifier: Modifier = Modifier` 参数，并将它传给最外层 `GlassCard`。新增导出入口卡：

```kotlin
@Composable
private fun RecordExportEntryCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(13.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(SuishoujiColors.MossGreen.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                FlatIcon(FlatIconKind.TABLE_FILE, SuishoujiColors.MossGreen, Modifier.size(23.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("记录导出", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = SuishoujiColors.TextPrimary)
                Text("导出 CSV、XLSX 或图片账单。", style = MaterialTheme.typography.bodySmall, color = SuishoujiColors.TextSecondary)
            }
            Text("导出  ›", style = MaterialTheme.typography.labelSmall, color = SuishoujiColors.MossGreen)
        }
    }
}
```

在 `recordEntryColumnsFor` 之后定义并同时应用于 `SourceEntryCard` 与 `RecordExportEntryCard`：

```kotlin
internal val RecordEntryCardMinHeight = 152.dp

modifier
    .fillMaxWidth()
    .heightIn(min = RecordEntryCardMinHeight)
```

在 `UiLayoutMetricsTest` 加入 `recordSourceAndExportCardsKeepTheSameMinimumHeight`，断言该度量为 `152.dp`。先运行测试确认常量未解析而失败，再加入常量和两个卡片的 `heightIn`，最后与既有布局测试一起验证通过。

- [x] **Step 4: 从混合面板中移除所有导入 UI，只保留导出范围和格式**

删除 `ImportExportActions`、`ImportExportPanel` 和其中的 `IMPORT` 分支。新增：

```kotlin
@Composable
private fun ExportActionsPanel(
    onExportCsv: (ExportDateRange) -> Unit,
    onExportXlsx: (ExportDateRange) -> Unit,
    onExportImage: (ExportDateRange) -> Unit
) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    var selectedRange by remember { mutableStateOf(ExportDateRange.all()) }

    fun chooseCustomRange() {
        DatePickerDialog(
            context,
            { _, startYear, startMonth, startDay ->
                val start = LocalDate.of(startYear, startMonth + 1, startDay)
                DatePickerDialog(
                    context,
                    { _, endYear, endMonth, endDay ->
                        if (!end.isBefore(start)) {
                            selectedRange = ExportDateRange.custom(
                                start,
                                LocalDate.of(endYear, endMonth + 1, endDay),
                                zone
                            )
                        }
                    },
                    start.year,
                    start.monthValue - 1,
                    start.dayOfMonth
                ).show()
            },
            today.year,
            today.monthValue - 1,
            today.dayOfMonth
        ).show()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SuishoujiColors.MistBlue.copy(alpha = 0.07f))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("导出范围：${selectedRange.label}", style = MaterialTheme.typography.bodySmall, color = SuishoujiColors.TextPrimary)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton(onClick = { selectedRange = ExportDateRange.all() }, modifier = Modifier.weight(1f)) { Text("全部") }
            TextButton(onClick = { selectedRange = ExportDateRange.month(today, zone) }, modifier = Modifier.weight(1f)) { Text("本月") }
            TextButton(onClick = { selectedRange = ExportDateRange.year(today, zone) }, modifier = Modifier.weight(1f)) { Text("今年") }
            TextButton(onClick = ::chooseCustomRange, modifier = Modifier.weight(1f)) { Text("自定义") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { onExportCsv(selectedRange) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SuishoujiColors.MossGreen.copy(alpha = 0.10f),
                    contentColor = SuishoujiColors.MossGreen
                )
            ) { Text("CSV") }
            OutlinedButton(
                onClick = { onExportXlsx(selectedRange) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SuishoujiColors.MistBlue.copy(alpha = 0.12f),
                    contentColor = SuishoujiColors.MistBlue
                )
            ) { Text("XLSX") }
            OutlinedButton(
                onClick = { onExportImage(selectedRange) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SuishoujiColors.WarmOrange.copy(alpha = 0.10f),
                    contentColor = SuishoujiColors.WarmOrange
                )
            ) { Text("图片") }
        }
    }
}
```

注意：写入 `ExportActionsPanel` 时，完整保留当前四个范围按钮、三种格式按钮及其现有回调；禁止新增默认导出格式，禁止改写 `MainActivity` 的 Activity Result 或任一导出器。

- [x] **Step 5: 将清除数据移到独立数据维护卡**

新增：

```kotlin
@Composable
private fun DataMaintenanceCard(onClearData: (DataClearSelection) -> Unit) {
    var clearDialogVisible by rememberSaveable { mutableStateOf(false) }
    SettingCard(
        title = "数据维护",
        subtitle = "按需清除本地账本、学习规则、分类或导入报告。"
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { clearDialogVisible = true }) {
                Text("清除数据", color = SuishoujiColors.DustyRed)
            }
        }
    }
    if (clearDialogVisible) {
        DataClearDialog(
            onDismiss = { clearDialogVisible = false },
            onConfirm = {
                onClearData(it)
                clearDialogVisible = false
            }
        )
    }
}
```

在管理分类之后插入：

```kotlin
item { DataMaintenanceCard(onClearData) }
```

保留 `DataClearDialog`、勾选范围与“通知读取授权会保留”的现有安全文案，不得调用任何自动清除操作。

- [x] **Step 6: 让来源详情完整承接导入反馈**

在 `SettingsScreen` 调用来源详情时传入：

```kotlin
importProgressMessage = importProgressMessage
```

并扩展签名：

```kotlin
private fun SourceSettingsScreen(
    notificationEnabled: Boolean,
    notificationSourceSetups: List<NotificationSourceSetup>,
    sourceStatuses: List<SourceStatus>,
    importProgressMessage: String?,
    onOpenNotificationSourceSettings: (NotificationSourcePlatform) -> Unit,
    onImportData: () -> Unit,
    onImportImage: () -> Unit,
    onOpenManualEntry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
)
```

在“其他记录方式”标题之前加入全行跨度的导入进度：

```kotlin
if (importProgressMessage != null) {
    item(span = { GridItemSpan(maxLineSpan) }) {
        ImportProgressRow(importProgressMessage)
    }
}
```

把 `RecordMethodCard` 签名扩展为：

```kotlin
private fun RecordMethodCard(
    status: SourceStatus,
    enabled: Boolean,
    onClick: () -> Unit
)
```

并在卡片与按钮上同时传入 `enabled`。调用处使用：

```kotlin
enabled = importProgressMessage == null || status.source == SourceType.MANUAL
```

这样导入进行时只禁用表格和图片入口，手动记账、导出和通知设置仍可用。

- [x] **Step 7: 编译并运行相关 JVM 回归**

Run:

```powershell
Push-Location Y:\
.\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.ui.UiLayoutMetricsTest --tests com.nanzhufeng.expensecapture.viewmodel.CapturePanelUiStateTest :app:compileDebugKotlin --no-daemon
Pop-Location
```

Expected: BUILD SUCCESSFUL。

- [x] **Step 8: 提交功能收拢改动**

```powershell
git add app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt app/src/test/java/com/nanzhufeng/expensecapture/ui/UiLayoutMetricsTest.kt
git commit -m "feat: consolidate imports and add record export card"
```

## Task 4: 端到端验证、交接与本地提交

**Files:**
- Modify: `docs/dev-handoff.md`
- Modify: `docs/local-build-and-device-check.md`

**Interfaces:**
- Consumes: Task 1 的入口宽度回归、Task 2 的底栏宽度回归、Task 3 的设置页入口与现有导出回调。
- Produces: 可复现的构建与 Find N5 双屏检查记录。

- [x] **Step 1: 强制运行完整 JVM 测试与 Debug 构建**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME='C:\Users\Administrator\AppData\Local\Android\Sdk'
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
Push-Location Y:\
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --rerun-tasks --no-daemon
Pop-Location
```

Expected: `BUILD SUCCESSFUL`。

- [x] **Step 2: 覆盖安装并恢复 Find N5 前台 App**

Run:

```powershell
$adb='C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe'
& $adb -s 3B157F009E800000 install -r 'C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem\app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk'
& $adb -s 3B157F009E800000 shell am start --activity-reorder-to-front -n com.nanzhufeng.expensecapture/.MainActivity
```

Expected: 安装输出 `Success`，主界面恢复前台；禁止卸载、清数据或运行 instrumentation。

- [x] **Step 3: Find N5 展开与外屏核对**（CSV 到达系统保存流程但受设备隐私验证拦截，未输入凭据或写入文件；详情见本计划记录和设备检查文档。）

在展开内屏进入设置：

1. 确认“记录来源”和“记录导出”两张入口卡并排，未开启导出面板时两者均无空白拉伸。
2. 点击“记录导出”，确认范围和三种格式在入口卡下方全宽显示；逐一点击 CSV、XLSX、图片导出动作进入既有系统保存流程后取消，不覆盖或新增文件。
3. 进入记录来源，确认表格导入、图片导入、手动记账仍按单列显示；逐一打开其既有入口后返回，不选择文件、不保存账目。
4. 依次在首页、流水、图表和设置之间切换，确认四个标签均保持相同横向位置与占位宽度；展开内屏整体向内收，中央“+”位置和点击行为不变。

折叠外屏后进入设置：

1. 确认记录导出卡紧邻记录来源卡下方。
2. 确认两张入口不是并排，导出面板在导出卡下方完整显示。
3. 不改变任何平台通知开关。
4. 依次切换四个标签，确认底栏保持原有边距且选中状态不改变任何标签的位置。

- [x] **Step 4: 更新交接文档**

在 `docs/dev-handoff.md` 增加以下事实：

```markdown
- 设置页导入入口已收拢到“记录来源 → 其他记录方式”；首页不再重复表格或图片导入按钮。记录导出为独立卡，外屏紧随来源卡，>=440dp 与来源卡并排，范围与格式面板全宽。数据维护独立承接清除数据。
```

在 `docs/local-build-and-device-check.md` 新增本轮实际的 JVM、构建、覆盖安装及 Find N5 外屏/内屏结果；未做的设备操作必须明确写未执行。

- [x] **Step 5: 提交验证和交接记录**

```powershell
git add docs/dev-handoff.md docs/local-build-and-device-check.md
git commit -m "docs: record export layout verification"
```

## Self-Review

- 规格覆盖：Task 1 锁定唯一 440dp 来源/导出响应式边界；Task 2 锁定底栏展开内屏比例；Task 3 去重导入入口、保留导入反馈、独立记录导出和数据维护；Task 4 覆盖构建、Find N5 双屏检查与交接。
- 占位检查：所有代码步骤给出具体函数、签名、命令和预期结果；没有未定义的后续实现引用。
- 类型一致性：`recordEntryColumnsFor` 在首页与来源详情共用；两个底栏度量函数只由 `MainBottomBar` 与 `BottomItem` 使用；`RecordExportEntryCard` 只触发展开状态；`ExportActionsPanel` 只接收三种导出回调；导入回调仅传入 `SourceSettingsScreen`。
