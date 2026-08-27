package com.nanzhufeng.expensecapture.ui.capture

import com.nanzhufeng.expensecapture.ui.presentation.MoneyText

/** 记一笔与编辑页共用的金额输入规则；不持有 Compose 或页面状态。 */
internal object ExpenseAmountInputPolicy {
    fun append(current: String, key: String): String {
        if (key == "+" || key == "-") {
            if (current.isBlank()) return if (key == "-") "-" else current
            if (current.lastOrNull() in listOf('+', '-', '.')) return current.dropLast(1) + key
            return current + key
        }
        if (key == "." && current.contains(".")) return current
        val next = when {
            key == "." && current.isBlank() -> "0."
            current == "0" && key != "." -> key
            else -> current + key
        }
        val lastToken = next.split('+', '-').lastOrNull().orEmpty()
        val decimalPart = lastToken.substringAfter(".", missingDelimiterValue = "")
        return if (lastToken.contains(".") && decimalPart.length > 2) current else next
    }

    fun evaluate(value: String): Double {
        val text = value.trim()
        if (text.isBlank()) return 0.0
        var total = 0.0
        var current = StringBuilder()
        var sign = 1.0

        fun flush() {
            val number = current.toString().toDoubleOrNull()
            if (number != null) total += sign * number
            current = StringBuilder()
        }

        text.forEachIndexed { index, char ->
            when {
                char == '+' -> {
                    flush()
                    sign = 1.0
                }
                char == '-' && index > 0 -> {
                    flush()
                    sign = -1.0
                }
                char == '-' && index == 0 -> sign = -1.0
                char.isDigit() || char == '.' -> current.append(char)
            }
        }
        flush()
        return total
    }

    fun format(value: Double): String = MoneyText.editable(value)
}
