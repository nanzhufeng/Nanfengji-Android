<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记全 App 同类信息整合实施计划

> **执行要求：** 使用 `superpowers:executing-plans` 在当前主任务内逐项实施；项目规则禁止子代理。每个生产改动先写失败契约，再做最小实现，完成声明前使用 `superpowers:verification-before-completion`。

**目标：** 在不改变业务规则、导航目标和数据行为的前提下，为流水与图表建立唯一共享筛选表现层，重组设置页信息层级，并固定记账表单与图片导入复核的唯一入口边界。

**架构：** `ui/common` 只拥有无业务状态的 Compose 表现组件；流水、图表、设置和导入页面继续拥有各自枚举、状态与回调。页面通过显示模型和回调组装共享组件，不允许共享层发起导航、查询、写账、导入、导出或清除。

**技术栈：** Kotlin 2.0.20、Jetpack Compose、Material 3、JUnit4、Android Gradle Plugin、ADB。

**依据规格：** `docs/superpowers/specs/2026-07-15-nanfengji-shared-interaction-pages-design.md`

## Global Constraints

- Git 根目录固定为 `C:\Users\Administrator\Documents\软件开发`；项目目录固定为 `ExpenseCaptureSystem`。
- 保持单主代理、一次一事、顺序执行；不得启用子代理或并行编辑。
- `docs/CURRENT_HANDOFF.md`、`docs/next-codex-prompt.md` 及未跟踪的 `docs/superpowers/plans/2026-07-15-nanfengji-shared-interaction-home-pilot.md` 是受保护成果，不得覆盖、暂存或提交。
- 禁止 reset、restore、checkout、clean、stash、删除未知文件；只暂存本计划明确列出的文件。
- 原始中文路径只做源文件编辑；Gradle 验证使用新的 ASCII 镜像 `C:\nfg-ecs-shared-ui-c-20260715`，复制只用 `robocopy /E`，禁止 `/MIR`。
- 首页统计顺序、消费日历、饼图、分类数量、查询窗口、数据库、流水写入、导入导出协议和导航目标保持不变。
- C 阶段不新增缓存、保留周期或存储清理；这些属于 D 阶段。
- 设备验收只允许 `emulator-5554`，仅 `adb install -r` 覆盖安装；不得卸载、清数据、删账、保存表单、确认导入、执行清除或操作 Find N5/外部消费 App。

---

## 文件结构

- 新建 `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/FilterControls.kt`：唯一筛选栏、筛选项、弹层选项行及纯颜色函数。
- 新建 `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/SectionHeader.kt`：设置页等页面可复用的纯标题/说明布局。
- 修改 `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt`：保留流水筛选业务状态，只改为组装共享表现组件。
- 修改 `app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt`：保留图表筛选业务状态与饼图，只改为组装共享表现组件。
- 修改 `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`：按任务分组现有入口，复用 `GroupedActionCard`，隔离危险操作。
- 新建 `app/src/test/java/com/nanzhufeng/expensecapture/ui/common/FilterControlsContractTest.kt`：共享层能力与无业务依赖契约。
- 新建 `app/src/test/java/com/nanzhufeng/expensecapture/ui/capture/LedgerFilterAssemblyContractTest.kt`：流水四项筛选和共享实现契约。
- 新建 `app/src/test/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsFilterAssemblyContractTest.kt`：图表三项筛选和饼图保真契约。
- 新建 `app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/SettingsRootInteractionContractTest.kt`：设置分组顺序、入口、危险操作和 DEBUG 诊断契约。
- 新建 `app/src/test/java/com/nanzhufeng/expensecapture/ui/UnifiedFormBoundaryContractTest.kt`：记账表单唯一实现与图片复核阻断契约。
- 修改 `docs/architecture-governance.md`：将同类交互共享所有者状态更新到 C 阶段。
- 新建 `docs/superpowers/design-qa/2026-07-15-shared-interaction-pages.md`：记录自动验证、模拟器证据和未验证边界。

## Task 1：建立共享筛选表现层与分组标题

