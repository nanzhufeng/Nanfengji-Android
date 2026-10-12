<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记 App 自有临时文件生命周期治理 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将完整备份、恢复、格式探测与旧版便携归档的临时对象统一收敛到 App 拥有的目录，并保证可观察、可立即清理、可在进程中断后安全回收。

**Architecture:** `AppTemporaryFileStore` 是唯一所有者，唯一根目录为 `cacheDir/nanfeng-transient/`。它以租约登记活动对象，公开有界文件/目录操作、摘要和清理结果；备份与导入入口只通过注入的租约适配器使用它，后台 Worker 与设置页仅消费同一 Store 的摘要/清理合同。

**Tech Stack:** Kotlin、Android Application、Jetpack Compose、WorkManager、JUnit、kotlinx-coroutines。

## Global Constraints

- 只触及 `cacheDir/nanfeng-transient/`；不得枚举或清空整个 `cacheDir`。
- 不触碰账本、Room 数据库/WAL/SHM、`filesDir/evidence`、恢复日志/回滚、草稿、MediaStore、外部截图或 Find N5。
- 正常、失败、异常、取消均在 `finally` 关闭租约；关闭失败必须有结构化结果和日志，不能静默吞掉。
- 周期维护仅清理超过 24 小时、非活动、仍在拥有根目录中的对象；使用 `ExistingPeriodicWorkPolicy.KEEP` 每 24 小时调度。
- 手动清理只删除拥有目录的非活动对象；设置页与证据原图管理保持两张语义独立的卡片。
- 每项生产实现前先运行对应失败测试；不新增账本写入、协议字段或数据库迁移。
- 未提交的 `docs/CURRENT_HANDOFF.md`、`docs/next-codex-prompt.md` 与既有首页试点计划为受保护内容，不纳入本任务暂存。

---

## File Structure

- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/maintenance/AppTemporaryFileStore.kt` — 临时根目录、租约、摘要、清理结果与路径边界的唯一所有者。
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/maintenance/AppTemporaryFileMaintenanceWorker.kt` — 唯一周期任务与 24 小时残留回收。
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/maintenance/AppTemporaryFileStoreTest.kt` — 根边界、租约、异常/取消、活动对象、时钟边界和清理结果。
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/maintenance/AppTemporaryFileStoreAssemblyContractTest.kt` — 生产入口无并行临时文件创建/删除的源码装配约束。
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt` — 创建 Store、注入四个入口、调度 Worker。
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupArchive.kt` — 把 ZIP 与 stage 生命周期改为租约关闭。
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/BackupFormatDetector.kt` — 把格式探测 ZIP 改为租约关闭。
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchive.kt` — 把旧版便携 ZIP 改为租约关闭。
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt` — 完整恢复输入副本改用同一 Store，且取消也关闭。
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt` — 增加仅针对临时根目录的摘要/刷新/清理卡片。
- Modify: 受影响的 `FullBackupArchiveTest.kt`、`BackupFormatDetectorTest.kt`、`PortableSubscriptionArchiveTest.kt` 与仪器测试复制 helper — 保留协议断言并让测试副本在 `finally` 清理。

## Task 1: 临时根目录、租约与清理领域合同

**Files:**
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/maintenance/AppTemporaryFileStoreTest.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/maintenance/AppTemporaryFileStore.kt`

**Interfaces:**
- Produces: `AppTemporaryFileStore(root: File, clock: () -> Long = System::currentTimeMillis)`。
- Produces: `TemporaryPurpose`, `TemporaryFileLease(file: File)`, `TemporaryStorageSummary`, `TemporaryCleanupResult`。
- Produces: `createFile`, `createDirectory`, `withTemporaryFile`, `withTemporaryDirectory`, `summary`, `cleanupStale`, `cleanupIdleNow`。

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `file lease is created below owned root and close removes it`() {
    val lease = store.createFile(TemporaryPurpose.FULL_BACKUP, "backup-", ".zip")
    assertTrue(lease.file.toPath().startsWith(root.resolve("nanfeng-transient").toPath()))
    assertTrue(lease.close().isFullyClean)
    assertFalse(lease.file.exists())
}

@Test fun `stale cleanup keeps active and recent files but removes old inactive file`() {
    val active = store.createFile(TemporaryPurpose.FULL_BACKUP, "active-", ".zip")
    val old = store.createFile(TemporaryPurpose.FULL_BACKUP, "old-", ".zip").also { it.closeWithoutDeletionForTest() }
    old.file.setLastModified(now - DAY_MILLIS - 1)
    val result = store.cleanupStale(now)
    assertTrue(active.file.exists())
    assertFalse(old.file.exists())
    assertEquals(1, result.deletedItemCount)
}
```

