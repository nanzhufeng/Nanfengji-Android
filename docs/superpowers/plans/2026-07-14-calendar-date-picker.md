<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 消费日历日期选择器 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让首页消费日历中间的周期标题可点击，并通过 Material 3 日期选择器跳转到用户确认的具体年月日。

**Architecture:** `SpendingCalendarUiState.anchorDate` 仍是唯一业务日期状态；新增的 `selectDate` 仅更新它并清除旧选中格。日期弹窗是 `SpendingCalendarCard` 的瞬时 UI 状态，使用 UTC 毫秒与 `LocalDate` 的纯函数转换，不写入流水、Room 或统计模型。

**Tech Stack:** Kotlin、Jetpack Compose Material 3、JUnit 4、Gradle Android。

## Global Constraints

- 保留左右翻页、当前 `visual`、`granularity`、`displayMode` 和现有 Saver 行为。
- DatePicker 默认定位当前 `anchorDate`；取消、返回、点外部均不修改状态。
- 不改变流水数据、分类、金额格式、筛选、折叠屏配置；不提交、不清理或覆盖无关工作区成果。
- 按 TDD 执行：先运行失败测试，再写最小实现；仅向 `emulator-5554` 覆盖安装验证。

---

### Task 1: 为日期状态和 UTC 转换建立回归测试

**Files:**
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarDataTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/FoldableStateContractTest.kt`

**Interfaces:**
- Consumes: `SpendingCalendarUiState`, `SpendingPeriodItem`, `LocalDate`。
- Produces: 对 `selectDate(date: LocalDate)`、`LocalDate.toDatePickerUtcMillis()`、`datePickerUtcMillisToLocalDate(millis: Long)` 和日期弹窗接线的可重复验收。

- [x] **Step 1: 写失败测试**

```kotlin
val state = SpendingCalendarUiState(LocalDate.of(2026, 7, 11)).apply {
    visual = SpendingVisual.BAR_CHART
    granularity = SpendingCalendarGranularity.MONTH
    displayMode = SpendingDisplayMode.PERCENTAGE
    selectedItem = selected
}

state.selectDate(LocalDate.of(2024, 2, 29))

assertEquals(LocalDate.of(2024, 2, 29), state.anchorDate)
assertNull(state.selectedItem)
assertEquals(SpendingVisual.BAR_CHART, state.visual)
assertEquals(SpendingCalendarGranularity.MONTH, state.granularity)
assertEquals(SpendingDisplayMode.PERCENTAGE, state.displayMode)
```

同时覆盖 `2026-07-01`、`2024-02-29` 的 UTC 往返，并在源码契约测试中断言 `DatePickerDialog`、`onTitleClick` 和 `selectDate` 均已接入。

- [x] **Step 2: 运行测试确认失败**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.ui.home.SpendingCalendarDataTest" --tests "com.nanzhufeng.expensecapture.ui.FoldableStateContractTest"`

Expected: FAIL，原因是 `selectDate` 和 UTC 转换函数尚不存在，或源码契约尚未成立。

### Task 2: 以最小 Compose 接线实现日期选择

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCard.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarDataTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/FoldableStateContractTest.kt`

**Interfaces:**
- Consumes: `selectDate(date: LocalDate)` 和两个 UTC 转换函数。
- Produces: `PeriodNavigator(title, onTitleClick, onPrevious, onNext)`；完整标题点击区与 Material 3 `DatePickerDialog`。

- [x] **Step 1: 添加最小状态和转换实现**

```kotlin
fun selectDate(date: LocalDate) {
    anchorDate = date
    selectedItem = null
}

internal fun LocalDate.toDatePickerUtcMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun datePickerUtcMillisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
```

- [x] **Step 2: 接入弹窗与标题点击**

```kotlin
PeriodNavigator(
    title = titleDate,
    onTitleClick = { showDatePicker = true },
    onPrevious = {
        anchorDate = when (granularity) {
            SpendingCalendarGranularity.DAY, SpendingCalendarGranularity.WEEK -> anchorDate.minusMonths(1)
            SpendingCalendarGranularity.MONTH -> anchorDate.minusYears(1)
            SpendingCalendarGranularity.YEAR -> anchorDate.minusYears(10)
        }
        selectedItem = null
    },
    onNext = {
        anchorDate = when (granularity) {
            SpendingCalendarGranularity.DAY, SpendingCalendarGranularity.WEEK -> anchorDate.plusMonths(1)
            SpendingCalendarGranularity.MONTH -> anchorDate.plusYears(1)
            SpendingCalendarGranularity.YEAR -> anchorDate.plusYears(10)
        }
        selectedItem = null
    }
)
```

弹窗确认时只在 `selectedDateMillis != null` 时调用 `state.selectDate(...)` 并关闭；取消和 `onDismissRequest` 仅关闭。标题使用全宽点击区及 `contentDescription = "选择日期，当前为$title"`。

- [x] **Step 3: 运行同一批测试确认通过**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.ui.home.SpendingCalendarDataTest" --tests "com.nanzhufeng.expensecapture.ui.FoldableStateContractTest"`

Expected: PASS。

### Task 3: 最小构建和模拟器验收

**Files:**
- Modify: `docs/CURRENT_HANDOFF.md`
- Modify: `docs/next-codex-prompt.md`

**Interfaces:**
- Consumes: Task 2 生成的 APK。
- Produces: 可交接的已验证与待验证边界。

- [x] **Step 1: 编译验证**

Run: `gradlew.bat :app:assembleDebug :app:compileDebugAndroidTestKotlin`

Expected: BUILD SUCCESSFUL。

- [x] **Step 2: 仅覆盖安装到模拟器**

Run: `adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk`

Expected: `Success`，不卸载、不清数据。

- [x] **Step 3: 手动验收并记录边界**

在模拟器首页点击日历中间标题，确认弹出系统 Material 3 日期选择器、选择新日期并确认后周期变化、取消后无变化；记录“模拟器已验证”，不把它表述为 Find N5 实机验证。

- [x] **Step 4: 更新交接文档**

在两个现有交接文档中仅补充该功能、测试结果、APK 验证边界和下一步，不改写既有历史结论。
