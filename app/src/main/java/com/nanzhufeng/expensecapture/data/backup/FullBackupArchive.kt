package com.nanzhufeng.expensecapture.data.backup

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import com.nanzhufeng.expensecapture.data.maintenance.AppTemporaryFileStore
import com.nanzhufeng.expensecapture.data.maintenance.TemporaryFileLease
import com.nanzhufeng.expensecapture.data.maintenance.TemporaryPurpose
import kotlin.io.path.createTempDirectory
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.io.outputstream.ZipOutputStream
import net.lingala.zip4j.model.FileHeader

interface BackupTempOperations {
    fun createTempZip(prefix: String): File
    fun createStageDirectory(): File
    fun deleteTempZip(file: File): Boolean
    fun deleteStageDirectory(directory: File): Boolean
}

private object SystemBackupTempOperations : BackupTempOperations {
    override fun createTempZip(prefix: String): File = File.createTempFile(prefix, ".zip")
    override fun createStageDirectory(): File = createTempDirectory("nanfeng-full-backup-stage-").toFile()
    override fun deleteTempZip(file: File): Boolean = !file.exists() || file.delete()
    override fun deleteStageDirectory(directory: File): Boolean = !directory.exists() || directory.deleteRecursively()
}

/** 归档兼容接口的 Store 适配器；创建和删除仍只由 AppTemporaryFileStore 执行。 */
class AppBackupTemporaryOperations(
    private val store: AppTemporaryFileStore
) : BackupTempOperations {
    private val leases = ConcurrentHashMap<String, TemporaryFileLease>()

    override fun createTempZip(prefix: String): File = store.createFile(
        purpose = TemporaryPurpose.FULL_BACKUP,
        prefix = prefix,
        suffix = ".zip"
    ).also(::register).file

    override fun createStageDirectory(): File = store.createDirectory(
        purpose = TemporaryPurpose.FULL_BACKUP_INSPECTION,
        prefix = "nanfeng-full-backup-stage-"
    ).also(::register).file

    override fun deleteTempZip(file: File): Boolean = close(file)

    override fun deleteStageDirectory(directory: File): Boolean = close(directory)

    private fun register(lease: TemporaryFileLease) {
        leases[lease.file.canonicalPath] = lease
    }

    private fun close(file: File): Boolean = leases.remove(file.canonicalPath)?.close()?.isFullyClean ?: false
}

/** 支持可选 AES-256 密码保护的 nanfeng-full-backup v1。 */
object FullBackupArchive {
    private const val MANIFEST_PATH = "manifest.json"
    private const val BUFFER_SIZE = BackupArchiveSafety.BUFFER_SIZE
    private val shaPattern = Regex("[0-9a-f]{64}")
    private val currencyPattern = Regex("[A-Z]{3}")
    private val allowedExtensions = setOf("png", "jpg", "jpeg", "webp", "heic", "heif")
    private val json = Json { encodeDefaults = true; explicitNulls = true; ignoreUnknownKeys = false }

    private data class Table<T>(val path: String, val rows: List<T>, val serializer: SerializationStrategy<T>)

    suspend fun write(
        snapshot: FullBackupSnapshot,
        output: OutputStream,
        password: CharArray? = null
    ): FullBackupWriteResult = write(snapshot, output, password, SystemBackupTempOperations)

    internal suspend fun write(
        snapshot: FullBackupSnapshot,
        output: OutputStream,
        password: CharArray?,
        tempOperations: BackupTempOperations
    ): FullBackupWriteResult {
        BackupPasswordProtection.emptyPasswordReason(password)?.let {
            return FullBackupWriteResult.Rejected(it)
        }
        return BackupPasswordProtection.usePasswordCopy(password) { internalPassword ->
            runCatching {
                validateSnapshot(snapshot)
                val temporary = tempOperations.createTempZip("nanfeng-full-backup-")
                val operation = runCatching {
                    val manifest = writeFile(snapshot, temporary, internalPassword)
                    when (val inspection = inspect(
                        temporary,
                        internalPassword,
                        ArchiveSafetyLimits(),
                        tempOperations
                    )) {
                        is FullBackupInspection.Ready -> inspection.staged.close()
                        is FullBackupInspection.Rejected -> error("写后校验失败：${inspection.reason}")
                        FullBackupInspection.PasswordRequired -> error("写后校验缺少密码")
                    }
                    FileInputStream(temporary).use { source -> source.copyTo(output, BUFFER_SIZE) }
                    output.flush()
                    FullBackupWriteResult.Success(manifest)
                }
                val cleaned = cleanupTempZip(temporary, tempOperations)
                operation.fold(
                    onSuccess = { success ->
                        if (cleaned) success else success.copy(
                            cleanupWarning = BackupPasswordProtection.TEMP_CLEANUP_WARNING
                        )
                    },
                    onFailure = { error ->
                        FullBackupWriteResult.Rejected(
                            if (cleaned) error.message ?: "完整备份写入失败"
                            else BackupPasswordProtection.TEMP_CLEANUP_FAILURE_REASON
                        )
                    }
                )
            }.getOrElse { FullBackupWriteResult.Rejected(it.message ?: "完整备份写入失败") }
        }
    }

    suspend fun inspect(
        inputFile: File,
        password: CharArray? = null,
        limits: ArchiveSafetyLimits = ArchiveSafetyLimits()
    ): FullBackupInspection = inspect(inputFile, password, limits, SystemBackupTempOperations)

