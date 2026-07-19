package com.nanzhufeng.expensecapture.data.evidence

import android.graphics.BitmapFactory
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetDao
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntity
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetStatus
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex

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

data class ImageDimensions(val width: Int, val height: Int)

data class EvidenceResidualCleanupSummary(
    val count: Long = 0L,
    val bytes: Long = 0L
)

data class EvidenceClearCompleted(
    val asset: EvidenceAssetEntity,
    val cleanupWarning: String = "",
    val residualCleanupPendingBytes: Long = 0L
)

fun interface ImageBoundsProbe {
    fun probe(file: File): ImageDimensions?
}

object AndroidImageBoundsProbe : ImageBoundsProbe {
    override fun probe(file: File): ImageDimensions? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        return if (options.outWidth > 0 && options.outHeight > 0) {
            ImageDimensions(options.outWidth, options.outHeight)
        } else {
            null
        }
    }
}

interface EvidenceFileOperations {
    fun createDirectories(directory: File)
    fun createTempFile(directory: File): File
    fun openInput(file: File): InputStream
    fun openOutput(file: File): OutputStream
    fun atomicMove(source: File, target: File)
    fun isRegularFile(file: File): Boolean
    fun deleteIfExists(file: File): Boolean
}

object NioEvidenceFileOperations : EvidenceFileOperations {
    override fun createDirectories(directory: File) {
        Files.createDirectories(directory.toPath())
    }

    override fun createTempFile(directory: File): File =
        Files.createTempFile(directory.toPath(), ".import-", PARTIAL_SUFFIX).toFile()

    override fun openInput(file: File): InputStream = Files.newInputStream(file.toPath())

    override fun openOutput(file: File): OutputStream = Files.newOutputStream(file.toPath())

    override fun atomicMove(source: File, target: File) {
        if (Files.exists(target.toPath())) throw FileAlreadyExistsException(target.absolutePath)
        Files.move(source.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
    }

    override fun isRegularFile(file: File): Boolean = Files.isRegularFile(file.toPath())

    override fun deleteIfExists(file: File): Boolean = Files.deleteIfExists(file.toPath())

    private const val PARTIAL_SUFFIX = ".partial"
}

class PrivateEvidenceStore(
    private val root: File,
    private val dao: EvidenceAssetDao,
    private val now: () -> Long = System::currentTimeMillis,
    private val imageBoundsProbe: ImageBoundsProbe = AndroidImageBoundsProbe,
    private val fileOperations: EvidenceFileOperations = NioEvidenceFileOperations,
    private val generationStore: EvidenceGenerationStore = EvidenceGenerationStore(root)
) : ImageEvidenceStore {
    suspend fun recordMissing(
        assetId: String,
        source: EvidenceAssetSource,
        capturedAt: Long,
        reason: String
    ): EvidenceAssetEntity {
        require(reason.isNotBlank()) { "缺失原因不能为空" }
        val existing = dao.findById(assetId)
        if (existing != null) {
            require(existing.status == EvidenceAssetStatus.ORIGINAL_MISSING && existing.sha256 == null) {
                "缺失资源 ID 已被其他资源占用: $assetId"
            }
            return existing
        }
        val timestamp = now()
        val missing = EvidenceAssetEntity(
            assetId = assetId,
            sha256 = null,
            relativePath = "",
            mimeType = "",
            extension = "",
            byteSize = 0,
            width = 0,
            height = 0,
            source = source,
            status = EvidenceAssetStatus.ORIGINAL_MISSING,
            statusReason = reason,
            createdAt = capturedAt,
            updatedAt = timestamp
        )
        if (dao.insertIgnore(missing) != -1L) return missing
        return dao.findById(assetId)
            ?: throw IOException("缺失资源写入冲突但记录不可见: $assetId")
    }

    override suspend fun importOriginal(input: EvidenceInput): EvidenceImportResult {
        val extension = extensionFor(input.mimeType)
            ?: return EvidenceImportResult.Failed("不支持的图片 MIME 类型: ${input.mimeType}")
        val originals = generationStore.activeRoot().resolve(ORIGINALS_DIRECTORY)
        try {
            fileOperations.createDirectories(originals)
        } catch (error: IOException) {
            return EvidenceImportResult.Failed("无法创建证据目录 ${originals.absolutePath}: ${detail(error)}")
        } catch (error: SecurityException) {
            return EvidenceImportResult.Failed("无权创建证据目录 ${originals.absolutePath}: ${detail(error)}")
        }

        val partial = try {
            fileOperations.createTempFile(originals)
        } catch (error: IOException) {
            return EvidenceImportResult.Failed("无法创建临时文件 ${originals.absolutePath}: ${detail(error)}")
        } catch (error: SecurityException) {
            return EvidenceImportResult.Failed("无权创建临时文件 ${originals.absolutePath}: ${detail(error)}")
        }

        val digest = MessageDigest.getInstance("SHA-256")
        var byteSize = 0L
        try {
            input.open().use { source ->
                fileOperations.openOutput(partial).buffered(BUFFER_SIZE).use { target ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        target.write(buffer, 0, count)
                        digest.update(buffer, 0, count)
                        byteSize += count
                    }
                }
            }
        } catch (error: CancellationException) {
            cleanupDiagnostic(partial, "临时文件")?.let { error.addSuppressed(IOException(it)) }
            throw error
        } catch (error: IOException) {
            return failedWithCleanup("读取输入失败: ${detail(error)}", partial, "临时文件")
        } catch (error: SecurityException) {
            return failedWithCleanup("读取输入失败: ${detail(error)}", partial, "临时文件")
        } catch (error: RuntimeException) {
            return failedWithCleanup("读取输入失败: ${detail(error)}", partial, "临时文件")
        }

        val dimensions = try {
            imageBoundsProbe.probe(partial)
        } catch (error: CancellationException) {
            cleanupDiagnostic(partial, "临时文件")?.let { error.addSuppressed(IOException(it)) }
            throw error
        } catch (error: IOException) {
            return failedWithCleanup("图片校验失败: ${detail(error)}", partial, "临时文件")
        } catch (error: RuntimeException) {
            return failedWithCleanup("图片校验失败: ${detail(error)}", partial, "临时文件")
        }
        if (dimensions == null) {
            return failedWithCleanup("图片校验失败: 无法读取有效尺寸", partial, "临时文件")
        }

        val sha256 = digest.digest().toHex()
        val lock = commitLock()
        lock.lock()
        return try {
            commitImport(input, extension, partial, sha256, byteSize, dimensions)
        } finally {
            lock.unlock()
        }
    }

