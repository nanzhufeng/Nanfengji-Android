<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 记录来源内屏布局与其他记录方式 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在展开内屏将通知平台排列为两列，并保留表格导入、图片导入、手动记账三种记录方式的状态和快捷入口。

**Architecture:** 复用 `CapturePanelUiState.sourceStatuses` 的账本聚合，新增纯函数筛选出三种非通知记录方式。`SettingsScreen` 同时接收通知来源状态、记录方式状态和原有操作回调；`BoxWithConstraints` 在 440dp 阈值上切换两列通知网格与外屏单列列表。

**Tech Stack:** Kotlin、Jetpack Compose、JUnit 4、现有 `SourceStatus` 与 `MainActivity` Activity Result 入口。

## Global Constraints

- 不改变通知裁决、通知证据或“已验证”的语义；导入和手动记录不得参与通知接入计数。
- L1 是生活行为、L2 是场景；不改变 CSV/XLSX、OCR、手动记账原始数据和分类规则。
- 展开内屏额外空间用于成组信息密度和稳定比例，不做无意义放大；外屏保持完整文案和触控面积。
- 不卸载、清数据、重置 App 或默认运行 `connectedDebugAndroidTest`；安装仅使用 `adb install -r`。
- Windows 验证使用 Android Studio JBR、当前 Gradle Wrapper，以及主工作区的 Android SDK 环境变量。

---

## 文件结构

| 文件 | 职责 |
|---|---|
| `viewmodel/CapturePanelViewModel.kt` | 提供 `recordMethodStatuses()` 纯筛选，维持 CSV/XLSX 同组。 |
| `ui/settings/SettingsScreen.kt` | 两列通知平台、其他记录方式单列卡和响应式布局。 |
| `MainActivity.kt` | 传递账本来源统计和现有表格/图片/手动入口回调。 |
| `viewmodel/CapturePanelUiStateTest.kt` | 锁定三项记录方式筛选与 CSV/XLSX 聚合。 |
| `ui/UiLayoutMetricsTest.kt` | 锁定 440dp 内屏两列阈值。 |

## Task 1: 记录方式状态筛选

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelViewModel.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelUiStateTest.kt`

**Interfaces:**
- Consumes: `List<SourceStatus>`。
- Produces: `fun List<SourceStatus>.recordMethodStatuses(): List<SourceStatus>`，顺序固定为 CSV、IMAGE、MANUAL。

- [x] **Step 1: 写入失败测试，指定三种记录方式与 XLSX 聚合边界**

```kotlin
@Test
fun recordMethodStatuses_keepTableImageAndManualInStableOrder() {
    val statuses = CapturePanelUiState.fromRows(
        rows = listOf(
            expense(1L, 10.0, EventType.EXPENSE, true, source = SourceType.XLSX),
            expense(2L, 20.0, EventType.EXPENSE, true, source = SourceType.IMAGE),
            expense(3L, 30.0, EventType.EXPENSE, true, source = SourceType.MANUAL)
        ),
        nowMillis = 3L
    ).sourceStatuses.recordMethodStatuses()

    assertEquals(listOf(SourceType.CSV, SourceType.IMAGE, SourceType.MANUAL), statuses.map { it.source })
    assertEquals(1, statuses.first().count)
}
```

- [x] **Step 2: 运行测试，确认因筛选函数不存在而失败**

Run: `Y:\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.viewmodel.CapturePanelUiStateTest.recordMethodStatuses_keepTableImageAndManualInStableOrder --no-daemon`

Expected: FAIL，提示 `recordMethodStatuses` 未解析。

- [x] **Step 3: 实现最小筛选函数**

```kotlin
fun List<SourceStatus>.recordMethodStatuses(): List<SourceStatus> {
    val bySource = associateBy { it.source }
    return listOf(SourceType.CSV, SourceType.IMAGE, SourceType.MANUAL)
        .mapNotNull(bySource::get)
}
```

不要把 `SourceType.XLSX` 加成第四项；`CapturePanelUiState` 已通过 `statusGroup()` 把它归入 CSV。

- [x] **Step 4: 运行 ViewModel 测试确认通过**

Run: `Y:\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.viewmodel.CapturePanelUiStateTest --no-daemon`

Expected: PASS。

## Task 2: 响应式通知网格和其他记录方式入口

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/UiLayoutMetricsTest.kt`

