<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记完整备份、恢复与私有证据库 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 建立不依赖系统相册的私有交易图片证据库，并让南枫记通过一个 ZIP 完整迁移账本、分类、学习规则、定期扣款、证据原图和 App 配置。

**Architecture:** 新增 `evidence_assets` 作为 Room 元数据索引，原图按 SHA-256 存在 App 私有目录；自动截图、手动图片导入和恢复共用一个流式入库仓库。新的 `nanfeng-full-backup` v1 由快照收集、ZIP 编解码、密码保护、恢复预检和事务协调五层组成，旧 `nanfeng-portable-ledger` v2/v3 仅保留兼容导入。

**Tech Stack:** Android 29+、Kotlin 2.0.20、Jetpack Compose、Room 2.6.1、Coroutines 1.8.1、WorkManager 2.10.5、kotlinx.serialization JSON 1.7.3、Zip4j 2.11.5、JUnit 4.13.2。

## Global Constraints

- 包名保持 `com.nanzhufeng.expensecapture`，显示名和交付 APK 保持 `南枫记`。
- 保留根目录全部未知未提交改动；禁止 `git reset`、`git checkout`、清理工作区、卸载或清除 App 数据。
- 当前工作区为脏工作树；除非南烛枫明确要求，不自动提交。每个任务以精确路径 diff 和测试结果作为检查点。
- 图片二进制不得进入 Room BLOB；私有原图默认永久保留，只允许用户主动清理。
- 待核对、拒绝、未关联、复制失败的图片不得自动删除。
- 不恢复 Android 系统权限、旧 MediaStore ID、旧 URI、监听水位或已扫描 ID。
- 不重新 OCR 历史证据，不直接修正或删除用户已有流水。
- CSV/XLSX 行级诊断保持现状，不用数量差或总额差猜测数据。
- 先在原工作区编译；JVM 用例实际运行使用物理 ASCII 镜像；先覆盖安装模拟器，验证通过后再覆盖安装 Find N5。
- 不默认运行 `connectedDebugAndroidTest`，未运行 instrumentation 时不得声称通过。

---

### Task 1: 建立证据资源 Room 模型与 v13→v14 迁移

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/EvidenceAssetEntity.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/EvidenceAssetDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/ScreenshotEvidenceEntity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/Converters.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/db/EvidenceAssetEntityTest.kt`

**Interfaces:**
- Produces: `EvidenceAssetEntity`, `EvidenceAssetStatus`, `EvidenceAssetSource`, `EvidenceAssetDao`。
- Produces: `ScreenshotEvidenceEntity.assetId: String?` 与 `sourceKind: EvidenceAssetSource`。
- Consumes: 现有 `ScreenshotEvidenceEntity`、`AppDatabase.MIGRATIONS`。

- [ ] **Step 1: 写失败的证据模型测试**

```kotlin
@Test
fun `restored asset never reuses an old MediaStore identity`() {
    val asset = EvidenceAssetEntity(
        assetId = "asset-1",
        sha256 = "a".repeat(64),
        relativePath = "originals/${"a".repeat(64)}.png",
        mimeType = "image/png",
        extension = "png",
        byteSize = 42,
        width = 1080,
        height = 2400,
        source = EvidenceAssetSource.BACKUP_RESTORE,
        status = EvidenceAssetStatus.AVAILABLE,
        createdAt = 1,
        updatedAt = 1
    )

    assertEquals(EvidenceAssetSource.BACKUP_RESTORE, asset.source)
    assertFalse(asset.relativePath.contains("content://"))
}
```

- [ ] **Step 2: 编译测试以确认缺少新类型**

Run: `./gradlew.bat :app:compileDebugUnitTestKotlin --no-daemon`  
Expected: FAIL，提示 `EvidenceAssetEntity`、`EvidenceAssetSource` 未定义。

- [ ] **Step 3: 增加实体、DAO 和迁移**

```kotlin
enum class EvidenceAssetStatus { AVAILABLE, ORIGINAL_MISSING, USER_CLEARED, WRITE_FAILED }
enum class EvidenceAssetSource { AUTO_SCREENSHOT, MANUAL_IMPORT, BACKUP_RESTORE }

