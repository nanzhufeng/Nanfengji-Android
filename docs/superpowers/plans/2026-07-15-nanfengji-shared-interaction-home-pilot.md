<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Nanfengji Shared Interaction Home Pilot Implementation Plan

> **状态（2026-07-15）：** 首页试点已完成并纳入本地检查点 `72735ad`。下方未勾选清单保留为历史实施轨迹；全 App 迁移不是自动待办。

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox syntax (`- [ ]`) for tracking.
>
> **南枫记项目覆盖规则：** 本项目保持单主代理、一次一事。除非南烛枫另行明确授权，不得使用 `subagent-driven-development`；执行本计划时使用 `superpowers:executing-plans`，逐任务完成并在检查点停止。

**Goal:** 把已确认的首页 2×2 消费概览提炼为唯一共享的同类动作卡片组件，在不改变四个流水入口、金额语义、消费日历或其他页面功能的前提下，建立可复用且适应窄屏/大字体的交互基础。

**Architecture:** `ui.common.GroupedActionCard` / `GroupedActionCell` 唯一持有同类动作面板的布局、分隔线、最小点击目标和 Button 语义；首页只负责按“今天、本周、本年、全部”构造显示数据与导航回调。组件不得依赖首页、账本筛选或 `FlatIconKind`，不得持有任何业务导航。消费日历继续由 `SpendingCalendarCard` 唯一持有 1:1 日期格约束。

**Tech Stack:** Kotlin、Jetpack Compose Material 3、JUnit 4 源码/纯函数契约、Gradle Android 插件、ADB（仅在再次取得明确设备授权后）。

## Global Constraints

- **仓库与分支：** Git 根目录为 `C:\Users\Administrator\Documents\软件开发`；项目为 `ExpenseCaptureSystem`；继续使用当前分支 `codex/nanfengji-governance-p1-p6-checkpoint-20260715`，不切分支、不建 worktree。
- **受保护现状：** `HomeScreen.kt`、`SpendingCalendarCard.kt`、`docs/CURRENT_HANDOFF.md`、`docs/next-codex-prompt.md` 及两个未跟踪成果已有受保护改动。不得 reset、restore、checkout、clean、stash、删除或覆盖无关内容；每次提交只能精确暂存本计划列出的、已复核的相关文件。
- **功能不可变量：** 今天、本周、本年、全部分别传入 `TODAY/WEEK/YEAR/ALL`；金额继续由 `MoneyText.cny` 展示；Hero、月度内容、消费日历含义、饼图分类和扇区、账本事实、写入、导入导出及导航返回行为不变。
- **交互不可变量：** 每个单元独立点击，保持 `Role.Button`；最小点击高度不低于 48dp；两列单元同排等高；窄于 320dp 或字体比例大于 1.3 时回落为一列，不靠省略金额维持两列。
- **验证分级：** ASCII 镜像 JVM/Android 测试源码编译、Debug 构建、模拟器、Find N5 必须分开记录。旧截图或旧设备证据不能替代当前提交验收。
- **设备边界：** 代码与构建完成后先停下，再为本子项目取得一次明确设备授权。若获授权，只允许覆盖安装到 `emulator-5554`；不得卸载、清数据、删账、改数据库、重录或重放截图，也不得自动切换 Find N5。
- **停止条件：** 定向契约、Android 测试源码编译和 Debug 构建通过；若获设备授权，再完成同视口截图和四入口核验；更新治理记录后停止。不得自动开始总设计的 B、C、D 子项目。

## Task 1: Lock the responsive column policy with TDD

**Files:**

- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionCard.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionCardContractTest.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionLayoutPolicyTest.kt`

- [x] **Step 1: Record the task contract and create one unique ASCII verification mirror**

  From `C:\Users\Administrator\Documents\软件开发`, confirm the status has not gained unexpected paths:

  ```powershell
  git status --short
  git branch --show-current
  ```

  Expected: the branch is `codex/nanfengji-governance-p1-p6-checkpoint-20260715`; existing protected paths remain present and no unrelated file is touched.

  Create one new mirror without deleting or reusing an older mirror:

  ```powershell
  $source = 'C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem'
  $stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
  $mirror = "C:\nfg-ecs-shared-ui-a-$stamp"
  if (Test-Path -LiteralPath $mirror) { throw "镜像路径已存在：$mirror" }
  New-Item -ItemType Directory -Path $mirror | Out-Null
  robocopy $source $mirror /E /XD .gradle .idea .kotlin build /XF local.properties /NFL /NDL /NJH /NJS /NP
  if ($LASTEXITCODE -ge 8) { throw "ASCII 镜像复制失败：$LASTEXITCODE" }
  $env:NFG_SHARED_UI_A_MIRROR = $mirror
  $mirror
  ```

  Expected: prints a fresh `C:\nfg-ecs-shared-ui-a-<timestamp>` path. Keep this path for all following checks and report it at handoff; do not delete it automatically.

  Define a session-local helper that only overwrites explicitly named files inside this newly created mirror:

  ```powershell
  function Sync-PlanFile([string]$relativePath) {
      $sourcePath = Join-Path $source $relativePath
      $targetPath = Join-Path $env:NFG_SHARED_UI_A_MIRROR $relativePath
      New-Item -ItemType Directory -Force -Path (Split-Path $targetPath) | Out-Null
      Copy-Item -LiteralPath $sourcePath -Destination $targetPath -Force
  }
  ```

- [x] **Step 2: Write a failing file-boundary contract before creating production code**

  Create `GroupedActionCardContractTest.kt` with:

  ```kotlin
  package com.nanzhufeng.expensecapture.ui.common

  import java.io.File
  import org.junit.Assert.assertTrue
  import org.junit.Test

  class GroupedActionCardContractTest {
      private val componentFile = File(
          "src/main/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionCard.kt"
      )

      @Test
      fun sharedGroupedActionComponentOwnsTheReusableBoundary() {
          assertTrue("必须建立共享同类动作卡片组件", componentFile.exists())
      }
  }
  ```

  Sync and run only this test:

  ```powershell
  Sync-PlanFile 'app\src\test\java\com\nanzhufeng\expensecapture\ui\common\GroupedActionCardContractTest.kt'
  Set-Location $env:NFG_SHARED_UI_A_MIRROR
  $env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
  $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
  .\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.ui.common.GroupedActionCardContractTest" --no-daemon
  ```

  Expected: one assertion failure containing `必须建立共享同类动作卡片组件`. A compile failure or a different test failure is not an accepted red state.

- [x] **Step 3: Add the minimum production boundary**

  Create `GroupedActionCard.kt` with the minimal policy stub:

  ```kotlin
  package com.nanzhufeng.expensecapture.ui.common

  internal fun groupedActionColumnCount(
      maxWidthDp: Float,
      fontScale: Float
  ): Int = 1
  ```

  Sync the file and rerun the contract test. Expected: the test passes.

- [x] **Step 4: Write failing pure policy tests**

  Create `GroupedActionLayoutPolicyTest.kt` with:

  ```kotlin
  package com.nanzhufeng.expensecapture.ui.common

  import org.junit.Assert.assertEquals
  import org.junit.Test

  class GroupedActionLayoutPolicyTest {
      @Test
      fun narrowWidthFallsBackToOneColumn() {
          assertEquals(1, groupedActionColumnCount(maxWidthDp = 319f, fontScale = 1f))
      }

      @Test
      fun normalWidthUsesTwoColumns() {
          assertEquals(2, groupedActionColumnCount(maxWidthDp = 320f, fontScale = 1f))
      }

      @Test
      fun largeFontFallsBackToOneColumn() {
          assertEquals(1, groupedActionColumnCount(maxWidthDp = 400f, fontScale = 1.31f))
      }
  }
  ```

  Sync and run only this class. Expected: `normalWidthUsesTwoColumns` fails with expected `2`, actual `1`.

- [x] **Step 5: Implement the exact responsive rule**

  Replace the stub body with:

  ```kotlin
  internal fun groupedActionColumnCount(
      maxWidthDp: Float,
      fontScale: Float
  ): Int = if (maxWidthDp >= 320f && fontScale <= 1.3f) 2 else 1
  ```

  Sync `GroupedActionCard.kt`, then run both classes:

  ```powershell
  .\gradlew.bat :app:testDebugUnitTest `
    --tests "com.nanzhufeng.expensecapture.ui.common.GroupedActionCardContractTest" `
    --tests "com.nanzhufeng.expensecapture.ui.common.GroupedActionLayoutPolicyTest" `
    --no-daemon
  ```

  Expected: 4 tests pass.

