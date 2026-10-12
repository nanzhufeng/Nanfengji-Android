<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 首页消费详情入口 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 首页“今天消费”和“本周消费”打开精确、仅支出的平铺日明细，而不改变通用流水页。

**Architecture:** `AppNavigationState` 保存唯一的账本入口意图，首页消费入口使用专用意图而不是页面私有布尔值。`LedgerViewModel` 将入口意图映射为范围、`includedInSpending` 与有界直接明细窗口；`CapturePanelScreen` 只根据意图显示通用折叠分组或平铺日明细。

**Tech Stack:** Kotlin、Jetpack Compose、StateFlow、Room、JUnit、kotlinx-coroutines-test。

## Global Constraints

- 只修改导航、共享只读查询、流水展示及对应测试；不改账本写入、数据库数据或其他首页卡片。
- 今天使用 `[today 00:00, tomorrow 00:00)`；本周使用 `[Monday 00:00, next Monday 00:00)`；两者均为 `includedInSpending=true`。
- 首页消费详情不读取完整账本，仍使用既有 `LedgerQueryRepository` / `LedgerWindow` 的 300 条上限。
- 系统返回保留状态；底部“流水”是返回通用流水的显式重置边界。
- 设备安装或数据操作不属于本计划的验收范围。

---

### Task 1: 建立首页消费详情入口意图

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/navigation/AppNavigationState.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/AppNavigationViewModel.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/AppNavigationViewModelTest.kt`

**Interfaces:**
- Produces: `LedgerEntryMode.GENERIC` 和 `LedgerEntryMode.HOME_SPENDING`；`AppNavigationState.ledgerEntryMode`。
- Produces: `navigateToHomeSpendingLedger(filter: LedgerDateFilter)`，仅接受 `TODAY` 或 `WEEK`。
- Consumes: 后续任务使用 `navigationState.ledgerEntryMode`，不能在 `MainActivity` 建立第二套入口状态。

- [ ] **Step 1: 写失败测试**

在 `AppNavigationViewModelTest.kt` 增加：

```kotlin
@Test
fun homeSpendingNavigationKeepsRequestedRangeAndMarksDedicatedEntry() {
    val viewModel = AppNavigationViewModel(SavedStateHandle())

    viewModel.navigateToHomeSpendingLedger(LedgerDateFilter.WEEK)

    assertEquals(MainTab.LEDGER, viewModel.state.value.selectedTab)
    assertEquals(LedgerDateFilter.WEEK, viewModel.state.value.ledgerDateFilter)
    assertEquals(LedgerEntryMode.HOME_SPENDING, viewModel.state.value.ledgerEntryMode)
}

@Test(expected = IllegalArgumentException::class)
fun homeSpendingNavigationRejectsNonConsumptionRange() {
    AppNavigationViewModel(SavedStateHandle())
        .navigateToHomeSpendingLedger(LedgerDateFilter.MONTH)
}
```

- [ ] **Step 2: 运行失败测试**

Run: `gradlew.bat testDebugUnitTest --tests com.nanzhufeng.expensecapture.viewmodel.AppNavigationViewModelTest`

Expected: FAIL，因为 `LedgerEntryMode` 与 `navigateToHomeSpendingLedger` 尚不存在。

- [ ] **Step 3: 最小实现**

在 `AppNavigationState.kt` 声明：

```kotlin
enum class LedgerEntryMode { GENERIC, HOME_SPENDING }

data class AppNavigationState(
    val selectedTab: MainTab = MainTab.HOME,
    val ledgerDateFilter: LedgerDateFilter = LedgerDateFilter.ALL,
    val ledgerEntryMode: LedgerEntryMode = LedgerEntryMode.GENERIC,
    val overlays: List<AppOverlay> = emptyList()
)
```

在 `AppNavigationViewModel.kt` 中让 `selectBottomTab(MainTab.LEDGER)`、`navigateToLedger` 与 `updateLedgerDateFilter` 写入 `GENERIC`；新增：

```kotlin
fun navigateToHomeSpendingLedger(filter: LedgerDateFilter) {
    require(filter == LedgerDateFilter.TODAY || filter == LedgerDateFilter.WEEK)
    updateState {
        it.copy(
            selectedTab = MainTab.LEDGER,
            ledgerDateFilter = filter,
            ledgerEntryMode = LedgerEntryMode.HOME_SPENDING,
            overlays = emptyList()
        )
    }
}
```

- [ ] **Step 4: 运行通过测试**

Run: `gradlew.bat testDebugUnitTest --tests com.nanzhufeng.expensecapture.viewmodel.AppNavigationViewModelTest`

Expected: PASS。

- [ ] **Step 5: 提交**

```powershell
git add -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/navigation/AppNavigationState.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/AppNavigationViewModel.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/AppNavigationViewModelTest.kt
git commit -m "feat: 定义首页消费详情入口"
```

### Task 2: 将入口意图原子映射为仅消费的有界查询

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/LedgerViewModel.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/LedgerViewModelTest.kt`

