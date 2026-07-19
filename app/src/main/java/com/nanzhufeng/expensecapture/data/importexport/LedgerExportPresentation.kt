package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.finance.netAmount
import com.nanzhufeng.expensecapture.domain.ledger.LedgerRemarkPolicy
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.io.StringWriter
import java.io.Writer

/** 面向用户阅读的精简导出，不暴露去重、OCR 与汇率内部字段。 */
object ReadableLedgerCsvExporter {
    val headers = listOf(
        "记录编号", "日期时间", "类型", "金额", "币种",
        "一级分类", "二级分类", "备注", "账户", "来源"
    )

    fun export(rows: List<ExpenseEntity>, zoneId: ZoneId = ZoneId.systemDefault()): String =
        StringWriter().also { write(it, rows, zoneId) }.toString()

    fun write(
        writer: Writer,
        rows: List<ExpenseEntity>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ) {
        writer.append('\uFEFF')
        writer.appendLine(headers.joinToString(",", transform = ::csvField))
        val sorted = sortedRows(rows)
        onProgress(0, sorted.size)
        sorted.forEachIndexed { index, row ->
            writer.append(readableRow(row, zoneId).joinToString(",", transform = ::csvField))
            writer.append('\n')
            if ((index + 1) % 250 == 0 || index == sorted.lastIndex) {
                onProgress(index + 1, sorted.size)
            }
        }
        writer.flush()
    }

    internal fun sortedRows(rows: List<ExpenseEntity>): List<ExpenseEntity> =
        rows.sortedWith(compareByDescending<ExpenseEntity> { it.timestamp }.thenByDescending { it.id })

    internal fun readableRow(row: ExpenseEntity, zoneId: ZoneId): List<String> = listOf(
        "NZF-${row.id}",
        Instant.ofEpochMilli(row.timestamp).atZone(zoneId).format(DATE_TIME_FORMAT),
        row.eventType.userLabel(),
        row.amountDetail(),
        row.currencyCode,
        row.l1Category.label,
        row.l2Category,
        LedgerRemarkPolicy.resolve(row),
        row.accountName,
        row.source.userLabel()
    )

    private fun ExpenseEntity.amountDetail(): String = if (refundAmount > 0.0) {
        "${money(amount)} - 退款 ${money(refundAmount)} = ${money(netAmount())}"
    } else {
        money(amount)
    }

    private fun csvField(value: String): String {
        val safe = if (value.firstOrNull() in setOf('=', '+', '-', '@')) "'$value" else value
        val escaped = safe.replace("\"", "\"\"")
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"$escaped\"" else safe
    }

    private fun money(value: Double): String = "%.2f".format(Locale.US, value)

    private fun EventType.userLabel(): String = when (this) {
        EventType.EXPENSE -> "支出"
        EventType.INCOME -> "收入"
        EventType.REPAYMENT -> "还款"
        EventType.REFUND -> "退款"
        EventType.TRANSFER -> "转账"
        EventType.ABNORMAL -> "异常记录"
    }

    private fun SourceType.userLabel(): String = when (this) {
        SourceType.WECHAT_PAY -> "微信支付"
        SourceType.ALIPAY -> "支付宝"
        SourceType.TAOBAO -> "淘宝"
        SourceType.MEITUAN_MONTHLY_PAY -> "美团月付"
        SourceType.BANK_CARD -> "银行卡"
        SourceType.CREDIT_CARD -> "信用卡"
        SourceType.CSV -> "CSV 导入"
        SourceType.XLSX -> "XLSX 导入"
        SourceType.IMAGE -> "图片导入"
        SourceType.SUBSCRIPTION_PLAN -> "订阅计划"
        SourceType.MANUAL -> "手动记账"
        else -> name
    }

    private val DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
}

object LedgerExportFileName {
    fun create(
        range: ExportDateRange,
        kind: String,
        extension: String,
        today: LocalDate = LocalDate.now()
    ): String {
        return NanfengjiFileName.create(
            date = today,
            range = range.label,
            kind = kind,
            extension = extension
        )
    }
}

/** 所有用户导出文件名的唯一所有者：日期_南枫记_范围_类型[_时间].扩展名。 */
object NanfengjiFileName {
    fun create(
        date: LocalDate,
        range: String,
        kind: String,
        extension: String,
        timeSuffix: String? = null
    ): String = buildList {
        add(date.format(DateTimeFormatter.BASIC_ISO_DATE))
        add("南枫记")
        add(safeSegment(range).ifBlank { "所选范围" })
        add(safeSegment(kind).ifBlank { "导出" })
        timeSuffix?.let(::safeSegment)?.takeIf(String::isNotBlank)?.let(::add)
    }.joinToString("_") + ".${safeSegment(extension).lowercase()}"

    fun fullBackup(time: LocalDateTime): String = create(
        date = time.toLocalDate(),
        range = "全部",
        kind = "完整备份",
        extension = "zip",
        timeSuffix = time.format(DateTimeFormatter.ofPattern("HHmm"))
    )

    private fun safeSegment(value: String): String = value
        .replace(Regex("\\s*至\\s*"), "至")
        .replace(Regex("[^0-9A-Za-z\\u4E00-\\u9FFF至]+"), "_")
        .replace(Regex("_+"), "_")
        .trim('_')
}