- [ ] **Step 2: Run the focused test and verify RED**

Run: `./gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.maintenance.AppTemporaryFileStoreTest" --console=plain`

Expected: compilation failure because `AppTemporaryFileStore` and its contract types do not exist.

- [ ] **Step 3: Implement the minimum Store**

```kotlin
class AppTemporaryFileStore(private val root: File, private val clock: () -> Long = System::currentTimeMillis) {
    fun createFile(purpose: TemporaryPurpose, prefix: String, suffix: String): TemporaryFileLease
    fun createDirectory(purpose: TemporaryPurpose, prefix: String): TemporaryFileLease
    fun summary(): TemporaryStorageSummary
    fun cleanupStale(nowMillis: Long = clock()): TemporaryCleanupResult
    fun cleanupIdleNow(): TemporaryCleanupResult
}
```

Use canonical/normalized path checks and `NOFOLLOW_LINKS`; lease close removes only its owned path, unregisters in `finally`, and returns failed item counts without exposing a path. `cleanupStale` uses `now - 24.hours` and never deletes future timestamps or active leases.

- [ ] **Step 4: Run the focused test and verify GREEN**

Run: `./gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.maintenance.AppTemporaryFileStoreTest" --console=plain`

Expected: all Store tests pass, including exception/cancellation closure, failed deletion residual, root escape rejection, unknown sibling protection and future timestamp protection.

- [ ] **Step 5: Commit**

```text
git add app/src/main/java/com/nanzhufeng/expensecapture/data/maintenance/AppTemporaryFileStore.kt app/src/test/java/com/nanzhufeng/expensecapture/data/maintenance/AppTemporaryFileStoreTest.kt
git commit -m "feat: 添加 App 自有临时文件存储"
```

## Task 2: 迁移备份、探测、便携归档与恢复输入

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupArchive.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/BackupFormatDetector.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchive.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/backup/FullBackupArchiveTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/backup/BackupFormatDetectorTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchiveTest.kt`

**Interfaces:**
- Consumes: Task 1 `AppTemporaryFileStore` and `TemporaryFileLease.close()`.
- Produces: archive temp adapters whose create/delete functions are backed by one injected Store.

- [ ] **Step 1: Write the failing entrypoint contract**

```kotlin
@Test fun `backup archive default temporary operations use supplied owned store`() = runTest {
    val store = AppTemporaryFileStore(root)
    FullBackupArchive.write(snapshot, ByteArrayOutputStream(), tempStore = store)
    assertEquals(0, store.summary().itemCount)
}
```

Add equivalent tests for detector, portable archive and `copyRestoreInput`: success, thrown write/parse failure and cancellation leave no active temporary object; preserve existing stable cleanup-failure wording.

- [ ] **Step 2: Run affected tests and verify RED**

Run: `./gradlew.bat testDebugUnitTest --tests "*FullBackupArchiveTest" --tests "*BackupFormatDetectorTest" --tests "*PortableSubscriptionArchiveTest" --console=plain`

Expected: compilation failure because the public/injectable Store overloads and restore-input lease do not exist.

- [ ] **Step 3: Implement minimal adapters and injection**

Keep archive formats, byte limits, encryption and result wording unchanged. Replace only default `File.createTempFile`, `createTempDirectory` and direct deletion with Store lease creation/close; ensure every `finally` handles cancellation. Expose one `temporaryFileStore` from `ExpenseCaptureApplication` and pass it to default archive/detector/portable entrypoints and `MainActivity.copyRestoreInput`.

- [ ] **Step 4: Run affected tests and verify GREEN**

Run: `./gradlew.bat testDebugUnitTest --tests "*FullBackupArchiveTest" --tests "*BackupFormatDetectorTest" --tests "*PortableSubscriptionArchiveTest" --console=plain`

Expected: existing protocol tests and new owned-root lifecycle tests pass.

- [ ] **Step 5: Commit**

```text
git add app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupArchive.kt app/src/main/java/com/nanzhufeng/expensecapture/data/backup/BackupFormatDetector.kt app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchive.kt app/src/test/java/com/nanzhufeng/expensecapture/data/backup/FullBackupArchiveTest.kt app/src/test/java/com/nanzhufeng/expensecapture/data/backup/BackupFormatDetectorTest.kt app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchiveTest.kt
git commit -m "refactor: 统一备份临时文件生命周期"
```

## Task 3: 周期维护与生产旁路契约

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/maintenance/AppTemporaryFileMaintenanceWorker.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/maintenance/AppTemporaryFileStoreAssemblyContractTest.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`