@Entity(
    tableName = "evidence_assets",
    indices = [Index(value = ["sha256"], unique = true)]
)
data class EvidenceAssetEntity(
    @PrimaryKey val assetId: String,
    val sha256: String,
    val relativePath: String,
    val mimeType: String,
    val extension: String,
    val byteSize: Long,
    val width: Int,
    val height: Int,
    val source: EvidenceAssetSource,
    val status: EvidenceAssetStatus,
    val statusReason: String = "",
    val createdAt: Long,
    val updatedAt: Long
)
```

DAO 必须提供 `findByHash`、`findById`、`listAll`、`insertIgnore`、`update`、`deleteAll`。`Converters` 增加两个新枚举的双向转换。`ScreenshotEvidenceEntity` 只新增可空 `assetId` 和有默认值的 `sourceKind`，保留旧字段供历史线索使用。`MIGRATION_13_14` 创建表、索引并为截图证据加列；数据库版本改为 14，迁移加入 `MIGRATIONS`。

- [ ] **Step 4: 重新编译并运行模型用例**

Run: `./gradlew.bat :app:compileDebugUnitTestKotlin --no-daemon`  
Expected: PASS。随后在 ASCII 镜像运行 `:app:testDebugUnitTest --tests "*.EvidenceAssetEntityTest"`，Expected: PASS。

- [ ] **Step 5: 检查本任务 diff**

Run: `git diff --check -- app/src/main/java/com/nanzhufeng/expensecapture/data/db app/src/test/java/com/nanzhufeng/expensecapture/data/db/EvidenceAssetEntityTest.kt`  
Expected: 无输出；不得暂存或提交无关文件。

---

### Task 2: 实现流式私有证据文件仓库

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/evidence/PrivateEvidenceStore.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/evidence/RoomEvidenceRepository.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/evidence/PrivateEvidenceStoreTest.kt`

**Interfaces:**
- Consumes: `EvidenceAssetDao`、`EvidenceAssetSource`、`InputStream`。
- Produces: `suspend fun importOriginal(input: EvidenceInput): EvidenceImportResult`。
- Produces: `fun open(asset: EvidenceAssetEntity): InputStream`、`suspend fun clearConfirmed(assetId: String): EvidenceAssetEntity`。

- [ ] **Step 1: 写失败的复制、哈希和去重测试**

```kotlin
@Test
fun `same bytes reuse one private original`() = runTest {
    val root = temporaryFolder.newFolder("evidence")
    val store = PrivateEvidenceStore(root, FakeEvidenceAssetDao(), now = { 100L })
    val first = assertIs<EvidenceImportResult.Stored>(
        store.importOriginal(EvidenceInput(
            open = { ByteArrayInputStream("one".encodeToByteArray()) },
            mimeType = "image/png",
            source = EvidenceAssetSource.MANUAL_IMPORT,
            capturedAt = 1L
        ))
    )
    val second = assertIs<EvidenceImportResult.Stored>(
        store.importOriginal(EvidenceInput(
            open = { ByteArrayInputStream("one".encodeToByteArray()) },
            mimeType = "image/png",
            source = EvidenceAssetSource.AUTO_SCREENSHOT,
            capturedAt = 2L
        ))
    )

    assertEquals(first.asset.assetId, second.asset.assetId)
    assertEquals(1, root.resolve("originals").listFiles().orEmpty().size)
}
```

再增加“输入中途抛错不留下正式文件”“校验后可重新打开”“用户清理只改状态并删除文件”三个用例。

- [ ] **Step 2: 运行目标用例确认失败**

Run: `./gradlew.bat :app:compileDebugUnitTestKotlin --no-daemon`  
Expected: FAIL，提示 `PrivateEvidenceStore` 未定义。

- [ ] **Step 3: 实现最小流式仓库**

```kotlin
data class EvidenceInput(
    val open: () -> InputStream,
    val mimeType: String,
    val source: EvidenceAssetSource,
    val capturedAt: Long
)

sealed interface EvidenceImportResult {
    data class Stored(val asset: EvidenceAssetEntity, val reused: Boolean) : EvidenceImportResult
    data class Failed(val reason: String) : EvidenceImportResult
}

class PrivateEvidenceStore(
    private val root: File,
    private val dao: EvidenceAssetDao,
    private val now: () -> Long = System::currentTimeMillis
) {
    suspend fun importOriginal(input: EvidenceInput): EvidenceImportResult
    fun open(asset: EvidenceAssetEntity): InputStream
    suspend fun clearConfirmed(assetId: String): EvidenceAssetEntity
}
```

实现必须使用 `.partial` 临时文件、32 KiB 缓冲、`MessageDigest("SHA-256")`、图片 bounds 解码和同目录原子移动。正式相对路径只能由 SHA-256 与受控扩展名组成；失败要删除临时文件并返回具体原因，不用笼统 `catch` 吞错。

- [ ] **Step 4: 在 ASCII 镜像运行仓库用例**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*.PrivateEvidenceStoreTest" --no-daemon`  
Expected: PASS；原工作区若出现已记录的 runner 初始化问题，只能报告 runner 边界，不能改称断言失败。

- [ ] **Step 5: 检查本任务 diff**

Run: `git diff --check -- app/src/main/java/com/nanzhufeng/expensecapture/data/evidence app/src/test/java/com/nanzhufeng/expensecapture/data/evidence`  
Expected: 无输出。