**Files:**

- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/FilterControls.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/SectionHeader.kt`
- Create test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/common/FilterControlsContractTest.kt`

**Interfaces:**

- Produces: `FilterBarItemSpec`、`FilterBar(items, modifier)`、`FilterBarItem(item, modifier)`、`SelectionSheetOption(label, selected, accent, iconContainerShape, icon, onClick)`、`SectionHeader(title, description, trailing)`。
- Consumes: 仅 Compose、Material 3、`Color`、`Shape`；不得依赖任何页面包或业务枚举。

- [ ] **Step 1: 写失败契约**

```kotlin
package com.nanzhufeng.expensecapture.ui.common

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterControlsContractTest {
    private val filterFile = File("src/main/java/com/nanzhufeng/expensecapture/ui/common/FilterControls.kt")
    private val sectionFile = File("src/main/java/com/nanzhufeng/expensecapture/ui/common/SectionHeader.kt")

    @Test
    fun sharedControlsOwnOnlyPresentationAndCallbacks() {
        assertTrue("必须建立共享筛选表现层", filterFile.isFile)
        val source = filterFile.readText()
        listOf("data class FilterBarItemSpec(", "fun FilterBar(", "fun FilterBarItem(", "fun SelectionSheetOption(")
            .forEach { assertTrue("缺少 $it", source.contains(it)) }
        listOf("ui.capture", "ui.analytics", "ui.settings", "Ledger", "ReportRange", "ChartMode", "SourceType")
            .forEach { assertFalse("共享层不应依赖 $it", source.contains(it)) }
        assertTrue(source.contains("require(items.size in 1..4)"))
        assertTrue(source.contains("Role.Button"))
        assertTrue(source.contains("TextOverflow.Ellipsis"))
    }

    @Test
    fun sectionHeaderIsAStatelessCommonSurface() {
        assertTrue("必须建立共享分组标题", sectionFile.isFile)
        val source = sectionFile.readText()
        assertTrue(source.contains("fun SectionHeader("))
        assertFalse(source.contains("remember"))
        assertFalse(source.contains("ViewModel"))
    }
}
```

- [ ] **Step 2: 在 ASCII 镜像运行测试并确认失败**

首次创建镜像：

```powershell
$source = 'C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem'
$mirror = 'C:\nfg-ecs-shared-ui-c-20260715'
robocopy $source $mirror /E /XD .git .gradle build
if ($LASTEXITCODE -ge 8) { throw "robocopy failed: $LASTEXITCODE" }
```

运行：

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME = 'C:\Users\Administrator\AppData\Local\Android\Sdk'
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
Set-Location 'C:\nfg-ecs-shared-ui-c-20260715'
.\gradlew.bat testDebugUnitTest --tests "*FilterControlsContractTest"
```

Expected: FAIL，提示共享文件不存在。

- [ ] **Step 3: 实现纯表现组件**

`FilterControls.kt` 必须实现以下完整接口和行为：

```kotlin
data class FilterBarItemSpec(
    val key: String,
    val valueLabel: String,
    val accent: Color,
    val active: Boolean = true,
    val onClick: () -> Unit
)