- [x] **Step 6: Commit only the responsive policy boundary**

  Return to the Git root, inspect exact files, then stage them explicitly:

  ```powershell
  Set-Location 'C:\Users\Administrator\Documents\软件开发'
  git diff -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionCard.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionCardContractTest.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionLayoutPolicyTest.kt
  git add -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionCard.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionCardContractTest.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionLayoutPolicyTest.kt
  git diff --cached --check
  git diff --cached --name-only
  ```

  Expected staged names: exactly the three Task 1 files. If any other path appears, stop before committing.

  ```powershell
  git commit -m "feat: 建立同类动作卡片响应式规则"
  ```

## Task 2: Implement the shared Compose owner with TDD

**Files:**

- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionCard.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionCardContractTest.kt`

- [x] **Step 1: Expand the source contract and observe the intended failure**

  Extend `sharedGroupedActionComponentOwnsTheReusableBoundary()` after the existence assertion:

  ```kotlin
  val source = componentFile.readText()
  assertTrue(source.contains("data class GroupedActionItem("))
  assertTrue(source.contains("fun GroupedActionCard("))
  assertTrue(source.contains("fun GroupedActionCell("))
  assertTrue(source.contains("Role.Button"))
  assertTrue(source.contains("IntrinsicSize.Min"))
  assertTrue(source.contains("heightIn(min = 124.dp)"))
  assertTrue(source.contains("groupedActionColumnCount("))
  ```

  Sync the contract test and run it. Expected: it fails because the data class and composables do not yet exist.

- [x] **Step 2: Replace the minimal file with the shared component implementation**

  Replace `GroupedActionCard.kt` with:

  ```kotlin
  package com.nanzhufeng.expensecapture.ui.common

  import androidx.compose.animation.animateContentSize
  import androidx.compose.foundation.BorderStroke
  import androidx.compose.foundation.background
  import androidx.compose.foundation.clickable
  import androidx.compose.foundation.layout.Arrangement
  import androidx.compose.foundation.layout.Box
  import androidx.compose.foundation.layout.BoxWithConstraints
  import androidx.compose.foundation.layout.Column
  import androidx.compose.foundation.layout.IntrinsicSize
  import androidx.compose.foundation.layout.Row
  import androidx.compose.foundation.layout.Spacer
  import androidx.compose.foundation.layout.fillMaxHeight
  import androidx.compose.foundation.layout.fillMaxWidth
  import androidx.compose.foundation.layout.height
  import androidx.compose.foundation.layout.heightIn
  import androidx.compose.foundation.layout.padding
  import androidx.compose.foundation.layout.size
  import androidx.compose.foundation.layout.width
  import androidx.compose.foundation.shape.RoundedCornerShape
  import androidx.compose.material3.Card
  import androidx.compose.material3.CardDefaults
  import androidx.compose.material3.MaterialTheme
  import androidx.compose.material3.Text
  import androidx.compose.runtime.Composable
  import androidx.compose.runtime.key
  import androidx.compose.ui.Alignment
  import androidx.compose.ui.Modifier
  import androidx.compose.ui.draw.clip
  import androidx.compose.ui.graphics.Color
  import androidx.compose.ui.platform.LocalDensity
  import androidx.compose.ui.semantics.Role
  import androidx.compose.ui.text.font.FontWeight
  import androidx.compose.ui.unit.dp

  data class GroupedActionItem(
      val key: String,
      val title: String,
      val supportingText: String,
      val valueText: String,
      val accent: Color,
      val icon: @Composable () -> Unit,
      val onClick: () -> Unit
  )

  internal fun groupedActionColumnCount(
      maxWidthDp: Float,
      fontScale: Float
  ): Int = if (maxWidthDp >= 320f && fontScale <= 1.3f) 2 else 1

  @Composable
  fun GroupedActionCard(
      items: List<GroupedActionItem>,
      modifier: Modifier = Modifier
  ) {
      if (items.isEmpty()) return

      val divider = Color(0xFFE7ECF2)
      Card(
          modifier = modifier
              .fillMaxWidth()
              .padding(horizontal = 2.dp, vertical = 1.dp),
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = Color(0xFFFEFFFF)),
          border = BorderStroke(1.dp, Color(0xFFEAF0F7).copy(alpha = 0.86f)),
          elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
      ) {
          BoxWithConstraints {
              val columnCount = groupedActionColumnCount(
                  maxWidthDp = maxWidth.value,
                  fontScale = LocalDensity.current.fontScale
              )
              val rows = items.chunked(columnCount)
              Column {
                  rows.forEachIndexed { rowIndex, rowItems ->
                      Row(
                          modifier = Modifier
                              .fillMaxWidth()
                              .height(IntrinsicSize.Min)
                      ) {
                          rowItems.forEachIndexed { columnIndex, item ->
                              key(item.key) {
                                  GroupedActionCell(
                                      item = item,
                                      modifier = Modifier
                                          .weight(1f)
                                          .fillMaxHeight()
                                  )
                              }
                              if (columnIndex < rowItems.lastIndex) {
                                  Box(
                                      Modifier
                                          .fillMaxHeight()
                                          .width(1.dp)
                                          .background(divider)
                                  )
                              }
                          }
                          if (rowItems.size < columnCount) {
                              Spacer(Modifier.weight(1f))
                          }
                      }
                      if (rowIndex < rows.lastIndex) {
                          Box(
                              Modifier
                                  .fillMaxWidth()
                                  .height(1.dp)
                                  .background(divider)
                          )
                      }
                  }
              }
          }
      }
  }

  @Composable
  fun GroupedActionCell(
      item: GroupedActionItem,
      modifier: Modifier = Modifier
  ) {
      Column(
          modifier = modifier
              .heightIn(min = 124.dp)
              .animateContentSize()
              .clickable(role = Role.Button, onClick = item.onClick)
              .padding(horizontal = 12.dp, vertical = 11.dp),
          verticalArrangement = Arrangement.spacedBy(5.dp)
      ) {
          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
          ) {
              Box(
                  modifier = Modifier
                      .size(34.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(item.accent.copy(alpha = 0.095f))
                      .padding(7.dp),
                  contentAlignment = Alignment.Center
              ) {
                  item.icon()
              }
              Text(
                  text = item.title,
                  style = MaterialTheme.typography.titleSmall,
                  color = SuishoujiColors.TextPrimary
              )
          }
          Text(
              text = item.supportingText,
              style = MaterialTheme.typography.labelSmall,
              color = SuishoujiColors.TextSecondary
          )
          Text(
              text = item.valueText,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = item.accent
          )
      }
  }
  ```

  The component deliberately receives an icon slot rather than `FlatIconKind`, so `ui.common` does not depend on a capture/home implementation detail. Text is allowed to increase row height; no amount ellipsis is introduced.

- [x] **Step 3: Run component contracts and Android compilation**

  Sync production and test files, then run:

  ```powershell
  Sync-PlanFile 'app\src\main\java\com\nanzhufeng\expensecapture\ui\common\GroupedActionCard.kt'
  Sync-PlanFile 'app\src\test\java\com\nanzhufeng\expensecapture\ui\common\GroupedActionCardContractTest.kt'
  Set-Location $env:NFG_SHARED_UI_A_MIRROR
  .\gradlew.bat :app:testDebugUnitTest `
    --tests "com.nanzhufeng.expensecapture.ui.common.GroupedActionCardContractTest" `
    --tests "com.nanzhufeng.expensecapture.ui.common.GroupedActionLayoutPolicyTest" `
    :app:compileDebugKotlin --no-daemon
  ```

  Expected: 4 tests pass and `compileDebugKotlin` succeeds. If Compose intrinsic measurement produces a compile or runtime warning that requires changing the public API, stop and revise the plan before continuing.

