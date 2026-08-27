package com.nanzhufeng.expensecapture.data.parser

import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import java.time.LocalDate
import java.time.ZoneId

/**
 * 图片文字解析的稳定公开入口。
 *
 * 消费者只依赖本门面；候选编排、账本行恢复和 OCR 修复细节留在包内实现，
 * 避免导入、截图或诊断入口直接绑定算法内部结构。
 */
object ImageTextExpenseParser {
    fun parseRecognizedText(
        text: String,
        importedAt: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ParsedExpenseEvent? = ImageTextExpenseParsingEngine.parseRecognizedText(text, importedAt, zoneId)

    fun parseRecognizedTextCandidates(
        texts: List<String>,
        importedAt: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ImageTextParseResult = ImageTextExpenseParsingEngine.parseRecognizedTextCandidates(texts, importedAt, zoneId)

    fun parseRecognizedOcrCandidates(
        candidates: List<OcrTextCandidate>,
        importedAt: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ImageTextParseResult = ImageTextExpenseParsingEngine.parseRecognizedOcrCandidates(candidates, importedAt, zoneId)

    fun recognizedLedgerDayTotalsForDiagnostics(
        candidates: List<OcrTextCandidate>,
        importedAt: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Map<LocalDate, Long> =
        ImageTextExpenseParsingEngine.recognizedLedgerDayTotalsForDiagnostics(candidates, importedAt, zoneId)
}