@Composable
fun FilterBar(items: List<FilterBarItemSpec>, modifier: Modifier = Modifier) {
    require(items.size in 1..4)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.98f))
            .border(1.dp, Color(0xFFEAF0F7).copy(alpha = 0.72f), RoundedCornerShape(22.dp))
            .padding(horizontal = 7.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                key(item.key) { FilterBarItem(item, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun FilterBarItem(item: FilterBarItemSpec, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(filterChipSurface(item.accent, item.active))
            .border(1.dp, tintedListBorder(item.accent, item.active), RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = item.onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "${item.valueLabel}⌄",
            style = MaterialTheme.typography.bodySmall,
            color = item.accent,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SelectionSheetOption(
    label: String,
    selected: Boolean,
    accent: Color,
    iconContainerShape: Shape = RoundedCornerShape(13.dp),
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) tintedListSurface(accent, true) else Color.White)
            .border(1.dp, tintedListBorder(accent, selected), RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(iconContainerShape)
                .background(accent.copy(alpha = if (selected) 0.15f else 0.07f)),
            contentAlignment = Alignment.Center
        ) { icon() }
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = SuishoujiColors.TextPrimary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
        if (selected) Text("已选", style = MaterialTheme.typography.labelSmall, color = accent)
    }
}
```

颜色函数必须原样迁移两页面现有算法：激活列表强度 `0.055f`，激活筛选项强度 `0.06f`，非激活筛选项强度 `0.026f`，激活边框 alpha `0.13f`。

`SectionHeader.kt`：

```kotlin
@Composable
fun SectionHeader(
    title: String,
    description: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = SuishoujiColors.TextPrimary)
            description?.takeIf(String::isNotBlank)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = SuishoujiColors.TextSecondary)
            }
        }
        trailing?.invoke()
    }
}
```

- [ ] **Step 4: 同步镜像并确认测试通过**

Run: 重跑 Task 1 的 `robocopy` 与 Gradle 命令。
Expected: `FilterControlsContractTest` PASS。

- [ ] **Step 5: 提交 Task 1**

```powershell
git add -- 'ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/common/FilterControls.kt' 'ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/common/SectionHeader.kt' 'ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/ui/common/FilterControlsContractTest.kt'
git commit -m "feat: 建立共享筛选交互组件"
```

## Task 2：迁移流水四项筛选

**Files:**

- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt`
- Create test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/capture/LedgerFilterAssemblyContractTest.kt`

**Interfaces:**

- Consumes: Task 1 的 `FilterBar`、`FilterBarItemSpec`、`SelectionSheetOption`。
- Preserves: `LedgerGroupMode`、`LedgerDateFilter`、`LedgerSheet`、来源/分类回调、日期选择和弹层状态。

- [ ] **Step 1: 写失败契约**

```kotlin
package com.nanzhufeng.expensecapture.ui.capture

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerFilterAssemblyContractTest {
    private val source = File("src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt").readText()

    @Test
    fun ledgerKeepsFourBusinessFiltersAndDelegatesRendering() {
        val bar = source.substringAfter("private fun LedgerBottomFilterBar(")
            .substringBefore("private fun LedgerFilterSheet(")
        assertEquals(4, Regex("FilterBarItemSpec\\(").findAll(bar).count())
        listOf("LedgerSheet.TIME", "LedgerSheet.CATEGORY", "LedgerSheet.SOURCE", "LedgerSheet.MORE")
            .forEach { assertTrue("缺少 $it", bar.contains(it)) }
        assertTrue(source.contains("SelectionSheetOption("))
        assertFalse(source.contains("private fun BottomFilterItem("))
        assertFalse(source.contains("private fun SheetOption("))
        assertFalse(source.contains("private fun filterChipSurface("))
        assertFalse(source.contains("private fun tintedListSurface("))
        assertFalse(source.contains("private fun tintedListBorder("))
    }
}
```

- [ ] **Step 2: 运行并确认失败**

Run: `.\gradlew.bat testDebugUnitTest --tests "*LedgerFilterAssemblyContractTest"`
Expected: FAIL，页面仍使用私有筛选实现。

- [ ] **Step 3: 最小迁移流水页面**

将 `LedgerBottomFilterBar` 改为：

```kotlin
FilterBar(
    modifier = Modifier
        .padding(bottom = 8.dp)
        .softLayerShadow(RoundedCornerShape(22.dp), elevation = 6.dp, ambientAlpha = 0x06, spotAlpha = 0x12),
    items = listOf(
        FilterBarItemSpec("time", groupMode.label, SuishoujiColors.WarmOrange) { onOpen(LedgerSheet.TIME) },
        FilterBarItemSpec("category", categoryFilter?.label ?: "全部分类", SuishoujiColors.MossGreen) { onOpen(LedgerSheet.CATEGORY) },
        FilterBarItemSpec("source", sourceFilter?.displayLabel() ?: "全部平台", SuishoujiColors.MistBlue) { onOpen(LedgerSheet.SOURCE) },
        FilterBarItemSpec("range", rangeLabel, SuishoujiColors.WarmOrange) { onOpen(LedgerSheet.MORE) }
    )
)
```

新增仅负责业务图标适配的薄函数：

```kotlin
@Composable
private fun LedgerSheetOption(
    label: String,
    selected: Boolean,
    accent: Color,
    iconKind: FlatIconKind,
    onClick: () -> Unit
) = SelectionSheetOption(
    label = label,
    selected = selected,
    accent = accent,
    iconContainerShape = CircleShape,
    icon = { FlatIcon(kind = iconKind, color = accent, modifier = Modifier.size(18.dp)) },
    onClick = onClick
)
```

把原 `SheetOption` 调用改为 `LedgerSheetOption`，删除三项私有颜色函数、`BottomFilterItem` 和原 `SheetOption`。不改 `LedgerFilterSheet` 的枚举、循环、日期按钮或回调。

- [ ] **Step 4: 运行定向测试**

Run: `.\gradlew.bat testDebugUnitTest --tests "*FilterControlsContractTest" --tests "*LedgerFilterAssemblyContractTest"`
Expected: PASS。

- [ ] **Step 5: 提交 Task 2**

```powershell
git add -- 'ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt' 'ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/ui/capture/LedgerFilterAssemblyContractTest.kt'
git commit -m "refactor: 流水筛选复用共享组件"
```

## Task 3：迁移图表三项筛选并锁定饼图

**Files:**

- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt`
- Create test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsFilterAssemblyContractTest.kt`

**Interfaces:**

- Consumes: Task 1 的共享筛选表现层。
- Preserves: `ReportRange`、`ChartMode`、`BarMode`、自定义日期、`DonutChart` 和明细入口。

- [ ] **Step 1: 写失败契约**

```kotlin
package com.nanzhufeng.expensecapture.ui.analytics

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsFilterAssemblyContractTest {
    private val source = File("src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt").readText()

    @Test
    fun analyticsKeepsThreeFiltersAndTheExistingPieChart() {
        val bar = source.substringAfter("private fun ReportBottomFilterBar(")
            .substringBefore("private fun ReportFilterSheet(")
        assertEquals(3, Regex("FilterBarItemSpec\\(").findAll(bar).count())
        listOf("ReportFilterSheet.RANGE", "ReportFilterSheet.CHART", "ReportFilterSheet.DIMENSION")
            .forEach { assertTrue("缺少 $it", bar.contains(it)) }
        assertTrue(source.contains("ChartMode.PIE -> ReportCard"))
        assertTrue(source.contains("DonutChart("))
        assertTrue(source.contains("SelectionSheetOption("))
        assertFalse(source.contains("private fun ReportBottomFilterItem("))
        assertFalse(source.contains("private fun SheetOption("))
        assertFalse(source.contains("private fun filterChipSurface("))
        assertFalse(source.contains("private fun tintedListSurface("))
        assertFalse(source.contains("private fun tintedListBorder("))
    }
}
```

- [ ] **Step 2: 运行并确认失败**

Run: `.\gradlew.bat testDebugUnitTest --tests "*AnalyticsFilterAssemblyContractTest"`
Expected: FAIL，图表仍使用私有筛选实现。

- [ ] **Step 3: 最小迁移图表页面**

`ReportBottomFilterBar` 改为组装三个 `FilterBarItemSpec`：

```kotlin
FilterBar(
    modifier = modifier,
    items = listOf(
        FilterBarItemSpec("range", range, SuishoujiColors.WarmOrange) { onOpen(ReportFilterSheet.RANGE) },
        FilterBarItemSpec("chart", chartMode, SuishoujiColors.MossGreen) { onOpen(ReportFilterSheet.CHART) },
        FilterBarItemSpec("dimension", dimension, SuishoujiColors.MistBlue) { onOpen(ReportFilterSheet.DIMENSION) }
    )
)
```

新增薄适配函数：

```kotlin
@Composable
private fun ReportSheetOption(
    label: String,
    selected: Boolean,
    accent: Color,
    iconKind: FlatIconKind,
    onClick: () -> Unit
) = SelectionSheetOption(
    label = label,
    selected = selected,
    accent = accent,
    icon = { FlatIcon(kind = iconKind, color = accent, modifier = Modifier.size(18.dp)) },
    onClick = onClick
)
```

把原 `SheetOption` 调用改为 `ReportSheetOption`，删除三项私有颜色函数、`ReportBottomFilterItem` 和原 `SheetOption`。不得编辑 `ChartMode.PIE` 分支、`DonutChart`、分类聚合或明细导航。

- [ ] **Step 4: 运行流水与图表定向测试**

Run: `.\gradlew.bat testDebugUnitTest --tests "*FilterControlsContractTest" --tests "*LedgerFilterAssemblyContractTest" --tests "*AnalyticsFilterAssemblyContractTest"`
Expected: PASS。

- [ ] **Step 5: 提交 Task 3**

```powershell
git add -- 'ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt' 'ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsFilterAssemblyContractTest.kt'
git commit -m "refactor: 图表筛选复用共享组件"
```

## Task 4：按任务重组设置首页

**Files:**

- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Modify test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreenLayoutTest.kt`
- Create test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/SettingsRootInteractionContractTest.kt`

**Interfaces:**

- Consumes: `SectionHeader`、现有 `GroupedActionCard` / `GroupedActionItem`。
- Preserves: `onOpenSources`、`onOpenSubscriptions`、`onOpenCategories`、三种导出回调、`onOpenBackupRestore`、`onOpenOcrDiagnostics` 和 `onClearData`。

- [ ] **Step 1: 写失败契约**

```kotlin
package com.nanzhufeng.expensecapture.ui.settings

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRootInteractionContractTest {
    private val source = File("src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt").readText()

    @Test
    fun rootUsesStableTaskOrderAndKeepsEveryExistingAction() {
        val root = source.substringAfter("private fun SettingsRootScreen(")
            .substringBefore("private fun ImportReportCard(")
        val titles = listOf("采集与权限", "账本与分类", "导入、导出与备份", "存储与诊断", "危险操作")
        val positions = titles.map { root.indexOf("title = \"$it\"") }
        assertTrue("设置分组必须全部存在", positions.all { it >= 0 })
        assertTrue("设置分组顺序错误", positions.zipWithNext().all { (a, b) -> a < b })
        listOf(
            "onOpenSources", "onOpenSubscriptions", "onOpenCategories", "onExportCsv",
            "onExportXlsx", "onExportImage", "onOpenBackupRestore", "onClearData"
        ).forEach { assertTrue("根页面丢失动作 $it", root.contains(it)) }
        assertTrue(root.contains("SettingsLedgerAndCategorySection("))
        assertTrue(root.contains("SettingsTransferSection("))
        assertTrue(root.indexOf("DataMaintenanceCard(") > root.indexOf("title = \"危险操作\""))
    }

    @Test
    fun dangerousAndDebugActionsKeepTheirGuards() {
        assertTrue(source.contains("if (BuildConfig.DEBUG)"))
        assertTrue(source.contains("DataClearDialog("))
        assertTrue(source.contains("clearDialogVisible = true"))
        assertTrue(source.contains("onClearData(it)"))
    }
}
```

- [ ] **Step 2: 运行并确认失败**

Run: `.\gradlew.bat testDebugUnitTest --tests "*SettingsRootInteractionContractTest"`
Expected: FAIL，当前设置首页尚无五个稳定分组。

- [ ] **Step 3: 组装五个稳定分组**

在 `SettingsRootScreen` 中按以下顺序使用 `SectionHeader`，每个标题与其内容保持在相邻 `LazyColumn.item`：

```kotlin
SectionHeader(title = "采集与权限", description = "管理记录来源和采集入口。")
SourceEntryCard(onOpenSources)

