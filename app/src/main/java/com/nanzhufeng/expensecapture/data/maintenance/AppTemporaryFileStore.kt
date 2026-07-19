package com.nanzhufeng.expensecapture.data.maintenance

import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.ConcurrentHashMap

/** App 明确拥有的短生命周期文件；绝不枚举或清理整个 cacheDir。 */
enum class TemporaryPurpose(val directoryName: String) {
    FULL_BACKUP("full-backup"),
    FULL_BACKUP_INSPECTION("full-backup-inspection"),
    FULL_RESTORE("full-restore"),
    BACKUP_FORMAT("backup-format"),
    PORTABLE_ARCHIVE("portable-archive")
}

data class TemporaryStorageSummary(
    val itemCount: Int,
    val totalBytes: Long,
    val oldestModifiedAtMillis: Long?
)

data class TemporaryCleanupResult(
    val deletedItemCount: Int = 0,
    val releasedBytes: Long = 0,
    val failedItemCount: Int = 0,
    val residualItemCount: Int = 0,
    val skippedActiveItemCount: Int = 0
) {
    val isFullyClean: Boolean get() = failedItemCount == 0 && residualItemCount == 0

    operator fun plus(other: TemporaryCleanupResult) = TemporaryCleanupResult(
        deletedItemCount = deletedItemCount + other.deletedItemCount,
        releasedBytes = releasedBytes + other.releasedBytes,
        failedItemCount = failedItemCount + other.failedItemCount,
        residualItemCount = residualItemCount + other.residualItemCount,
        skippedActiveItemCount = skippedActiveItemCount + other.skippedActiveItemCount
    )
}

data class TemporaryUseResult<T>(
    val value: T,
    val cleanup: TemporaryCleanupResult
)

class TemporaryFileLease internal constructor(
    val file: File,
    private val closeAction: (File) -> TemporaryCleanupResult
) {
    @Volatile
    private var closed = false

    fun close(): TemporaryCleanupResult = synchronized(this) {
        if (closed) return@synchronized TemporaryCleanupResult()
        closed = true
        closeAction(file)
    }
}

/**
 * 临时文件生命周期的唯一所有者。
 *
 * 所有可删除对象都必须是指定 purpose 目录的直接子项；目录内内容只由该对象自己拥有。
 */