**Interfaces:**
- Consumes: Task 1 Store 的 `cleanupStale()`。
- Produces: `AppTemporaryFileMaintenanceScheduler.ensureScheduled(context)` 与唯一 Worker 名称。

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `periodic maintenance keeps one daily work name and KEEP policy`() {
    assertEquals("nanfeng-temporary-file-maintenance", AppTemporaryFileMaintenanceScheduler.UNIQUE_WORK_NAME)
    assertEquals(24L, AppTemporaryFileMaintenanceScheduler.repeatHours)
}

@Test fun `production temporary creation is owned by AppTemporaryFileStore`() {
    assertFalse(productionSources.any { it.contains("File.createTempFile(") || it.contains("createTempDirectory(") })
}
```

The source scan excludes test sources and the Store implementation itself; it asserts the four production entrance files contain the Store adapter instead of a parallel creation/deletion path.

- [ ] **Step 2: Run the focused test and verify RED**

Run: `./gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.maintenance.AppTemporaryFileStoreAssemblyContractTest" --console=plain`

Expected: compilation/test failure because the maintenance scheduler and source boundary contract do not exist.

- [ ] **Step 3: Implement Worker and scheduling**

```kotlin
object AppTemporaryFileMaintenanceScheduler {
    const val UNIQUE_WORK_NAME = "nanfeng-temporary-file-maintenance"
    fun ensureScheduled(context: Context) { /* 24h, KEEP, lightweight worker */ }
}
```

Worker calls only `application.temporaryFileStore.cleanupStale()` and returns `retry()` on unexpected I/O; it does not open Room, evidence or MediaStore. Schedule it only after restore recovery succeeds, alongside existing schedulers.

- [ ] **Step 4: Run the focused test and verify GREEN**

Run: `./gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.maintenance.AppTemporaryFileStoreAssemblyContractTest" --console=plain`

Expected: the worker configuration and all four entrypoint source contracts pass.

- [ ] **Step 5: Commit**

```text
git add app/src/main/java/com/nanzhufeng/expensecapture/data/maintenance/AppTemporaryFileMaintenanceWorker.kt app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt app/src/test/java/com/nanzhufeng/expensecapture/data/maintenance/AppTemporaryFileStoreAssemblyContractTest.kt
git commit -m "feat: 增加临时文件周期维护"
```