---

### Task 3: 让自动截图和手动图片导入统一先保存原图

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAutoCaptureManager.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinator.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/RoomScreenshotCapturePersistence.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotPrivateEvidenceFlowTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/ManualImagePrivateEvidenceTest.kt`

**Interfaces:**
- Consumes: `PrivateEvidenceStore.importOriginal`。
- Produces: OCR 输入始终来自 `EvidenceAssetEntity` 对应私有文件。
- Produces: `ScreenshotEvidenceEntity.assetId` 与 `sourceKind` 在自动和手动路径均有值。

- [ ] **Step 1: 写失败的顺序与删除保险测试**

```kotlin
@Test
fun `external screenshot is never deleted before private copy is verified`() = runTest {
    val events = mutableListOf<String>()
    val result = captureFlow.run(candidate, store = FailingStore(events), ocr = RecordingOcr(events), deleter = RecordingDeleter(events))

    assertTrue(result is ScreenshotCaptureResult.RequiresReview)
    assertEquals(listOf("copy"), events)
}
```

手动图片用例锁定 `copy -> OCR -> preview -> commit`，取消预览仍保留证据记录但不生成流水。

- [ ] **Step 2: 编译确认新顺序尚未实现**

Run: `./gradlew.bat :app:compileDebugUnitTestKotlin --no-daemon`  
Expected: FAIL，新测试缺少统一流程接口或断言显示 OCR 先于复制。

- [ ] **Step 3: 注入并接通私有仓库**

```kotlin
val stored = evidenceStore.importOriginal(
    EvidenceInput(
        open = { contentResolver.openInputStream(candidate.uri) ?: error("无法读取截图") },
        mimeType = candidate.mimeType,
        source = EvidenceAssetSource.AUTO_SCREENSHOT,
        capturedAt = candidate.capturedAt
    )
)
if (stored !is EvidenceImportResult.Stored) return requireReview("原图写入私有证据库失败")
val ocrResult = recognizer.recognize(evidenceStore.open(stored.asset))
```

手动导入同样使用 `MANUAL_IMPORT`，预览模型携带 `assetId`；提交流水时关联现有证据，不重复复制。外部删除策略必须额外要求 `asset.status == AVAILABLE` 且私有文件可打开。

- [ ] **Step 4: 运行两条统一流程回归**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*.ScreenshotPrivateEvidenceFlowTest" --tests "*.ManualImagePrivateEvidenceTest" --no-daemon`  
Expected: PASS。

- [ ] **Step 5: 编译 App 并检查 diff**

Run: `./gradlew.bat :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon`  
Expected: BUILD SUCCESSFUL；`git diff --check` 无输出。

---

### Task 4: 回补历史截图证据而不重新入账

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/evidence/HistoricalEvidenceBackfillWorker.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/ScreenshotEvidenceDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/evidence/HistoricalEvidenceBackfillWorkerTest.kt`

**Interfaces:**
- Consumes: `ScreenshotEvidenceDao.listWithoutAsset(limit: Int)`、`PrivateEvidenceStore`。
- Produces: 可中断的 WorkManager 唯一任务 `evidence-original-backfill-v1`。

- [ ] **Step 1: 写失败的可续跑和不重入账测试**

```kotlin
@Test
fun `backfill links readable originals without invoking OCR or ledger persistence`() = runTest {
    val result = worker.backfillBatch(limit = 20)

    assertEquals(1, result.stored)
    assertEquals(1, result.missing)
    assertEquals(0, fakeOcr.calls)
    assertEquals(0, fakeExpenseDao.insertCalls)
}
```

- [ ] **Step 2: 运行用例确认 worker 不存在**

Run: `./gradlew.bat :app:compileDebugUnitTestKotlin --no-daemon`  
Expected: FAIL，提示 `HistoricalEvidenceBackfillWorker` 未定义。

- [ ] **Step 3: 实现批处理和唯一调度**

```kotlin
data class EvidenceBackfillSummary(val stored: Int, val reused: Int, val missing: Int)

suspend fun backfillBatch(limit: Int): EvidenceBackfillSummary {
    val rows = screenshotDao.listWithoutAsset(limit)
    rows.forEach { row ->
        val result = runCatching { importLegacyUri(row) }
        updateOnlyEvidenceAssetState(row, result)
    }
    return summary
}
```

只更新证据资源关联与缺失原因；不得调用 OCR、候选裁决或流水 DAO。应用启动使用 `ExistingWorkPolicy.KEEP` 调度，批次仍有数据时重试续跑。

- [ ] **Step 4: 运行回补用例**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*.HistoricalEvidenceBackfillWorkerTest" --no-daemon`  
Expected: PASS。