- [x] **Step 4: Commit only the shared component implementation**

  Inspect, explicitly stage only the two modified Task 2 files, run `git diff --cached --check`, and commit:

  ```powershell
  Set-Location 'C:\Users\Administrator\Documents\软件开发'
  git add -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionCard.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionCardContractTest.kt
  git diff --cached --check
  git diff --cached --name-only
  git commit -m "feat: 提取统一同类动作卡片组件"
  ```

  Expected staged names: exactly two Task 2 files.

## Task 3: Migrate the protected home pilot and preserve the calendar contract

**Files:**

- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt:57-63,88-92,269-392`
- Preserve/verify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCard.kt:81-83,468-510`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/home/HomeInteractionContractTest.kt:16-55`

- [x] **Step 1: Strengthen the existing protected home contract and observe red**

  Replace `spendingSummariesUseOneTwoByTwoPanelWithFourClickableCells()` with:

  ```kotlin
  @Test
  fun spendingSummariesUseTheSharedPanelWithFourIndependentItems() {
      assertTrue("首页统计必须复用共享面板", homeSource.contains("GroupedActionCard("))
      assertEquals(4, Regex("GroupedActionItem\\(").findAll(homeSource).count())
      assertTrue("首页不得继续维护私有面板", !homeSource.contains("private fun SpendStatsPanel("))
      assertTrue("首页不得继续维护私有单元格", !homeSource.contains("private fun SpendStatCell("))
      assertTrue("业务页不得绕过共享单元格", !homeSource.contains("GroupedActionCell("))
  }
  ```

  Keep the existing time-order/filter test and the calendar square-cell test unchanged. Sync and run only `HomeInteractionContractTest`.

  Expected: it fails because `HomeScreen.kt` still contains `SpendStatsPanel` / `SpendStatCell` and does not call `GroupedActionCard`.

- [x] **Step 2: Replace the home-private implementation with display data plus callbacks**

  Add imports:

  ```kotlin
  import com.nanzhufeng.expensecapture.ui.common.GroupedActionCard
  import com.nanzhufeng.expensecapture.ui.common.GroupedActionItem
  ```

  At `HomeScreen.kt:88`, replace `SpendStatsPanel` with `HomeSpendingOverview`.

  Replace the private block at current lines 269-392 with:

  ```kotlin
  @Composable
  private fun HomeSpendingOverview(
      state: CapturePanelUiState,
      onOpenLedger: (LedgerDateFilter) -> Unit
  ) {
      val allTotal = remember(state.expenses) { state.expenses.sumOf { it.amountInCny() } }
      val items = listOf(
          GroupedActionItem(
              key = "today",
              title = "今天消费",
              supportingText = "查看今天的每一笔支出",
              valueText = MoneyText.cny(state.todayTotal),
              accent = SuishoujiColors.DustyRed,
              icon = { FlatIcon(FlatIconKind.STATS_TODAY, SuishoujiColors.DustyRed, Modifier.fillMaxSize()) },
              onClick = { onOpenLedger(LedgerDateFilter.TODAY) }
          ),
          GroupedActionItem(
              key = "week",
              title = "本周消费",
              supportingText = "本周流水和分类明细",
              valueText = MoneyText.cny(state.weekTotal),
              accent = SuishoujiColors.WarmOrange,
              icon = { FlatIcon(FlatIconKind.STATS_WEEK, SuishoujiColors.WarmOrange, Modifier.fillMaxSize()) },
              onClick = { onOpenLedger(LedgerDateFilter.WEEK) }
          ),
          GroupedActionItem(
              key = "year",
              title = "本年消费",
              supportingText = "全年消费总览，可继续筛选",
              valueText = MoneyText.cny(state.yearTotal),
              accent = SuishoujiColors.MossGreen,
              icon = { FlatIcon(FlatIconKind.STATS_YEAR, SuishoujiColors.MossGreen, Modifier.fillMaxSize()) },
              onClick = { onOpenLedger(LedgerDateFilter.YEAR) }
          ),
          GroupedActionItem(
              key = "all",
              title = "全部消费",
              supportingText = "查看所有平台归集的流水",
              valueText = MoneyText.cny(allTotal),
              accent = SuishoujiColors.MistBlue,
              icon = { FlatIcon(FlatIconKind.STATS_ALL, SuishoujiColors.MistBlue, Modifier.fillMaxSize()) },
              onClick = { onOpenLedger(LedgerDateFilter.ALL) }
          )
      )

      GroupedActionCard(items = items)
  }
  ```

  Remove only imports proven unused after this exact replacement. Do not reformat or reorganize the rest of `HomeScreen.kt`.

- [x] **Step 3: Run the home and calendar contracts**

  Sync exactly these files into the mirror:

  ```powershell
  Sync-PlanFile 'app\src\main\java\com\nanzhufeng\expensecapture\ui\home\HomeScreen.kt'
  Sync-PlanFile 'app\src\main\java\com\nanzhufeng\expensecapture\ui\home\SpendingCalendarCard.kt'
  Sync-PlanFile 'app\src\test\java\com\nanzhufeng\expensecapture\ui\home\HomeInteractionContractTest.kt'
  Set-Location $env:NFG_SHARED_UI_A_MIRROR
  .\gradlew.bat :app:testDebugUnitTest `
    --tests "com.nanzhufeng.expensecapture.ui.common.GroupedActionCardContractTest" `
    --tests "com.nanzhufeng.expensecapture.ui.common.GroupedActionLayoutPolicyTest" `
    --tests "com.nanzhufeng.expensecapture.ui.home.HomeInteractionContractTest" `
    :app:compileDebugKotlin --no-daemon
  ```

  Expected: 7 tests pass and Kotlin compilation succeeds. The calendar test must still find exactly two uses of `aspectRatio(CalendarTileAspectRatio)`—one blank cell and one real cell.

- [x] **Step 4: Review protected diffs before any commit**

  ```powershell
  Set-Location 'C:\Users\Administrator\Documents\软件开发'
  git diff --check -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCard.kt
  git diff -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCard.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/ui/home/HomeInteractionContractTest.kt
  ```

  Expected: only the confirmed home panel, time order, independent filters, shared-component migration and calendar 1:1 changes are present. If either production file contains unrelated pre-existing hunks that cannot be separated safely, do not stage it; report the overlap and leave the working tree protected.

  If the diff is cleanly scoped, explicitly stage only the three files and commit:

  ```powershell
  git add -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCard.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/ui/home/HomeInteractionContractTest.kt
  git diff --cached --check
  git diff --cached --name-only
  git commit -m "refactor: 首页复用统一同类动作卡片"
  ```

  Expected staged names: exactly the three Task 3 files.

## Task 4: Build and perform the gated visual/device acceptance

**Files:**

- Modify after current-subproject verification: `docs/superpowers/design-qa/2026-07-15-home-summary-panel.md:32-46`
- Produce only after device authorization: `C:\Users\Administrator\.codex\visualizations\2026\07\15\019f6401-91b4-7293-93cc-2137b2784733\nanfengji-ux-audit\08-home-shared-component.png`

- [x] **Step 1: Run the complete minimum non-device verification in the ASCII mirror**

  Ensure all six source/test files are synced, then run:

  ```powershell
  Set-Location $env:NFG_SHARED_UI_A_MIRROR
  .\gradlew.bat :app:testDebugUnitTest `
    --tests "com.nanzhufeng.expensecapture.ui.common.GroupedActionCardContractTest" `
    --tests "com.nanzhufeng.expensecapture.ui.common.GroupedActionLayoutPolicyTest" `
    --tests "com.nanzhufeng.expensecapture.ui.home.HomeInteractionContractTest" `
    :app:compileDebugAndroidTestKotlin :app:assembleDebug --no-daemon
  ```

  Expected: 7 targeted tests pass; Android test sources compile; Debug APK is created at `$env:NFG_SHARED_UI_A_MIRROR\app\build\outputs\apk\debug\app-debug.apk`.

  Record this strictly as `ASCII 镜像定向 JVM 契约 + Android 测试源码编译 + Debug 构建`, not original-path JVM evidence and not device acceptance.

- [x] **Step 2: Stop at the device authorization boundary**

  Ask 南烛枫 for explicit authorization to overlay-install this subproject build to `emulator-5554` while preserving App data. If authorization is not given, mark the remaining items `待模拟器验证` and proceed only to Task 5 documentation; do not infer authorization from an older subproject.

- [x] **Step 3: If authorized, overlay-install only to the named emulator**

  ```powershell
  $adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
  & $adb devices
  & $adb -s emulator-5554 install -r "$env:NFG_SHARED_UI_A_MIRROR\app\build\outputs\apk\debug\app-debug.apk"
  & $adb -s emulator-5554 shell am start -n com.nanzhufeng.expensecapture/.MainActivity
  ```

  Expected: `emulator-5554` is listed as `device`, install reports `Success`, and the existing App data remains. If the target is missing, unauthorized, or another device is selected, stop—do not switch to Find N5.

- [x] **Step 4: Verify the visible contract and four independent entries**

  On the emulator, verify:

  1. 首页 order is 今天 → 本周 → 本年 → 全部.
  2. At the default viewport, the panel is two columns; cells in each row are equal height; no title, explanation, or amount is clipped.
  3. Consumer-calendar blank cells and date cells are visually square and aligned.
  4. Tapping the four cells opens titles `今天流水`, `本周流水`, `本年流水`, `全部流水`, returning to Home between checks without resetting App data.
  5. The pie chart categories and sectors are unchanged.

  Capture the current full-screen result at the exact output path above. Compare it in the same visual review input with the already selected reference:

  `C:\Users\Administrator\.codex\generated_images\019f6401-91b4-7293-93cc-2137b2784733\exec-e5455aa3-42f5-4623-811e-341a257c7183.png`

  Also compare with the previous implementation screenshot:

  `C:\Users\Administrator\.codex\visualizations\2026\07\15\019f6401-91b4-7293-93cc-2137b2784733\nanfengji-ux-audit\07-home-option2-implemented.png`

  Any P0/P1 issue, broken entry, amount truncation, changed pie semantics, or non-square calendar cell blocks completion. A P2 visual difference may be fixed once within this scope and rechecked; after two ineffective fixes, stop and return to the component ownership/layout evidence.

- [x] **Step 5: Append Pass 2 to the existing protected QA record**

  Preserve Pass 0 and Pass 1. Append a Pass 2 entry that states:

  - current commit/build identifier;
  - current screenshot path;
  - viewport and data state;
  - four destination titles actually observed;
  - whether two-column and responsive ownership are established;
  - explicitly `模拟器已验证` or `待模拟器验证`;
  - explicitly `Find N5 未验证`.

  Stage/commit this QA file only if its entire existing untracked content is confirmed to belong to this same home pilot. Otherwise leave it protected and report the completed Pass 2 addition without staging.

## Task 5: Register ownership, update the handoff, and stop

**Files:**

- Modify: `docs/architecture-governance.md:19-37`
- Modify carefully without staging unrelated pre-existing changes: `docs/CURRENT_HANDOFF.md`
- Modify: `docs/superpowers/specs/2026-07-15-nanfengji-unified-ux-performance-stability-design.md:3`
- Preserve unchanged: `docs/next-codex-prompt.md`

- [x] **Step 1: Register the shared interaction owner**

  Add this row to the current ownership table after the modal-content row:

  ```markdown
  | 同类动作面板与交互分组 | `GroupedActionCard`、`GroupedActionCell` | 首页；其他页面仅在后续独立迁移时接入 | 页面重复实现网格、分隔和点击语义；共享组件持有业务导航、筛选或写入 | 子项目 A 已建立共享所有者；当前仅首页接入 |
  ```

  This row records the reusable interaction owner without claiming the rest of the App has migrated.

- [x] **Step 2: Mark the approved design as planned**

  Replace the spec status line with:

  ```markdown
  > 状态：2026-07-15 已由南烛枫书面确认；子项目 A 已派生实施计划。本文仍是总设计与拆分边界，不授权一次性实施全部阶段。
  ```

- [x] **Step 3: Update the dynamic handoff without overwriting protected history**

  Append one concise subproject-A section to `docs/CURRENT_HANDOFF.md` containing five separate buckets:

  - `已实现`：shared component, home consumer, time order, four callbacks, calendar square invariant.
  - `仅测试/构建`：exact 7 targeted tests, Android test source compile, Debug build, and the unique ASCII mirror path.
  - `模拟器`：only current-run observations if Step 4 was authorized and completed.
  - `Find N5`：not verified for this subproject.
  - `待验证风险/停止点`：large-font/narrow-width runtime evidence if not exercised; B/C/D not started.

  Because `CURRENT_HANDOFF.md` already had protected modifications before this plan, do not stage or commit it unless the new section can be isolated and the full diff is confirmed. Keep `docs/next-codex-prompt.md` untouched.

- [x] **Step 4: Run final scope checks**

  ```powershell
  Set-Location 'C:\Users\Administrator\Documents\软件开发'
  git diff --check
  git status --short
  git log -5 --oneline
  ```

  Confirm:

  - no unexpected path changed;
  - no staged file remains;
  - no code from query performance, other screens, cache cleanup, storage deletion, import/export, screenshot decision, ledger write, or pie-chart semantics entered the diff;
  - protected `CURRENT_HANDOFF.md` / `next-codex-prompt.md` content remains intact;
  - verification claims remain separated by level.

- [x] **Step 5: Commit only clean documentation files and stop**

  If the architecture/spec diffs contain only the exact rows/status above:

  ```powershell
  git add -- ExpenseCaptureSystem/docs/architecture-governance.md ExpenseCaptureSystem/docs/superpowers/specs/2026-07-15-nanfengji-unified-ux-performance-stability-design.md
  git diff --cached --check
  git diff --cached --name-only
  git commit -m "docs: 登记统一交互组件所有权"
  ```

  Expected staged names: exactly two documentation files. Do not include `CURRENT_HANDOFF.md`, `next-codex-prompt.md`, or the QA file unless their entire protected content was separately confirmed and intentionally accepted.

  Report changed files, exact verification levels, the ASCII mirror path, current Git status, device status, and remaining risks. Then stop; the next task requires a fresh user choice and must not automatically begin subproject B, C, or D.

## Plan Self-Review

- The plan covers every approved subproject-A requirement: one shared owner, independent cell clicks, time order, 48dp-or-larger targets, narrow/large-font fallback, home migration, calendar 1:1, visual comparison, and verification-level separation.
- It explicitly preserves the pie chart, business navigation parameters, amounts, ledger writes, imports/exports, screenshots, storage and all non-home pages.
- Public types are consistent across snippets: `GroupedActionItem`, `GroupedActionCard`, `GroupedActionCell`, and `groupedActionColumnCount` use the same names and parameter types in production and tests.
- Every red step has a specific expected failure, every green step has a narrow command, and every commit stages exact paths only.
- No placeholder markers or deferred implementation decisions remain. Runtime device work has a deliberate authorization gate, not an unspecified technical dependency.
