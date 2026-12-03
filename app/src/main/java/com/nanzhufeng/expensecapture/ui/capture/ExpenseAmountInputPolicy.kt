package com.nanzhufeng.expensecapture.ui.capture

import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import java.math.BigDecimal

/** 记一笔与编辑页共用的金额输入规则；不持有 Compose 或页面状态。 */
internal object ExpenseAmountInputPolicy {
    fun append(current: String, key: String): String {
        if (key == "+" || key == "-") {
            if (current.isBlank()) return if (key == "-") "-" else current
            if (current.lastOrNull() in listOf('+', '-', '.')) return current.dropLast(1) + key
            return current + key
        }
        val operand = current.substringAfterLast('+').substringAfterLast('-')
        if (key == ".") {
            if ('.' in operand) return current
            return current + if (operand.isEmpty()) "0." else "."
        }
        if ('.' in operand && operand.substringAfter('.').length >= 2) return current
        return if (current == "0") key else current + key
    }

    /** Whole amounts have two display-only zeros. Keep existing cents and unfinished expressions. */
    fun forEditing(value: String): String =
        if (value.drop(1).none { it == '+' || it == '-' }) value.removeSuffix(".00") else value

    fun evaluate(value: String): Double {
        val text = value.trim()
        if (text.isBlank()) return 0.0
        var total = BigDecimal.ZERO
        var current = StringBuilder()
        var subtract = false

        fun flush() {
            val number = current.toString().toBigDecimalOrNull()
            if (number != null) total = if (subtract) total.subtract(number) else total.add(number)
            current = StringBuilder()
        }

        text.forEachIndexed { index, char ->
            when {
                char == '+' -> {
                    flush()
                    subtract = false
                }
                char == '-' && index > 0 -> {
                    flush()
                    subtract = true
                }
                char == '-' && index == 0 -> subtract = true
                char.isDigit() || char == '.' -> current.append(char)
            }
        }
        flush()
        return total.toDouble()
    }

    fun format(value: Double): String = MoneyText.editable(value)
}