- [ ] **Step 5: 检查本任务 diff**

Run: `git diff --check -- app/src/main/java/com/nanzhufeng/expensecapture/data/evidence app/src/main/java/com/nanzhufeng/expensecapture/data/db/ScreenshotEvidenceDao.kt`  
Expected: 无输出。

---

### Task 5: 定义完整备份 DTO、设置快照与 v1 ZIP 编解码

**Files:**
- Modify: `build.gradle.kts`
- Modify: `app/build.gradle.kts`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupModels.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/AppSettingsSnapshotStore.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupArchive.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/backup/FullBackupArchiveTest.kt`

**Interfaces:**
- Produces: `FullBackupSnapshot`、`FullBackupManifest`、`FullBackupPreview`。
- Produces: `suspend fun write(snapshot, output, password): FullBackupWriteResult`。
- Produces: `suspend fun inspect(inputFile, password): FullBackupInspection`。
- Consumes: 原有八张业务表 DTO、新增证据资源表 DTO、可迁移设置与草稿 DTO。

- [ ] **Step 1: 写失败的全量往返与安全解析测试**

```kotlin
@Test
fun `v1 round trip preserves every layer and multiline OCR`() = runTest {
    val snapshot = FullBackupFixtures.complete(rawOcr = "商品待取件\n商品費用\n合計 ¥17.5")
    val bytes = archive.writeToBytes(snapshot, password = null)
    val restored = archive.readFromBytes(bytes, password = null)

    assertEquals(snapshot.expenses, restored.expenses)
    assertEquals(snapshot.screenshotEvidence, restored.screenshotEvidence)
    assertEquals(snapshot.settings, restored.settings)
    assertContentEquals(snapshot.assets.single().bytes, restored.assets.single().bytes)
}
```

同文件增加路径穿越、重复条目、未声明文件、哈希不一致、截断 ZIP、不支持版本测试。

- [ ] **Step 2: 编译确认备份类型不存在**

Run: `./gradlew.bat :app:compileDebugUnitTestKotlin --no-daemon`  
Expected: FAIL，提示 `FullBackupSnapshot`、`FullBackupArchive` 未定义。

- [ ] **Step 3: 加入固定依赖与序列化插件**

```kotlin
// root build.gradle.kts
id("org.jetbrains.kotlin.plugin.serialization") version "2.0.20" apply false

// app/build.gradle.kts
id("org.jetbrains.kotlin.plugin.serialization")
implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
implementation("net.lingala.zip4j:zip4j:2.11.5")
```

- [ ] **Step 4: 实现 v1 清单和流式编解码**

```kotlin
@Serializable
data class FullBackupManifest(
    val format: String = "nanfeng-full-backup",
    val version: Int = 1,
    val appVersion: String,
    val createdAt: Long,
    val counts: Map<String, Long>,
    val missingAssetCount: Long,
    val entries: List<BackupEntryDigest>
)

sealed interface FullBackupInspection {
    data class Ready(val preview: FullBackupPreview, val staged: StagedFullBackup) : FullBackupInspection
    data class Rejected(val reason: String) : FullBackupInspection
    data object PasswordRequired : FullBackupInspection
}
```

每张表使用独立 JSONL；归档局部 ID 用字符串，所有引用经映射，不信任旧 Room ID。解析器限制条目名必须在清单中、拒绝 `..`/绝对路径/重复条目，并在写入暂存区时同时核对大小和 SHA-256。

- [ ] **Step 5: 在 ASCII 镜像运行编解码测试**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*.FullBackupArchiveTest" --no-daemon`  
Expected: PASS。

- [ ] **Step 6: 检查依赖和 diff**

Run: `./gradlew.bat :app:dependencies --configuration debugRuntimeClasspath --no-daemon`  
Expected: 输出包含 serialization-json 1.7.3 与 zip4j 2.11.5；`git diff --check` 无输出。

---

### Task 6: 增加可选 AES 密码保护

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/BackupPasswordProtection.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupArchive.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/backup/BackupPasswordProtectionTest.kt`

**Interfaces:**
- Consumes: `CharArray?` 密码与 Zip4j 2.11.5。
- Produces: AES-256 加密 ZIP；密码错误和认证失败映射为稳定用户错误。

- [ ] **Step 1: 写失败的密码测试**

```kotlin
@Test
fun `encrypted backup opens only with the original password`() = runTest {
    val bytes = archive.writeToBytes(FullBackupFixtures.complete(), "南枫记-2026".toCharArray())

    assertTrue(archive.inspectBytes(bytes, null) is FullBackupInspection.PasswordRequired)
    assertTrue(archive.inspectBytes(bytes, "错误".toCharArray()) is FullBackupInspection.Rejected)
    assertTrue(archive.inspectBytes(bytes, "南枫记-2026".toCharArray()) is FullBackupInspection.Ready)
}
```

- [ ] **Step 2: 运行用例确认当前 ZIP 未加密**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*.BackupPasswordProtectionTest" --no-daemon`  
Expected: FAIL，空密码仍能读取或加密接口尚不存在。

