package com.nanzhufeng.expensecapture

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.nanzhufeng.expensecapture.data.export.RememberedExportDirectory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Settings changes only the shared destination; it never creates an export or touches the ledger. */
internal class ExportDirectorySettings(
    private val activity: ComponentActivity,
    private val onMessage: (String) -> Unit,
    private val directory: RememberedExportDirectory = RememberedExportDirectory(activity),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val label = MutableStateFlow("正在读取保存位置…")
    val directoryLabel = label.asStateFlow()
    private var refreshJob: Job? = null
    private var choosing = false
    private val chooser = activity.registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) choosing = false
        else activity.lifecycleScope.launch {
            try {
                withContext(ioDispatcher) { directory.remember(uri.toString()) }
                refresh()
                onMessage("已更新导出保存位置")
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) {
                onMessage("无法保存目录授权，请重新选择可写入的目录")
            } finally {
                choosing = false
            }
        }
    }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = activity.lifecycleScope.launch {
            label.value = withContext(ioDispatcher) {
                runCatching { directory.description() }.getOrDefault("无法读取，点此重新设置")
            }
        }
    }

    fun choose() {
        if (choosing) return
        choosing = true
        activity.lifecycleScope.launch {
            try {
                val tree = withContext(ioDispatcher) { directory.selectedTree() }
                chooser.launch(tree?.let(Uri::parse))
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) {
                choosing = false
                onMessage("无法打开目录选择，请稍后重试")
            }
        }
    }
}
