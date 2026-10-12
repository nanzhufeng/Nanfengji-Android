<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Find N5 展开内屏逐页审计适配 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在 Find N5 展开内屏让记一笔、设置和导入报告保持稳定比例与完整信息，同时不改变外屏、流水页或任何账本数据行为。

**Architecture:** 新建一个只定义展开阈值和尺寸上限的 UI 度量文件，由记一笔和设置页共同引用。记一笔使用该阈值将四个选择字段改为两行两列，并限制整体编辑内容及数字键盘宽度；设置页在同一阈值下限制 LazyColumn 的阅读宽度，导入报告自动继承该约束。

**Tech Stack:** Kotlin、Jetpack Compose、Material 3、JUnit 4、Android Gradle Wrapper。

## Global Constraints

- 仅当可用宽度大于等于 `640.dp` 时启用展开布局；外屏维持当前单列交互。
- 展开内屏阅读与数字键盘最大宽度为 `720.dp`；不隐藏 OCR 证据、表格拒绝行、退款或其他导入诊断。
- 流水页不改；不修改 Room、导入、OCR 仲裁、分类、金额、事件类型或系统返回语义。
- 不卸载、清数据、重置 App，也不运行 `connectedDebugAndroidTest`。
- 验证使用当前 Gradle Wrapper、Android Studio JBR、`adb install -r` 和重新启动 `MainActivity`。

---

## File Structure

- Create: `C:\Users\Administrator\Documents\软件开发\.worktrees\expense-capture-system\ExpenseCaptureSystem\app\src\main\java\com\nanzhufeng\expensecapture\ui\common\ExpandedLayout.kt` — 展开屏宽度阈值、最大阅读宽度、最大键盘宽度和字段列数的唯一来源。
- Modify: `C:\Users\Administrator\Documents\软件开发\.worktrees\expense-capture-system\ExpenseCaptureSystem\app\src\main\java\com\nanzhufeng\expensecapture\ui\capture\ExpenseEditScreen.kt` — 使用度量常量，限制内容宽度并在内屏排列选择字段。
- Modify: `C:\Users\Administrator\Documents\软件开发\.worktrees\expense-capture-system\ExpenseCaptureSystem\app\src\main\java\com\nanzhufeng\expensecapture\ui\settings\SettingsScreen.kt` — 使用度量常量限制设置与导入报告的阅读宽度。
- Modify: `C:\Users\Administrator\Documents\软件开发\.worktrees\expense-capture-system\ExpenseCaptureSystem\app\src\test\java\com\nanzhufeng\expensecapture\ui\UiLayoutMetricsTest.kt` — 固定展开布局的可回归度量。

### Task 1: 建立可回归的展开内屏度量

**Files:**

- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/ExpandedLayout.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/UiLayoutMetricsTest.kt`

**Interfaces:**

- Produces: `ExpandedScreenMinWidth: Dp`、`ExpandedReadingMaxWidth: Dp`、`ExpandedNumberPadMaxWidth: Dp`、`ExpandedEditFieldColumnCount: Int`、`isExpandedScreenWidth(width: Dp): Boolean`、`editFieldColumnCountFor(width: Dp): Int`、`readingMaxWidthFor(width: Dp): Dp?`。
- Consumes: 无。

- [ ] **Step 1: 写入失败的度量测试**

在 `UiLayoutMetricsTest.kt` 添加导入和测试：

```kotlin
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.ui.common.ExpandedEditFieldColumnCount
import com.nanzhufeng.expensecapture.ui.common.ExpandedNumberPadMaxWidth
import com.nanzhufeng.expensecapture.ui.common.ExpandedReadingMaxWidth
import com.nanzhufeng.expensecapture.ui.common.ExpandedScreenMinWidth
import com.nanzhufeng.expensecapture.ui.common.editFieldColumnCountFor
import com.nanzhufeng.expensecapture.ui.common.isExpandedScreenWidth
import com.nanzhufeng.expensecapture.ui.common.readingMaxWidthFor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

@Test
fun expandedScreensKeepTheApprovedWidthAndFieldMetrics() {
    assertEquals(640.dp, ExpandedScreenMinWidth)
    assertEquals(720.dp, ExpandedReadingMaxWidth)
    assertEquals(720.dp, ExpandedNumberPadMaxWidth)
    assertEquals(2, ExpandedEditFieldColumnCount)
    assertFalse(isExpandedScreenWidth(639.dp))
    assertTrue(isExpandedScreenWidth(640.dp))
    assertEquals(1, editFieldColumnCountFor(639.dp))
    assertEquals(2, editFieldColumnCountFor(640.dp))
    assertNull(readingMaxWidthFor(639.dp))
    assertEquals(720.dp, readingMaxWidthFor(640.dp))
}
```

- [ ] **Step 2: 运行测试，确认因接口缺失而失败**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.ui.UiLayoutMetricsTest
```

Expected: 编译失败，错误指向尚不存在的 `ui.common.ExpandedLayout` 接口；不得因测试拼写或 Gradle 环境错误失败。

