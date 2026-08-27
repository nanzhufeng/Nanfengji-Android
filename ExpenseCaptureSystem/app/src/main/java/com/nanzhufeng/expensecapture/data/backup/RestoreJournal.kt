package com.nanzhufeng.expensecapture.data.backup

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** 恢复日志只保存恢复边界；实际回滚快照由 RestoreStore 放在 App 私有目录。 */
enum class RestorePhase {
    STAGED,
    SNAPSHOT_READY,
    FILES_READY,
    DB_COMMITTED,
    SETTINGS_COMMITTED,
    COMPLETE_PENDING_RESUME,
    ROLLBACK_PENDING_RESUME,
    COMPLETE,
    ROLLING_BACK
}

data class RestoreJournal(
    val phase: RestorePhase,
    val rollbackSnapshotId: String?,
    val previousEvidenceGeneration: String?,
    val preparedEvidenceGeneration: String? = null,
    val runtimeResumeError: String? = null
)

interface RestoreJournalStore {
    fun read(): RestoreJournal?
    fun write(journal: RestoreJournal): Boolean
    fun clear(): Boolean
}

/**
 * 使用同步、原子替换的私有文件日志，避免把恢复中的状态延后到 apply()。
 * 日志内容不含密码、账本内容或旧设备 URI。
 */
class FileRestoreJournalStore(private val file: File) : RestoreJournalStore {
    override fun read(): RestoreJournal? {
        if (!file.exists()) return null
        val values = file.readLines(Charsets.UTF_8)
            .mapNotNull { line -> line.substringBefore('=', "").takeIf { it.isNotBlank() }?.let { it to line.substringAfter('=', "") } }
            .toMap()
        val phase = values["phase"]?.let { value -> runCatching { RestorePhase.valueOf(value) }.getOrNull() }
            ?: throw IOException("恢复日志阶段无效: ${file.absolutePath}")
        return RestoreJournal(
            phase = phase,
            rollbackSnapshotId = values["rollback"].orEmpty().ifBlank { null },
            previousEvidenceGeneration = values["previousGeneration"].orEmpty().ifBlank { null },
            preparedEvidenceGeneration = values["preparedGeneration"].orEmpty().ifBlank { null },
            runtimeResumeError = values["runtimeResumeError"].orEmpty().ifBlank { null }
        )
    }

    override fun write(journal: RestoreJournal): Boolean {
        val parent = file.parentFile ?: return false
        if (!parent.exists() && !parent.mkdirs()) return false
        val temporary = File(parent, ".${file.name}.tmp")
        val content = buildString {
            append("phase=").append(journal.phase.name).append('\n')
            append("rollback=").append(journal.rollbackSnapshotId.orEmpty()).append('\n')
            append("previousGeneration=").append(journal.previousEvidenceGeneration.orEmpty()).append('\n')
            append("preparedGeneration=").append(journal.preparedEvidenceGeneration.orEmpty()).append('\n')
            append("runtimeResumeError=")
                .append(journal.runtimeResumeError.orEmpty().replace('\n', ' ').replace('\r', ' '))
                .append('\n')
        }
        return try {
            FileOutputStream(temporary).use { output ->
                output.write(content.toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            Files.move(
                temporary.toPath(), file.toPath(),
                StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING
            )
            true
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    override fun clear(): Boolean = !file.exists() || file.delete()
}