    override fun open(asset: EvidenceAssetEntity): InputStream {
        if (asset.status != EvidenceAssetStatus.AVAILABLE) {
            throw FileNotFoundException("证据资源不可用: ${asset.assetId} (${asset.status})")
        }
        val file = resolveControlledPath(asset)
        if (!fileOperations.isRegularFile(file)) {
            throw FileNotFoundException("证据原图不存在: ${file.absolutePath}")
        }
        return fileOperations.openInput(file)
    }

    /** Exposes one validated private original for a short-lived read-only grant. */
    fun fileForExternalRead(asset: EvidenceAssetEntity): File {
        require(asset.status == EvidenceAssetStatus.AVAILABLE) { "非 AVAILABLE 资源不应提供原图" }
        val file = resolveControlledPath(asset)
        if (!fileOperations.isRegularFile(file)) {
            throw FileNotFoundException("证据原图不存在: ${file.absolutePath}")
        }
        return file
    }

    /** 仅向完整备份暴露经过受控路径与普通文件校验的原图。 */
    fun fileForBackup(asset: EvidenceAssetEntity): File = fileForExternalRead(asset)

    /** 只读取当前 active generation 的受控原图，不遍历历史 generation 或 rollback 快照。 */
    fun activeOriginalByteSize(asset: EvidenceAssetEntity): Long {
        if (asset.status != EvidenceAssetStatus.AVAILABLE) return 0L
        val file = resolveControlledPath(asset)
        return if (fileOperations.isRegularFile(file)) file.length().coerceAtLeast(0L) else 0L
    }

    override suspend fun discardIfUnreferenced(assetId: String): Boolean {
        val lock = commitLock()
        lock.lock()
        return try {
            val asset = dao.findById(assetId) ?: return false
            if (asset.status != EvidenceAssetStatus.AVAILABLE) return false
            if (dao.deleteIfUnreferenced(assetId) == 0) return false
            val file = resolveControlledPath(asset)
            try {
                fileOperations.deleteIfExists(file)
                true
            } catch (error: Exception) {
                val restored = dao.insertIgnore(asset) != -1L || dao.findById(assetId) != null
                if (!restored) {
                    throw IOException("丢弃未引用证据失败，且无法恢复索引 ${file.absolutePath}: ${detail(error)}", error)
                }
                throw IOException("丢弃未引用证据失败，已恢复索引 ${file.absolutePath}: ${detail(error)}", error)
            }
        } finally {
            lock.unlock()
        }
    }

