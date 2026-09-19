package com.nanzhufeng.expensecapture.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import androidx.room.Room
import androidx.room.withTransaction
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.nanzhufeng.expensecapture.data.db.*
import com.nanzhufeng.expensecapture.data.repository.*
import com.nanzhufeng.expensecapture.data.evidence.DetachedEvidenceLinks
import com.nanzhufeng.expensecapture.data.exchangerate.ExpenseRateSnapshotPreparer
import com.nanzhufeng.expensecapture.domain.model.*
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ExpenseEditorDraft
import com.nanzhufeng.expensecapture.ui.analytics.*
import com.nanzhufeng.expensecapture.ui.common.AppSurfaceBackground
import com.nanzhufeng.expensecapture.ui.capture.ExpenseEditScreen
import com.nanzhufeng.expensecapture.ui.capture.toEditorDraft
import com.nanzhufeng.expensecapture.ui.theme.*
import com.nanzhufeng.expensecapture.viewmodel.*
import kotlinx.coroutines.*

/** Empty in-memory database only. Never reads the application ledger or calls a provider. */
class ReportBatchPreviewActivity : ComponentActivity() {
    private lateinit var db: AppDatabase
    private lateinit var sessions: ReportDetailSessions
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = Room.inMemoryDatabaseBuilder(this, AppDatabase::class.java).build()
        sessions = ReportDetailSessions(RoomLedgerQueryRepository(db.expenseDao()))
        val service = RoomLedgerMutationService(db.expenseDao(), db.merchantLearningDao(), db.subscriptionDao(),
            object : LedgerTransactionRunner { override suspend fun <T> run(block: suspend () -> T): T = db.withTransaction { block() } },
            { DetachedEvidenceLinks(0,0) }, ExpenseRateSnapshotPreparer { entity, _ -> entity })
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { db.withTransaction {
                repeat(262) { index -> db.expenseDao().insert(ExpenseEntity(amount = 18.0 + index, merchant = "演示商户 ${index + 1}",
                    normalizedMerchant = "演示商户 ${index + 1}", rawText = "隔离演示证据", userRemark = "演示备注",
                    l1Category = L1Category.OTHER_ABNORMAL, l2Category = "其他消费", region = Region.CN,
                    timestamp = 1_789_660_000_000L - index * 86400000L, source = SourceType.IMAGE, confidence = .9,
                    eventType = EventType.EXPENSE, includedInSpending = true, dedupGroupId = "isolated:$index", createdAt = 1000, updatedAt = 1000)) }
            } }
            val model = sessions.get(1, ReportDrilldown("其他 明细", LedgerQuery(effectiveCategory = L1Category.OTHER_ABNORMAL)))
            val groups = CategoryCatalog.expenseL1Categories.map { l1 -> ManagedCategoryGroup(l1, l1.label,
                CategoryCatalog.expenseL2Options[l1].orEmpty().map { ManagedL2Category(it,it,true,true) }) }
            setContent { ExpenseCaptureTheme(skin = AppSkin.fromStoredId(intent.getStringExtra("skin"))) {
                AppSurfaceBackground {
                    val state by model.uiState.collectAsState()
                    var editor by remember { mutableStateOf<ExpenseEditorDraft?>(null) }
                    val holder = rememberSaveableStateHolder()
                    androidx.activity.compose.BackHandler(editor != null) { editor = null }
                    val draft = editor
                    if (draft != null) ExpenseEditScreen(draft, { editor = null }, service::saveEditorDraft, { editor = null }, groups)
                    else holder.SaveableStateProvider("detail") { ReportDetailScreen(state, { finish() }, model::loadMore, model::retry,
                        { editor = it.toEditorDraft() }, {}, {}, {}, categoryGroups = groups,
                        onChangeCategories = { ids, choice ->
                            val start = android.os.SystemClock.elapsedRealtime()
                            service.changeCategories(ids,choice).also { android.util.Log.i("BatchPreview", "result=$it elapsedMs=${android.os.SystemClock.elapsedRealtime()-start}") }
                        }, onBatchSaved = { android.util.Log.i("BatchPreview", "saved=$it") }) }
                }
            } }
        }
    }
    override fun onDestroy() { sessions.retain(emptySet()); super.onDestroy(); db.close() }
}
