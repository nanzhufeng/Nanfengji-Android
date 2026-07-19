package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.time.ZoneId
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object XlsxExporter {
    fun export(expenses: List<ExpenseEntity>): ByteArray {
        val output = ByteArrayOutputStream()
        write(output, expenses)
        return output.toByteArray()
    }

    /** 逐行写入工作表，避免大账本同时持有完整 XML 与完整 XLSX 两份内存。 */
    fun write(
        output: OutputStream,
        expenses: List<ExpenseEntity>,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> },
        zoneId: ZoneId = ZoneId.systemDefault()
    ) {
        val sorted = ReadableLedgerCsvExporter.sortedRows(expenses)
        val columnWidths = readableColumnWidths(sorted, zoneId)
        ZipOutputStream(output).use { zip ->
            zip.writeEntry("[Content_Types].xml", contentTypesXml())
            zip.writeEntry("_rels/.rels", rootRelsXml())
            zip.writeEntry("xl/workbook.xml", workbookXml())
            zip.writeEntry("xl/_rels/workbook.xml.rels", workbookRelsXml())
            zip.writeEntry("xl/styles.xml", stylesXml())
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            zip.writeUtf8(worksheetPrefix(columnWidths, sorted.size + 1))
            zip.writeUtf8(rowXml(1, ReadableLedgerCsvExporter.headers, styleIndex = HEADER_STYLE, header = true))
            onProgress(0, sorted.size)
            sorted.forEachIndexed { index, expense ->
                val values = ReadableLedgerCsvExporter.readableRow(expense, zoneId)
                zip.writeUtf8(rowXml(index + 2, values, styleIndex = BODY_STYLE))
                if ((index + 1) % PROGRESS_INTERVAL == 0 || index == sorted.lastIndex) {
                    onProgress(index + 1, sorted.size)
                }
            }
            zip.writeUtf8(worksheetSuffix(sorted.size + 1))
            zip.closeEntry()
        }
    }

    private fun rowXml(
        rowNumber: Int,
        values: List<String>,
        styleIndex: Int,
        header: Boolean = false
    ): String {
        val cells = values.mapIndexed { index, value ->
            val reference = "${columnName(index)}$rowNumber"
            """<c r="$reference" s="$styleIndex" t="inlineStr"><is><t xml:space="preserve">${xml(value)}</t></is></c>"""
        }
        val height = if (header) " ht=\"28\" customHeight=\"1\"" else ""
        return """<row r="$rowNumber"$height>${cells.joinToString("")}</row>"""
    }

    private fun readableColumnWidths(rows: List<ExpenseEntity>, zoneId: ZoneId): List<Double> {
        val widths = ReadableLedgerCsvExporter.headers.map(::displayWidth).toIntArray()
        rows.forEach { expense ->
            ReadableLedgerCsvExporter.readableRow(expense, zoneId).forEachIndexed { index, value ->
                widths[index] = maxOf(widths[index], displayWidth(value))
            }
        }
        return widths.mapIndexed { index, width ->
            (width + COLUMN_PADDING).coerceIn(MIN_COLUMN_WIDTHS[index], MAX_COLUMN_WIDTHS[index]).toDouble()
        }
    }

    private fun displayWidth(value: String): Int = value.codePoints().toArray().fold(0) { total, codePoint ->
        total + when {
            Character.isIdeographic(codePoint) -> 2
            Character.isSupplementaryCodePoint(codePoint) -> 2
            else -> 1
        }
    }

    private fun columnName(index: Int): String {
        var value = index + 1
        val result = StringBuilder()
        while (value > 0) {
            val remainder = (value - 1) % 26
            result.insert(0, ('A' + remainder))
            value = (value - 1) / 26
        }
        return result.toString()
    }

    private fun contentTypesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
          <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
          <Default Extension="xml" ContentType="application/xml"/>
          <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
          <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
          <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
        </Types>
    """.trimIndent()

    private fun rootRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
        </Relationships>
    """.trimIndent()

    private fun workbookXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <sheets>
            <sheet name="南枫记" sheetId="1" r:id="rId1"/>
          </sheets>
        </workbook>
    """.trimIndent()

    private fun workbookRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
          <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
        </Relationships>
    """.trimIndent()

    private fun stylesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          <fonts count="2">
            <font><sz val="11"/><name val="微软雅黑"/><family val="2"/></font>
            <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="微软雅黑"/><family val="2"/></font>
          </fonts>
          <fills count="3">
            <fill><patternFill patternType="none"/></fill>
            <fill><patternFill patternType="gray125"/></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FF159A91"/><bgColor indexed="64"/></patternFill></fill>
          </fills>
          <borders count="2">
            <border><left/><right/><top/><bottom/><diagonal/></border>
            <border><left/><right/><top/><bottom style="thin"><color rgb="FFE7E9E8"/></bottom><diagonal/></border>
          </borders>
          <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
          <cellXfs count="3">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
            <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
            <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
          </cellXfs>
          <cellStyles count="1"><cellStyle name="常规" xfId="0" builtinId="0"/></cellStyles>
        </styleSheet>
    """.trimIndent()

    private fun worksheetPrefix(columnWidths: List<Double>, lastRow: Int): String {
        val lastColumn = columnName(ReadableLedgerCsvExporter.headers.lastIndex)
        val columns = columnWidths.mapIndexed { index, width ->
            val column = index + 1
            """<col min="$column" max="$column" width="${"%.2f".format(Locale.US, width)}" customWidth="1"/>"""
        }.joinToString("")
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><dimension ref="A1:$lastColumn$lastRow"/><sheetViews><sheetView showGridLines="0" workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/><selection pane="bottomLeft" activeCell="A2" sqref="A2"/></sheetView></sheetViews><sheetFormatPr defaultRowHeight="22"/><cols>$columns</cols><sheetData>"""
    }

    private fun worksheetSuffix(lastRow: Int): String {
        val lastColumn = columnName(ReadableLedgerCsvExporter.headers.lastIndex)
        return """</sheetData><autoFilter ref="A1:$lastColumn$lastRow"/></worksheet>"""
    }

    private fun ZipOutputStream.writeEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        writeUtf8(content)
        closeEntry()
    }

    private fun ZipOutputStream.writeUtf8(content: String) {
        write(content.toByteArray(Charsets.UTF_8))
    }

    private fun xml(value: String): String =
        value.filter { char ->
            char == '\t' || char == '\n' || char == '\r' ||
                (char >= ' ' && char != '\uFFFE' && char != '\uFFFF')
        }.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private const val PROGRESS_INTERVAL = 250
    private const val HEADER_STYLE = 1
    private const val BODY_STYLE = 2
    private const val COLUMN_PADDING = 3
    private val MIN_COLUMN_WIDTHS = intArrayOf(14, 21, 9, 16, 8, 12, 14, 24, 12, 12)
    private val MAX_COLUMN_WIDTHS = intArrayOf(18, 23, 11, 34, 10, 16, 22, 52, 24, 18)
}