- [ ] **Step 3: 写入最小度量实现**

创建 `ExpandedLayout.kt`：

```kotlin
package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val ExpandedScreenMinWidth = 640.dp
internal val ExpandedReadingMaxWidth = 720.dp
internal val ExpandedNumberPadMaxWidth = 720.dp
internal const val ExpandedEditFieldColumnCount = 2

internal fun isExpandedScreenWidth(width: Dp): Boolean = width >= ExpandedScreenMinWidth

internal fun editFieldColumnCountFor(width: Dp): Int =
    if (isExpandedScreenWidth(width)) ExpandedEditFieldColumnCount else 1

internal fun readingMaxWidthFor(width: Dp): Dp? =
    ExpandedReadingMaxWidth.takeIf { isExpandedScreenWidth(width) }
```

- [ ] **Step 4: 再次运行度量测试，确认通过**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.ui.UiLayoutMetricsTest
```

Expected: `UiLayoutMetricsTest` 全部通过。

- [ ] **Step 5: 提交本任务（仅在南烛枫要求提交时执行）**

```powershell
git add app/src/main/java/com/nanzhufeng/expensecapture/ui/common/ExpandedLayout.kt app/src/test/java/com/nanzhufeng/expensecapture/ui/UiLayoutMetricsTest.kt
git commit -m "test: define expanded screen layout metrics"
```

### Task 2: 让记一笔在内屏使用两列字段和稳定键盘宽度

**Files:**

- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/UiLayoutMetricsTest.kt`

**Interfaces:**

- Consumes: Task 1 的 `editFieldColumnCountFor(maxWidth)`、`readingMaxWidthFor(maxWidth)` 和 `ExpandedNumberPadMaxWidth`。
- Produces: 展开内屏中的 `分类 / 平台` 与 `币种 / 日期` 两列布局；外屏保持四个单行字段。

- [ ] **Step 1: 确认 Task 1 的失败测试已覆盖本任务的布局分支**

`UiLayoutMetricsTest.expandedScreensKeepTheApprovedWidthAndFieldMetrics` 必须已经先验证过 `639.dp -> 1 列 / 无最大阅读宽度` 与 `640.dp -> 2 列 / 720.dp 最大阅读宽度`。该纯函数测试是 Compose 分支的可重复边界，不新增测试专用 UI API。

- [ ] **Step 2: 在 `ExpenseEditScreen` 使用展开宽度和两列字段**

1. 添加 Compose 布局导入：

```kotlin
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import com.nanzhufeng.expensecapture.ui.common.ExpandedNumberPadMaxWidth
import com.nanzhufeng.expensecapture.ui.common.editFieldColumnCountFor
import com.nanzhufeng.expensecapture.ui.common.readingMaxWidthFor
```

2. 用 `BoxWithConstraints` 包裹现有根 `Column`，计算：

```kotlin
val fieldColumnCount = editFieldColumnCountFor(maxWidth)
val readingMaxWidth = readingMaxWidthFor(maxWidth)
```

3. 将可滚动编辑内容包在居中 `Box` 中；内层 `Column` 保留 `fillMaxWidth()`，并按 `readingMaxWidth` 追加：

```kotlin
Modifier.then(readingMaxWidth?.let { Modifier.widthIn(max = it) } ?: Modifier)
```

4. 把现有四次 `EditFieldRow` 调用替换为以下分支；调用内容、颜色、图标和回调全部沿用现有实现：

```kotlin
if (fieldColumnCount == 2) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        EditFieldRow(label = "分类", value = categorySummary, accent = accent,
            mark = categoryMark(effectiveCategory),
            iconKind = selectedMembershipQuick?.let { iconKindForOption(it.label, it.label) }
                ?: iconKindForCategorySummary(effectiveCategory, effectiveL2),
            onClick = { amountPadVisible = false; activeSheet = EditSheet.CATEGORY },
            modifier = Modifier.weight(1f))
        EditFieldRow(label = "平台", value = source.displayLabel(), accent = sourceAccent(source),
            mark = sourceMark(source), iconKind = iconKindForSource(source),
            onClick = { amountPadVisible = false; activeSheet = EditSheet.SOURCE },
            modifier = Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        EditFieldRow(label = "币种", value = region.name, accent = regionAccent(region),
            mark = regionMark(region), iconKind = iconKindForRegion(region),
            onClick = { amountPadVisible = false; activeSheet = EditSheet.REGION },
            modifier = Modifier.weight(1f))
        EditFieldRow(label = "日期", value = selectedDate, accent = SuishoujiColors.MistBlue,
            mark = "日", iconKind = FlatIconKind.CALENDAR,
            onClick = { amountPadVisible = false; activeSheet = EditSheet.DATE },
            modifier = Modifier.weight(1f))
    }
} else {
    // 保留原有四次 EditFieldRow 调用及顺序。
}
```

5. 给 `EditFieldRow` 添加末尾参数并将其应用到最外层 `Row`：

