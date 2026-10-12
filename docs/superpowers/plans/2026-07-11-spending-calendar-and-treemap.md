<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 消费日历与树形图 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** 在首页每日支出统计上方提供可切换的消费日历和树形图，并支持日、周、月与金额、百分比两种查看口径。

**Architecture:** 纯 Kotlin 聚合器从已有账目中生成日/周/月统计项和确定性树形分区；独立 Compose 组件维护展示状态与交互。`HomeScreen` 只插入组件，现有每日折线统计保持不变。

**Tech Stack:** Kotlin、Jetpack Compose、JUnit 4、AndroidX Compose UI Test。

## Global Constraints

- 仅统计 `includedInSpending = true` 的账目金额人民币折算值。
- 日、周、月分别对应选中月的日、选中月的自然周、选中年的月份；百分比的分母是当前视图所有项的总支出。
- 不能替换现有“本月每日支出统计”，新模块固定插入其上方。
- 不新增依赖，不运行 `connectedDebugAndroidTest`，设备验证后覆盖安装主 APK 并重新打开。
- 当前工作区已有其他未提交改动；不提交、不回滚、不删除无关文件。

### Task 1: 聚合与树形布局

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarData.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarDataTest.kt`

- [ ] 先写失败测试：月内日聚合、跨月自然周、年度月聚合、退款/转账排除、零总额百分比为 0、树形块面积总和为 1。
- [ ] 运行 `:app:testDebugUnitTest --tests 'com.nanzhufeng.expensecapture.ui.home.SpendingCalendarDataTest'`，确认因聚合器不存在而失败。
- [ ] 实现 `SpendingCalendarGranularity`、`SpendingDisplayMode`、`SpendingPeriodItem`、`SpendingCalendarAggregator.items(expenses, granularity, anchorDate, zoneId)` 与 `SpendingTreemapLayout.layout(items)`。
- [ ] 重新运行 Task 1 测试，确认通过。

### Task 2: 首页消费日历与树形图组件

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCard.kt`
- Test: `app/src/androidTest/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCardInstrumentedTest.kt`

- [ ] 写失败的 Compose 测试：默认显示“消费日历”、日视图、金额模式；点击树形图、百分比、周/月控件后显示对应语义标签。
- [ ] 使用直接 instrumentation 运行该类，确认组件不存在而失败。
- [ ] 实现图标切换、日/周/月分段控件、金额/百分比切换、时间导航、7 列日历、周/月格网、确定性树形画布、点击选中摘要和空态。
- [ ] 重新运行组件 instrumentation 测试，确认通过。

### Task 3: 接入首页与顺序回归

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt:122-125`
- Modify: `app/src/androidTest/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCardInstrumentedTest.kt`

- [ ] 写失败测试，断言首页语义树中“消费日历”位于“本月每日支出统计”之前。
- [ ] 在 `MonthlyDailySpendCard(expenses = state.expenses)` 前插入 `SpendingCalendarCard(expenses = state.expenses)`；不改动现有折线卡片。
- [ ] 运行首页组件测试，确认通过。

### Task 4: 构建与安全设备回归

**Files:**
- Verify: Task 1 至 Task 3 文件与现有 `ImageImportInstrumentedTest`。

- [ ] 运行聚合器单测、`assembleDebug`、`assembleDebugAndroidTest`。
- [ ] 覆盖安装主 APK 与测试 APK，直接运行消费日历组件测试和完整 `ImageImportInstrumentedTest`。
- [ ] 覆盖安装主 APK，启动 `com.nanzhufeng.expensecapture/.MainActivity` 并检查当前焦点。