**Interfaces:**
- Consumes: `sourceStatuses: List<SourceStatus>`、`onImportData: () -> Unit`、`onImportImage: () -> Unit`、`onOpenManualEntry: () -> Unit`。
- Produces: `SourceSettingsScreen` 的通知网格和 `RecordMethodCard`。

- [x] **Step 1: 写入失败测试，锁定宽屏阈值与列数**

```kotlin
@Test
fun sourceSettingsColumns_useTwoColumnsAtExpandedThreshold() {
    assertEquals(1, sourceSettingsColumnsFor(439.dp))
    assertEquals(2, sourceSettingsColumnsFor(440.dp))
    assertEquals(2, sourceSettingsColumnsFor(509.dp))
}
```

- [x] **Step 2: 运行测试，确认阈值函数不存在而失败**

Run: `Y:\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.ui.UiLayoutMetricsTest.sourceSettingsColumns_useTwoColumnsAtExpandedThreshold --no-daemon`

Expected: FAIL，提示 `sourceSettingsColumnsFor` 未解析。

- [x] **Step 3: 实现宽屏列数与设置页参数接线**

在 `SettingsScreen.kt` 定义：

```kotlin
internal fun sourceSettingsColumnsFor(width: Dp): Int = if (width >= 440.dp) 2 else 1
```

为 `SettingsScreen` 和 `SourceSettingsScreen` 增加：

```kotlin
sourceStatuses: List<SourceStatus>,
onOpenManualEntry: () -> Unit
```

在 `MainActivity` 的 `SettingsScreen(...)` 调用中传入：

```kotlin
sourceStatuses = captureState.sourceStatuses,
onOpenManualEntry = { editingExpense = newManualExpense(categoryState.enabledGroups) }
```

既有 `onImportData` 与 `onImportImage` 继续直接复用，禁止复制 launcher 或导入实现。

- [x] **Step 4: 将通知卡改为内屏两列、外屏单列**

使用一个 `LazyVerticalGrid` 同时处理单列和两列，标题、权限提示和“其他记录方式”使用全行 span：

```kotlin
BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val columns = sourceSettingsColumnsFor(maxWidth)
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        contentPadding = PaddingValues(start = 16.dp, top = 40.dp, end = 16.dp, bottom = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { SourceSettingsHeader(onBack) }
        if (!notificationEnabled) {
            item(span = { GridItemSpan(maxLineSpan) }) { NotificationPermissionHint() }
        }
        items(notificationSourceSetups, key = { it.platform.name }) { sourceSetup ->
            NotificationSourceSetupCard(
                sourceSetup = sourceSetup,
                compact = columns == 2,
                onOpenSettings = { onOpenNotificationSourceSettings(sourceSetup.platform) }
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Text("其他记录方式") }
        items(recordMethods, key = { it.source.name }, span = { GridItemSpan(maxLineSpan) }) { status ->
            RecordMethodCard(status = status, onClick = recordMethodAction(status.source))
        }
    }
}
```

`recordMethodAction` 是 `SourceSettingsScreen` 内的 `when` 表达式，只接受 CSV、IMAGE、MANUAL 三个来源；遇到其他来源立即抛出 `error(...)`，不能静默错跳。

两列卡将 `NotificationSourceSetupCard` 的内边距降为 11dp、图标降为 36dp、纵向间距降为 7dp；按钮仍使用 `Modifier.fillMaxWidth()`。外屏继续使用现有 13dp/42dp/9dp 度量。