    suspend fun clearConfirmed(assetId: String): EvidenceAssetEntity {
        return clearConfirmedWithOutcome(assetId).asset
    }

    /**
     * 返回清理完成后的稳定结果。恢复副本删不掉时，受控原图已删除且状态已落库，
     * 所以仍然是成功；残留只在当前 active generation 中等待下次安全重试。
     */
    suspend fun clearConfirmedWithOutcome(assetId: String): EvidenceClearCompleted {
        val lock = commitLock()
        lock.lock()
        return try {
            clearConfirmedLocked(assetId)
        } finally {
            lock.unlock()
        }
    }

    /** 只检查当前 active generation/originals 目录，不扫描 rollback generation。 */
    fun residualCleanupSummary(): EvidenceResidualCleanupSummary {
        val files = residualCleanupFiles()
        return EvidenceResidualCleanupSummary(
            count = files.size.toLong(),
            bytes = files.sumOf { it.length().coerceAtLeast(0L) }
        )
    }

    /** 残留不是用户证据；按固定文件名模式在后续刷新或清理时安全重试。 */
    suspend fun retryResidualCleanup(): EvidenceResidualCleanupSummary {
        val lock = commitLock()
        lock.lock()
        return try {
            residualCleanupFiles().sortedBy { it.name }.forEach { residual ->
                try {
                    fileOperations.deleteIfExists(residual)
                } catch (_: IOException) {
                    // 下次刷新再试；不影响账本、裁决或已清理状态。
                } catch (_: SecurityException) {
                    // 下次刷新再试；不影响账本、裁决或已清理状态。
                }
            }
            residualCleanupSummary()
        } finally {
            lock.unlock()
        }
    }

    private suspend fun commitImport(
        input: EvidenceInput,
        extension: String,
        partial: File,
        sha256: String,
        byteSize: Long,
        dimensions: ImageDimensions
    ): EvidenceImportResult {
        val existing = try {
            dao.findByHash(sha256)
        } catch (error: CancellationException) {
            cleanupDiagnostic(partial, "临时文件")?.let { error.addSuppressed(IOException(it)) }
            throw error
        } catch (error: RuntimeException) {
            return failedWithCleanup("数据库查询失败: ${detail(error)}", partial, "临时文件")
        }
        if (existing != null) {
            val cleanupFailure = cleanupDiagnostic(partial, "临时文件")
            if (cleanupFailure != null) return EvidenceImportResult.Failed(cleanupFailure)
            return reusableResult(existing)
        }

        val relativePath = "$ORIGINALS_DIRECTORY/$sha256.$extension"
        val finalFile = generationStore.resolve(relativePath)
        val finalAlreadyLanded = try {
            fileOperations.isRegularFile(finalFile)
        } catch (error: RuntimeException) {
            return failedWithCleanup(
                "检查正式文件失败 ${finalFile.absolutePath}: ${detail(error)}",
                partial,
                "临时文件"
            )
        }
        if (finalAlreadyLanded) {
            val actualHash = hashFile(finalFile)
                ?: return failedWithCleanup(
                    "无法校验已落盘正式文件: ${finalFile.absolutePath}",
                    partial,
                    "临时文件"
                )
            if (actualHash != sha256) {
                return failedWithCleanup(
                    "已落盘正式文件哈希不一致: ${finalFile.absolutePath}",
                    partial,
                    "临时文件"
                )
            }
            val cleanupFailure = cleanupDiagnostic(partial, "临时文件")
            if (cleanupFailure != null) return EvidenceImportResult.Failed(cleanupFailure)
        } else {
            try {
                fileOperations.atomicMove(partial, finalFile)
            } catch (error: FileAlreadyExistsException) {
                val actualHash = hashFile(finalFile)
                if (actualHash != sha256) {
                    return failedWithCleanup(
                        "并发落盘文件无法复用 ${finalFile.absolutePath}: 哈希校验失败",
                        partial,
                        "临时文件"
                    )
                }
                val cleanupFailure = cleanupDiagnostic(partial, "临时文件")
                if (cleanupFailure != null) return EvidenceImportResult.Failed(cleanupFailure)
            } catch (error: IOException) {
                return failedWithCleanup(
                    "原子移动失败 ${partial.absolutePath} -> ${finalFile.absolutePath}: ${detail(error)}",
                    partial,
                    "临时文件"
                )
            } catch (error: SecurityException) {
                return failedWithCleanup(
                    "原子移动失败 ${partial.absolutePath} -> ${finalFile.absolutePath}: ${detail(error)}",
                    partial,
                    "临时文件"
                )
            }
        }

        val timestamp = now()
        val asset = EvidenceAssetEntity(
            assetId = sha256,
            sha256 = sha256,
            relativePath = relativePath,
            mimeType = input.mimeType,
            extension = extension,
            byteSize = byteSize,
            width = dimensions.width,
            height = dimensions.height,
            source = input.source,
            status = EvidenceAssetStatus.AVAILABLE,
            createdAt = input.capturedAt,
            updatedAt = timestamp
        )
        val insertResult = try {
            dao.insertIgnore(asset)
        } catch (error: CancellationException) {
            throw error
        } catch (error: RuntimeException) {
            return resolveUncertainInsert(asset, finalFile, error)
        }
        if (insertResult == -1L) {
            val racedAsset = try {
                dao.findByHash(sha256)
            } catch (error: CancellationException) {
                throw error
            } catch (error: RuntimeException) {
                return EvidenceImportResult.Failed(
                    "数据库写入冲突后查询失败，正式文件保留以便重试 ${finalFile.absolutePath}: ${detail(error)}"
                )
            }
            return if (racedAsset != null) {
                reusableResult(racedAsset)
            } else {
                EvidenceImportResult.Failed(
                    "数据库写入冲突但索引尚不可见，正式文件保留以便重试: ${finalFile.absolutePath}"
                )
            }
        }

        val reopenFailure = verifyReadable(asset)
        if (reopenFailure == null) return EvidenceImportResult.Stored(asset, reused = false)

        val failedAsset = asset.copy(
            status = EvidenceAssetStatus.WRITE_FAILED,
            statusReason = reopenFailure,
            updatedAt = now()
        )
        val statusFailure = try {
            dao.update(failedAsset)
            null
        } catch (error: CancellationException) {
            throw error
        } catch (error: RuntimeException) {
            "；数据库失败状态更新失败: ${detail(error)}"
        }
        return EvidenceImportResult.Failed(reopenFailure + statusFailure.orEmpty())
    }