- [ ] **Step 3: 使用 Zip4j AES-256 参数实现保护**

```kotlin
fun encryptedParameters(entryName: String) = ZipParameters().apply {
    fileNameInZip = entryName
    isEncryptFiles = true
    encryptionMethod = EncryptionMethod.AES
    aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
    compressionMethod = CompressionMethod.DEFLATE
}
```

密码仅以 `CharArray` 生命周期存在，使用后覆盖；不得写入日志、清单、状态保存或错误报告。未加密归档仍使用同一 v1 结构。错误统一成“密码不正确或备份已损坏”，不泄漏内部认证细节。

- [ ] **Step 4: 运行密码与篡改测试**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*.BackupPasswordProtectionTest" --no-daemon`  
Expected: PASS。

- [ ] **Step 5: 检查本任务 diff**

Run: `git diff --check -- app/src/main/java/com/nanzhufeng/expensecapture/data/backup app/src/test/java/com/nanzhufeng/expensecapture/data/backup`  
Expected: 无输出。

---

### Task 7: 收集一致性快照并导出完整备份

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRepository.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/NotificationEvidenceDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/ScreenshotEvidenceDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/MerchantLearningDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionEditorDraftStore.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRepositoryTest.kt`

**Interfaces:**
- Consumes: 所有 DAO 的 `listAll`、设置快照、私有证据文件。
- Produces: `suspend fun previewExport(): FullBackupExportPreview`。
- Produces: `suspend fun export(output: OutputStream, password: CharArray?): FullBackupWriteResult`。

- [ ] **Step 1: 写失败的全层快照测试**

```kotlin
@Test
fun `snapshot includes all room tables settings drafts and missing assets`() = runTest {
    val snapshot = repository.captureSnapshot()

    assertEquals(9, snapshot.roomLayerCount)
    assertEquals(1, snapshot.subscriptionDrafts.size)
    assertEquals(1, snapshot.missingAssets.size)
    assertFalse(snapshot.settings.containsKey("seen_ids"))
    assertFalse(snapshot.settings.containsKey("watermark"))
}
```

- [ ] **Step 2: 编译确认 DAO 列表接口不足**

Run: `./gradlew.bat :app:compileDebugUnitTestKotlin --no-daemon`  
Expected: FAIL，缺少画像/权重/截图证据或草稿的完整枚举接口。

- [ ] **Step 3: 增加精确列表接口与设置导出**

```kotlin
data class MigratableAppSettings(
    val screenshotCaptureDesired: Boolean,
    val guidedPlatformIds: Set<String>
)

interface SubscriptionEditorDraftStore {
    fun load(planId: Long): SubscriptionEditorDraft?
    fun listAll(): Map<String, SubscriptionEditorDraft>
    fun replaceAll(drafts: Map<String, SubscriptionEditorDraft>): Boolean
    fun save(planId: Long, draft: SubscriptionEditorDraft)
    fun clear(planId: Long)
}
```

截图偏好只导出启用意愿；`watermark`、`seen_ids` 永不进入快照。SharedPreferences 恢复必须使用同步 `commit()` 并返回成功/失败，供恢复协调器判断。

- [ ] **Step 4: 实现 Room 一致性快照与流式导出**

在 `database.withTransaction` 中读取原有八张业务表和新增证据资源表；事务结束后逐个打开清单内私有文件写入 ZIP。文件在事务后丢失时把导出判为失败，不静默降低为完整成功。

- [ ] **Step 5: 运行仓库测试并编译**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*.FullBackupRepositoryTest" --no-daemon`  
Expected: PASS。  
Run: `./gradlew.bat :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon`  
Expected: BUILD SUCCESSFUL。

- [ ] **Step 6: 检查本任务 diff**

Run: `git diff --check -- app/src/main/java/com/nanzhufeng/expensecapture/data app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`  
Expected: 无输出。

---