    internal suspend fun inspect(
        inputFile: File,
        password: CharArray?,
        limits: ArchiveSafetyLimits,
        tempOperations: BackupTempOperations
    ): FullBackupInspection {
        BackupPasswordProtection.emptyPasswordReason(password)?.let {
            return FullBackupInspection.Rejected(it)
        }
        return BackupPasswordProtection.usePasswordCopy(password) { internalPassword ->
            var stage: File? = null
            var encrypted = false
            try {
                ZipFile(inputFile, internalPassword).use { zip ->
                    val headers = zip.fileHeaders
                    encrypted = headers.any(FileHeader::isEncrypted)
                    if (encrypted && internalPassword == null) return@use FullBackupInspection.PasswordRequired
                    if (encrypted && headers.any { !BackupPasswordProtection.isAes256(it) }) {
                        error(BackupPasswordProtection.INVALID_PASSWORD_OR_ARCHIVE_REASON)
                    }
                    stage = tempOperations.createStageDirectory()
                    inspectFile(zip, headers, requireNotNull(stage), limits, encrypted, tempOperations)
                }
            } catch (_: Exception) {
                val cleaned = stage?.let { cleanupStageDirectory(it, tempOperations) } ?: true
                FullBackupInspection.Rejected(if (cleaned) {
                    BackupPasswordProtection.inspectionFailureReason(encrypted, internalPassword != null)
                } else {
                    BackupPasswordProtection.TEMP_CLEANUP_FAILURE_REASON
                })
            }
        }
    }

    suspend fun inspect(
        input: InputStream,
        password: CharArray? = null,
        limits: ArchiveSafetyLimits = ArchiveSafetyLimits()
    ): FullBackupInspection = inspect(input, password, limits, SystemBackupTempOperations)

    internal suspend fun inspect(
        input: InputStream,
        password: CharArray?,
        limits: ArchiveSafetyLimits,
        tempOperations: BackupTempOperations
    ): FullBackupInspection {
        BackupPasswordProtection.emptyPasswordReason(password)?.let {
            return FullBackupInspection.Rejected(it)
        }
        val temporary = runCatching {
            tempOperations.createTempZip("nanfeng-full-backup-input-")
        }.getOrElse {
            return FullBackupInspection.Rejected(
                BackupPasswordProtection.inspectionFailureReason(encrypted = false, passwordProvided = password != null)
            )
        }
        val inspection = try {
            FileOutputStream(temporary).use { output -> input.copyTo(output, BUFFER_SIZE) }
            inspect(temporary, password, limits, tempOperations)
        } catch (_: Exception) {
            FullBackupInspection.Rejected(
                BackupPasswordProtection.inspectionFailureReason(encrypted = false, passwordProvided = password != null)
            )
        }
        if (cleanupTempZip(temporary, tempOperations)) return inspection
        if (inspection is FullBackupInspection.Ready) runCatching { inspection.staged.close() }
        return FullBackupInspection.Rejected(BackupPasswordProtection.TEMP_CLEANUP_FAILURE_REASON)
    }

    /** 仅供小型 JVM 测试使用；生产调用方应使用流式 API。 */
    suspend fun writeToBytes(snapshot: FullBackupSnapshot, password: CharArray? = null): ByteArray {
        val output = ByteArrayOutputStream()
        when (val result = write(snapshot, output, password)) {
            is FullBackupWriteResult.Success -> return output.toByteArray()
            is FullBackupWriteResult.Rejected -> error(result.reason)
        }
    }

    /** 仅供小型 JVM 测试使用；生产调用方应使用 File/InputStream API。 */
    suspend fun readFromBytes(bytes: ByteArray, password: CharArray? = null): FullBackupSnapshot =
        when (val inspection = inspect(ByteArrayInputStream(bytes), password)) {
            is FullBackupInspection.Ready -> inspection.staged.use { staged ->
                val copied = staged.snapshot.originals.mapValues { (_, file) -> file.readBytes() }
                staged.snapshot.copy(originals = emptyMap(), originalBytes = copied)
            }
            is FullBackupInspection.Rejected -> error(inspection.reason)
            FullBackupInspection.PasswordRequired -> error("备份需要密码")
        }

    private fun cleanupTempZip(file: File, tempOperations: BackupTempOperations): Boolean =
        runCatching { tempOperations.deleteTempZip(file) && !file.exists() }.getOrDefault(false)

    private fun cleanupStageDirectory(directory: File, tempOperations: BackupTempOperations): Boolean =
        runCatching { tempOperations.deleteStageDirectory(directory) && !directory.exists() }.getOrDefault(false)

    private fun writeFile(snapshot: FullBackupSnapshot, target: File, password: CharArray?): FullBackupManifest {
        val digests = mutableListOf<BackupEntryDigest>()
        val encrypted = password != null
        BufferedOutputStream(FileOutputStream(target)).use { fileOutput ->
            val zipOutput = if (password == null) ZipOutputStream(fileOutput) else ZipOutputStream(fileOutput, password)
            zipOutput.use { zip ->
                tables(snapshot).forEach { table ->
                    digests += writeEntry(zip, table.path, encrypted) { sink ->
                        table.rows.forEach { row ->
                            val line = json.encodeToString(table.serializer, row)
                            sink.write(line.toByteArray(Charsets.UTF_8))
                            sink.write('\n'.code)
                        }
                    }
                }
                digests += writeEntry(zip, "settings/app-settings.json", encrypted) { sink ->
                    sink.write(json.encodeToString(AppSettingsSnapshot.serializer(), snapshot.settings).toByteArray(Charsets.UTF_8))
                }

                val writtenOriginals = mutableSetOf<String>()
                snapshot.assets.filter { it.status == "AVAILABLE" }.forEach { asset ->
                    val sha = requireNotNull(asset.sha256)
                    if (writtenOriginals.add(sha)) {
                        val path = originalPath(sha, asset.extension)
                        digests += writeEntry(zip, path, encrypted) { sink ->
                            originalInput(snapshot, asset.assetId).use { it.copyTo(sink, BUFFER_SIZE) }
                        }
                    }
                }

                val counts = counts(snapshot)
                val originalEntries = digests.filter { it.path.startsWith("evidence/originals/") }
                val manifest = FullBackupManifest(
                    appVersion = snapshot.appVersion,
                    createdAt = snapshot.createdAt,
                    counts = counts,
                    originalAssetCount = originalEntries.size.toLong(),
                    originalAssetBytes = originalEntries.sumOf { it.size },
                    complete = snapshot.missingAssets.isEmpty(),
                    missingAssetCount = snapshot.missingAssets.size.toLong(),
                    entries = digests.toList()
                )
                writeEntry(zip, MANIFEST_PATH, encrypted) { sink ->
                    sink.write(json.encodeToString(FullBackupManifest.serializer(), manifest).toByteArray(Charsets.UTF_8))
                }
                return manifest
            }
        }
    }