    private suspend fun resolveUncertainInsert(
        attempted: EvidenceAssetEntity,
        finalFile: File,
        insertError: RuntimeException
    ): EvidenceImportResult {
        val committed = try {
            dao.findByHash(requireNotNull(attempted.sha256) { "可用资源缺少 SHA-256" })
        } catch (error: CancellationException) {
            throw error
        } catch (queryError: RuntimeException) {
            return EvidenceImportResult.Failed(
                "数据库写入结果不确定，正式文件保留以便重试 ${finalFile.absolutePath}: " +
                    "${detail(insertError)}；提交结果查询失败: ${detail(queryError)}"
            )
        }
        return if (committed != null) {
            reusableResult(committed)
        } else {
            EvidenceImportResult.Failed(
                "数据库写入失败，正式文件保留以便重试 ${finalFile.absolutePath}: ${detail(insertError)}"
            )
        }
    }

    private fun reusableResult(asset: EvidenceAssetEntity): EvidenceImportResult {
        if (asset.status != EvidenceAssetStatus.AVAILABLE) {
            return EvidenceImportResult.Failed(
                "重复资源不可复用: ${asset.assetId} 状态为 ${asset.status}"
            )
        }
        val validationFailure = try {
            verifyReadable(asset)
        } catch (error: IllegalArgumentException) {
            "资源路径校验失败: ${error.message}"
        }
        return if (validationFailure == null) {
            EvidenceImportResult.Stored(asset, reused = true)
        } else {
            EvidenceImportResult.Failed(validationFailure)
        }
    }

    private fun verifyReadable(asset: EvidenceAssetEntity): String? {
        val file = resolveControlledPath(asset)
        return try {
            if (!fileOperations.isRegularFile(file)) {
                "私有原图重新打开失败: 文件不存在 ${file.absolutePath}"
            } else {
                fileOperations.openInput(file).use { stream ->
                    if (stream.read() < 0) {
                        "私有原图重新打开失败: 文件为空 ${file.absolutePath}"
                    } else {
                        null
                    }
                }
            }
        } catch (error: IOException) {
            "私有原图重新打开失败 ${file.absolutePath}: ${detail(error)}"
        } catch (error: SecurityException) {
            "私有原图重新打开失败 ${file.absolutePath}: ${detail(error)}"
        } catch (error: RuntimeException) {
            "私有原图重新打开失败 ${file.absolutePath}: ${detail(error)}"
        }
    }

