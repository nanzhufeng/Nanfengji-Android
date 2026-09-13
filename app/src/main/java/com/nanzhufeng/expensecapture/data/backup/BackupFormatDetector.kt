package com.nanzhufeng.expensecapture.data.backup

import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import com.nanzhufeng.expensecapture.data.maintenance.AppTemporaryFileStore
import com.nanzhufeng.expensecapture.data.maintenance.TemporaryFileLease
import com.nanzhufeng.expensecapture.data.maintenance.TemporaryPurpose
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Properties
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.FileHeader
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

enum class BackupFormat {
    FULL_V1,
    FULL_V2,
    FULL_V3,
    FULL_V4,
    LEGACY_PORTABLE_V2,
    LEGACY_PORTABLE_V3,
    LEGACY_PORTABLE_V4,
    PASSWORD_PROTECTED_FULL_BACKUP,
    ENCRYPTED_UNVERIFIED_ARCHIVE,
    UNSUPPORTED
}

data class BackupFormatInspection(
    val format: BackupFormat,
    val isCompleteBackup: Boolean,
    val warning: String,
    val requiresPassword: Boolean = false
)

/**
 * 仅从 ZIP 内的 manifest 判断备份格式。读取时限制条目、路径和解压大小，避免格式探测变成
 * 恶意压缩包的内存或路径攻击入口。
 */
interface BackupFormatTempOperations {
    fun createTempZip(): File
    fun deleteTempZip(file: File): Boolean
}

private object SystemBackupFormatTempOperations : BackupFormatTempOperations {
    override fun createTempZip(): File = File.createTempFile("nanfeng-backup-format-", ".zip")
    override fun deleteTempZip(file: File): Boolean = !file.exists() || file.delete()
}

/** 格式探测的临时 ZIP 适配器，不让探测器拥有第二套文件生命周期。 */
class AppBackupFormatTemporaryOperations(
    private val store: AppTemporaryFileStore
) : BackupFormatTempOperations {
    private val leases = ConcurrentHashMap<String, TemporaryFileLease>()

    override fun createTempZip(): File = store.createFile(
        purpose = TemporaryPurpose.BACKUP_FORMAT,
        prefix = "nanfeng-backup-format-",
        suffix = ".zip"
    ).also { lease -> leases[lease.file.canonicalPath] = lease }.file

    override fun deleteTempZip(file: File): Boolean =
        leases.remove(file.canonicalPath)?.close()?.isFullyClean ?: false
}