SectionHeader(title = "账本与分类", description = "管理周期性支出和账本分类。")
SettingsLedgerAndCategorySection(subscriptionPlanCount, nearestSubscriptionDue, onOpenSubscriptions, onOpenCategories)

SectionHeader(title = "导入、导出与备份", description = "迁移、留存或恢复账本数据。")
SettingsTransferSection(onExportCsv, onExportXlsx, onExportImage, onOpenBackupRestore)

SectionHeader(title = "存储与诊断", description = "查看计价口径和只读诊断。")
// 保留原计价口径 SettingCard；DEBUG 时紧随其后显示 OCR 诊断。

SectionHeader(title = "危险操作", description = "以下操作可能移除本地数据，请先确认范围。")
DataMaintenanceCard(onClearData)
```

`SettingsLedgerAndCategorySection` 必须是两格共享卡，每格独立点击：

```kotlin
@Composable
private fun SettingsLedgerAndCategorySection(
    planCount: Int,
    nearestDue: LocalDate?,
    onOpenSubscriptions: () -> Unit,
    onOpenCategories: () -> Unit
) {
    val subscriptionSummary = if (planCount == 0) "尚未添加" else "$planCount 项计划"
    val subscriptionDescription = when {
        planCount == 0 -> "按月或按年记录定期支出。"
        nearestDue != null -> "最近 ${nearestDue.monthValue}月${nearestDue.dayOfMonth}日扣款"
        else -> "已启用，当前没有近期扣款日期。"
    }
    GroupedActionCard(
        items = listOf(
            GroupedActionItem(
                key = "subscriptions", title = "定期扣款", supportingText = subscriptionDescription,
                valueText = subscriptionSummary, accent = SuishoujiColors.SoftPurple,
                icon = { FlatIcon(FlatIconKind.CALENDAR, SuishoujiColors.SoftPurple, Modifier.size(20.dp)) },
                onClick = onOpenSubscriptions
            ),
            GroupedActionItem(
                key = "categories", title = "管理分类", supportingText = "新增、改名和删除二级分类。",
                valueText = "打开", accent = SuishoujiColors.MossGreen,
                icon = { FlatIcon(FlatIconKind.BOX, SuishoujiColors.MossGreen, Modifier.size(20.dp)) },
                onClick = onOpenCategories
            )
        )
    )
}
```

`SettingsTransferSection` 必须拥有自身可保存的展开状态；导出与备份两格分别点击，展开后复用原 `ExportActionsPanel`：

```kotlin
@Composable
private fun SettingsTransferSection(
    onExportCsv: (ExportDateRange) -> Unit,
    onExportXlsx: (ExportDateRange) -> Unit,
    onExportImage: (ExportDateRange) -> Unit,
    onOpenBackupRestore: () -> Unit
) {
    var exportPanelVisible by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GroupedActionCard(
            items = listOf(
                GroupedActionItem(
                    key = "export", title = "记录导出", supportingText = "CSV、XLSX 或图片账单。",
                    valueText = if (exportPanelVisible) "收起" else "展开", accent = SuishoujiColors.MossGreen,
                    icon = { FlatIcon(FlatIconKind.TABLE_FILE, SuishoujiColors.MossGreen, Modifier.size(20.dp)) },
                    onClick = { exportPanelVisible = !exportPanelVisible }
                ),
                GroupedActionItem(
                    key = "backup", title = "备份与恢复", supportingText = "完整迁移或校验后恢复账本。",
                    valueText = "打开", accent = SuishoujiColors.WarmOrange,
                    icon = { FlatIcon(FlatIconKind.BOOK, SuishoujiColors.WarmOrange, Modifier.size(20.dp)) },
                    onClick = onOpenBackupRestore
                )
            )
        )
        if (exportPanelVisible) ExportActionsPanel(onExportCsv, onExportXlsx, onExportImage)
    }
}
```

删除已无调用的 `SubscriptionEntryCard`、`RecordSourceAndExportSection`、`RecordExportEntryCard`、`ExportCardHeightPolicy` 和 `exportCardHeightPolicy`。同步删除 `SettingsScreenLayoutTest` 中旧导出卡高度策略测试；`recordEntryColumnsFor` 仍由记录来源次级页的响应式网格使用，必须保留。保留 `SourceEntryCard`、`RecordEntryCardMinHeight`、`ExportActionsPanel`、`DataMaintenanceCard`、`DataClearDialog`、计价口径内容和 DEBUG 条件。

- [ ] **Step 4: 运行设置与共享组件测试**

Run: `.\gradlew.bat testDebugUnitTest --tests "*GroupedActionCardContractTest" --tests "*UiLayoutMetricsTest" --tests "*SettingsScreenLayoutTest" --tests "*FilterControlsContractTest" --tests "*SettingsRootInteractionContractTest"`
Expected: PASS。

- [ ] **Step 5: 提交 Task 4**

```powershell
git add -- 'ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt' 'ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreenLayoutTest.kt' 'ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/SettingsRootInteractionContractTest.kt'
git commit -m "refactor: 按任务整合设置入口"
```

## Task 5：固定唯一表单与图片复核边界

**Files:**

- Create test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/UnifiedFormBoundaryContractTest.kt`