**Interfaces:**
- Consumes: `LedgerEntryMode` 和已解析的日期范围。
- Produces: `LedgerViewModel.applyEntry(filters: LedgerEntryFilters)`；一次性更新日期、来源、分类、`includedInSpending`、分组维度和展示模式。
- Produces: `LedgerPresentationMode.GROUPED` 与 `LedgerPresentationMode.FLAT_DAILY_SPENDING`。

- [ ] **Step 1: 写失败测试**

在 `LedgerViewModelTest.kt` 增加：

```kotlin
@Test
fun homeSpendingEntryUsesExactRangeAndSpendingOnlyQuery() = runTest {
    val repository = FakeLedgerQueryRepository()
    val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler), zone)

    viewModel.applyEntry(
        LedgerEntryFilters(
            startInclusive = 100L,
            endExclusive = 200L,
            includedInSpending = true,
            groupMode = LedgerGroupMode.DAY,
            presentationMode = LedgerPresentationMode.FLAT_DAILY_SPENDING
        )
    )
    repository.emitBase()
    advanceUntilIdle()

    assertEquals(true, repository.summaryQueries.last().includedInSpending)
    assertEquals(100L, repository.summaryQueries.last().startInclusive)
    assertEquals(200L, repository.summaryQueries.last().endExclusive)
    assertEquals(LedgerPresentationMode.FLAT_DAILY_SPENDING, viewModel.uiState.value.presentationMode)
}
```

- [ ] **Step 2: 运行失败测试**

Run: `gradlew.bat testDebugUnitTest --tests com.nanzhufeng.expensecapture.viewmodel.LedgerViewModelTest`

Expected: FAIL，因为入口过滤对象、展示模式和 `applyEntry` 尚不存在。

- [ ] **Step 3: 最小实现**

在 `LedgerViewModel.kt` 扩展 `LedgerFilterState`：

```kotlin
val includedInSpending: Boolean? = null
```

并在 `toQuery()` 中传入该值；声明：

```kotlin
enum class LedgerPresentationMode { GROUPED, FLAT_DAILY_SPENDING }

data class LedgerEntryFilters(
    val startInclusive: Long?,
    val endExclusive: Long?,
    val includedInSpending: Boolean?,
    val groupMode: LedgerGroupMode,
    val presentationMode: LedgerPresentationMode
)
```

增加 `applyEntry`，以一次 `updateFilters` 同时写入范围、支出条件、分组维度和 `LedgerUiState.presentationMode`，清空旧窗口。`MainActivity` 的 `LaunchedEffect` 根据 `LedgerEntryMode` 构造 `LedgerEntryFilters`：首页消费入口固定 `true/DAY/FLAT_DAILY_SPENDING`，其他入口使用交互状态的分组维度与 `null/GROUPED`。首页为 `TODAY/WEEK` 新增 `onOpenHomeSpendingLedger` 回调，并改用 `navigateToHomeSpendingLedger`；本年和全部继续使用既有 `onOpenLedger`。

- [ ] **Step 4: 运行通过测试**

Run: `gradlew.bat testDebugUnitTest --tests com.nanzhufeng.expensecapture.viewmodel.LedgerViewModelTest`

Expected: PASS。

- [ ] **Step 5: 提交**

```powershell
git add -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/LedgerViewModel.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/LedgerViewModelTest.kt
git commit -m "feat: 收敛首页消费详情查询"
```