## Task 4: 设置页可观察摘要与受限手动清理

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreenContractTest.kt` (or the existing settings contract file)

**Interfaces:**
- Consumes: `TemporaryStorageSummary`, `TemporaryCleanupResult`, `summary()` and `cleanupIdleNow()`.
- Produces: `TemporaryStorageUiState` plus refresh/cleanup callbacks passed from Activity to Settings.

- [ ] **Step 1: Write the failing UI-state test**

```kotlin
@Test fun `temporary storage card distinguishes empty busy completed and failed states`() {
    assertEquals("临时文件 0 B · 无待清理项", TemporaryStorageUiState.from(emptySummary).label)
    assertTrue(TemporaryStorageUiState.cleaning(emptySummary).actionsDisabled)
    assertEquals("已释放 18.4 MB，0 项失败", TemporaryStorageUiState.completed(result).label)
}
```

- [ ] **Step 2: Run the focused test and verify RED**

Run: `./gradlew.bat testDebugUnitTest --tests "*SettingsScreenContractTest" --console=plain`

Expected: failure because temporary storage UI state/card callbacks are not defined.

- [ ] **Step 3: Implement the smallest UI wiring**

In the existing “存储与诊断” group add a separate `SettingCard(title = "临时文件")` with “刷新” and “清理临时文件”. Activity performs the Store calls on IO, disables duplicate actions while running, refreshes afterward, and shows item/byte/failure counts without absolute paths. Do not invoke `EvidenceStorageRepository`, data-clear actions or any dangerous confirmation flow.

- [ ] **Step 4: Run the focused test and verify GREEN**

Run: `./gradlew.bat testDebugUnitTest --tests "*SettingsScreenContractTest" --console=plain`

Expected: all temporary-storage labels and action-state contracts pass.

- [ ] **Step 5: Commit**

```text
git add app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreenContractTest.kt
git commit -m "feat: 增加临时文件存储管理入口"
```

## Task 5: 仪器测试副本收尾、完整回归与受限模拟器验收

**Files:**
- Modify: only Android test helper files that copy test images into App cache without `finally` cleanup.
- Modify: `docs/architecture-governance.md` and `docs/CURRENT_HANDOFF.md` only after fresh evidence; never overwrite protected unstaged changes.

- [ ] **Step 1: Write the failing cleanup helper test or source contract**

```kotlin
@Test fun `instrumented image copy helper deletes its own copy in finally`() {
    assertTrue(helperSource.contains("finally") && helperSource.contains("delete()"))
}
```

- [ ] **Step 2: Run the focused test and verify RED**

Run: `./gradlew.bat testDebugUnitTest --tests "*Temporary*ContractTest" --console=plain`

Expected: source contract fails until each affected helper owns and deletes its own copy.

- [ ] **Step 3: Add only test-owned finally cleanup**

Each helper stores a reference to the copy it created and deletes it in `finally`; it must not enumerate cache directories or delete existing test artifacts it did not create.

- [ ] **Step 4: Run full automated verification**

Run in the approved ASCII mirror after incremental source sync:

```text
.\gradlew.bat testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug --rerun-tasks --console=plain
```

Expected: JVM tests, Android test source compilation and Debug APK assembly succeed. Record the exact APK SHA-256.

- [ ] **Step 5: Run bounded `emulator-5554` validation**

Overlay-install only with `adb install -r`; create one Store-owned file under `cacheDir/nanfeng-transient`, refresh the Settings card, clean it, then verify the Store summary returns zero. Read only the app’s ledger count, database file metadata, evidence directory metadata and MediaStore screenshot count before/after; do not open or modify them. Do not uninstall, clear data, alter Find N5 or create external screenshots.

- [ ] **Step 6: Commit only task-owned production/tests/docs**

```text
git add <only task-owned D implementation, tests, and newly-created D plan/QA documents>
git commit -m "feat: 完成临时文件生命周期治理"
```

## Plan Self-Review

- Spec coverage: Tasks 1–2 implement the owner, four production paths and immediate cleanup; Task 3 implements 24-hour periodic fallback and no-parallel-entrypoint proof; Task 4 implements separate visible summary/manual cleanup; Task 5 closes test-owned copies and verifies JVM/build/device boundaries.
- Placeholder scan: no deferred implementation markers are used; each task has a concrete file set, named contract and command.
- Type consistency: every later task uses `AppTemporaryFileStore`, `TemporaryFileLease`, `TemporaryStorageSummary` and `TemporaryCleanupResult` defined by Task 1; Application is the only runtime composition root.