    private fun writeEntry(
        zip: ZipOutputStream,
        path: String,
        encrypted: Boolean,
        content: (OutputStream) -> Unit
    ): BackupEntryDigest {
        zip.putNextEntry(BackupPasswordProtection.entryParameters(path, encrypted))
        val digest = MessageDigest.getInstance("SHA-256")
        var size = 0L
        val sink = object : FilterOutputStream(zip) {
            override fun write(value: Int) {
                out.write(value)
                digest.update(value.toByte())
                size++
            }

            override fun write(bytes: ByteArray, offset: Int, length: Int) {
                out.write(bytes, offset, length)
                digest.update(bytes, offset, length)
                size += length
            }

            override fun close() = Unit
        }
        content(sink)
        zip.closeEntry()
        return BackupEntryDigest(path, size, digest.digest().hex())
    }

    private fun inspectFile(
        zip: ZipFile,
        entries: List<FileHeader>,
        stage: File,
        limits: ArchiveSafetyLimits,
        encrypted: Boolean,
        tempOperations: BackupTempOperations
    ): FullBackupInspection.Ready {
            require(entries.size <= limits.maxEntries) { "ZIP 条目数超过上限" }
            val names = mutableSetOf<String>()
            entries.forEach { entry ->
                require(!entry.isDirectory) { "不允许目录条目：${entry.fileName}" }
            BackupArchiveSafety.requireSafePath(entry.fileName)
                require(names.add(entry.fileName)) { "ZIP 存在重复条目：${entry.fileName}" }
                if (entry.uncompressedSize >= 0 && entry.fileName != MANIFEST_PATH) {
                    require(entry.uncompressedSize <= limits.maxEntryBytes) { "ZIP 单项超过上限：${entry.fileName}" }
                }
            }
            val manifestEntry = zip.getFileHeader(MANIFEST_PATH) ?: error("缺少 manifest.json")
            val manifest = zip.getInputStream(manifestEntry).use { source ->
                json.decodeFromString(FullBackupManifest.serializer(), source.readLimited(BackupArchiveSafety.MAX_FULL_MANIFEST_BYTES).toString(Charsets.UTF_8))
            }
            require(manifest.format == FullBackupManifest.FORMAT) { "不支持的备份格式" }
            require(manifest.version in FullBackupManifest.SUPPORTED_VERSIONS) {
                "不支持的备份版本：${manifest.version}"
            }
            require(manifest.entries.size <= limits.maxEntries - 1) { "清单条目数超过上限" }

            val declared = mutableSetOf<String>()
            var declaredTotal = 0L
            manifest.entries.forEach { digest ->
                BackupArchiveSafety.requireSafePath(digest.path)
                if (digest.path.startsWith("evidence/originals/")) requireOriginalEntryPath(digest.path)
                require(digest.path != MANIFEST_PATH) { "manifest 不能声明自身" }
                require(declared.add(digest.path)) { "清单存在重复条目：${digest.path}" }
                require(digest.size in 0..limits.maxEntryBytes) { "清单单项大小超过上限：${digest.path}" }
                require(shaPattern.matches(digest.sha256)) { "清单哈希非法：${digest.path}" }
                declaredTotal = Math.addExact(declaredTotal, digest.size)
                require(declaredTotal <= limits.maxTotalBytes) { "ZIP 总解压大小超过上限" }
            }
            val actual = names - MANIFEST_PATH
            require(actual == declared) {
                val undeclared = actual - declared
                val missing = declared - actual
                when {
                    undeclared.isNotEmpty() -> "ZIP 包含未声明条目：${undeclared.first()}"
                    else -> "清单声明的条目缺失：${missing.first()}"
                }
            }

            manifest.entries.forEach { expected ->
                val target = File(stage, expected.path)
                target.parentFile?.mkdirs()
                val actualDigest = MessageDigest.getInstance("SHA-256")
                var size = 0L
                zip.getInputStream(zip.getFileHeader(expected.path)).use { raw ->
                    BufferedInputStream(raw).use { source ->
                        BufferedOutputStream(FileOutputStream(target)).use { output ->
                            val buffer = ByteArray(BUFFER_SIZE)
                            while (true) {
                                val count = source.read(buffer)
                                if (count < 0) break
                                size += count
                                require(size <= limits.maxEntryBytes && size <= expected.size) { "条目大小不匹配：${expected.path}" }
                                actualDigest.update(buffer, 0, count)
                                output.write(buffer, 0, count)
                            }
                        }
                    }
                }
                require(size == expected.size) { "条目大小不匹配：${expected.path}" }
                require(actualDigest.digest().hex() == expected.sha256) { "条目哈希不匹配：${expected.path}" }
            }

            val snapshot = readSnapshot(stage, manifest)
            validateSnapshot(snapshot)
            require(countsForVersion(snapshot, manifest.version) == manifest.counts) { "清单记录数与内容不一致" }
            require(snapshot.missingAssets.size.toLong() == manifest.missingAssetCount) { "缺失资源数量不一致" }
            require(manifest.complete == (manifest.missingAssetCount == 0L)) { "清单完整状态与缺失资源不一致" }
            val originals = manifest.entries.filter { it.path.startsWith("evidence/originals/") }
            val expectedOriginalPaths = snapshot.assets.filter { it.status == "AVAILABLE" }
                .map { originalPath(requireNotNull(it.sha256), it.extension) }.toSet()
            require(originals.map { it.path }.toSet() == expectedOriginalPaths) { "原图条目与资源索引不一致" }
            require(originals.size.toLong() == manifest.originalAssetCount) { "原图数量不一致" }
            require(originals.sumOf { it.size } == manifest.originalAssetBytes) { "原图字节数不一致" }
            return FullBackupInspection.Ready(
                FullBackupPreview(
                    manifest.appVersion,
                    manifest.createdAt,
                    manifest.counts,
                    manifest.originalAssetCount,
                    manifest.originalAssetBytes,
                    manifest.missingAssetCount,
                    encrypted, manifest.includesOriginalImages
                ),
                StagedFullBackup(snapshot, stage, tempOperations::deleteStageDirectory)
            )
    }

