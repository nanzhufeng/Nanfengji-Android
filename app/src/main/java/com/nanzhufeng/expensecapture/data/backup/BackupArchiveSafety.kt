package com.nanzhufeng.expensecapture.data.backup

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/** 备份格式检测和旧版归档解析共用的 ZIP 安全边界。 */
object BackupArchiveSafety {
    const val MAX_FULL_MANIFEST_BYTES = 16L * 1024 * 1024
    const val MAX_LEGACY_MANIFEST_BYTES = 128L * 1024
    const val BUFFER_SIZE = 64 * 1024

    /** 流式扫描全部条目并仅保留调用方指定的内容。 */
    fun readSelectedEntries(
        input: InputStream,
        limits: ArchiveSafetyLimits,
        retainedPaths: Set<String>,
        retainedPathLimits: Map<String, Long> = emptyMap()
    ): Map<String, ByteArray> {
        val entries = linkedMapOf<String, ByteArray>()
        forEachSelectedEntry(input, limits, retainedPaths, retainedPathLimits) { path, bytes ->
            entries[path] = bytes
        }
        return entries
    }

    fun forEachSelectedEntry(
        input: InputStream,
        limits: ArchiveSafetyLimits,
        retainedPaths: Set<String>,
        retainedPathLimits: Map<String, Long> = emptyMap(),
        consume: (String, ByteArray) -> Unit
    ) {
        val names = mutableSetOf<String>()
        var entryCount = 0
        var totalBytes = 0L

        ZipInputStream(BufferedInputStream(input)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(!entry.isDirectory) { "ZIP 不允许目录条目：${entry.name}" }
                requireSafePath(entry.name)
                require(names.add(entry.name)) { "ZIP 存在重复条目：${entry.name}" }
                require(++entryCount <= limits.maxEntries) { "ZIP 条目数超过上限" }

                val retained = entry.name in retainedPaths
                val buffer = if (retained) ByteArrayOutputStream() else null
                val retainedLimit = retainedPathLimits[entry.name] ?: limits.maxEntryBytes
                require(retainedLimit in 1..limits.maxEntryBytes) { "保留条目上限非法：${entry.name}" }
                val scratch = ByteArray(BUFFER_SIZE)
                var entryBytes = 0L
                while (true) {
                    val count = zip.read(scratch)
                    if (count < 0) break
                    entryBytes = Math.addExact(entryBytes, count.toLong())
                    totalBytes = Math.addExact(totalBytes, count.toLong())
                    require(entryBytes <= limits.maxEntryBytes) { "ZIP 单项大小超过上限：${entry.name}" }
                    require(totalBytes <= limits.maxTotalBytes) { "ZIP 总解压大小超过上限" }
                    if (buffer != null) {
                        require(entryBytes <= retainedLimit) { "保留条目大小超过上限：${entry.name}" }
                        buffer.write(scratch, 0, count)
                    }
                }
                if (buffer != null) consume(entry.name, buffer.toByteArray())
            }
        }
    }

    fun requireSafePath(path: String) {
        require(path.isNotBlank() && !path.startsWith('/') && !path.startsWith('\\')) { "ZIP 包含绝对路径" }
        require('\\' !in path) { "ZIP 条目禁止反斜杠：$path" }
        require(!Regex("^[A-Za-z]:").containsMatchIn(path)) { "ZIP 包含绝对路径：$path" }
        require(path.split('/').none { it == "." || it == ".." || it.isEmpty() }) { "ZIP 路径穿越：$path" }
    }
}
