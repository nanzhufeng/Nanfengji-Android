package com.nanzhufeng.expensecapture.debug

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import com.nanzhufeng.expensecapture.ui.common.*
import com.nanzhufeng.expensecapture.ui.theme.ExpenseCaptureTheme
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.nanzhufeng.expensecapture.feedback.*

/** Isolated emulator visual fixture. No capture, model or ledger calls. */
class IslandPreviewActivity : ComponentActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private val island by lazy { DynamicIslandWindow(this, token = { window.decorView.windowToken }) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getBooleanExtra("accessibility", false)) {
            (application as com.nanzhufeng.expensecapture.data.capture.ShortcutProbeOwner).shortcutProbe.acceptAndEnable()
        }
        renderPreview()
    }

    private fun renderPreview() {
        if (intent.getStringExtra("state") == "operation") { operationPreview(); return }
        val dark = intent.getBooleanExtra("dark", false)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(210), dp(24), dp(24))
            setBackgroundColor(if (dark) Color.rgb(37, 44, 49) else Color.rgb(243, 245, 246))
            addView(TextView(context).apply {
                text = "南枫记\n顶部动态提示"
                textSize = 28f
                setTextColor(if (dark) Color.WHITE else Color.rgb(40, 49, 56))
            })
            addView(TextView(context).apply {
                text = "隔离预览 · 所有金额均为演示数据\n不采集页面，不调用模型，不写入账本"
                textSize = 13f; setTextColor(Color.GRAY); setPadding(0, dp(12), 0, dp(20))
            })
            listOf("processing" to "处理中", "success" to "入账成功", "duplicate" to "重复交易", "review" to "待核对", "error" to "失败", "sequence" to "连续切换").forEach { (key, label) ->
                addView(Button(context).apply { text = label; setOnClickListener { show(key) } })
            }
        }
        setContentView(root)
        root.post { show(intent.getStringExtra("state") ?: "processing") }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        android.util.Log.d("IslandPreview", "intent=${intent.getStringExtra("state")}")
        setIntent(intent)
        island.close()
        handler.removeCallbacksAndMessages(null)
        renderPreview()
    }

    private fun operationPreview() = setContent {
        ExpenseCaptureTheme {
            var state by remember { mutableStateOf<FileOperationUiState?>(
                FileOperationUiState.running("正在导出账本", "演示数据 · 20 / 100", 20, 100)) }
            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(2_000)
                state = FileOperationUiState.running("正在导出账本", "演示数据 · 80 / 100", 80, 100)
                kotlinx.coroutines.delay(2_000)
                state = FileOperationUiState.success("导出完成", "100 条演示记录已处理")
            }
            state?.let { FileOperationDialog(it) { state = null } }
        }
    }

    private fun show(state: String) {
        android.util.Log.d("IslandPreview", "show=$state")
        handler.removeCallbacksAndMessages(null)
        if (state == "sequence") {
            show("processing")
            handler.postDelayed({ showNotice("success") }, 2200)
            handler.postDelayed({ showNotice("review") }, 4300)
            handler.postDelayed({ showNotice("error") }, 6700)
            handler.postDelayed({ island.dismiss("preview") }, 9000)
        } else showNotice(state)
    }

    private fun showNotice(state: String) {
        val notice = when (state) {
            "success" -> IslandNotice("已成功入账", "¥36.50 · 午餐", IslandKind.SUCCESS)
            "duplicate" -> IslandNotice("已记录这笔交易", "识别到相同订单，不会重复入账", IslandKind.DUPLICATE)
            "review" -> IslandNotice("有一笔消费待核对", "金额信息需要确认，原始证据已保留", IslandKind.REVIEW,
                actions = listOf(IslandAction("打开核对") { showNotice("opened") }, IslandAction("稍后") { island.dismiss("preview") }))
            "error" -> IslandNotice("识别暂未完成", "模型服务暂时不可用，证据已保留，可稍后重试。", IslandKind.ERROR,
                actions = listOf(IslandAction("重试") { showNotice("processing") }, IslandAction("关闭") { island.dismiss("preview") }))
            "opened" -> IslandNotice("已响应", kind = IslandKind.INFO)
            else -> IslandNotice("正在识别交易", kind = IslandKind.PROCESSING)
        }
        island.show("preview", notice.copy(compactOnly = true), 0)
    }

    override fun onDestroy() { handler.removeCallbacksAndMessages(null); island.close(); super.onDestroy() }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
