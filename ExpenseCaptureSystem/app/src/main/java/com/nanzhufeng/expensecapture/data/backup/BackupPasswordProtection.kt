package com.nanzhufeng.expensecapture.data.backup

import net.lingala.zip4j.model.FileHeader
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod

/** 集中管理完整备份的 Zip4j AES 参数、密码生命周期与稳定错误文案。 */
internal object BackupPasswordProtection {
    const val EMPTY_PASSWORD_REASON = "备份密码不能为空"
    const val INVALID_PASSWORD_OR_ARCHIVE_REASON = "密码不正确或备份已损坏"
    const val DAMAGED_OR_UNSUPPORTED_REASON = "备份文件已损坏或格式不受支持"
    const val TEMP_CLEANUP_FAILURE_REASON = "无法清理完整备份临时资源"
    const val TEMP_CLEANUP_WARNING = "完整备份已生成，但临时文件清理失败"

    fun emptyPasswordReason(password: CharArray?): String? =
        if (password != null && password.isEmpty()) EMPTY_PASSWORD_REASON else null

    /**
     * 调用者仍拥有原数组，本方法不会覆盖它；内部副本在 Zip4j 使用结束后立即清零。
     */
    inline fun <T> usePasswordCopy(password: CharArray?, block: (CharArray?) -> T): T {
        require(password == null || password.isNotEmpty()) { EMPTY_PASSWORD_REASON }
        val internal = password?.copyOf()
        return try {
            block(internal)
        } finally {
            internal?.fill('\u0000')
        }
    }

    fun entryParameters(entryName: String, encrypted: Boolean): ZipParameters = ZipParameters().apply {
        fileNameInZip = entryName
        compressionMethod = CompressionMethod.DEFLATE
        isEncryptFiles = encrypted
        if (encrypted) {
            encryptionMethod = EncryptionMethod.AES
            aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
        }
    }

    fun isAes256(header: FileHeader): Boolean =
        header.isEncrypted &&
            header.encryptionMethod == EncryptionMethod.AES &&
            header.aesExtraDataRecord?.aesKeyStrength == AesKeyStrength.KEY_STRENGTH_256

    fun inspectionFailureReason(encrypted: Boolean, passwordProvided: Boolean): String =
        if (encrypted || passwordProvided) {
            INVALID_PASSWORD_OR_ARCHIVE_REASON
        } else {
            DAMAGED_OR_UNSUPPORTED_REASON
        }
}