    private fun readSnapshot(stage: File, manifest: FullBackupManifest): FullBackupSnapshot {
        val assets = readLines(stage, "evidence/assets.jsonl", BackupEvidenceAsset.serializer())
        val originalsBySha = manifest.entries.filter { it.path.startsWith("evidence/originals/") }
            .associate { entry -> entry.path.substringAfterLast('/').substringBefore('.') to File(stage, entry.path) }
        val originals = assets.filter { it.status == "AVAILABLE" }.associate { asset ->
            asset.assetId to (originalsBySha[asset.sha256] ?: error("AVAILABLE 资源缺少原图：${asset.assetId}"))
        }
        return FullBackupSnapshot(
            appVersion = manifest.appVersion,
            createdAt = manifest.createdAt,
            expenses = readLines(stage, "data/expenses.jsonl", BackupExpense.serializer()),
            notificationEvidence = readLines(stage, "data/notification-evidence.jsonl", BackupNotificationEvidence.serializer()),
            screenshotEvidence = readLines(stage, "data/screenshot-evidence.jsonl", BackupScreenshotEvidence.serializer()),
            captureReviews = readLinesIfPresent(stage, "data/capture-reviews.jsonl", BackupCaptureReview.serializer()),
            subscriptionPlans = readLines(stage, "data/subscription-plans.jsonl", BackupSubscriptionPlan.serializer()),
            subscriptionOccurrences = readLines(stage, "data/subscription-occurrences.jsonl", BackupSubscriptionOccurrence.serializer()),
            merchantProfiles = readLines(stage, "data/merchant-profiles.jsonl", BackupMerchantProfile.serializer()),
            merchantCategoryWeights = readLines(stage, "data/merchant-category-weights.jsonl", BackupMerchantCategoryWeight.serializer()),
            managedCategories = readLines(stage, "data/managed-categories.jsonl", BackupManagedCategory.serializer()),
            assets = assets,
            correctionLearningEvents = readLinesIfPresent(stage, "data/correction-learning-events.jsonl", BackupCorrectionLearningEvent.serializer()),
            personalCategoryMemories = readLinesIfPresent(stage, "data/personal-category-memories.jsonl", BackupPersonalCategoryMemory.serializer()),
            learningJobs = readLinesIfPresent(stage, "data/learning-jobs.jsonl", BackupLearningJob.serializer()),
            personalCategoryRules = readLinesIfPresent(stage, "data/personal-category-rules.jsonl", BackupPersonalCategoryRule.serializer()),
            ledgerLearningCorrections = readLinesIfPresent(stage, "data/ledger-learning-corrections.jsonl", BackupLedgerLearningCorrection.serializer()),
            settings = File(stage, "settings/app-settings.json").reader(Charsets.UTF_8).use {
                json.decodeFromString(AppSettingsSnapshot.serializer(), it.readText())
            },
            subscriptionDrafts = readLines(stage, "settings/subscription-drafts.jsonl", BackupSubscriptionDraft.serializer()),
            missingAssets = readLines(stage, "diagnostics/missing-assets.jsonl", MissingAssetDiagnostic.serializer()),
            originals = originals
        )
    }