### Task 3: 显示平铺的日消费明细并保留通用流水

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/LedgerViewModel.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/home/HomeInteractionContractTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/LedgerViewModelTest.kt`

**Interfaces:**
- Consumes: `LedgerUiState.presentationMode` 与直接窗口的 `LedgerWindow.items`。
- Produces: 平铺日明细：今天显示一个日期段，本周显示周一至周日七个日期段；每笔仍调用既有 `onOpenEditor`。
- Preserves: `GROUPED` 分支继续保留现有分组、展开和分页行为。

- [ ] **Step 1: 写失败测试**

在 `HomeInteractionContractTest.kt` 增加源级契约：

```kotlin
@Test
fun spendingCardsUseDedicatedHomeSpendingNavigation() {
    val source = homeSource.readText()

    assertTrue(source.contains("onOpenHomeSpendingLedger(LedgerDateFilter.TODAY)"))
    assertTrue(source.contains("onOpenHomeSpendingLedger(LedgerDateFilter.WEEK)"))
    assertTrue(source.contains("LedgerDateFilter.TODAY"))
    assertTrue(source.contains("LedgerDateFilter.WEEK"))
}
```

在 `LedgerViewModelTest.kt` 增加：

```kotlin
@Test
fun flatDailySpendingEntryLoadsItsInitialBoundedWindowWithoutGroupExpansion() = runTest {
    val repository = FakeLedgerRepository()
    val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler), zone)
    viewModel.applyEntry(
        LedgerEntryFilters(
            startInclusive = 100L,
            endExclusive = 200L,
            includedInSpending = true,
            groupMode = LedgerGroupMode.DAY,
            presentationMode = LedgerPresentationMode.FLAT_DAILY_SPENDING
        )
    )
    repository.emitBase()
    advanceUntilIdle()
    repository.pageFlows.single().emit(page(3 downTo 1, endReached = true))
    advanceUntilIdle()

    assertNull(viewModel.uiState.value.expandedGroupKey)
    assertEquals(listOf(3L, 2L, 1L), viewModel.uiState.value.window.items.map(ExpenseEntity::id))
    assertEquals(null, repository.pageRequests.single().anchor)
}
```

- [ ] **Step 2: 运行失败测试**

Run: `gradlew.bat testDebugUnitTest --tests com.nanzhufeng.expensecapture.ui.home.HomeInteractionContractTest --tests com.nanzhufeng.expensecapture.viewmodel.LedgerViewModelTest`

Expected: FAIL，因为首页尚未调用专用导航，且 ViewModel 尚未为平铺模式加载直接窗口。

- [ ] **Step 3: 最小实现**

在 `LedgerViewModel` 的平铺模式基准读取成功后，使用当前完整查询和 `LedgerPageRequest()` 加载一次直接页面；该页面不依赖 `expandedGroupKey`。为平铺模式补充 `loadMore` 分支，继续以完整日期范围追加 `LedgerWindow`，不因未展开分组而提前返回。为避免基准流再次发射时重复发起首个页面请求，使用随 `applyEntry` 重置的私有请求代次标记。在 `CapturePanelScreen` 中分支：

```kotlin
if (state.presentationMode == LedgerPresentationMode.FLAT_DAILY_SPENDING) {
    FlatDailySpendingContent(
        dailyGroups = state.groups,
        range = state.filters,
        items = state.window.items,
        onOpenEditor = onOpenEditor,
        onLoadMore = onLoadMore
    )
} else {
    GroupedLedgerContent(/* 保留原有 groups、展开与分页逻辑 */)
}
```

`FlatDailySpendingContent` 从 `state.filters.startInclusive/endExclusive` 枚举今天的一天或本周周一至周日；按 `LedgerGroupSummary` 显示每一天的精确支出总额，将 `LedgerWindow.items` 依本地日期放在对应日期标题下。无支出的日期仍显示“支出 ¥0.00”，不渲染 `LedgerGroupCard`、`onExpandGroup` 或范围/分组筛选栏。每笔继续使用既有 `ExpenseCard` 和 `onOpenEditor`；空状态继续使用既有 `EmptyLedgerHint`。

- [ ] **Step 4: 运行通过测试**

Run: `gradlew.bat testDebugUnitTest --tests com.nanzhufeng.expensecapture.ui.home.HomeInteractionContractTest --tests com.nanzhufeng.expensecapture.viewmodel.LedgerViewModelTest`

Expected: PASS。

- [ ] **Step 5: 提交**

```powershell
git add -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/LedgerViewModel.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/ui/home/HomeInteractionContractTest.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/LedgerViewModelTest.kt
git commit -m "feat: 平铺首页消费日明细"
```

### Task 4: 定向回归与交接

**Files:**
- Modify: `docs/CURRENT_HANDOFF.md` only if its existing protected edit does not overlap this task; otherwise report the handoff update as blocked.

- [ ] **Step 1: 运行定向 JVM 回归**

Run: `gradlew.bat testDebugUnitTest --tests com.nanzhufeng.expensecapture.viewmodel.AppNavigationViewModelTest --tests com.nanzhufeng.expensecapture.viewmodel.LedgerViewModelTest --tests com.nanzhufeng.expensecapture.ui.home.HomeInteractionContractTest`

Expected: PASS。

- [ ] **Step 2: 运行最小构建验证**

Run: `gradlew.bat compileDebugAndroidTestKotlin assembleDebug --console=plain`

Expected: `BUILD SUCCESSFUL`。

- [ ] **Step 3: 检查改动边界**

Run: `git diff --check` and `git status --short`

Expected: 无本任务空白错误；两份受保护交接文件和既有未跟踪计划不被暂存。

- [ ] **Step 4: 记录或报告交接状态**

仅当与受保护文档不重叠且得到单独确认时，写入本次实现和验证等级；否则在最终回报中给出精确阻塞原因。

- [ ] **Step 5: 提交本任务文档（如有）**

```powershell
git add -- ExpenseCaptureSystem/docs/CURRENT_HANDOFF.md
git commit -m "docs: 记录首页消费详情验收"
```

仅在 Step 4 实际修改了该文件时执行；绝不暂存其他受保护文件。
