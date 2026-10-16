package com.nanzhufeng.expensecapture

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.nanzhufeng.expensecapture.data.export.ExportDestination
import com.nanzhufeng.expensecapture.data.export.RememberedExportDirectory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference

internal fun interface ExportFileLauncher { fun launch(fileName: String) }

/** Export-only adapter. Settings owns directory selection for every format. */
internal class RememberedExportFilePicker(
    private val activity: ComponentActivity,
    private val onResolving: () -> Unit,
    private val onFailure: (String) -> Unit,
    private val directory: RememberedExportDirectory = RememberedExportDirectory(activity),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private data class Request(val mime: String, val name: String, val result: (Uri?) -> Unit)
    private var pending: Request? = null

    fun launcher(mime: String, result: (Uri?) -> Unit) = ExportFileLauncher { name ->
        if (pending == null) {
            val request = Request(mime, name, result)
            pending = request
            resolve(request)
        }
    }

    private fun resolve(request: Request) {
        onResolving()
        activity.lifecycleScope.launch {
            val prepared = AtomicReference<String?>(null)
            try {
                val destination = withContext(ioDispatcher) {
                    directory.create(request.mime, request.name).also {
                        if (it is ExportDestination.Ready) prepared.set(it.document)
                    }
                }
                if (pending !== request) return@launch
                when (destination) {
                    is ExportDestination.Ready -> {
                        pending = null
                        request.result(Uri.parse(destination.document))
                        prepared.set(null) // Existing export operation now owns the new document.
                    }
                    is ExportDestination.ChooseDirectory -> fail(request,
                        "请先在设置的“导出保存位置”中设置或重新授权保存目录")
                }
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) { fail(request, "无法打开保存目录，请检查目录是否可用后重试")
            } finally {
                prepared.getAndSet(null)?.let { document ->
                    withContext(NonCancellable + ioDispatcher) {
                        runCatching { directory.discard(document) }.onFailure {
                            android.util.Log.w("NanfengExport", "unfinished-document-cleanup-failed")
                        }
                    }
                }
            }
        }
    }

    private fun fail(request: Request, message: String) {
        if (pending !== request) return
        pending = null
        request.result(null)
        onFailure(message)
    }

    fun close() { pending = null }
}
