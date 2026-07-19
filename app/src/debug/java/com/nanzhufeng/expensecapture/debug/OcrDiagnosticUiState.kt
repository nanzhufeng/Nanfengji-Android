package com.nanzhufeng.expensecapture.debug

import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticTrace

/** State for a serial, debug-only OCR replay batch. */
sealed interface OcrDiagnosticUiState {
    val current: Int
    val total: Int
    val traces: List<OcrDiagnosticTrace>

    fun append(trace: OcrDiagnosticTrace): OcrDiagnosticUiState

    fun fail(sourceName: String, reason: String): Failed

    data object Idle : OcrDiagnosticUiState {
        override val current: Int = 0
        override val total: Int = 0
        override val traces: List<OcrDiagnosticTrace> = emptyList()

        fun start(total: Int): Running {
            require(total > 0) { "Diagnostic replay requires at least one image" }
            return Running(current = 0, total = total)
        }

        override fun append(trace: OcrDiagnosticTrace): OcrDiagnosticUiState = this

        override fun fail(sourceName: String, reason: String): Failed =
            Failed(current = 0, total = 0, traces = emptyList(), sourceName = sourceName, reason = reason)
    }

    data class Running(
        override val current: Int,
        override val total: Int,
        override val traces: List<OcrDiagnosticTrace> = emptyList()
    ) : OcrDiagnosticUiState {
        override fun append(trace: OcrDiagnosticTrace): OcrDiagnosticUiState {
            val updated = traces + trace
            return if (updated.size >= total) Complete(total = total, traces = updated)
            else copy(current = updated.size, traces = updated)
        }

        override fun fail(sourceName: String, reason: String): Failed =
            Failed(current = current, total = total, traces = traces, sourceName = sourceName, reason = reason)
    }

    data class Complete(
        override val total: Int,
        override val traces: List<OcrDiagnosticTrace>
    ) : OcrDiagnosticUiState {
        override val current: Int = total

        override fun append(trace: OcrDiagnosticTrace): OcrDiagnosticUiState =
            copy(total = total + 1, traces = traces + trace)

        override fun fail(sourceName: String, reason: String): Failed =
            Failed(current = current, total = total, traces = traces, sourceName = sourceName, reason = reason)
    }

    data class Failed(
        override val current: Int,
        override val total: Int,
        override val traces: List<OcrDiagnosticTrace>,
        val sourceName: String,
        val reason: String
    ) : OcrDiagnosticUiState {
        override fun append(trace: OcrDiagnosticTrace): OcrDiagnosticUiState = this

        override fun fail(sourceName: String, reason: String): Failed = this
    }
}
