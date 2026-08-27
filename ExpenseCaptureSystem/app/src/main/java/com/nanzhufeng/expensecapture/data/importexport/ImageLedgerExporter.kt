package com.nanzhufeng.expensecapture.data.importexport

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.ledger.LedgerRemarkPolicy
import com.nanzhufeng.expensecapture.domain.finance.netAmount
import com.nanzhufeng.expensecapture.domain.model.EventType
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ImageLedgerExporter {
    const val DEFAULT_PAGE_SIZE = 36

    fun pageCount(rowCount: Int, pageSize: Int = DEFAULT_PAGE_SIZE): Int {
        require(pageSize > 0) { "pageSize 必须大于 0" }
        return (rowCount.coerceAtLeast(1) + pageSize - 1) / pageSize
    }

    fun exportPng(rows: List<ExpenseEntity>, nowMillis: Long = System.currentTimeMillis()): ByteArray =
        ByteArrayOutputStream().also { writePng(it, rows, nowMillis) }.toByteArray()

    fun writePng(output: OutputStream, rows: List<ExpenseEntity>, nowMillis: Long = System.currentTimeMillis()) {
        val sortedRows = rows.sortedByDescending { it.timestamp }
        val firstPage = sortedRows.take(DEFAULT_PAGE_SIZE)
        writePage(output, firstPage, rows, 0, pageCount(sortedRows.size), nowMillis)
    }

    fun exportPages(rows: List<ExpenseEntity>, nowMillis: Long = System.currentTimeMillis()): List<ByteArray> {
        val sortedRows = rows.sortedByDescending { it.timestamp }
        return sortedRows.chunked(DEFAULT_PAGE_SIZE).ifEmpty { listOf(emptyList()) }
            .mapIndexed { pageIndex, pageRows -> exportPage(pageRows, rows, pageIndex, pageCount(sortedRows.size), nowMillis) }
    }

    fun exportZip(rows: List<ExpenseEntity>, nowMillis: Long = System.currentTimeMillis()): ByteArray {
        val output = ByteArrayOutputStream()
        writeZip(output, rows, nowMillis)
        return output.toByteArray()
    }

    /** 每次只渲染并写出一页，避免上百张 PNG 同时驻留内存。 */
    fun writeZip(
        output: OutputStream,
        rows: List<ExpenseEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ) {
        val sortedRows = rows.sortedByDescending { it.timestamp }
        val chunks = sortedRows.chunked(DEFAULT_PAGE_SIZE).ifEmpty { listOf(emptyList()) }
        ZipOutputStream(output).use { zip ->
            chunks.forEachIndexed { index, pageRows ->
                zip.putNextEntry(ZipEntry(zipPageEntryName(index + 1)))
                writePage(zip, pageRows, rows, index, chunks.size, nowMillis)
                zip.closeEntry()
                onProgress(index + 1, chunks.size)
            }
        }
    }

    /** ZIP 内页名只用 ASCII，避免 macOS/Windows 解压工具对中文文件名采用不同编码。 */
    internal fun zipPageEntryName(pageNumber: Int): String {
        require(pageNumber > 0) { "页码必须大于 0" }
        return "Nanfengji_Ledger_${pageNumber.toString().padStart(3, '0')}.png"
    }

    private fun exportPage(
        visibleRows: List<ExpenseEntity>,
        allRows: List<ExpenseEntity>,
        pageIndex: Int,
        pageCount: Int,
        nowMillis: Long
    ): ByteArray {
        val width = 1080
        val rowHeight = 118
        val dateSectionHeight = 34
        val dateSectionCount = visibleRows
            .map { formatDate(it.timestamp) }
            .distinct()
            .size
        val height = 360 + visibleRows.size.coerceAtLeast(1) * rowHeight + dateSectionCount * dateSectionHeight + 96
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(31, 37, 52)
            textSize = 46f
            isFakeBoldText = true
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(53, 61, 78)
            textSize = 30f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(118, 132, 150)
            textSize = 24f
        }
        val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(222, 116, 54)
            textSize = 30f
            textAlign = Paint.Align.RIGHT
            isFakeBoldText = true
        }

        canvas.drawColor(Color.rgb(255, 250, 244))
        drawRoundRect(canvas, 44f, 44f, width - 44f, height - 44f, 34f, Color.WHITE)
        canvas.drawText("南枫记", 86f, 122f, titlePaint)
        canvas.drawText("流水导出 · ${formatDateTime(nowMillis)} · ${pageIndex + 1}/$pageCount", 86f, 166f, mutedPaint)

        val expenseTotal = allRows
            .filter { it.eventType == EventType.EXPENSE && it.includedInSpending }
            .sumOf { it.netAmount() }
        val incomeTotal = allRows
            .filter { it.eventType == EventType.INCOME }
            .sumOf { it.netAmount() }

        drawSummaryPill(canvas, 86f, 214f, 442f, 300f, "支出", expenseTotal, Color.rgb(244, 154, 69))
        drawSummaryPill(canvas, 470f, 214f, 826f, 300f, "收入", incomeTotal, Color.rgb(79, 165, 111))
        canvas.drawText("共 ${allRows.size} 条", 870f, 268f, bodyPaint)

        var y = 372f
        if (visibleRows.isEmpty()) {
            canvas.drawText("暂无可导出的流水", 86f, y, bodyPaint)
        } else {
            var previousDate: String? = null
            visibleRows.forEach { row ->
                val date = formatDate(row.timestamp)
                if (date != previousDate) {
                    canvas.drawText(date, 86f, y + 22f, mutedPaint)
                    y += dateSectionHeight
                    previousDate = date
                }
                drawLedgerRow(canvas, row, y, bodyPaint, mutedPaint, amountPaint)
                y += rowHeight
            }
        }

        return ByteArrayOutputStream().also { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
            bitmap.recycle()
        }.toByteArray()
    }

    private fun writePage(
        output: OutputStream,
        visibleRows: List<ExpenseEntity>,
        allRows: List<ExpenseEntity>,
        pageIndex: Int,
        pageCount: Int,
        nowMillis: Long
    ) {
        val bytes = exportPage(visibleRows, allRows, pageIndex, pageCount, nowMillis)
        output.write(bytes)
    }

    private fun drawLedgerRow(
        canvas: Canvas,
        row: ExpenseEntity,
        top: Float,
        bodyPaint: Paint,
        mutedPaint: Paint,
        amountPaint: Paint
    ) {
        val left = 86f
        val right = 994f
        val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(247, 241, 234) }
        canvas.drawRoundRect(RectF(left, top, right, top + 102f), 18f, 18f, chipPaint)
        canvas.drawText(row.l2Category.ifBlank { row.l1Category.label }, left + 24f, top + 30f, bodyPaint)
        canvas.drawText("${sourceLabel(row)} · ${row.currencyCode} · ${formatDateTime(row.timestamp)}", left + 24f, top + 57f, mutedPaint)
        canvas.drawText(imageLedgerRemark(row), left + 24f, top + 84f, mutedPaint)
        canvas.drawText(formatAmount(row), right - 24f, top + 43f, amountPaint)
    }

    private fun drawSummaryPill(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        label: String,
        value: Double,
        accent: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 24f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            isFakeBoldText = true
        }
        canvas.drawRoundRect(RectF(left, top, right, bottom), 24f, 24f, paint)
        canvas.drawText(label, left + 28f, top + 34f, labelPaint)
        canvas.drawText("¥%.2f".format(Locale.US, value), left + 28f, top + 70f, valuePaint)
    }

    private fun drawRoundRect(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, radius: Float, color: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        canvas.drawRoundRect(RectF(left, top, right, bottom), radius, radius, paint)
    }

    private fun formatAmount(row: ExpenseEntity): String {
        val prefix = if (row.eventType == EventType.INCOME) "+" else "-"
        val currencyMark = when (row.currencyCode.uppercase(Locale.ROOT)) {
            "USD" -> "$"
            "HKD" -> "HK$"
            "EUR" -> "EUR "
            "GBP" -> "GBP "
            "JPY" -> "JPY "
            else -> "¥"
        }
        return "$prefix$currencyMark%.2f".format(Locale.US, row.netAmount())
    }

    private fun sourceLabel(row: ExpenseEntity): String = when (row.source) {
        com.nanzhufeng.expensecapture.domain.model.SourceType.WECHAT_PAY -> "微信"
        com.nanzhufeng.expensecapture.domain.model.SourceType.ALIPAY -> "支付宝"
        com.nanzhufeng.expensecapture.domain.model.SourceType.BANK_CARD -> "银行卡"
        com.nanzhufeng.expensecapture.domain.model.SourceType.CREDIT_CARD -> "信用卡"
        com.nanzhufeng.expensecapture.domain.model.SourceType.CSV,
        com.nanzhufeng.expensecapture.domain.model.SourceType.XLSX -> "表格导入"
        com.nanzhufeng.expensecapture.domain.model.SourceType.IMAGE -> "图片导入"
        com.nanzhufeng.expensecapture.domain.model.SourceType.SUBSCRIPTION_PLAN -> "订阅计划"
        else -> "手动记账"
    }

    private fun formatDateTime(timestamp: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(timestamp))

    private fun formatDate(timestamp: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(timestamp))
}

internal fun imageLedgerRemark(row: ExpenseEntity): String =
    LedgerRemarkPolicy.resolve(row).take(28)
