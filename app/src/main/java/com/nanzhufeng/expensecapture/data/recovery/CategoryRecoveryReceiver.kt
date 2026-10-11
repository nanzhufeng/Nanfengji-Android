package com.nanzhufeng.expensecapture.data.recovery

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Base64
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication
import com.nanzhufeng.expensecapture.domain.ledger.mutation.CategoryMigrationRecoveryBatch
import com.nanzhufeng.expensecapture.domain.ledger.mutation.CategoryMigrationRecoveryResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 受系统DUMP权限保护的事故修正入口，普通App不可调用；没有后台自动修复触发器。 */
class CategoryRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as ExpenseCaptureApplication
                val operation = intent.getStringExtra("operation")
                val outcome = when (operation) {
                    "apply" -> {
                        val encoded = requireNotNull(intent.getStringExtra("payload")); require(encoded.length <= 180_000)
                        val json = JSONObject(Base64.decode(encoded, Base64.DEFAULT).toString(Charsets.UTF_8))
                        val entries = json.getJSONArray("patches")
                        val batch = CategoryMigrationRecoveryBatch(json.getString("batchId"),
                            (0 until entries.length()).map { entries.getJSONObject(it).toCategoryRecoveryPatch() })
                        app.ledgerMutations.repairCategoryMigration(batch)
                    }
                    "undo" -> app.ledgerMutations.undoCategoryMigrationRepair(requireNotNull(intent.getStringExtra("batchId")))
                    else -> CategoryMigrationRecoveryResult.Rejected("不支持的分类修正操作")
                }
                result.resultCode = if (outcome is CategoryMigrationRecoveryResult.Applied) 1 else 0
                result.resultData = when (outcome) {
                    is CategoryMigrationRecoveryResult.Applied -> "changed=${outcome.changed},alreadyCorrect=${outcome.alreadyCorrect}"
                    is CategoryMigrationRecoveryResult.Rejected -> outcome.reason
                }
            } catch (_: Exception) { result.resultCode = 0; result.resultData = "分类修正未执行：请求无效" }
            finally { result.finish() }
        }
    }
    companion object { const val ACTION = "com.nanzhufeng.expensecapture.CATEGORY_MIGRATION_RECOVERY" }
}