    private fun <T> readLines(stage: File, path: String, serializer: DeserializationStrategy<T>): List<T> =
        File(stage, path).bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.map { line ->
                require(line.isNotBlank()) { "JSONL 包含空白记录：$path" }
                json.decodeFromString(serializer, line)
            }.toList()
        }

    private fun <T> readLinesIfPresent(stage: File, path: String, serializer: DeserializationStrategy<T>): List<T> =
        if (File(stage, path).isFile) readLines(stage, path, serializer) else emptyList()

    @Suppress("UNCHECKED_CAST")
    private fun tables(snapshot: FullBackupSnapshot): List<Table<Any>> = listOf(
        Table("data/expenses.jsonl", snapshot.expenses, BackupExpense.serializer()),
        Table("data/notification-evidence.jsonl", snapshot.notificationEvidence, BackupNotificationEvidence.serializer()),
        Table("data/screenshot-evidence.jsonl", snapshot.screenshotEvidence, BackupScreenshotEvidence.serializer()),
        Table("data/capture-reviews.jsonl", snapshot.captureReviews, BackupCaptureReview.serializer()),
        Table("data/subscription-plans.jsonl", snapshot.subscriptionPlans, BackupSubscriptionPlan.serializer()),
        Table("data/subscription-occurrences.jsonl", snapshot.subscriptionOccurrences, BackupSubscriptionOccurrence.serializer()),
        Table("data/merchant-profiles.jsonl", snapshot.merchantProfiles, BackupMerchantProfile.serializer()),
        Table("data/merchant-category-weights.jsonl", snapshot.merchantCategoryWeights, BackupMerchantCategoryWeight.serializer()),
        Table("data/managed-categories.jsonl", snapshot.managedCategories, BackupManagedCategory.serializer()),
        Table("data/correction-learning-events.jsonl", snapshot.correctionLearningEvents, BackupCorrectionLearningEvent.serializer()),
        Table("data/personal-category-memories.jsonl", snapshot.personalCategoryMemories, BackupPersonalCategoryMemory.serializer()),
        Table("data/learning-jobs.jsonl", snapshot.learningJobs, BackupLearningJob.serializer()),
        Table("data/personal-category-rules.jsonl", snapshot.personalCategoryRules, BackupPersonalCategoryRule.serializer()),
        Table("data/ledger-learning-corrections.jsonl", snapshot.ledgerLearningCorrections, BackupLedgerLearningCorrection.serializer()),
        Table("evidence/assets.jsonl", snapshot.assets, BackupEvidenceAsset.serializer()),
        Table("settings/subscription-drafts.jsonl", snapshot.subscriptionDrafts, BackupSubscriptionDraft.serializer()),
        Table("diagnostics/missing-assets.jsonl", snapshot.missingAssets, MissingAssetDiagnostic.serializer())
    ).map { it as Table<Any> }

    private fun counts(snapshot: FullBackupSnapshot): Map<String, Long> = linkedMapOf(
        "expenses" to snapshot.expenses.size.toLong(),
        "notification_evidence" to snapshot.notificationEvidence.size.toLong(),
        "screenshot_evidence" to snapshot.screenshotEvidence.size.toLong(),
        "capture_reviews" to snapshot.captureReviews.size.toLong(),
        "subscription_plans" to snapshot.subscriptionPlans.size.toLong(),
        "subscription_occurrences" to snapshot.subscriptionOccurrences.size.toLong(),
        "merchant_profiles" to snapshot.merchantProfiles.size.toLong(),
        "merchant_category_weights" to snapshot.merchantCategoryWeights.size.toLong(),
        "managed_categories" to snapshot.managedCategories.size.toLong(),
        "correction_learning_events" to snapshot.correctionLearningEvents.size.toLong(),
        "personal_category_memories" to snapshot.personalCategoryMemories.size.toLong(),
        "learning_jobs" to snapshot.learningJobs.size.toLong(),
        "personal_category_rules" to snapshot.personalCategoryRules.size.toLong(),
        "ledger_learning_corrections" to snapshot.ledgerLearningCorrections.size.toLong(),
        "evidence_assets" to snapshot.assets.size.toLong(),
        "subscription_drafts" to snapshot.subscriptionDrafts.size.toLong()
    )

    private fun countsForVersion(snapshot: FullBackupSnapshot, version: Int): Map<String, Long> =
        counts(snapshot).let { all ->
            if (version >= FullBackupManifest.VERSION) all else all.filterKeys { it !in LEARNING_COUNT_KEYS }
        }

    private fun validateSnapshot(snapshot: FullBackupSnapshot) {
        require(snapshot.includesOriginalImages || (snapshot.assets.isEmpty() && snapshot.originals.isEmpty() &&
            snapshot.originalBytes.isEmpty() && snapshot.missingAssets.isEmpty())) { "不含原图的备份不得携带原图资源" }
        require(snapshot.appVersion.isNotBlank()) { "App 版本不能为空" }
        require(snapshot.createdAt >= 0) { "备份创建时间非法" }
        val expenseIds = uniqueIds("expense", snapshot.expenses.map { it.id })
        val planIds = uniqueIds("plan", snapshot.subscriptionPlans.map { it.id })
        uniqueIds("occurrence", snapshot.subscriptionOccurrences.map { it.id })
        uniqueIds("notification", snapshot.notificationEvidence.map { it.id })
        uniqueIds("screenshot", snapshot.screenshotEvidence.map { it.id })
        val assetIds = uniqueIds("asset", snapshot.assets.map { it.assetId })
        val eventIds = uniqueIds("correction learning event", snapshot.correctionLearningEvents.map { it.id })
        uniqueIds("personal category memory", snapshot.personalCategoryMemories.map { it.id })
        val jobIds = uniqueIds("learning job", snapshot.learningJobs.map { it.id })
        val ruleIds = uniqueIds("personal category rule", snapshot.personalCategoryRules.map { it.id })
        val legacyCorrectionIds = uniqueIds("legacy learning correction", snapshot.ledgerLearningCorrections.map { it.id })
        uniqueIds("planKey", snapshot.subscriptionPlans.map { it.planKey })
        uniqueIds("merchant profile", snapshot.merchantProfiles.map { it.normalizedMerchant })
        uniqueIds("managed category", snapshot.managedCategories.map { it.key })
        uniqueIds("subscription draft", snapshot.subscriptionDrafts.map { it.key })
        require(snapshot.subscriptionOccurrences.map { it.planId to it.periodKey }.distinct().size == snapshot.subscriptionOccurrences.size) {
            "执行记录计划与账期重复"
        }
        require(snapshot.merchantCategoryWeights.map { it.normalizedMerchant to it.l1Category }.distinct().size == snapshot.merchantCategoryWeights.size) {
            "商户分类权重重复"
        }

        snapshot.expenses.forEach {
            requireFinite("流水金额", it.amount)
            requireFinite("退款金额", it.refundAmount)
            requireProbability("流水置信度", it.confidence)
            requireEnum("一级分类", it.l1Category, L1_CATEGORIES)
            it.correctionLearningOriginalEventType?.let { value -> requireEnum("学习原收支类型", value, EVENT_TYPES) }
            it.correctionLearningOriginalCurrencyCode?.let { value -> require(currencyPattern.matches(value)) { "学习原币种非法" } }
            requireEnum("地区", it.region, REGIONS)
            requireEnum("流水来源", it.source, SOURCES)
            requireEnum("事件类型", it.eventType, EVENT_TYPES)
            require(currencyPattern.matches(it.currencyCode)) { "币种非法：${it.currencyCode}" }
            require(it.timestamp >= 0 && it.createdAt >= 0 && it.updatedAt >= 0 && (it.refundUpdatedAt ?: 0) >= 0) { "流水日期非法" }
        }
        snapshot.notificationEvidence.forEach {
            it.parsedAmount?.let { amount -> requireFinite("通知金额", amount) }
            requireProbability("通知置信度", it.confidence)
            requireEnum("通知来源", it.detectedSourceType, SOURCES)
            requireEnum("通知事件", it.eventType, EVENT_TYPES)
            requireEnum("通知裁决", it.decision, NOTIFICATION_DECISIONS)
            it.linkedExpenseId?.let { id -> require(id in expenseIds) { "通知存在悬空流水引用：$id" } }
            require(it.timestamp >= 0) { "通知日期非法" }
        }
        snapshot.screenshotEvidence.forEach {
            it.parsedAmount?.let { amount -> requireFinite("截图金额", amount) }
            requireEnum("截图裁决", it.decision, SCREENSHOT_DECISIONS)
            requireEnum("证据来源", it.sourceKind, ASSET_SOURCES)
            it.linkedExpenseId?.let { id -> require(id in expenseIds) { "截图存在悬空流水引用：$id" } }
            it.assetId?.let { id -> require(id in assetIds) { "截图存在悬空资源引用：$id" } }
            require(it.capturedAt >= 0 && it.observedAt >= 0) { "截图日期非法" }
        }
        val screenshotIds = snapshot.screenshotEvidence.map { it.id }.toSet()
        snapshot.correctionLearningEvents.forEach {
            require((it.expenseId in expenseIds) != it.expenseDeleted) { "修正学习事件流水关联状态不一致：${it.id}" }
            requireEnum("修正学习来源", it.sourceType, SOURCES)
            requireEnum("修正前分类", it.originalL1, L1_CATEGORIES)
            requireEnum("修正后分类", it.correctedL1, L1_CATEGORIES)
            it.originalEventType?.let { value -> requireEnum("原收支类型", value, EVENT_TYPES) }
            it.originalSource?.let { value -> requireEnum("原平台", value, SOURCES) }
            it.correctedSource?.let { value -> requireEnum("修正平台", value, SOURCES) }
            it.originalCurrencyCode?.let { value -> require(currencyPattern.matches(value)) { "原币种非法" } }
            it.correctedCurrencyCode?.let { value -> require(currencyPattern.matches(value)) { "修正币种非法" } }
            it.correctedEventType?.let { value -> requireEnum("修正后收支类型", value, EVENT_TYPES) }
            it.correctedRuleId?.let { ruleId -> require(ruleId in ruleIds) { "修正学习事件存在悬空规则引用：${it.id}" } }
            it.jobId?.let { jobId -> require(jobId in jobIds) { "修正学习事件存在悬空任务引用：${it.id}" } }
            it.evidenceId?.let { evidenceId -> require(evidenceId in screenshotIds) { "修正学习事件存在悬空截图引用：${it.id}" } }
            require(it.revision > 0 && it.createdAt >= 0 && it.updatedAt >= 0) { "修正学习事件版本或时间非法" }
        }
        snapshot.personalCategoryMemories.forEach {
            require(it.eventId in eventIds && ((it.expenseId in expenseIds) != it.expenseDeleted)) { "个人分类记忆关联不完整：${it.id}" }
            val event = snapshot.correctionLearningEvents.first { event -> event.id == it.eventId }
            require(event.expenseId == it.expenseId && event.expenseDeleted == it.expenseDeleted) { "个人分类记忆与修正事件的流水不一致：${it.id}" }
            requireEnum("个人记忆分类", it.l1Category, L1_CATEGORIES)
            require(it.createdAt >= 0 && it.updatedAt >= 0) { "个人分类记忆时间非法" }
        }
        snapshot.learningJobs.forEach {
            require(it.idempotencyKey.isNotBlank() && it.attempt >= 0 && it.createdAt >= 0 && it.updatedAt >= 0) { "学习任务字段非法" }
        }
        snapshot.personalCategoryRules.forEach {
            require(it.normalizedMerchant.isNotBlank() && it.requiredKeywords.isNotBlank()) { "个人分类规则字段非法：${it.id}" }
            requireEnum("个人规则分类", it.l1Category, L1_CATEGORIES)
            it.originalEventType?.let { value -> requireEnum("原收支类型", value, EVENT_TYPES) }
            it.originalSource?.let { value -> requireEnum("原平台", value, SOURCES) }
            it.correctedSource?.let { value -> requireEnum("修正平台", value, SOURCES) }
            it.originalCurrencyCode?.let { value -> require(currencyPattern.matches(value)) { "原币种非法" } }
            it.correctedCurrencyCode?.let { value -> require(currencyPattern.matches(value)) { "修正币种非法" } }
            it.correctedEventType?.let { value -> requireEnum("修正后收支类型", value, EVENT_TYPES) }
            require(it.sourceCorrectionIds.all { source ->
                if (source in legacyCorrectionIds || source in eventIds) true else {
                    val reference = com.nanzhufeng.expensecapture.domain.ledger.RuleCorrectionSources.parseToken(source)
                    reference?.legacyId != null && reference.eventId != null &&
                        "legacy-correction:${reference.legacyId}" in legacyCorrectionIds &&
                        "correction-event:${reference.eventId}" in eventIds
                }
            }) { "个人分类规则存在悬空来源修正：${it.id}" }
            require(it.evidenceCount >= 0 && it.appliedCount >= 0 && it.overriddenCount >= 0 && it.version > 0) { "个人分类规则统计非法" }
        }
        snapshot.ledgerLearningCorrections.forEach {
            require((it.expenseId in expenseIds) != it.expenseDeleted) { "旧修正学习流水关联状态不一致：${it.id}" }
            it.evidenceId?.let { evidenceId -> require(evidenceId in screenshotIds) { "旧修正学习记录存在悬空截图引用：${it.id}" } }
            requireEnum("旧修正前分类", it.originalL1, L1_CATEGORIES)
            requireEnum("旧修正后分类", it.correctedL1, L1_CATEGORIES)
            it.originalEventType?.let { value -> requireEnum("原收支类型", value, EVENT_TYPES) }
            it.originalSource?.let { value -> requireEnum("原平台", value, SOURCES) }
            it.correctedSource?.let { value -> requireEnum("修正平台", value, SOURCES) }
            it.originalCurrencyCode?.let { value -> require(currencyPattern.matches(value)) { "原币种非法" } }
            it.correctedCurrencyCode?.let { value -> require(currencyPattern.matches(value)) { "修正币种非法" } }
            it.correctedEventType?.let { value -> requireEnum("修正后收支类型", value, EVENT_TYPES) }
            require(it.createdAt >= 0 && (it.processedAt ?: 0) >= 0) { "旧修正学习时间非法" }
        }
        val planKeys = snapshot.subscriptionPlans.associate { it.id to it.planKey }
        snapshot.subscriptionPlans.forEach {
            require(it.planKey.isNotBlank()) { "计划稳定键不能为空" }
            requireFinite("计划金额", it.amount)
            requireEnum("计划分类", it.l1Category, L1_CATEGORIES)
            requireEnum("计划地区", it.region, REGIONS)
            requireEnum("计划周期", it.cadence, CADENCES)
            require(currencyPattern.matches(it.currencyCode)) { "币种非法：${it.currencyCode}" }
            require(it.billingDay in 1..31) { "计划扣款日非法" }
            it.billingMonth?.let { month -> require(month in 1..12) { "计划月份非法" } }
            require((it.cadence == "YEARLY") == (it.billingMonth != null)) { "计划周期与月份不一致" }
            require(it.effectiveStartEpochDay in -365_000..365_000) { "计划日期非法" }
            require(it.createdAt >= 0 && it.updatedAt >= 0 && (it.archivedAt ?: 0) >= 0) { "计划时间非法" }
        }
        snapshot.subscriptionOccurrences.forEach {
            require(it.planId in planIds) { "执行记录存在悬空计划引用：${it.planId}" }
            require(it.expenseId in expenseIds) { "执行记录存在悬空流水引用：${it.expenseId}" }
            require(planKeys[it.planId] == it.planKey) { "执行记录 planKey 与计划不一致" }
            require(it.periodKey.isNotBlank()) { "执行记录账期不能为空" }
            require(it.scheduledAt >= 0 && it.createdAt >= 0) { "执行记录日期非法" }
        }
        val profileKeys = snapshot.merchantProfiles.map { it.normalizedMerchant }.toSet()
        snapshot.merchantProfiles.forEach {
            require(it.normalizedMerchant.isNotBlank()) { "商户标准化键不能为空" }
            requireEnum("商户分类", it.preferredCategory, L1_CATEGORIES)
            require(it.lastUpdated >= 0 && it.totalCorrections >= 0 && it.consistentCorrections in 0..it.totalCorrections) { "商户画像数值或日期非法" }
        }
        snapshot.merchantCategoryWeights.forEach {
            requireEnum("商户权重分类", it.l1Category, L1_CATEGORIES)
            require(it.normalizedMerchant in profileKeys) { "商户权重存在悬空画像引用：${it.normalizedMerchant}" }
            require(it.weight.isFinite() && it.weight >= 0.0) { "商户权重非法" }
            require(it.lastUpdated >= 0) { "商户权重日期非法" }
        }
        val categoriesByKey = snapshot.managedCategories.associateBy { it.key }
        snapshot.managedCategories.forEach { category ->
            require(category.key.isNotBlank() && category.name.isNotBlank()) { "分类稳定键或名称不能为空" }
            requireEnum("管理分类", category.l1Category, L1_CATEGORIES)
            require(category.level in 1..2 && category.sortOrder >= 0) { "分类层级或顺序非法" }
            require(category.createdAt >= 0 && category.updatedAt >= 0) { "分类日期非法" }
            if (category.level == 1) {
                require(category.parentKey.isEmpty() && category.key == "l1:${category.l1Category}") { "一级分类父级或稳定键非法" }
            } else {
                val parent = categoriesByKey[category.parentKey]
                require(parent != null && parent.level == 1) { "二级分类存在悬空父级：${category.parentKey}" }
                require(parent.l1Category == category.l1Category) { "二级分类与父级一级分类不一致" }
            }
        }
        snapshot.subscriptionDrafts.forEach {
            require(it.key.isNotBlank()) { "草稿键不能为空" }
            requireEnum("草稿分类", it.l1Category, L1_CATEGORIES)
            requireEnum("草稿周期", it.cadence, CADENCES)
            require(currencyPattern.matches(it.currencyCode)) { "草稿币种非法：${it.currencyCode}" }
            require(it.startDateEpochDay in -365_000..365_000) { "草稿日期非法" }
            require((it.targetPlanId == null) == (it.targetPlanKey == null)) { "草稿计划 ID 与 planKey 必须同时为空或同时存在" }
            it.targetPlanId?.let { id ->
                require(id in planIds) { "草稿存在悬空计划引用：$id" }
                require(planKeys[id] == it.targetPlanKey) { "草稿 planKey 与计划不一致" }
            }
        }
        require(snapshot.settings.guidedPlatformIds.none(String::isBlank)) { "通知引导平台 ID 不能为空" }

        snapshot.assets.forEach { asset ->
            requireEnum("资源来源", asset.source, ASSET_SOURCES)
            requireEnum("资源状态", asset.status, ASSET_STATUSES)
            require(asset.byteSize >= 0 && asset.width >= 0 && asset.height >= 0) { "资源尺寸非法" }
            require(asset.createdAt >= 0 && asset.updatedAt >= 0) { "资源日期非法" }
            when (asset.status) {
                "AVAILABLE" -> {
                    val sha = requireNotNull(asset.sha256) { "AVAILABLE 资源缺少 SHA-256" }
                    require(shaPattern.matches(sha)) { "资源 SHA-256 非法" }
                    require(asset.extension.lowercase() in allowedExtensions) { "资源扩展名不受支持：${asset.extension}" }
                    val sourceFile = snapshot.originals[asset.assetId]
                    val sourceBytes = snapshot.originalBytes[asset.assetId]
                    require((sourceFile != null) xor (sourceBytes != null)) { "AVAILABLE 资源必须恰有一个原图来源：${asset.assetId}" }
                    sourceFile?.let { source ->
                        require(source.isFile) { "AVAILABLE 原图不可读：${asset.assetId}" }
                        require(source.length() == asset.byteSize) { "AVAILABLE 原图大小不匹配：${asset.assetId}" }
                        require(sha256(source) == sha) { "AVAILABLE 原图哈希不匹配：${asset.assetId}" }
                    }
                    sourceBytes?.let { bytes ->
                        require(bytes.size.toLong() == asset.byteSize) { "AVAILABLE 原图大小不匹配：${asset.assetId}" }
                        require(sha256(bytes) == sha) { "AVAILABLE 原图哈希不匹配：${asset.assetId}" }
                    }
                }
                "ORIGINAL_MISSING" -> require(asset.sha256 == null) { "ORIGINAL_MISSING 不应包含 SHA-256" }
                else -> asset.sha256?.let { require(shaPattern.matches(it)) { "资源 SHA-256 非法" } }
            }
            if (asset.status != "AVAILABLE") require(asset.assetId !in snapshot.originals && asset.assetId !in snapshot.originalBytes) { "非 AVAILABLE 资源不应写入原图" }
        }
        snapshot.assets.filter { it.sha256 != null }.groupBy { it.sha256 }.values.forEach { sameHash ->
            require(sameHash.size == 1) { "多个资源 assetId 共享同一 SHA-256" }
        }
        require(snapshot.originals.keys.intersect(snapshot.originalBytes.keys).isEmpty()) { "原图来源重复" }
        val availableIds = snapshot.assets.filter { it.status == "AVAILABLE" }.map { it.assetId }.toSet()
        require(snapshot.originals.keys + snapshot.originalBytes.keys == availableIds) { "资源索引与原图来源集合不一致" }
        uniqueIds("missing diagnostic", snapshot.missingAssets.map { it.assetId })
        val assetsById = snapshot.assets.associateBy { it.assetId }
        snapshot.missingAssets.forEach { diagnostic ->
            val asset = assetsById[diagnostic.assetId] ?: error("缺失诊断存在悬空资源引用：${diagnostic.assetId}")
            require(asset.status != "AVAILABLE" && diagnostic.status == asset.status) { "缺失诊断状态与资源不一致：${diagnostic.assetId}" }
            diagnostic.expectedSha256?.let { require(shaPattern.matches(it)) { "缺失诊断 SHA-256 非法" } }
            if (asset.sha256 != null && diagnostic.expectedSha256 != null) {
                require(diagnostic.expectedSha256 == asset.sha256) { "缺失诊断 SHA-256 与资源不一致" }
            }
        }
        val nonAvailableIds = snapshot.assets.filter { it.status != "AVAILABLE" }.map { it.assetId }.toSet()
        require(snapshot.missingAssets.map { it.assetId }.toSet() == nonAvailableIds) { "非 AVAILABLE 资源必须恰有一条缺失诊断" }
    }

    private fun uniqueIds(label: String, ids: List<String>): Set<String> {
        require(ids.none(String::isBlank)) { "$label 局部 ID 不能为空" }
        val result = ids.toSet()
        require(result.size == ids.size) { "$label 局部 ID 重复" }
        return result
    }

    private fun originalPath(sha: String, extension: String): String {
        require(shaPattern.matches(sha)) { "资源 SHA-256 非法" }
        val normalized = extension.lowercase()
        require(normalized in allowedExtensions) { "资源扩展名不受支持：$extension" }
        return "evidence/originals/$sha.$normalized"
    }

    private fun requireOriginalEntryPath(path: String) {
        val fileName = path.removePrefix("evidence/originals/")
        require('/' !in fileName) { "原图路径层级非法：$path" }
        val sha = fileName.substringBeforeLast('.', "")
        val extension = fileName.substringAfterLast('.', "")
        require(shaPattern.matches(sha) && extension in allowedExtensions && path == originalPath(sha, extension)) {
            "原图路径非法：$path"
        }
    }

    private fun requireEnum(label: String, value: String, allowed: Set<String>) =
        require(value in allowed || (allowed === L1_CATEGORIES && runCatching {
            com.nanzhufeng.expensecapture.domain.model.L1Category.valueOf(value)
        }.isSuccess)) { "$label 枚举非法：$value" }

    private fun requireFinite(label: String, value: Double) = require(value.isFinite()) { "$label 非法" }
    private fun requireProbability(label: String, value: Double) = require(value.isFinite() && value in 0.0..1.0) { "$label 非法" }

    private fun originalInput(snapshot: FullBackupSnapshot, assetId: String): InputStream =
        snapshot.originals[assetId]?.let(::FileInputStream)
            ?: snapshot.originalBytes[assetId]?.let(::ByteArrayInputStream)
            ?: error("AVAILABLE 资源缺少原图：$assetId")

    private fun sha256(file: File): String = FileInputStream(file).use { source ->
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE)
        while (true) {
            val count = source.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
        digest.digest().hex()
    }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).hex()

    private fun InputStream.readLimited(limit: Long): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        var total = 0L
        while (true) {
            val count = read(buffer)
            if (count < 0) break
            total += count
            require(total <= limit) { "条目超过读取上限" }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it) }

    private val L1_CATEGORIES = com.nanzhufeng.expensecapture.domain.model.L1Category.entries.map { it.name }.toSet()
    private val REGIONS = setOf("CN", "US", "HK")
    private val SOURCES = setOf("ALIPAY", "WECHAT_PAY", "BANK_CARD", "CREDIT_CARD", "JD_BAITIAO", "MEITUAN_MONTHLY_PAY", "TAOBAO", "PINDUODUO", "CSV", "XLSX", "IMAGE", "MANUAL", "SUBSCRIPTION_PLAN", "UNKNOWN")
    private val EVENT_TYPES = setOf("EXPENSE", "REPAYMENT", "REFUND", "TRANSFER", "INCOME", "ABNORMAL")
    private val CADENCES = setOf("MONTHLY", "YEARLY")
    private val NOTIFICATION_DECISIONS = setOf("IMPORTED", "DUPLICATE", "REQUIRES_REVIEW", "REJECTED_PENDING", "REJECTED_FAILURE")
    private val SCREENSHOT_DECISIONS = NOTIFICATION_DECISIONS + "IGNORED"
    private val ASSET_SOURCES = com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource.entries.map { it.name }.toSet()
    private val ASSET_STATUSES = setOf("AVAILABLE", "ORIGINAL_MISSING", "USER_CLEARED", "WRITE_FAILED")
    private val LEARNING_COUNT_KEYS = setOf(
        "correction_learning_events", "personal_category_memories", "learning_jobs",
        "personal_category_rules", "ledger_learning_corrections"
    )
}