```kotlin
modifier: Modifier = Modifier
```

```kotlin
modifier = modifier.fillMaxWidth().clickable(onClick = onClick)
```

6. 用居中 `Box` 包裹现有 `AmountNumberPad`；保留 `padding(horizontal = 12.dp, bottom = 6.dp)`，并仅在 `useExpandedLayout` 时追加：

```kotlin
readingMaxWidth?.let { Modifier.widthIn(max = ExpandedNumberPadMaxWidth) } ?: Modifier
```

不得修改 `AmountNumberPad` 的四列按键、`appendAmountKey`、金额计算或保存回调。

- [ ] **Step 3: 运行 JVM 测试，确认度量和既有编辑规则通过**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.ui.UiLayoutMetricsTest --tests com.nanzhufeng.expensecapture.viewmodel.CapturePanelUiStateTest
```

Expected: 两个测试类均通过；不产生 Kotlin 编译警告或失败。

- [ ] **Step 4: 提交本任务（仅在南烛枫要求提交时执行）**

```powershell
git add app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt app/src/test/java/com/nanzhufeng/expensecapture/ui/UiLayoutMetricsTest.kt
git commit -m "feat: adapt expense editor for expanded screens"
```

### Task 3: 限制设置与导入报告的内屏阅读宽度

**Files:**

- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/UiLayoutMetricsTest.kt`

**Interfaces:**

- Consumes: Task 1 的 `readingMaxWidthFor(maxWidth)`。
- Produces: 设置页面和其中的 `ImportReportCard` 继承同一最大阅读宽度，报告字段不删减。

- [ ] **Step 1: 确认 Task 1 的失败测试已覆盖本任务的阅读宽度分支**

`UiLayoutMetricsTest.expandedScreensKeepTheApprovedWidthAndFieldMetrics` 已先验证 `readingMaxWidthFor(639.dp) == null` 与 `readingMaxWidthFor(640.dp) == 720.dp`。设置页只消费这个经过测试的纯布局决策。

- [ ] **Step 2: 在设置根布局接入居中最大阅读宽度**

1. 添加导入：

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import com.nanzhufeng.expensecapture.ui.common.readingMaxWidthFor
```

2. 在承载现有 `LazyColumn` 的设置组合函数中使用：

```kotlin
BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val readingMaxWidth = readingMaxWidthFor(maxWidth)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val listModifier = Modifier
            .fillMaxSize()
            .then(readingMaxWidth?.let { Modifier.widthIn(max = it) } ?: Modifier)
            .padding(horizontal = 16.dp)
            .padding(top = 40.dp, bottom = 7.dp)
        LazyColumn(modifier = listModifier, verticalArrangement = Arrangement.spacedBy(2.5f.dp))
    }
}
```

将原有 `LazyColumn` 的 `modifier` 替换为 `listModifier`，其原有 `content` lambda（标题、自动捕获、来源、分类、导入导出、`ImportReportCard`、计价口径）逐项保持不变。

不得改动 `ImportReportCard` 中 `tableRejectedRows`、`candidateDecisions`、`pendingImageEvents`、`unmatchedRefunds` 的显示上限和文案；仅改变其父级可用宽度。

- [ ] **Step 3: 运行设置相关 JVM 测试和完整 Debug 构建**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.ui.UiLayoutMetricsTest --tests com.nanzhufeng.expensecapture.data.importexport.ImportReportTest :app:assembleDebug
```

Expected: 两个测试类通过，并生成 `app/build/outputs/apk/nanfeng/南枫记-v0.1.0-debug.apk`。

- [ ] **Step 4: 覆盖安装并在 Find N5 展开内屏回归**

Run:

```powershell
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s 3B157F009E800000 install -r app/build/outputs/apk/nanfeng/南枫记-v0.1.0-debug.apk
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s 3B157F009E800000 shell am start -n com.nanzhufeng.expensecapture/.MainActivity
```

Expected: 覆盖安装成功且 App 启动。手工核对展开内屏：记一笔四个字段为两行两列、数字键盘未宽于 720dp、设置和最近导入报告阅读宽度受控、流水页保持现状；不执行任何导入、清除或删除操作。

- [ ] **Step 5: 提交本任务（仅在南烛枫要求提交时执行）**

```powershell
git add app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt app/src/main/java/com/nanzhufeng/expensecapture/ui/common/ExpandedLayout.kt app/src/test/java/com/nanzhufeng/expensecapture/ui/UiLayoutMetricsTest.kt
git commit -m "feat: constrain settings reading width on foldables"
```

## Final Verification

- [ ] 运行 `git diff --check`，确认没有空白错误。
- [ ] 运行 `:app:testDebugUnitTest --tests UiLayoutMetricsTest --tests ImportReportTest` 和 `:app:assembleDebug`，记录退出码。
- [ ] 在已展开的 Find N5 使用覆盖安装验证；最后停留在已启动的 `南枫记`，不清除数据。
