package com.nanzhufeng.expensecapture.data.evidence

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** 同步持久化活动 generation；null 代表兼容历史的 files/evidence/originals。 */
interface EvidenceGenerationPointerStore {
    fun read(): String?
    fun replace(generationId: String?): Boolean
}

class FileEvidenceGenerationPointerStore(private val file: File) : EvidenceGenerationPointerStore {
    override fun read(): String? {
        if (!file.exists()) return null
        val value = file.readText(Charsets.UTF_8).trim()
        require(value.matches(GENERATION_ID)) { "活动证据 generation 非法: ${file.absolutePath}" }
        return value
    }

    override fun replace(generationId: String?): Boolean {
        if (generationId == null) return !file.exists() || file.delete()
        return try {
            require(generationId.matches(GENERATION_ID)) { "generation ID 非法" }
            file.parentFile?.let { parent -> if (!parent.exists() && !parent.mkdirs()) return false }
            val temporary = File(requireNotNull(file.parentFile), ".${file.name}.tmp")
            FileOutputStream(temporary).use { output ->
                output.write(generationId.toByteArray(Charsets.UTF_8))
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

    private companion object {
        val GENERATION_ID = Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,127}")
    }
}

/**
 * 所有证据路径通过该对象解释：无指针时保持 legacy 平铺目录；有指针时读取新 generation。
 * Entity relativePath 始终保持 originals/<sha>.<ext>，不把 generation 泄漏进 Room。
 */
class EvidenceGenerationStore(
    private val evidenceRoot: File,
    private val pointerStore: EvidenceGenerationPointerStore = FileEvidenceGenerationPointerStore(
        evidenceRoot.resolve("active-generation")
    )
) {
    fun activeGeneration(): String? = pointerStore.read()

    fun activate(generationId: String?): Boolean = pointerStore.replace(generationId)

    fun generationDirectory(generationId: String): File {
        require(generationId.matches(GENERATION_ID)) { "generation ID 非法" }
        return evidenceRoot.resolve("generations").resolve(generationId)
    }

    fun activeRoot(): File = activeGeneration()?.let(::generationDirectory) ?: evidenceRoot

    fun resolve(relativePath: String): File {
        require(relativePath.matches(CONTROLLED_RELATIVE_PATH)) { "非法证据相对路径: $relativePath" }
        return activeRoot().resolve(relativePath)
    }

    fun removeGeneration(generationId: String): Boolean {
        require(activeGeneration() != generationId) { "不能删除当前活动证据 generation" }
        val directory = generationDirectory(generationId)
        return !directory.exists() || directory.deleteRecursively()
    }

    private companion object {
        val GENERATION_ID = Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,127}")
        val CONTROLLED_RELATIVE_PATH = Regex("originals/[0-9a-f]{64}\\.(png|jpg|webp|gif|heic|heif)")
    }
}