- [x] **Step 5: 在通知平台之后加入“其他记录方式”单列分组**

```kotlin
val recordMethods = sourceStatuses.recordMethodStatuses()
Text("其他记录方式", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
recordMethods.forEach { status ->
    RecordMethodCard(
        status = status,
        onClick = when (status.source) {
            SourceType.CSV -> onImportData
            SourceType.IMAGE -> onImportImage
            SourceType.MANUAL -> onOpenManualEntry
            else -> error("Unsupported record method: ${status.source}")
        }
    )
}
```

`RecordMethodCard` 显示 `status.label`、`status.count`、格式化后的 `status.latestTimestamp` 和说明；整卡 `clickable`，主按钮分别为“导入表格”“导入图片”“记一笔”。卡片使用 `iconKindForSource(status.source)`，不显示通知状态或“已验证”。

- [x] **Step 6: 运行 UI 与 ViewModel 回归、编译**

Run: `Y:\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.ui.UiLayoutMetricsTest --tests com.nanzhufeng.expensecapture.viewmodel.CapturePanelUiStateTest --no-daemon`

Expected: PASS。

Run: `Y:\gradlew.bat :app:compileDebugKotlin --no-daemon`

Expected: BUILD SUCCESSFUL。

## Task 3: 端到端验证与交接

**Files:**
- Modify: `docs/dev-handoff.md`
- Modify: `docs/local-build-and-device-check.md`

**Interfaces:**
- Consumes: Task 1、Task 2 的测试、构建与 Find N5 检查结果。
- Produces: 可复现的主工作区验证记录。

- [x] **Step 1: 运行完整 JVM 测试与 Debug APK 构建**

Run: `Y:\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon`

Expected: BUILD SUCCESSFUL。

- [x] **Step 2: 覆盖安装并启动 Find N5**

Run: `& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s 3B157F009E800000 install -r app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk`

Expected: `Success`。

Run: `& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s 3B157F009E800000 shell am start -n com.nanzhufeng.expensecapture/.MainActivity`

Expected: MainActivity 前台打开。

- [x] **Step 3: Find N5 手动审计**（展开内屏已实测；外屏以 439dp 单列 JVM 回归锁定，未在本轮重新折叠做视觉审计。）

在展开内屏进入“设置 → 记录来源”：确认六个通知平台为两列，卡片没有被过度拉长；确认表格导入、图片导入、手动记账三项单列可见。分别点击三项，确认进入既有文件选择器、图片选择器和记一笔页；返回后不丢失页面状态。外屏只确认通知平台恢复单列，不修改任何通知开关。

- [x] **Step 4: 更新交接文档并提交**

在 `docs/dev-handoff.md` 记录“通知平台两列仅在 >=440dp，其他记录方式保持独立语义”；在 `docs/local-build-and-device-check.md` 记录实际执行的 JVM、构建、安装和 Find N5 检查。随后执行：

```powershell
git add app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelViewModel.kt app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelUiStateTest.kt app/src/test/java/com/nanzhufeng/expensecapture/ui/UiLayoutMetricsTest.kt docs/dev-handoff.md docs/local-build-and-device-check.md
git commit -m "feat: optimize source layout on expanded screens"
```

## Self-Review

- Spec coverage：Task 1 保留并筛选三种非通知记录方式；Task 2 覆盖 440dp 两列通知平台、外屏单列和原入口回调；Task 3 覆盖构建、Find N5 审计、文档和提交。
- Placeholder scan：计划没有 TBD、TODO、"implement later"、未定义的后续步骤或“类似上一任务”的引用。
- Type consistency：`recordMethodStatuses()`、`sourceSettingsColumnsFor()`、`RecordMethodCard`、`onOpenManualEntry` 在各任务使用同一名称；CSV/XLSX 始终经 `SourceStatus` 的 CSV 聚合处理。
