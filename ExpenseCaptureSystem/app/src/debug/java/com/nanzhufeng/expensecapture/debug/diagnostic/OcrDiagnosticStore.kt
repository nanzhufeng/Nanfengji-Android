package com.nanzhufeng.expensecapture.debug.diagnostic

import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticTrace
import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticBatchTrace
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Stores replay diagnostics only in the app-private directory selected by the caller. */
class OcrDiagnosticStore(root: File) {
    private val canonicalRoot = root.canonicalFile.also { directory ->
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("Cannot create OCR diagnostic directory: $directory")
        }
        if (!directory.isDirectory) {
            throw IOException("OCR diagnostic root is not a directory: $directory")
        }
    }

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = false
    }

    fun save(trace: OcrDiagnosticTrace): File {
        val destination = fileInsideRoot("${trace.runId}.json")
        val temporary = fileInsideRoot("${trace.runId}.json.tmp")
        temporary.outputStream().bufferedWriter(StandardCharsets.UTF_8).use { writer ->
            writer.write(json.encodeToString(trace))
        }
        if (!temporary.renameTo(destination)) {
            temporary.delete()
            throw IOException("Cannot rename OCR diagnostic trace to: $destination")
        }
        return destination
    }

    fun read(file: File): OcrDiagnosticTrace =
        json.decodeFromString(fileInsideRoot(file).readText(StandardCharsets.UTF_8))

    fun save(batch: OcrDiagnosticBatchTrace): File {
        val destination = fileInsideRoot("batch-${batch.runId}.json")
        val temporary = fileInsideRoot("batch-${batch.runId}.json.tmp")
        temporary.outputStream().bufferedWriter(StandardCharsets.UTF_8).use { writer ->
            writer.write(json.encodeToString(batch))
        }
        if (!temporary.renameTo(destination)) {
            temporary.delete()
            throw IOException("Cannot rename OCR diagnostic batch to: $destination")
        }
        return destination
    }

    fun export(trace: OcrDiagnosticTrace, output: OutputStream) {
        output.writer(StandardCharsets.UTF_8).apply {
            write(json.encodeToString(trace))
            flush()
        }
    }

    fun export(batch: OcrDiagnosticBatchTrace, output: OutputStream) {
        output.writer(StandardCharsets.UTF_8).apply {
            write(json.encodeToString(batch))
            flush()
        }
    }

    private fun fileInsideRoot(name: String): File = fileInsideRoot(File(canonicalRoot, name))

    private fun fileInsideRoot(file: File): File {
        val canonical = file.canonicalFile
        if (canonical.parentFile != canonicalRoot) {
            throw IOException("OCR diagnostic file is outside private root: $file")
        }
        return canonical
    }
}
