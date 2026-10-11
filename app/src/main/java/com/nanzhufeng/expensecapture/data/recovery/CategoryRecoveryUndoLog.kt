package com.nanzhufeng.expensecapture.data.recovery

import android.util.AtomicFile
import com.nanzhufeng.expensecapture.domain.ledger.mutation.CategoryMigrationRecoveryPatch
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.L1Category
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 仅记本次改动的分类与核验摘要，以便撤销；不是账本备份，不包含交易正文。 */
class CategoryRecoveryUndoLog(private val directory: File) {
    private fun file(batchId: String): AtomicFile {
        require(batchId.matches(Regex("[a-z0-9-]{1,80}")))
        return AtomicFile(File(directory, "$batchId.json"))
    }
    fun prepare(batchId: String, patches: List<CategoryMigrationRecoveryPatch>) {
        val previous = load(batchId)
        if (previous != null) { require(previous == patches) { "恢复批次编号已占用" }; return }
        check(directory.isDirectory || directory.mkdirs()) { "无法保存分类撤销记录" }
        val atomic = file(batchId); val stream = atomic.startWrite()
        try {
            stream.write(JSONArray().apply { patches.forEach { put(it.toJson()) } }.toString().toByteArray(Charsets.UTF_8))
            atomic.finishWrite(stream)
        } catch (e: Exception) { atomic.failWrite(stream); throw e }
    }
    /** 已尝试的定向修正事实供只读取证使用；未执行/后来变更的记录由消费者保持原值。 */
    fun readAllRecords(): List<CategoryMigrationRecoveryPatch> {
        if (!directory.exists()) return emptyList()
        val files = requireNotNull(directory.listFiles()).filter { it.isFile &&
            (it.name.endsWith(".json") || it.name.endsWith(".json.bak")) }
        require(files.size <= 1024 && files.sumOf { it.length() } <= 25_000_000) { "分类修正记录过大" }
        return files.map { it.name.removeSuffix(".bak").removeSuffix(".json") }.distinct().sorted()
            .flatMap { load(it).orEmpty() }
    }
    fun load(batchId: String): List<CategoryMigrationRecoveryPatch>? {
        val atomic = file(batchId)
        if (!atomic.baseFile.exists() && !File(atomic.baseFile.path + ".bak").exists()) return null
        val bytes = atomic.readFully(); require(bytes.size <= 1_000_000)
        val array = JSONArray(bytes.toString(Charsets.UTF_8))
        return (0 until array.length()).map { array.getJSONObject(it).toCategoryRecoveryPatch() }
    }
}
internal fun CategoryMigrationRecoveryPatch.toJson() = JSONObject().put("expenseId", expenseId)
    .put("expectedL1", expectedCategory.l1.name).put("expectedL2", expectedCategory.l2)
    .put("restoredL1", restoredCategory.l1.name).put("restoredL2", restoredCategory.l2)
    .put("updatedAt", expectedUpdatedAt).put("identity", expectedIdentity)
internal fun JSONObject.toCategoryRecoveryPatch() = CategoryMigrationRecoveryPatch(getLong("expenseId"),
    CategoryChoice(L1Category.valueOf(getString("expectedL1")), getString("expectedL2")),
    CategoryChoice(L1Category.valueOf(getString("restoredL1")), getString("restoredL2")), getLong("updatedAt"), getString("identity"))