class BackupFormatDetector(
    private val limits: ArchiveSafetyLimits = ArchiveSafetyLimits(),
    private val tempOperations: BackupFormatTempOperations = SystemBackupFormatTempOperations
) {
    fun inspect(bytes: ByteArray): BackupFormatInspection = inspect(ByteArrayInputStream(bytes), password = null)

    fun inspect(bytes: ByteArray, password: CharArray?): BackupFormatInspection =
        inspect(ByteArrayInputStream(bytes), password)

    fun inspect(input: InputStream): BackupFormatInspection = inspect(input, password = null)

    fun inspect(input: InputStream, password: CharArray?): BackupFormatInspection {
        val staged = runCatching { tempOperations.createTempZip() }.getOrElse { return unsupported() }
        val result = runCatching {
            stageInput(input, staged)
            val internalPassword = password?.copyOf()
            try {
                ZipFile(staged).use { zip ->
                    val encrypted = zip.fileHeaders.any(FileHeader::isEncrypted)
                    if (encrypted) inspectEncrypted(staged, internalPassword) else FileInputStream(staged).use(::inspectUnencrypted)
                }
            } finally {
                internalPassword?.fill('\u0000')
            }
        }.getOrElse { unsupported() }
        return if (runCatching { tempOperations.deleteTempZip(staged) }.getOrDefault(false)) {
            result
        } else {
            cleanupFailure()
        }
    }

    private fun inspectUnencrypted(input: InputStream): BackupFormatInspection {
        val entries = BackupArchiveSafety.readSelectedEntries(
            input = input,
            limits = limits,
            retainedPaths = setOf(FULL_MANIFEST, LEGACY_MANIFEST),
            retainedPathLimits = mapOf(
                FULL_MANIFEST to BackupArchiveSafety.MAX_FULL_MANIFEST_BYTES,
                LEGACY_MANIFEST to BackupArchiveSafety.MAX_LEGACY_MANIFEST_BYTES
            )
        )
        val manifests = Manifests(full = entries[FULL_MANIFEST], legacy = entries[LEGACY_MANIFEST])
        return when {
            manifests.full != null && manifests.legacy == null -> inspectFull(manifests.full)
            manifests.full == null && manifests.legacy != null -> inspectLegacy(manifests.legacy)
            else -> unsupported()
        }
    }

    private fun stageInput(input: InputStream, target: File) {
        FileOutputStream(target).use { output ->
            val buffer = ByteArray(BackupArchiveSafety.BUFFER_SIZE)
            var totalBytes = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                totalBytes = Math.addExact(totalBytes, count.toLong())
                require(totalBytes <= limits.maxTotalBytes) { "ZIP 压缩文件大小超过上限" }
                output.write(buffer, 0, count)
            }
        }
    }

    private fun inspectEncrypted(stagedFile: File, password: CharArray?): BackupFormatInspection {
        if (password == null) return encryptedUnverified()
        return when (val inspection = runBlocking {
            FullBackupArchive.inspect(stagedFile, password, ArchiveSafetyLimits())
        }) {
            is FullBackupInspection.Ready -> {
                if (runCatching { inspection.staged.close() }.isSuccess) {
                    BackupFormatInspection(
                        format = BackupFormat.PASSWORD_PROTECTED_FULL_BACKUP,
                        isCompleteBackup = true,
                        warning = "密码保护的完整备份已验证",
                        requiresPassword = false
                    )
                } else {
                    encryptedUnverified()
                }
            }
            is FullBackupInspection.PasswordRequired,
            is FullBackupInspection.Rejected -> encryptedUnverified()
        }
    }

    private fun inspectFull(bytes: ByteArray): BackupFormatInspection {
        val root = Json.parseToJsonElement(bytes.toString(Charsets.UTF_8)).jsonObject
        val format = root["format"]?.jsonPrimitive?.contentOrNull
        val version = root["version"]?.jsonPrimitive?.intOrNull
        if (format != FullBackupManifest.FORMAT) return unsupported()
        val backupFormat = when (version) {
            FullBackupManifest.LEGACY_VERSION -> BackupFormat.FULL_V1
            FullBackupManifest.PREVIOUS_VERSION -> BackupFormat.FULL_V2
            3 -> BackupFormat.FULL_V3
            FullBackupManifest.VERSION -> BackupFormat.FULL_V4
            else -> return unsupported()
        }
        return BackupFormatInspection(backupFormat, isCompleteBackup = true, warning = "")
    }

    private fun inspectLegacy(bytes: ByteArray): BackupFormatInspection {
        val properties = Properties().apply { load(ByteArrayInputStream(bytes)) }
        if (properties.getProperty("format") != LEGACY_FORMAT) return unsupported()
        return when (properties.getProperty("version")) {
            "2" -> BackupFormatInspection(BackupFormat.LEGACY_PORTABLE_V2, false, LEGACY_WARNING)
            "3" -> BackupFormatInspection(BackupFormat.LEGACY_PORTABLE_V3, false, LEGACY_WARNING)
            "4" -> BackupFormatInspection(BackupFormat.LEGACY_PORTABLE_V4, false, LEGACY_WARNING)
            else -> unsupported()
        }
    }

    private fun encryptedUnverified() = BackupFormatInspection(
        format = BackupFormat.ENCRYPTED_UNVERIFIED_ARCHIVE,
        isCompleteBackup = false,
        warning = "加密归档，需密码验证格式",
        requiresPassword = true
    )

    private fun cleanupFailure() = BackupFormatInspection(
        format = BackupFormat.UNSUPPORTED,
        isCompleteBackup = false,
        warning = TEMP_CLEANUP_FAILURE_WARNING
    )

    private fun unsupported() = BackupFormatInspection(
        format = BackupFormat.UNSUPPORTED,
        isCompleteBackup = false,
        warning = "不支持或已损坏的备份文件"
    )

    private data class Manifests(val full: ByteArray?, val legacy: ByteArray?)

    companion object {
        const val TEMP_CLEANUP_FAILURE_WARNING = "无法清理备份检测临时文件"
        const val FULL_MANIFEST = "manifest.json"
        const val LEGACY_MANIFEST = "manifest.properties"
        const val FULL_FORMAT = FullBackupManifest.FORMAT
        const val FULL_VERSION = FullBackupManifest.VERSION
        const val LEGACY_FORMAT = "nanfeng-portable-ledger"
        const val LEGACY_WARNING = "不包含自定义分类、商户学习、完整配置和原始截图"
    }
}
