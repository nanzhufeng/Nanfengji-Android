package com.nanzhufeng.expensecapture.data.recovery

import android.util.AtomicFile
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.screenshot.categoryRecoveryIdentity
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.io.File
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

/** Private metadata-only receipt. No amounts, merchants, remarks, model bodies or originals. */
class CaptureSourceReconciliationReceipt(private val file: File) {
    fun record(before: List<ExpenseEntity>, after: List<ExpenseEntity>, count: Int) {
        verify(before, after, count)
        if (count == 0 && file.exists()) return
        val next = after.associateBy { it.id }
        val changes = JSONArray()
        before.forEach { row ->
            val updated = requireNotNull(next[row.id])
            if (row.source != updated.source) changes.put(JSONObject().put("id", row.id)
                .put("beforeSource", row.source.name).put("afterSource", updated.source.name))
        }
        fun sources(rows: List<ExpenseEntity>) = JSONObject().apply {
            rows.groupingBy { it.source.name }.eachCount().forEach { (source, n) -> put(source, n) }
        }
        write(JSONObject().put("status", "COMMIT_PENDING").put("changedCount", count)
            .put("beforeRows", before.size).put("afterRows", after.size)
            .put("beforeLedgerIdentitySha256", identities(before)).put("afterLedgerIdentitySha256", identities(after))
            .put("beforeFactsSha256", facts(before)).put("afterFactsSha256", facts(after))
            .put("beforeSources", sources(before)).put("afterSources", sources(after))
            .put("protectedImageRows", before.count { it.source == SourceType.IMAGE && (it.userCorrected || it.correctionLearningPending) })
            .put("changes", changes).put("recordedAt", System.currentTimeMillis()))
    }

    suspend fun confirmCommitted(currentRows: suspend () -> List<ExpenseEntity>) {
        if (!file.exists()) return
        val receipt = JSONObject(file.readText())
        if (receipt.optString("status") == "COMMIT_PENDING") {
            val rows = currentRows()
            check(identities(rows) == receipt.getString("afterLedgerIdentitySha256") &&
                facts(rows) == receipt.getString("afterFactsSha256")) { "来源修正提交回读不一致" }
            write(receipt.put("status", "COMMITTED"))
        }
    }

    private fun write(receipt: JSONObject) {
        file.parentFile?.mkdirs()
        val atomic = AtomicFile(file)
        val stream = atomic.startWrite()
        try { stream.write(receipt.toString().toByteArray(Charsets.UTF_8)); atomic.finishWrite(stream) }
        catch (error: Throwable) { atomic.failWrite(stream); throw error }
    }

    companion object {
        const val FILE_NAME = "capture-source-reconciliation.json"
        fun verify(before: List<ExpenseEntity>, after: List<ExpenseEntity>, count: Int) {
            val next = after.associateBy { it.id }
            check(before.size == after.size && before.map { it.id }.toSet() == next.keys) { "来源修正改变了账单身份" }
            var changed = 0
            before.forEach { row ->
                val updated = requireNotNull(next[row.id])
                if (row != updated) {
                    check(row.source == SourceType.IMAGE && updated.source == SourceType.ONE_SHOT_CAPTURE &&
                        !row.userCorrected && !row.correctionLearningPending) { "来源修正触及受保护账单" }
                    check(row.copy(source = updated.source, updatedAt = updated.updatedAt) == updated) { "来源修正改变了交易事实" }
                    changed++
                }
            }
            check(changed == count) { "来源修正数量不一致" }
        }
        private fun digest(value: String) = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        private fun identities(rows: List<ExpenseEntity>) = digest(rows.sortedBy { it.id }
            .joinToString("", transform = { "${it.id}:${it.categoryRecoveryIdentity()}\n" }))
        private fun facts(rows: List<ExpenseEntity>) = digest(rows.sortedBy { it.id }.joinToString("") {
            "${it.id}:${digest(it.copy(source = SourceType.UNKNOWN, updatedAt = 0).toString())}\n"
        })
    }
}
