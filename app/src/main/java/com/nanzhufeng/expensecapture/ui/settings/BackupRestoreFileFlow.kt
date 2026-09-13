package com.nanzhufeng.expensecapture.ui.settings

import java.time.LocalDateTime
import com.nanzhufeng.expensecapture.data.importexport.NanfengjiFileName
import java.io.Closeable
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import com.nanzhufeng.expensecapture.data.backup.BackupFormat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

const val FULL_BACKUP_DOCUMENT_MIME = "application/zip"

internal fun tableImportMimeTypes(): Array<String> = arrayOf(
    "text/*",
    "text/csv",
    "text/comma-separated-values",
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
)

enum class BackupInputRoute { FULL, LEGACY, PASSWORD, UNSUPPORTED }

internal fun backupInputRoute(format: BackupFormat): BackupInputRoute = when (format) {
    BackupFormat.FULL_V1,
    BackupFormat.FULL_V2,
    BackupFormat.FULL_V3,
    BackupFormat.FULL_V4,
    BackupFormat.PASSWORD_PROTECTED_FULL_BACKUP -> BackupInputRoute.FULL
    BackupFormat.LEGACY_PORTABLE_V2,
    BackupFormat.LEGACY_PORTABLE_V3,
    BackupFormat.LEGACY_PORTABLE_V4 -> BackupInputRoute.LEGACY
    BackupFormat.ENCRYPTED_UNVERIFIED_ARCHIVE -> BackupInputRoute.PASSWORD
    BackupFormat.UNSUPPORTED -> BackupInputRoute.UNSUPPORTED
}

internal fun fullBackupDocumentName(time: LocalDateTime): String =
    NanfengjiFileName.fullBackup(time)

/** 导出请求是密码开关和密码内容的唯一交界；关闭开关时绝不携带旧密码。 */
class BackupExportRequest(passwordEnabled: Boolean, password: String) {
    private var chars: CharArray? = password.takeIf { passwordEnabled && it.isNotBlank() }?.toCharArray()
    val isCleared: Boolean get() = chars == null

    fun takePassword(): CharArray? = chars?.also { chars = null }

    fun clear() {
        chars?.fill('\u0000')
        chars = null
    }
}

/**
 * 把预检结果与当前所选文件绑定。过期任务即使在取消后才返回，也必须自行关闭新建暂存包。
 */
data class RestoreStageSessionBegin<T : Closeable>(
    val token: Long,
    val stagesToClose: List<T>
)

data class RestoreStageSessionAccept<T : Closeable>(
    val accepted: Boolean,
    val stagesToClose: List<T>
)

/** 关闭失败不携带文件路径，避免向用户界面暴露私有暂存位置。 */
data class StageCleanupResult(val warning: String? = null)

const val STAGED_BACKUP_CLEANUP_WARNING = "临时恢复文件清理未完成。"

/**
 * 清理完整备份暂存目录的唯一入口。
 * 即使调用者已取消，也必须在 IO 线程完成清理；IOException 仅转为稳定警告，不覆盖原业务结果。
 */
suspend fun closeStagesOnIo(
    stages: Iterable<Closeable>,
    dispatcher: CoroutineDispatcher = Dispatchers.IO
): StageCleanupResult = withContext(NonCancellable + dispatcher) {
    var failed = false
    stages.forEach { stage ->
        try {
            stage.close()
        } catch (_: IOException) {
            failed = true
        }
    }
    StageCleanupResult(if (failed) STAGED_BACKUP_CLEANUP_WARNING else null)
}

class RestoreStageSession<T : Closeable> {
    private var generation = 0L
    private var staged: T? = null

    @Synchronized
    fun begin(): RestoreStageSessionBegin<T> {
        generation += 1
        return RestoreStageSessionBegin(generation, detachCurrent().asList())
    }

    @Synchronized
    fun isActive(token: Long): Boolean = token == generation

    @Synchronized
    fun accept(token: Long, next: T): RestoreStageSessionAccept<T> {
        if (token != generation) {
            return RestoreStageSessionAccept(false, listOf(next))
        }
        val previous = detachCurrent()
        staged = next
        return RestoreStageSessionAccept(true, previous.asList())
    }

    @Synchronized
    fun current(token: Long): T? = if (token == generation) staged else null

    @Synchronized
    fun release(token: Long): T? = if (token == generation) detachCurrent() else null

    @Synchronized
    fun cancel(token: Long): List<T> = if (token == generation) {
        generation += 1
        detachCurrent().asList()
    } else emptyList()

    @Synchronized
    fun end(): List<T> {
        generation += 1
        return detachCurrent().asList()
    }

    private fun detachCurrent(): T? = staged.also { staged = null }

    private fun T?.asList(): List<T> = if (this == null) emptyList() else listOf(this)
}

/**
 * IO 已创建暂存包但尚未回到主协程交接时的兜底所有者。
 * 外层 finally 必须把 [takeForCleanup] 的返回值交给 [closeStagesOnIo]；成功交接使用 [takeForTransfer] 清空本地引用。
 */
class OwnedStageReference<T : Closeable> {
    private val reference = AtomicReference<T?>(null)

    fun register(stage: T) {
        check(reference.compareAndSet(null, stage)) { "暂存包已被登记" }
    }

    fun takeForTransfer(): T? = reference.getAndSet(null)

    fun takeForCleanup(): T? = reference.getAndSet(null)
}
