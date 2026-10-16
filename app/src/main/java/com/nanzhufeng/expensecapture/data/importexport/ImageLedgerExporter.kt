package com.nanzhufeng.expensecapture.data.importexport

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.StaticLayout
import android.text.TextPaint
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.ledger.LedgerRemarkPolicy
import com.nanzhufeng.expensecapture.domain.finance.netAmount
import com.nanzhufeng.expensecapture.data.db.LedgerSummaryRow
import com.nanzhufeng.expensecapture.data.repository.LedgerQueryAggregation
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
        require(rows.size <= DEFAULT_PAGE_SIZE) { "记录超过单张图片容量，请使用分页图片导出" }
        val sortedRows = ReadableLedgerCsvExporter.sortedRows(rows)
        val firstPage = sortedRows.take(DEFAULT_PAGE_SIZE)
        writePage(output, firstPage, rows, 0, pageCount(sortedRows.size), nowMillis)
    }

    fun exportPages(rows: List<ExpenseEntity>, nowMillis: Long = System.currentTimeMillis()): List<ByteArray> {
        val sortedRows = ReadableLedgerCsvExporter.sortedRows(rows)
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
        val sortedRows = ReadableLedgerCsvExporter.sortedRows(rows)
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
        val dateSectionHeight = 34
        val dateSectionCount = visibleRows
            .map { formatDate(it.timestamp) }
            .distinct()
            .size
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

        val remarks = visibleRows.map { row ->
            val text = buildList {
                if (row.refundAmount > 0.0) add("原金额 %.2f · 退款 %.2f".format(Locale.US, row.amount, row.refundAmount))
                add(imageLedgerRemark(row))
            }.joinToString("\n")
            StaticLayout.Builder.obtain(text, 0, text.length, TextPaint(mutedPaint), 860)
                .setIncludePad(false).setLineSpacing(4f, 1f).build()
        }
        val rowHeights = remarks.map { maxOf(118, 86 + it.height) }
        val requiredHeight = 456L + rowHeights.sumOf { it.toLong() }.coerceAtLeast(118) + dateSectionCount * dateSectionHeight
        require(requiredHeight <= 20_000) { "备注过长，图片无法完整容纳，请改用 CSV 或 Excel 导出" }
        val height = requiredHeight.toInt()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(255, 250, 244))
        drawRoundRect(canvas, 44f, 44f, width - 44f, height - 44f, 34f, Color.WHITE)
        canvas.drawText("南枫记", 86f, 122f, titlePaint)
        canvas.drawText("流水导出 · ${formatDateTime(nowMillis)} · ${pageIndex + 1}/$pageCount", 86f, 166f, mutedPaint)

        val totals = imageLedgerTotals(allRows)
        drawSummaryPill(canvas, 86f, 214f, 442f, 300f, "支出（人民币）", totals.expenseCny, Color.rgb(244, 154, 69))
        drawSummaryPill(canvas, 470f, 214f, 826f, 300f, "收入（人民币）", totals.incomeCny, Color.rgb(79, 165, 111))
        canvas.drawText("共 ${allRows.size} 条", 870f, 268f, bodyPaint)

        if (totals.missingRates > 0) canvas.drawText("${totals.missingRates} 笔缺少汇率，未计入人民币汇总", 86f, 336f, mutedPaint)
        var y = 372f
        if (visibleRows.isEmpty()) {
            canvas.drawText("暂无可导出的流水", 86f, y, bodyPaint)
        } else {
            var previousDate: String? = null
            visibleRows.forEachIndexed { index, row ->
                val date = formatDate(row.timestamp)
                if (date != previousDate) {
                    canvas.drawText(date, 86f, y + 22f, mutedPaint)
                    y += dateSectionHeight
                    previousDate = date
                }
                drawLedgerRow(canvas, row, y, bodyPaint, mutedPaint, amountPaint, remarks[index], rowHeights[index])
                y += rowHeights[index]
            }
        }

        return try {
            ByteArrayOutputStream().also { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "图片编码失败，请重试" }
            }.toByteArray()
        } finally { bitmap.recycle() }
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
        amountPaint: Paint,
        remarkLayout: StaticLayout,
        rowHeight: Int
    ) {
        val left = 86f
        val right = 994f
        val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(247, 241, 234) }
        canvas.drawRoundRect(RectF(left, top, right, top + rowHeight - 16f), 18f, 18f, chipPaint)
        canvas.drawText(row.l2Category.ifBlank { row.l1Category.label }, left + 24f, top + 30f, bodyPaint)
        canvas.drawText("${imageLedgerSourceLabel(row)} · ${row.currencyCode} · ${formatDateTime(row.timestamp)} · ${ReadableLedgerCsvExporter.eventTypeLabel(row.eventType)}", left + 24f, top + 57f, mutedPaint)
        canvas.save()
        canvas.translate(left + 24f, top + 66f)
        remarkLayout.draw(canvas)
        canvas.restore()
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
        val prefix = when (row.eventType) {
            EventType.INCOME, EventType.REFUND -> "+"
            EventType.EXPENSE, EventType.REPAYMENT -> "-"
            else -> ""
        }
        val currencyMark = when (row.currencyCode.uppercase(Locale.ROOT)) {
            "USD" -> "$"
            "HKD" -> "HK$"
            "EUR" -> "EUR "
            "GBP" -> "GBP "
            "JPY" -> "JPY "
            "CNY" -> "¥"
            else -> row.currencyCode.uppercase(Locale.ROOT) + " "
        }
        return "$prefix$currencyMark%.2f".format(Locale.US, row.netAmount())
    }

    private fun formatDateTime(timestamp: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(timestamp))

    private fun formatDate(timestamp: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(timestamp))
}

internal fun imageLedgerRemark(row: ExpenseEntity): String =
    LedgerRemarkPolicy.resolve(row)

internal fun imageLedgerSourceLabel(row: ExpenseEntity): String = ReadableLedgerCsvExporter.sourceLabel(row.source)


internal data class ImageLedgerTotals(val expenseCny: Double, val incomeCny: Double, val missingRates: Int)

internal fun imageLedgerTotals(rows: List<ExpenseEntity>): ImageLedgerTotals {
    val summary = LedgerQueryAggregation.summary(rows.map { row ->
        LedgerSummaryRow(row.region, row.eventType, row.includedInSpending, row.netAmount(), 1,
            row.currencyCode, row.cnyRate, row.rateStatus)
    })
    return ImageLedgerTotals(summary.spendingCny, summary.incomeCny, summary.pendingForeignRateCount)
}
