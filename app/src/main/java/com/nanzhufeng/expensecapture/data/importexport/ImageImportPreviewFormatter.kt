package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import java.util.Locale

object ImageImportPreviewFormatter {
    fun line(event: ParsedExpenseEvent): String =
        "%s ¥%,.2f".format(Locale.CHINA, event.merchant, event.amount)

    fun detailLine(event: ParsedExpenseEvent): String =
        "%s · %s · ¥%,.2f".format(Locale.CHINA, event.merchant, event.l2Category, event.amount)
}