### Task 8: 实现预检、完整替换、合并和崩溃回滚协调器

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/RestoreJournal.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRestoreCoordinator.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/NotificationEvidenceDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/ScreenshotEvidenceDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/MerchantLearningDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/CategoryDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/SubscriptionDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRestoreCoordinatorTest.kt`

**Interfaces:**
- Consumes: `StagedFullBackup`、`RestoreMode.REPLACE|MERGE`。
- Produces: `RestorePreview`、`RestoreResult.Success|Rejected|RolledBack`。
- Produces: 持久化阶段 `RestorePhase.STAGED|SNAPSHOT_READY|DB_COMMITTED|SETTINGS_COMMITTED|COMPLETE|ROLLING_BACK`。

- [ ] **Step 1: 写失败的空账本、替换、冲突和失败回滚测试**

```kotlin
@Test
fun `failure after database commit restores database settings and active evidence directory`() = runTest {
    val before = fixture.captureCurrentState()
    fixture.failSettingsCommit = true

    val result = coordinator.restore(stagedBackup, RestoreMode.REPLACE)

    assertTrue(result is RestoreResult.RolledBack)
    assertEquals(before, fixture.captureCurrentState())
}
```

增加：空账本判定、引用 ID 重映射、金额相同但稳定证据不同不判重、分类冲突进入报告、重启读取 journal 自动回滚。

- [ ] **Step 2: 编译确认恢复接口不存在**

Run: `./gradlew.bat :app:compileDebugUnitTestKotlin --no-daemon`  
Expected: FAIL，提示 `FullBackupRestoreCoordinator` 未定义。

- [ ] **Step 3: 实现恢复状态机与原子边界**

```kotlin
enum class RestoreMode { REPLACE, MERGE }
enum class RestorePhase { STAGED, SNAPSHOT_READY, FILES_READY, DB_COMMITTED, SETTINGS_COMMITTED, COMPLETE, ROLLING_BACK }

sealed interface RestoreResult {
    data class Success(val summary: RestoreSummary, val permissionsToRegrant: Set<RestorePermission>) : RestoreResult
    data class Rejected(val reason: String) : RestoreResult
    data class RolledBack(val reason: String) : RestoreResult
}
```

恢复前检查空间，建立并校验当前设备内部回滚快照；证据使用版本目录并在最后切换活动指针。Room 替换在单一 `withTransaction` 中执行，按归档局部 ID 建立 `expenseId`、`planId` 和 `assetId` 映射。设置 `commit()` 失败或应用被杀后由 journal 触发回滚。恢复期间停止截图观察和定期扣款补记，结束后重新调度。

- [ ] **Step 4: 实现可解释合并规则**

流水仅使用非空 `importEvidence`、`dedupGroupId` 或既有可解释规则；证据按 SHA-256；计划按 `planKey`；执行记录按计划键+`periodKey`；分类同键不同内容和学习权重冲突进入报告，不静默覆盖。关联缺失、非法枚举、金额或日期非法均拒绝对应记录并报告原字段。

- [ ] **Step 5: 运行恢复协调器回归**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*.FullBackupRestoreCoordinatorTest" --no-daemon`  
Expected: PASS。

- [ ] **Step 6: 检查本任务 diff**

Run: `git diff --check -- app/src/main/java/com/nanzhufeng/expensecapture/data/backup app/src/main/java/com/nanzhufeng/expensecapture/data/db`  
Expected: 无输出。

---

### Task 9: 保留旧 v2/v3 导入并提供明确兼容诊断

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchive.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/BackupFormatDetector.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/backup/BackupFormatDetectorTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchiveTest.kt`

**Interfaces:**
- Produces: `BackupFormat.FULL_V1|LEGACY_PORTABLE_V2|LEGACY_PORTABLE_V3|UNSUPPORTED`。
- Consumes: 文件头与 manifest，不依赖扩展名猜测。

- [ ] **Step 1: 写失败的格式检测测试**

```kotlin
@Test
fun `legacy v3 is importable but explicitly incomplete`() {
    val result = detector.inspect(legacyV3Bytes)

    assertEquals(BackupFormat.LEGACY_PORTABLE_V3, result.format)
    assertFalse(result.isCompleteBackup)
    assertTrue(result.warning.contains("不包含原始截图"))
}
```

- [ ] **Step 2: 运行格式用例确认缺少显式诊断**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*.BackupFormatDetectorTest" --no-daemon`  
Expected: FAIL。

- [ ] **Step 3: 实现 manifest 驱动检测**

```kotlin
enum class BackupFormat { FULL_V1, LEGACY_PORTABLE_V2, LEGACY_PORTABLE_V3, UNSUPPORTED }

data class BackupFormatInspection(
    val format: BackupFormat,
    val isCompleteBackup: Boolean,
    val warning: String
)
```

现有 `PortableSubscriptionArchive.parse` 保持 v2/v3 行为；新导出不再调用旧 exporter。ZIP 扩展名或 MIME 只能作为候选，最终以 manifest 内容判定。

- [ ] **Step 4: 运行新旧格式测试**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*.BackupFormatDetectorTest" --tests "*.PortableSubscriptionArchiveTest" --no-daemon`  
Expected: PASS。

- [ ] **Step 5: 检查本任务 diff**