**Interfaces:**

- Verifies: `ExpenseEditScreen` 是记一笔/编辑流水唯一实现；`ImageImportReviewScreen` 不复用普通记账表单，仍由 `result.canCommit` 控制确认动作。
- Production changes: 无。现有边界已经符合规格，避免无收益抽取 `FormSection`。

- [ ] **Step 1: 写特征契约**

```kotlin
package com.nanzhufeng.expensecapture.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnifiedFormBoundaryContractTest {
    private val sourceRoot = File("src/main/java/com/nanzhufeng/expensecapture")
    private val editor = File(sourceRoot, "ui/capture/ExpenseEditScreen.kt").readText()
    private val review = File(sourceRoot, "ui/settings/ImageImportReviewScreen.kt").readText()

    @Test
    fun manualAndExistingLedgerUseOneEditorImplementation() {
        val declarations = sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sumOf { Regex("fun ExpenseEditScreen\\(").findAll(it.readText()).count() }
        assertEquals(1, declarations)
        assertTrue(editor.contains("text = if (isNew) \"记一笔\" else \"编辑流水\""))
        assertTrue(editor.contains("if (amountPadVisible)"))
        assertTrue(editor.contains("onSave("))
    }

    @Test
    fun imageReviewKeepsItsSourceEvidenceGate() {
        assertFalse(review.contains("ExpenseEditScreen("))
        assertTrue(review.contains("if (result.canCommit)"))
        assertTrue(review.contains("onReviewReady(result.report)"))
        assertTrue(review.contains("我已逐项核对原图"))
    }
}
```