    private suspend fun clearConfirmedLocked(assetId: String): EvidenceClearCompleted {
        val asset = try {
            dao.findById(assetId)
        } catch (error: CancellationException) {
            throw error
        } catch (error: RuntimeException) {
            throw IOException("查询证据资源失败 $assetId: ${detail(error)}", error)
        } ?: throw FileNotFoundException("找不到证据资源: $assetId")
        val file = try {
            resolveControlledPath(asset)
        } catch (error: IllegalArgumentException) {
            throw IOException("证据路径校验失败 $assetId: ${error.message}", error)
        }
        if (!fileOperations.isRegularFile(file)) {
            throw FileNotFoundException("删除证据原图失败，文件不存在: ${file.absolutePath}")
        }

        val parent = file.parentFile
            ?: throw IOException("证据原图没有父目录: ${file.absolutePath}")
        val staged = parent.resolve(".${requireNotNull(asset.sha256)}.${UUID.randomUUID()}.clearing.partial")
        val recovery = parent.resolve(".${requireNotNull(asset.sha256)}.${UUID.randomUUID()}.recovery.partial")
        try {
            fileOperations.atomicMove(file, staged)
        } catch (error: IOException) {
            throw IOException(
                "删除证据原图失败，无法暂存 ${asset.relativePath} (${file.absolutePath}): ${detail(error)}",
                error
            )
        } catch (error: SecurityException) {
            throw IOException(
                "删除证据原图失败，无法暂存 ${asset.relativePath} (${file.absolutePath}): ${detail(error)}",
                error
            )
        }

        try {
            copyFile(staged, recovery)
            if (!fileOperations.isRegularFile(recovery)) {
                throw IOException("恢复副本未落盘: ${recovery.absolutePath}")
            }
            if (!fileOperations.deleteIfExists(staged) || fileOperations.isRegularFile(staged)) {
                throw IOException("暂存原图删除失败: ${staged.absolutePath}")
            }
        } catch (error: CancellationException) {
            restoreStagedFile(staged, file, assetId, error)
            cleanupDiagnostic(recovery, "恢复副本")?.let { error.addSuppressed(IOException(it)) }
            throw error
        } catch (error: Exception) {
            val restoreFailure = restoreStagedFile(staged, file, assetId, error)
            cleanupDiagnostic(recovery, "恢复副本")
            val message = if (restoreFailure == null) {
                "暂存原图删除失败，原图已恢复 $assetId: ${detail(error)}"
            } else {
                "暂存原图删除失败，且原图恢复失败 $assetId: ${detail(error)}；$restoreFailure"
            }
            throw IOException(message, error)
        }

        val updated = asset.copy(
            status = EvidenceAssetStatus.USER_CLEARED,
            statusReason = "用户主动清理",
            updatedAt = now()
        )
        try {
            dao.update(updated)
        } catch (error: CancellationException) {
            restoreStagedFile(recovery, file, assetId, error)
            throw error
        } catch (error: RuntimeException) {
            val restoreFailure = restoreStagedFile(recovery, file, assetId, error)
            val message = if (restoreFailure == null) {
                "数据库状态更新失败，原图已恢复 $assetId: ${detail(error)}"
            } else {
                "数据库状态更新失败，且原图恢复失败 $assetId: ${detail(error)}；$restoreFailure"
            }
            throw IOException(message, error)
        }

        try {
            if (!fileOperations.deleteIfExists(recovery) || fileOperations.isRegularFile(recovery)) {
                throw IOException("恢复副本删除失败: ${recovery.absolutePath}")
            }
        } catch (error: IOException) {
            return EvidenceClearCompleted(
                asset = updated,
                cleanupWarning = "已清理原图，残留清理待重试。",
                residualCleanupPendingBytes = recovery.length().coerceAtLeast(0L)
            )
        } catch (error: SecurityException) {
            return EvidenceClearCompleted(
                asset = updated,
                cleanupWarning = "已清理原图，残留清理待重试。",
                residualCleanupPendingBytes = recovery.length().coerceAtLeast(0L)
            )
        }
        return EvidenceClearCompleted(updated)
    }