Run: `git diff --check -- app/src/main/java/com/nanzhufeng/expensecapture/data/importexport app/src/main/java/com/nanzhufeng/expensecapture/data/backup/BackupFormatDetector.kt`  
Expected: 无输出。

---

### Task 10: 增加独立备份恢复界面与 Activity 文件流程

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/BackupRestoreScreen.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/BackupRestoreUiState.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/BackupRestoreUiStateTest.kt`

**Interfaces:**
- Consumes: `FullBackupExportPreview`、`FullBackupInspection`、`RestoreResult`。
- Produces: 独立“创建完整备份”“从完整备份恢复”“证据图片存储管理”入口。

- [ ] **Step 1: 写失败的 UI 状态和文案测试**

```kotlin
@Test
fun `non empty target recommends replace only after rollback snapshot`() {
    val state = BackupRestoreUiState.preview(nonEmptyTarget = true, rollbackReady = false)

    assertFalse(state.replaceEnabled)
    assertTrue(state.primaryMessage.contains("创建回滚快照"))
    assertEquals("合并导入（高级）", state.mergeLabel)
}
```

增加旧 v3 显示“旧版不完整备份”、未加密显示敏感警告、权限显示“需重新授权”的测试。

- [ ] **Step 2: 编译确认新 UI 状态不存在**

Run: `./gradlew.bat :app:compileDebugUnitTestKotlin --no-daemon`  
Expected: FAIL。

- [ ] **Step 3: 实现与现有设置风格一致的页面**

```kotlin
enum class BackupRestoreStep { HOME, EXPORT_PREVIEW, PASSWORD, RESTORE_PREVIEW, RESTORING, RESULT }

data class BackupRestoreUiState(
    val step: BackupRestoreStep,
    val busy: Boolean,
    val replaceEnabled: Boolean,
    val primaryMessage: String,
    val errorMessage: String = ""
)
```

页面使用现有灰底、白色卡片、圆角、间距和原生文本输入；密码框支持正常选择、复制和粘贴，不使用会阻断系统文字浮层的独立窗口。外屏纵向、`>=440dp` 用额外宽度展示完整内容清单和冲突摘要，不放大按钮。

- [ ] **Step 4: 替换 Activity 入口与文件选择器**

新增独立 `CreateDocument("application/zip")` 和 `OpenDocument()` launcher。文件名使用 `南枫记-完整备份-yyyyMMdd-HHmm.zip`。旧 ZIP 检测从“导入表格”移出，CSV/XLSX 与图片入口保持原语义。导出和恢复采用进度状态，不一次把文件读入 `ByteArray`。

- [ ] **Step 5: 运行 UI 状态测试并构建**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*.BackupRestoreUiStateTest" --no-daemon`  
Expected: PASS。  
Run: `./gradlew.bat :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon`  
Expected: BUILD SUCCESSFUL。

- [ ] **Step 6: 检查本任务 diff**

Run: `git diff --check -- app/src/main/java/com/nanzhufeng/expensecapture/ui/settings app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`  
Expected: 无输出。

---

### Task 11: 增加证据存储统计与用户主动清理

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/evidence/EvidenceStorageRepository.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/BackupRestoreScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/EvidenceAssetDao.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/evidence/EvidenceStorageRepositoryTest.kt`

**Interfaces:**
- Produces: `EvidenceStorageSummary`、`listClearableAssets()`、`clearConfirmedAssets(ids)`。
- Consumes: 证据状态、截图裁决和流水关联。

- [ ] **Step 1: 写失败的清理资格测试**

```kotlin
@Test
fun `only imported or confirmed duplicate originals are clearable`() = runTest {
    val candidates = repository.listClearableAssets()

    assertEquals(setOf("imported", "duplicate"), candidates.map { it.assetId }.toSet())
    assertFalse(candidates.any { it.assetId in setOf("review", "rejected", "unlinked") })
}
```

- [ ] **Step 2: 运行用例确认无存储管理仓库**

Run: `./gradlew.bat :app:compileDebugUnitTestKotlin --no-daemon`  
Expected: FAIL。

- [ ] **Step 3: 实现聚合和显式清理**

```kotlin
data class EvidenceStorageSummary(
    val availableCount: Long,
    val missingCount: Long,
    val clearedCount: Long,
    val bytesOnDisk: Long
)
```

DAO 查询必须通过 `screenshot_evidence.assetId` 与裁决/关联筛选可清理项。删除文件成功后才将状态改为 `USER_CLEARED`；失败保留 `AVAILABLE` 并报告具体文件。界面确认文案明确“流水和 OCR 保留，未来备份不再包含这些原图”。

- [ ] **Step 4: 运行清理测试并构建**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*.EvidenceStorageRepositoryTest" --no-daemon`  
Expected: PASS。  
Run: `./gradlew.bat :app:assembleDebug --no-daemon`  
Expected: BUILD SUCCESSFUL。

