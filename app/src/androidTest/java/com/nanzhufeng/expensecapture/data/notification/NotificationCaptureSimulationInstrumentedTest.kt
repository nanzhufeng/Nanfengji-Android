package com.nanzhufeng.expensecapture.data.notification

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nanzhufeng.expensecapture.data.db.AppDatabase
import com.nanzhufeng.expensecapture.data.parser.NotificationParser
import com.nanzhufeng.expensecapture.data.repository.createInstrumentedLedgerMutations
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationCaptureSimulationInstrumentedTest {
    private lateinit var db: AppDatabase
    private lateinit var coordinator: NotificationCaptureCoordinator

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        coordinator = NotificationCaptureCoordinator(
            RoomNotificationCapturePersistence(
                evidenceDao = db.notificationEvidenceDao(),
                mutations = db.createInstrumentedLedgerMutations()
            )
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun simulatedPlatformNotificationsCaptureExpectedSpendingRows() = runBlocking {
        val samples = listOf(
            NotificationSample(
                packageName = "com.tencent.mm",
                title = "微信支付",
                text = "收款方：星巴克中国\n金额：¥32.00\n支付成功",
                amount = 32.00,
                merchant = "星巴克中国",
                source = SourceType.WECHAT_PAY,
                category = L1Category.FOOD
            ),
            NotificationSample(
                packageName = "com.eg.android.AlipayGphone",
                title = "支付宝",
                text = "付款成功 ￥43.80\n商家：鸭喜香轻柠茶",
                amount = 43.80,
                merchant = "鸭喜香轻柠茶",
                source = SourceType.ALIPAY,
                category = L1Category.FOOD
            ),
            NotificationSample(
                packageName = "com.cmbchina.ccd.pluto.cmbActivity",
                title = "招商银行动账提醒",
                text = "您尾号1234的储蓄卡07月09日10:21快捷支付人民币329.00元，商户：电波条纹毛衣",
                amount = 329.00,
                merchant = "电波条纹毛衣",
                source = SourceType.BANK_CARD,
                category = L1Category.SHOPPING
            ),
            NotificationSample(
                packageName = "com.icbc",
                title = "信用卡动账提醒",
                text = "您尾号6666信用卡消费人民币299.00元，商户XUMA25F/W卫衣",
                amount = 299.00,
                merchant = "XUMA25F/W卫衣",
                source = SourceType.CREDIT_CARD,
                category = L1Category.SHOPPING
            ),
            NotificationSample(
                packageName = "com.jingdong.app.mall",
                title = "京东白条",
                text = "白条支付成功，交易金额¥599.00，商户：京东自营",
                amount = 599.00,
                merchant = "京东自营",
                source = SourceType.JD_BAITIAO,
                category = L1Category.SHOPPING
            ),
            NotificationSample(
                packageName = "com.sankuai.meituan",
                title = "美团月付",
                text = "月付支付成功，商家：美团外卖，金额42.80元",
                amount = 42.80,
                merchant = "美团外卖",
                source = SourceType.MEITUAN_MONTHLY_PAY,
                category = L1Category.FOOD
            )
        )

        samples.forEachIndexed { index, sample ->
            val event = NotificationParser.parse(
                packageName = sample.packageName,
                title = sample.title,
                text = sample.text,
                timestamp = 1_000L + index * 60_000L
            )

            assertNotNull("应该识别平台消费通知：${sample.title} ${sample.text}", event)
            assertEquals(sample.amount, event!!.amount, 0.001)
            assertEquals(sample.merchant, event.merchant)
            assertEquals(sample.source, event.sourceType)
            assertEquals("分类不匹配：${sample.merchant}", sample.category, event.l1Category)
            assertEquals(EventType.EXPENSE, event.eventType)
            assertTrue(event.includedInSpending)
            assertEquals(
                NotificationCaptureDecision.IMPORTED,
                coordinator.capture(sample.toPayload(1_000L + index * 60_000L))
            )
        }

        val rows = db.expenseDao().listIncludedExpenses(0L, 10 * 60_000L)
        assertEquals(samples.size, rows.size)

        samples.forEach { sample ->
            val row = rows.firstOrNull { it.merchant == sample.merchant }
            assertNotNull("流水中应该存在：${sample.merchant}", row)
            assertEquals(sample.amount, row!!.amount, 0.001)
            assertEquals(sample.source, row.source)
            assertEquals(sample.category, row.l1Category)
            assertEquals(EventType.EXPENSE, row.eventType)
            assertTrue(row.includedInSpending)
        }
        assertEquals(samples.size, db.notificationEvidenceDao().listAll().size)
    }

    @Test
    fun simulatedNonExpenseNotificationsDoNotIncreaseSpendingRows() = runBlocking {
        val samples = listOf(
            NonExpenseSample("com.eg.android.AlipayGphone", "支付宝", "退款成功，已退回¥43.80，商家：鸭喜香轻柠茶", EventType.REFUND),
            NonExpenseSample("com.tencent.mm", "微信支付", "转账给张三 ¥200.00 已完成", EventType.TRANSFER),
            NonExpenseSample("com.cmbchina.ccd.pluto.cmbActivity", "招商银行", "您尾号1234账户收入人民币8000.00元，工资到账", EventType.INCOME),
            NonExpenseSample("com.sankuai.meituan", "美团月付", "美团月付自动还款42.80元成功", EventType.REPAYMENT)
        )

        samples.forEachIndexed { index, sample ->
            val event = NotificationParser.parse(
                packageName = sample.packageName,
                title = sample.title,
                text = sample.text,
                timestamp = 1_000L + index * 60_000L
            )

            assertNotNull("应该识别但不计入支出：${sample.title} ${sample.text}", event)
            assertEquals(sample.eventType, event!!.eventType)
            assertEquals(
                NotificationCaptureDecision.IMPORTED,
                coordinator.capture(sample.toPayload(1_000L + index * 60_000L))
            )
        }

        val rows = db.expenseDao().listIncludedExpenses(0L, 10 * 60_000L)
        assertEquals(0, rows.size)
        assertEquals(samples.size, db.notificationEvidenceDao().listAll().size)
    }

    @Test
    fun simulatedFundInvestmentDeductionsDoNotIncreaseSpendingRows() = runBlocking {
        val recognizedSamples = listOf(
            NonExpenseSample(
                packageName = "com.chinamworld.bocmbci",
                title = "中国银行",
                text = "您尾号8899账户基金定投扣款人民币1,000.00元成功，商户：广发基金管理有限公司",
                eventType = EventType.TRANSFER
            ),
            NonExpenseSample(
                packageName = "com.chinamworld.bocmbci",
                title = "中国银行动账提醒",
                text = "您尾号8899账户基金申购扣款人民币10.00元，商户：华安基金管理有限公司",
                eventType = EventType.TRANSFER
            ),
            NonExpenseSample(
                packageName = "com.eg.android.AlipayGphone",
                title = "支付宝理财",
                text = "基金定投扣款成功 ￥10.00，产品：华安基金",
                eventType = EventType.TRANSFER
            )
        )

        recognizedSamples.forEachIndexed { index, sample ->
            val event = NotificationParser.parse(
                packageName = sample.packageName,
                title = sample.title,
                text = sample.text,
                timestamp = 1_000L + index * 60_000L
            )

            assertNotNull("基金扣款应该识别为非消费：${sample.title} ${sample.text}", event)
            assertEquals(sample.eventType, event!!.eventType)
            assertEquals(false, event.includedInSpending)
            assertEquals(
                NotificationCaptureDecision.IMPORTED,
                coordinator.capture(sample.toPayload(1_000L + index * 60_000L))
            )
        }

        val fundAppOnly = NotificationParser.parse(
            packageName = "com.gffunds.app",
            title = "广发基金",
            text = "定投申购受理成功，金额1000.00元",
            timestamp = 10_000L
        )
        assertNull("基金 App 自身业务提醒没有银行/支付扣款来源时直接忽略", fundAppOnly)

        val rows = db.expenseDao().listIncludedExpenses(0L, 10 * 60_000L)
        assertEquals(0, rows.size)
        assertEquals(recognizedSamples.size, db.notificationEvidenceDao().listAll().size)
    }

    private data class NotificationSample(
        val packageName: String,
        val title: String,
        val text: String,
        val amount: Double,
        val merchant: String,
        val source: SourceType,
        val category: L1Category
    ) {
        fun toPayload(timestamp: Long): NotificationCapturePayload = NotificationCapturePayload(
            packageName = packageName,
            appName = title,
            notificationKey = "simulation:$packageName:$timestamp",
            channelId = "simulation",
            channelName = "模拟通知",
            title = title,
            text = text,
            timestamp = timestamp
        )
    }

    private data class NonExpenseSample(
        val packageName: String,
        val title: String,
        val text: String,
        val eventType: EventType
    ) {
        fun toPayload(timestamp: Long): NotificationCapturePayload = NotificationCapturePayload(
            packageName = packageName,
            appName = title,
            notificationKey = "simulation:$packageName:$timestamp",
            channelId = "simulation",
            channelName = "模拟通知",
            title = title,
            text = text,
            timestamp = timestamp
        )
    }
}