- [ ] **Step 2: 运行特征契约**

Run: `.\gradlew.bat testDebugUnitTest --tests "*UnifiedFormBoundaryContractTest"`
Expected: PASS；若失败，停止并按当前真实入口修正规格或最小修复边界，不得为了让测试通过而合并两种表单。

- [ ] **Step 3: 提交 Task 5**

```powershell
git add -- 'ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/ui/UnifiedFormBoundaryContractTest.kt'
git commit -m "test: 固定记账与图片复核表单边界"
```

## Task 6：静态、构建、文档与 emulator-5554 只读验收

**Files:**

- Modify: `docs/architecture-governance.md`
- Create: `docs/superpowers/design-qa/2026-07-15-shared-interaction-pages.md`
- Read only: `docs/CURRENT_HANDOFF.md`、`docs/next-codex-prompt.md`

**Interfaces:**

- Produces: C 阶段自动验证、APK 哈希、同视口截图、交互核验和边界结论。
- Preserves: 受保护交接文件、模拟器账本和 Find N5。

- [ ] **Step 1: 执行完整最小构建验证**

同步原项目到 ASCII 镜像后运行：

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME = 'C:\Users\Administrator\AppData\Local\Android\Sdk'
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
Set-Location 'C:\nfg-ecs-shared-ui-c-20260715'
.\gradlew.bat testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug --rerun-tasks
```

Expected: JVM 测试 0 failed、Android 测试源码编译成功、Debug APK 生成。记录测试数、任务数、警告和：

```powershell
Get-FileHash '.\app\build\outputs\apk\debug\app-debug.apk' -Algorithm SHA256
```

- [ ] **Step 2: 更新所有权与 QA 文档**

将 `docs/architecture-governance.md` 的“同类动作面板与交互分组”状态更新为：共享所有者包括 `GroupedActionCard`、`FilterBar`、`SelectionSheetOption`、`SectionHeader`；首页、流水、图表和设置已接入；业务筛选和导航仍归页面所有者。

QA 文档逐项记录：

- Task 1–5 的提交与实际测试结果。
- 饼图和首页未改的源码/截图证据。
- 设置五组及每格独立入口证据。
- 表单与图片复核边界契约。
- 构建、APK 哈希和警告。
- 模拟器只读结果、未执行动作和 Find N5 未验证边界。

- [ ] **Step 3: 覆盖安装到唯一授权模拟器**

```powershell
adb devices
adb -s emulator-5554 get-state
adb -s emulator-5554 install -r 'C:\nfg-ecs-shared-ui-c-20260715\app\build\outputs\apk\debug\app-debug.apk'
```

Expected: `emulator-5554` 为 `device`，安装返回 `Success`。所有后续 ADB 命令都必须带 `-s emulator-5554`。

- [ ] **Step 4: 执行只读交互与同视口视觉核验**

依次核验并在本地 QA 目录用 `adb -s emulator-5554 exec-out screencap -p` 保存截图：

1. 流水四个筛选都能打开、选择项和日期入口未丢失；不执行删除、复制、退款或编辑保存。
2. 图表三个筛选都能打开；饼图分类、小扇区、图例、明细进入与返回保持原样。
3. 设置五个分组顺序正确；定期扣款、管理分类、记录导出、备份与恢复四格分别可点击进入/展开并安全返回。
4. 导出只展开面板，不点击 CSV/XLSX/图片；清除数据只打开弹窗后取消。
5. 记一笔只查看金额键盘和字段后返回；编辑流水只查看原值后返回，不保存。
6. 图片导入复核仅在已有入口可达时只读查看；不确认导入、不补录、不移除暂存记录。
7. 首页与当前基线截图一致；图表饼图与 `nanfengji-c-audit/03-analytics-recapture.png` 并排比较无可见改变。

- [ ] **Step 5: 检查运行稳定性证据**

```powershell
adb -s emulator-5554 shell dumpsys gfxinfo com.nanzhufeng.expensecapture reset
# 对流水和设置执行只读滚动后：
adb -s emulator-5554 shell dumpsys gfxinfo com.nanzhufeng.expensecapture framestats
adb -s emulator-5554 shell dumpsys meminfo com.nanzhufeng.expensecapture
adb -s emulator-5554 logcat -d -t 1500
```

记录帧分布、单点内存和是否存在 App FATAL/ANR。单点内存只能作为基线，不得写成泄漏结论；宿主 qemu 崩溃与 App 崩溃必须分开。

- [ ] **Step 6: 完成 C 阶段审计并提交文档**

逐条对照规格第 9 节八项完成定义；任一项证据不足则继续补证，不得宣称 C 完成。只暂存两份干净文档：

```powershell
git add -- 'ExpenseCaptureSystem/docs/architecture-governance.md' 'ExpenseCaptureSystem/docs/superpowers/design-qa/2026-07-15-shared-interaction-pages.md'
git commit -m "docs: 记录统一交互阶段验收"
```

## C 阶段最终停止条件

只有 Task 1–6 全部通过、模拟器只读验收完成、受保护成果未被暂存或覆盖，才进入 D 阶段缓存与长期稳定性治理。构建通过不能替代模拟器验收，模拟器截图也不能替代可点击入口和状态保真核验。