- [ ] **Step 5: 检查本任务 diff**

Run: `git diff --check -- app/src/main/java/com/nanzhufeng/expensecapture/data/evidence app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/BackupRestoreScreen.kt`  
Expected: 无输出。

---

### Task 12: 完整回归、模拟器验证、手机交付和文档同步

**Files:**
- Modify: `docs/dev-handoff.md`
- Modify: `docs/product-brief.md`
- Modify: `docs/user-preference-rules.md`
- Modify: `docs/decision-log.md`
- Modify: `docs/local-build-and-device-check.md`
- Modify: `docs/next-codex-prompt.md` if present
- Test: all targeted JVM tests above

**Interfaces:**
- Consumes: Tasks 1–11 的最终实现。
- Produces: 可安装 APK、真实验证记录和准确交接边界。

- [ ] **Step 1: 在原工作区执行结构编译与 APK 构建**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME='C:\Users\Administrator\AppData\Local\Android\Sdk'
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
.\gradlew.bat :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon
```

Expected: BUILD SUCCESSFUL，生成 `app/build/outputs/apk/nanfeng/南枫记-v0.1.0-debug.apk`。

- [ ] **Step 2: 在物理 ASCII 镜像运行目标 JVM 套件**

Run: 将同一源码同步到新的物理目录 `C:\nfg-expensecapture-jvm-20260712-backup`，保留排除 `.git`、`.gradle`、`build` 的规则，再运行：

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "*.EvidenceAssetEntityTest" --tests "*.PrivateEvidenceStoreTest" --tests "*.ScreenshotPrivateEvidenceFlowTest" --tests "*.ManualImagePrivateEvidenceTest" --tests "*.HistoricalEvidenceBackfillWorkerTest" --tests "*.FullBackupArchiveTest" --tests "*.BackupPasswordProtectionTest" --tests "*.FullBackupRepositoryTest" --tests "*.FullBackupRestoreCoordinatorTest" --tests "*.BackupFormatDetectorTest" --tests "*.BackupRestoreUiStateTest" --tests "*.EvidenceStorageRepositoryTest" --no-daemon
```

Expected: 所列测试全部 PASS；报告测试数与失败数，不把“能编译”写成“测试通过”。

- [ ] **Step 3: 覆盖安装模拟器并验证非破坏路径**

Run:

```powershell
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s emulator-5554 install -r 'app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk'
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s emulator-5554 shell am start -n com.nanzhufeng.expensecapture/.MainActivity
```

Expected: 覆盖安装成功、未卸载未清数据。人工验证创建未加密/加密备份、错误密码、恢复预览、旧 v3 提示、存储统计和权限提示。使用专门测试数据和可回滚快照；完整替换只在模拟器测试账本执行。

- [ ] **Step 4: 模拟中断并核对回滚**

在模拟器恢复提交阶段强制停止 App，再重新启动。Expected: journal 检测未完成恢复并自动回滚；首页、流水、分类、计划、设置和证据文件回到恢复前状态，不出现半套数据。

- [ ] **Step 5: 覆盖安装 Find N5 并验证安全路径**

仅当 Tasks 1–4 全部通过后执行用户提供的 Find N5 覆盖安装命令。打开备份页，创建一份真实完整备份并检查清单/文件大小/原图数量；只做恢复预览和取消，不在真实手机执行完整替换，除非南烛枫再次明确授权。

- [ ] **Step 6: 同步项目文档**

记录已实现范围、ZIP 格式、私有证据默认、旧版兼容、权限不可迁移、真实测试命令和设备边界。若某项未验证，明确写“未验证”，不得写成已通过。

- [ ] **Step 7: 最终 diff 和工作区保护检查**

Run:

```powershell
git diff --check
git status --short
```

Expected: 无空白错误；只报告本计划实际涉及的文件，不覆盖、删除或提交用户原有未知改动。

## Plan Self-Review

- Spec coverage: 私有证据库、历史回补、原有八张业务表、新增证据资源表、设置与草稿、证据原图、加密、旧格式、空/非空账本、合并、回滚、权限重建、存储管理、模拟器优先验证均有对应任务。
- Placeholder scan: 每个代码改动都有明确接口、用例、命令和期望结果，没有空白占位，也没有用数量或金额差猜测数据。
- Type consistency: `EvidenceAssetEntity.assetId`、`FullBackupSnapshot`、`FullBackupInspection`、`RestoreMode`、`RestoreResult`、`EvidenceStorageSummary` 在生产与消费任务中名称一致。
- Safety: 计划不使用 reset/checkout/uninstall/clear-data，不自动提交脏工作树，不在 Find N5 直接执行破坏性恢复。
