<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Daily Exchange Rate Snapshot Current Architecture Implementation Plan

> **状态（2026-07-15）：** 已在本地检查点 `72735ad` 完成。下方未勾选清单保留为历史实施轨迹，不是下一轮待办；当前验证等级见 `docs/CURRENT_HANDOFF.md`。

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 用每笔流水锁定的消费发生日人民币参考汇率快照替换固定港币/美元汇率，使历史统计不再变化。

**Architecture:** `RoomLedgerMutationService` 是所有普通流水写入的唯一入口，统一准备人民币或外币快照；`expenses` 保存不可变快照，`daily_exchange_rates` 仅缓存按币种与交易日取得的 ECB/Frankfurter 日参考价。所有汇总、日历和报表只读取流水快照；未联网取得汇率的外币流水保留原币并标为待补，不使用固定值。

**Tech Stack:** Kotlin、Room 2.6.1、WorkManager、kotlinx.serialization、`HttpsURLConnection`、Frankfurter v2 ECB provider。

## Global Constraints

- 只覆盖 `CNY`、`USD`、`HKD`；人民币快照为 `1.0 / CNY_SELF / RESOLVED`。
- 外币快照按交易发生日锁定；周末或节假日接受不晚于交易日的最近 ECB 发布日。
- 已解析快照不得被后台、编辑、导入或恢复重估；交易日期或币种改变时才初始化新的快照。
- 无网络、接口失败或旧外币缺字段时为 `PENDING`，不回退 `0.866` 或 `6.79`，不伪造人民币合计。
- 本次删除设置页固定“计价口径”卡；仅在确有待补外币时，于相关汇总显示统一待补提示。
- 云端账本同步不在本计划范围。
- 不触碰真实账本、证据原图、外部截图或 Find N5 数据；迁移和网络以测试夹具或隔离模拟器验证。

---

### Task 1: Add immutable rate fields and Room 20 to 21 migration

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseEntity.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/DailyExchangeRateEntity.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/DailyExchangeRateDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/db/DailyExchangeRateEntityTest.kt`
- Test: `app/src/androidTest/java/com/nanzhufeng/expensecapture/data/db/ExpenseDatabaseMigrationInstrumentedTest.kt`

**Interfaces:**
- Produces: `RateStatus { RESOLVED, PENDING }`, `RateSource { CNY_SELF, ECB_FRANKFURTER }`.
- Produces: nullable `cnyRate`, `rateReferenceEpochDay`, `rateSource`; non-null `rateStatus`.
- Produces: `DailyExchangeRateDao.find(currencyCode, requestedEpochDay)` and `upsert(entity)`.

- [ ] Write failing entity and migration tests for CNY-resolved and foreign-pending legacy rows.
- [ ] Run the two focused tests and confirm RED because the fields/table/migration do not exist.
- [ ] Add the fields and cache entity, bump Room to 21, and add `MIGRATION_20_21`.
- [ ] Migration SQL must set CNY rows to `cnyRate=1.0`, `rateSource='CNY_SELF'`, `rateStatus='RESOLVED'`; USD/HKD remain null with `PENDING`.
- [ ] Run entity and migration tests and confirm GREEN.

### Task 2: Replace fixed conversion with nullable snapshot aggregation

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/domain/finance/Money.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/LedgerQueryProjection.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/LedgerQuerySql.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/LedgerQueryAggregation.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/LedgerQueryRepository.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/domain/finance/MoneyTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/repository/LedgerQueryAggregationTest.kt`

**Interfaces:**
- Produces: `ExpenseEntity.cnyAmountOrNull()`, `originalCnyAmountOrNull()`, `refundCnyAmountOrNull()`.
- Produces: `LedgerSummary.pendingForeignRateCount` and bucket-level pending count where displayed.

- [ ] Write failing tests proving each resolved foreign row uses its own rate, pending rows return null, and mixed totals exclude pending foreign rows while counting them.
- [ ] Run focused tests and confirm RED against the fixed constants.
- [ ] Delete `HKD_TO_CNY`, `USD_TO_CNY` and `Money.toCny(amount, region)` from aggregation paths.
- [ ] Include `currencyCode`, `cnyRate`, and `rateStatus` in query projections; group summaries by rate snapshot rather than region-only fixed conversion.
- [ ] Update day headers and summaries to sum non-null snapshot amounts and show `N 笔外币待补汇率，人民币统计暂未计入` only when count is positive.
- [ ] Run Money and aggregation tests and confirm GREEN.

