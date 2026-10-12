<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Ledger Live Window Refresh Implementation Plan

> **状态（2026-07-15）：** 已在本地检查点 `72735ad` 完成。下方未勾选清单保留为历史实施轨迹，不是下一轮待办；当前验证等级见 `docs/CURRENT_HANDOFF.md`。

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让流水页与报表明细在新增、修改、退款、复制、自动录入和删除后自动更新当前可见窗口，不再依赖手动刷新。

**Architecture:** `LedgerQueryRepository` 继续作为唯一读取所有者，新增一个“可持续观察当前窗口”的公开查询。ViewModel 的分页请求仍是一次性动作，但每次窗口形成后都启动一个独立的 Room 实时窗口观察；位于顶部时新流水进入窗口，位于历史中段时保持当前锚点，不跳回顶部。

**Tech Stack:** Kotlin、Room Flow、Coroutines、JUnit、kotlinx-coroutines-test。

## Global Constraints

- 不修改任何流水写入语义、筛选语义、排序、50 条分页和 300 条窗口上限。
- 不新增页面级刷新事件总线；数据库失效通知仍通过唯一 `LedgerQueryRepository` 传播。
- 不触碰账本、数据库、证据原图、外部截图或 Find N5 数据。
- 只修改本计划列出的代码和测试；保护现有未提交文档与计划。

---

### Task 1: Add a stable live-window query contract

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/LedgerQueryRepository.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/LedgerQuerySql.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerQueryRepository.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/repository/LedgerQuerySqlTest.kt`

**Interfaces:**
- Produces: `LedgerWindowRequest(anchor: LedgerCursor?, limit: Int)`。
- Produces: `LedgerQueryRepository.observeWindow(query, request): Flow<LedgerPage>`。
- `anchor == null` 表示窗口位于查询顶部；非空锚点必须以 `timestamp DESC, id DESC` 从该行（含）向旧记录读取。

- [ ] **Step 1: Write the failing SQL contract test**

```kotlin
@Test
fun liveWindowIncludesItsStableAnchorAndKeepsDescendingOrder() {
    val statement = LedgerQuerySql.window(
        LedgerQuery(),
        LedgerWindowRequest(LedgerCursor(timestamp = 200L, id = 9L), limit = 50)
    )
    assertTrue(statement.sql.contains("id <= ?"))
    assertTrue(statement.sql.endsWith("ORDER BY timestamp DESC, id DESC LIMIT ?"))
    assertEquals(listOf(200L, 200L, 9L, 51), statement.arguments.takeLast(4))
}
```

- [ ] **Step 2: Run the test and verify RED**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*LedgerQuerySqlTest.liveWindowIncludesItsStableAnchorAndKeepsDescendingOrder" --no-daemon`

Expected: compilation fails because `LedgerWindowRequest` and `LedgerQuerySql.window` do not exist.

- [ ] **Step 3: Implement the minimal query contract**

```kotlin
data class LedgerWindowRequest(
    val anchor: LedgerCursor? = null,
    val limit: Int = LedgerPageRequest.DEFAULT_PAGE_SIZE
) {
    init { require(limit in 1..MAX_WINDOW_SIZE) }

    companion object {
        const val MAX_WINDOW_SIZE = 300
    }
}
```

`LedgerQuerySql.window` must append:

```kotlin
request.anchor?.let { cursor ->
    builder.append(
        "(timestamp < ? OR (timestamp = ? AND id <= ?))",
        cursor.timestamp,
        cursor.timestamp,
        cursor.id
    )
}
return builder.finish("ORDER BY timestamp DESC, id DESC LIMIT ?", request.limit + 1)
```

`RoomLedgerQueryRepository.observeWindow` must map Room rows with the same `buildPage` helper used by normal descending pages and must not call `take(1)`.

- [ ] **Step 4: Run repository SQL tests and verify GREEN**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*LedgerQuerySqlTest" --no-daemon`

Expected: PASS.

### Task 2: Keep ledger and report windows subscribed to Room invalidation

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/LedgerWindow.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/LedgerViewModel.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/ReportDetailViewModel.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/LedgerViewModelTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/ReportDetailViewModelTest.kt`

**Interfaces:**
- Consumes: `observeWindow(query, LedgerWindowRequest)` from Task 1.
- Produces: `LedgerWindow.fromPage(page, newerEndReached)` so a middle window preserves `newerEndReached = false`.

- [ ] **Step 1: Write failing ViewModel regression tests**

```kotlin
@Test
fun flatWindowReflectsDatabaseReemissionWithoutManualRefresh() = runTest {
    val repository = FakeLedgerRepository()
    val viewModel = LedgerViewModel(repository, StandardTestDispatcher(testScheduler))
    repository.emitBase()
    advanceUntilIdle()
    repository.pageFlows.single().emit(page(3 downTo 1))
    advanceUntilIdle()
    repository.windowFlows.single().emit(page(4 downTo 1))
    advanceUntilIdle()
    assertEquals(listOf(4L, 3L, 2L, 1L), viewModel.uiState.value.window.items.map { it.id })
}
```

Add the equivalent report-detail test, then emit a second window containing one fewer row and assert the deleted id disappears without calling `retry()`.

- [ ] **Step 2: Run both regression tests and verify RED**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*LedgerViewModelTest" --tests "*ReportDetailViewModelTest" --no-daemon`

Expected: FAIL because the fakes and ViewModels do not expose or collect live windows.

- [ ] **Step 3: Implement one live-window job per visible page window**

After an initial page or merged page succeeds:

```kotlin
private fun observeVisibleWindow(query: LedgerQuery, window: LedgerWindow) {
    windowJob?.cancel()
    val request = LedgerWindowRequest(
        anchor = if (window.newerEndReached) null else window.newerCursor,
        limit = window.items.size.coerceAtLeast(LedgerPageRequest.DEFAULT_PAGE_SIZE)
    )
    windowJob = viewModelScope.launch(dispatcher) {
        repository.observeWindow(query, request)
            .catch { error -> applyWindowFailure(error) }
            .collect { page ->
                _uiState.value = _uiState.value.copy(
                    window = LedgerWindow.fromPage(page, newerEndReached = request.anchor == null),
                    pageError = null
                )
            }
    }
}
```

Use a separate `pageJob` for one-shot pagination and a `windowJob` for continuous refresh. Cancel both when filters, detail identity, group, or generation changes. Do not clear the current rows while a refresh is in flight.

- [ ] **Step 4: Run ViewModel tests and verify GREEN**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*LedgerViewModelTest" --tests "*ReportDetailViewModelTest" --no-daemon`

Expected: PASS, including existing paging, retry and 300-row window tests.

- [ ] **Step 5: Run the minimal query/UI contract set**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*LedgerQuerySqlTest" --tests "*LedgerViewModelTest" --tests "*ReportDetailViewModelTest" --tests "*LedgerReadBoundaryContractTest" --no-daemon`

Expected: PASS.