class AppTemporaryFileStore internal constructor(
    private val cacheRoot: File,
    private val clock: () -> Long = System::currentTimeMillis,
    private val deleteOwnedObject: (File) -> Boolean = ::deleteTreeWithoutFollowingLinks
) {
    private val ownedRoot = cacheRoot.resolve(OWNED_DIRECTORY_NAME)
    private val activePaths = ConcurrentHashMap.newKeySet<String>()

    fun createFile(purpose: TemporaryPurpose, prefix: String, suffix: String): TemporaryFileLease {
        requireSafeName(prefix, "前缀")
        requireSafeName(suffix, "后缀")
        val directory = purposeDirectory(purpose)
        val file = File.createTempFile(prefix, suffix, directory)
        return register(file)
    }

    fun createDirectory(purpose: TemporaryPurpose, prefix: String): TemporaryFileLease {
        requireSafeName(prefix, "前缀")
        val directory = purposeDirectory(purpose)
        val target = File(directory, "$prefix${java.util.UUID.randomUUID()}")
        check(target.mkdir()) { "无法创建 App 临时目录" }
        return register(target)
    }

    fun <T> withTemporaryFile(
        purpose: TemporaryPurpose,
        prefix: String,
        suffix: String,
        block: (File) -> T
    ): TemporaryUseResult<T> {
        val lease = createFile(purpose, prefix, suffix)
        var closed = false
        try {
            val value = block(lease.file)
            val cleanup = lease.close()
            closed = true
            return TemporaryUseResult(value, cleanup)
        } finally {
            if (!closed) lease.close()
        }
    }

    fun <T> withTemporaryDirectory(
        purpose: TemporaryPurpose,
        prefix: String,
        block: (File) -> T
    ): TemporaryUseResult<T> {
        val lease = createDirectory(purpose, prefix)
        var closed = false
        try {
            val value = block(lease.file)
            val cleanup = lease.close()
            closed = true
            return TemporaryUseResult(value, cleanup)
        } finally {
            if (!closed) lease.close()
        }
    }

    fun summary(): TemporaryStorageSummary {
        val items = ownedItems()
        return TemporaryStorageSummary(
            itemCount = items.size,
            totalBytes = items.fold(0L) { total, item -> saturatingAdd(total, ownedByteSize(item)) },
            oldestModifiedAtMillis = items.map(File::lastModified).filter { it >= 0L }.minOrNull()
        )
    }

    /** 进程中断后的保守兜底；只处理超过 24 小时且不在活动租约中的对象。 */
    fun cleanupStale(nowMillis: Long = clock()): TemporaryCleanupResult = cleanupItems { item ->
        val modifiedAt = item.lastModified()
        modifiedAt in 0..nowMillis && nowMillis - modifiedAt >= STALE_AFTER_MILLIS
    }

    /** 用户明确操作后的即时清理；仍不触及活动租约。 */
    fun cleanupIdleNow(): TemporaryCleanupResult = cleanupItems { true }

    private fun cleanupItems(shouldDelete: (File) -> Boolean): TemporaryCleanupResult =
        ownedItems().fold(TemporaryCleanupResult()) { result, item ->
            val path = canonicalPath(item)
            when {
                path in activePaths -> result + TemporaryCleanupResult(skippedActiveItemCount = 1)
                !shouldDelete(item) -> result
                else -> result + removeOwnedItem(item)
            }
        }

    private fun register(file: File): TemporaryFileLease {
        requireOwnedDirectChild(file)
        activePaths += canonicalPath(file)
        return TemporaryFileLease(file, ::closeLease)
    }

    private fun closeLease(file: File): TemporaryCleanupResult {
        activePaths -= canonicalPath(file)
        return removeOwnedItem(file)
    }

    private fun removeOwnedItem(file: File): TemporaryCleanupResult {
        if (!file.exists()) return TemporaryCleanupResult()
        if (!isOwnedDirectChild(file) || Files.isSymbolicLink(file.toPath())) {
            return TemporaryCleanupResult(failedItemCount = 1, residualItemCount = 1)
        }
        val bytes = ownedByteSize(file)
        val deleted = runCatching { deleteOwnedObject(file) && !file.exists() }.getOrDefault(false)
        return if (deleted) {
            TemporaryCleanupResult(deletedItemCount = 1, releasedBytes = bytes)
        } else {
            TemporaryCleanupResult(failedItemCount = 1, residualItemCount = 1)
        }
    }

    private fun purposeDirectory(purpose: TemporaryPurpose): File {
        ensureOwnedRoot()
        val directory = ownedRoot.resolve(purpose.directoryName)
        if (!directory.exists()) check(directory.mkdirs()) { "无法创建 App 临时目录" }
        require(directory.isDirectory && !Files.isSymbolicLink(directory.toPath())) { "临时目录无效" }
        requireOwnedDirectory(directory)
        return directory
    }

    private fun ownedItems(): List<File> {
        if (!ownedRoot.exists() || Files.isSymbolicLink(ownedRoot.toPath())) return emptyList()
        return TemporaryPurpose.entries.flatMap { purpose ->
            val directory = ownedRoot.resolve(purpose.directoryName)
            if (!directory.isDirectory || Files.isSymbolicLink(directory.toPath()) || !isOwnedDirectory(directory)) {
                emptyList()
            } else {
                directory.listFiles().orEmpty().filter { item ->
                    !Files.isSymbolicLink(item.toPath()) && isOwnedDirectChild(item)
                }
            }
        }
    }

    private fun ensureOwnedRoot() {
        if (!ownedRoot.exists()) check(ownedRoot.mkdirs()) { "无法创建 App 临时根目录" }
        require(ownedRoot.isDirectory && !Files.isSymbolicLink(ownedRoot.toPath())) { "App 临时根目录无效" }
        requireOwnedDirectory(ownedRoot)
    }

    private fun requireOwnedDirectChild(file: File) {
        require(isOwnedDirectChild(file)) { "临时对象必须位于 App 临时根目录" }
    }

    private fun isOwnedDirectChild(file: File): Boolean = TemporaryPurpose.entries.any { purpose ->
        val parent = ownedRoot.resolve(purpose.directoryName)
        file.parentFile?.canonicalFile == parent.canonicalFile && isOwnedDirectory(parent)
    }

    private fun requireOwnedDirectory(directory: File) {
        require(isOwnedDirectory(directory)) { "临时目录越出 App 拥有范围" }
    }

    private fun isOwnedDirectory(directory: File): Boolean = try {
        directory.canonicalFile.toPath().startsWith(ownedRoot.canonicalFile.toPath()) &&
            ownedRoot.canonicalFile.toPath().startsWith(cacheRoot.canonicalFile.toPath())
    } catch (_: IOException) {
        false
    }

    private fun canonicalPath(file: File): String = file.canonicalFile.path

    private fun requireSafeName(value: String, label: String) {
        require(value.length >= 3 && '/' !in value && '\\' !in value && ".." !in value) { "$label 不允许包含路径" }
    }

    companion object {
        const val OWNED_DIRECTORY_NAME = "nanfeng-transient"
        const val STALE_AFTER_MILLIS = 24L * 60L * 60L * 1000L
    }
}

private fun deleteTreeWithoutFollowingLinks(target: File): Boolean {
    if (!target.exists()) return true
    if (Files.isSymbolicLink(target.toPath())) return false
    return runCatching {
        Files.walkFileTree(target.toPath(), object : SimpleFileVisitor<Path>() {
            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (Files.isSymbolicLink(file)) return FileVisitResult.CONTINUE
                Files.deleteIfExists(file)
                return FileVisitResult.CONTINUE
            }

            override fun postVisitDirectory(directory: Path, error: IOException?): FileVisitResult {
                if (error != null) throw error
                Files.deleteIfExists(directory)
                return FileVisitResult.CONTINUE
            }
        })
        !target.exists()
    }.getOrDefault(false)
}

private fun ownedByteSize(target: File): Long {
    if (!target.exists() || Files.isSymbolicLink(target.toPath())) return 0L
    if (target.isFile) return target.length()
    var bytes = 0L
    runCatching {
        Files.walkFileTree(target.toPath(), object : SimpleFileVisitor<Path>() {
            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (!Files.isSymbolicLink(file)) bytes = saturatingAdd(bytes, attrs.size())
                return FileVisitResult.CONTINUE
            }
        })
    }
    return bytes
}

private fun saturatingAdd(left: Long, right: Long): Long =
    if (right > Long.MAX_VALUE - left) Long.MAX_VALUE else left + right