### Task 3: Implement validated Frankfurter ECB cache and background fill

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/exchangerate/ExchangeRateSnapshotService.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/exchangerate/FrankfurterExchangeRateClient.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/exchangerate/ExchangeRateRefreshWorker.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/exchangerate/ExchangeRateRefreshScheduler.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/exchangerate/ExchangeRateSnapshotServiceTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/exchangerate/FrankfurterExchangeRateClientTest.kt`

**Interfaces:**
- Consumes official endpoint `GET https://api.frankfurter.dev/v2/rate/{base}/CNY?date=YYYY-MM-DD&providers=ECB`.
- Produces: `prepare(entity, previous): PreparedRateExpense` and `fillPending(currencyCode, requestedEpochDay)`.

- [ ] Write failing tests for CNY, cache hit, weekend reference day, malformed response, HTTP failure, and resolved snapshot immutability.
- [ ] Verify RED, then implement strict HTTPS host, currency/date/rate validation and cached preparation.
- [ ] Add DAO update constrained by `currencyCode`, transaction epoch day and `rateStatus='PENDING'`; never update business fields.
- [ ] Add unique WorkManager job name `exchange-rate-{currency}-{epochDay}` with `NetworkType.CONNECTED` and KEEP policy.
- [ ] Add only `android.permission.INTERNET`; run focused tests and confirm GREEN.

### Task 4: Route every ordinary write through snapshot preparation

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationService.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationServiceTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/architecture/LedgerMutationBoundaryContractTest.kt`

**Interfaces:**
- Consumes: `ExchangeRateSnapshotService.prepare(entity, previous)` from Task 3.
- Produces: all calls to `expenseDao.insert` inside `RoomLedgerMutationService` pass through one private `persistWithRateSnapshot(entity, previous)` helper.

- [ ] Write failing cross-entry tests for manual, screenshot/notification event, import, subscription and duplicate paths.
- [ ] Confirm RED because new entities do not carry snapshot state.
- [ ] Replace direct inserts with the helper; preserve a resolved snapshot when currency and transaction epoch day are unchanged, and reset only when either changes.
- [ ] Ensure refund/category/remark changes preserve the existing snapshot and duplicate uses its new transaction date.
- [ ] Run mutation and architecture tests and confirm GREEN.

### Task 5: Preserve snapshots through import, export and full backup

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvExporter.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxExporter.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporter.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxImporter.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchive.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupModels.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupEntityMapper.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRepository.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRestoreCoordinator.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/RoomFullBackupRestoreStore.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/CsvExporterTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/XlsxExporterTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporterTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/XlsxImporterTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchiveTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/backup/FullBackupArchiveTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRepositoryTest.kt`

**Interfaces:**
- New formats append `cnyRate`, `rateReferenceEpochDay`, `rateSource`, `rateStatus`.
- Old formats remain readable: CNY resolves to 1.0; missing foreign snapshots become pending.

- [ ] Write failing round-trip tests for resolved USD, pending HKD and old files without rate columns.
- [ ] Confirm RED, then extend serializers/mappers without changing old required headers or backup restore semantics.
- [ ] Restore must preserve archived resolved snapshots and must not call the network.
- [ ] Run the focused import/export and backup test classes and confirm GREEN.

### Task 6: Remove the misleading fixed-rate card and expose only actionable pending state

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/HomeViewModel.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/AnalyticsViewModel.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreenLayoutTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/HomeViewModelTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/AnalyticsViewModelTest.kt`

- [ ] Write failing tests asserting settings no longer renders `计价口径` or fixed HKD/USD numbers, and pending counts are consistent across home and analytics.
- [ ] Confirm RED, remove the card, and thread the structured pending count through existing shared summary state.
- [ ] Run settings, home and analytics tests and confirm GREEN.

### Task 7: Minimal verification and safe installation

**Files:**
- Update only the necessary rate ownership/decision section in `docs/architecture-governance.md`.
- Update protected handoff files only after preserving and merging their existing user changes.

- [ ] Run the focused JVM suites for Money, rate service, mutation, query aggregation, import/export, backup and affected ViewModels.
- [ ] Run `./gradlew.bat :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon` in the original workspace.
- [ ] If the Chinese path still prevents JVM execution, create a new ASCII verification mirror without altering the Git worktree and record the exact evidence level.
- [ ] Overlay-install the Debug APK to connected `emulator-5554`; install to OPPO only if connected, without uninstalling or clearing app data.
- [ ] Do not manufacture real ledger conditions; report simulator/build evidence separately from unverified real exchange-rate user paths.
