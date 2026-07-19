package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity

object CsvExporter {
    fun export(expenses: List<ExpenseEntity>): String {
        return buildList {
            add("\uFEFF" + PortableLedgerFormat.headers.joinToString(",") { csvField(it) })
            expenses.forEach { expense ->
                add(PortableLedgerFormat.row(expense).joinToString(",") { csvField(it) })
            }
        }
            .joinToString("\n")
    }

    private fun csvField(value: Any): String {
        val text = value.toString()
        val escaped = text.replace("\"", "\"\"")
        return if (text.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"$escaped\""
        } else {
            text
        }
    }
}