    private fun copyFile(source: File, target: File) {
        fileOperations.openInput(source).use { input ->
            fileOperations.openOutput(target).buffered(BUFFER_SIZE).use { output ->
                input.copyTo(output, BUFFER_SIZE)
            }
        }
    }

    private fun residualCleanupFiles(): List<File> {
        val originals = generationStore.activeRoot().resolve(ORIGINALS_DIRECTORY)
        return originals.listFiles()
            .orEmpty()
            .filter { file -> file.isFile && RESIDUAL_RECOVERY_FILE.matches(file.name) }
    }

    private fun restoreStagedFile(
        staged: File,
        original: File,
        assetId: String,
        cause: Throwable
    ): String? {
        return try {
            fileOperations.atomicMove(staged, original)
            null
        } catch (rollbackError: IOException) {
            val message =
                "原图恢复失败 $assetId: ${staged.absolutePath} -> ${original.absolutePath}: ${detail(rollbackError)}"
            cause.addSuppressed(IOException(message, rollbackError))
            message
        } catch (rollbackError: SecurityException) {
            val message =
                "原图恢复失败 $assetId: ${staged.absolutePath} -> ${original.absolutePath}: ${detail(rollbackError)}"
            cause.addSuppressed(IOException(message, rollbackError))
            message
        } catch (rollbackError: RuntimeException) {
            val message =
                "原图恢复失败 $assetId: ${staged.absolutePath} -> ${original.absolutePath}: ${detail(rollbackError)}"
            cause.addSuppressed(
                IOException(message, rollbackError)
            )
            message
        }
    }

    private fun hashFile(file: File): String? {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            fileOperations.openInput(file).use { input ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (count > 0) digest.update(buffer, 0, count)
                }
            }
            digest.digest().toHex()
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun resolveControlledPath(asset: EvidenceAssetEntity): File {
        val sha256 = requireNotNull(asset.sha256) { "资源缺少 SHA-256: ${asset.assetId}" }
        val expectedPath = "$ORIGINALS_DIRECTORY/$sha256.${asset.extension}"
        require(sha256.matches(SHA_256_PATTERN)) { "非法 SHA-256: $sha256" }
        require(asset.extension in CONTROLLED_EXTENSIONS) { "非法扩展名: ${asset.extension}" }
        require(asset.relativePath == expectedPath) { "非法证据相对路径: ${asset.relativePath}" }
        return generationStore.resolve(expectedPath)
    }

    private fun extensionFor(mimeType: String): String? =
        MIME_EXTENSIONS[mimeType.lowercase(Locale.ROOT)]

    private fun failedWithCleanup(reason: String, file: File, label: String): EvidenceImportResult.Failed {
        val cleanupFailure = cleanupDiagnostic(file, label)
        return EvidenceImportResult.Failed(reason + cleanupFailure?.let { "；$it" }.orEmpty())
    }

    private fun cleanupDiagnostic(file: File, label: String): String? {
        return try {
            fileOperations.deleteIfExists(file)
            null
        } catch (error: IOException) {
            "${label}清理失败 ${file.absolutePath}: ${detail(error)}"
        } catch (error: SecurityException) {
            "${label}清理失败 ${file.absolutePath}: ${detail(error)}"
        }
    }

    private fun commitLock(): Mutex {
        val key = root.toPath().toAbsolutePath().normalize().toString()
        return COMMIT_LOCKS.computeIfAbsent(key) { Mutex() }
    }

    private fun detail(error: Throwable): String =
        error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private companion object {
        const val ORIGINALS_DIRECTORY = "originals"
        const val BUFFER_SIZE = 32 * 1024

        val RESIDUAL_RECOVERY_FILE = Regex("\\.[0-9a-f]{64}\\.[A-Za-z0-9-]+\\.recovery\\.partial")

        val COMMIT_LOCKS = ConcurrentHashMap<String, Mutex>()
        val SHA_256_PATTERN = Regex("[0-9a-f]{64}")
        val MIME_EXTENSIONS = mapOf(
            "image/png" to "png",
            "image/jpeg" to "jpg",
            "image/webp" to "webp",
            "image/gif" to "gif",
            "image/heic" to "heic",
            "image/heif" to "heif"
        )
        val CONTROLLED_EXTENSIONS = MIME_EXTENSIONS.values.toSet()
    }
}
