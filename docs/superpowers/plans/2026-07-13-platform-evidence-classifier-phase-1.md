<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 平台证据分类器（第一阶段）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在不写入真实账本、不改动现有 `SourceType` 的前提下，把南烛枫确认的逐平台强/重要证据规则实现为可独立回归的纯分类器。

**Architecture:** 新分类器只接受已经标记为“当前订单区”的 OCR 行，输出平台、判定层级和命中证据。广告、推荐、评论和系统栏在进入分类器前标为排除区，分类器绝不读取它们。第一阶段不接线 `ScreenshotEvidenceCoordinator`，以免未完成的跨平台验证改变自动入账行为。

**Tech Stack:** Kotlin、JUnit4、本地 JVM 单元测试。

## 全局约束

- 截图 + OCR 为主路径；通知仅兼容，不为本任务扩张。
- 平台归属表示实际消费平台；商家/支付文本中的核心平台强依据高于付款容器。
- 强依据命中一次即可归属；同一平台两个及以上重要依据可归属；不得跨平台拼凑。
- `账单详情`单独不得判支付宝；`账单详情 + 全部账单`才是支付宝强组合。
- `京东白条 -> 京东`、`信用卡 -> 银行卡`，无法归属为其他；退款/取消不因平台识别变为支出。
- 只读取当前订单区；推荐、广告、猜你喜欢、评论和系统栏全部排除。
- 不连接生产账本、不安装真机、不运行整批 OCR、不开启其他平台真机回归。

---

### Task 1: 纯平台规则模型与回归用例

**Files:**

- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotPlatformEvidenceClassifier.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotPlatformEvidenceClassifierTest.kt`

**Interfaces:**

- Produces `ScreenshotPlatform`：`ALIPAY`、`DIDI`、`JD`、`GAODE`、`WECHAT_PAY`、`PINDUODUO`、`MEITUAN`、`BANK_CARD`、`OTHER`。
- Produces `PlatformEvidenceArea`：`ORDER_HEADER`、`MERCHANT_OR_PAYMENT`、`ORDER_DETAIL`、`SETTLEMENT`、`EXCLUDED`。
- Consumes `PlatformEvidenceLine(text, area)`；仅前四种区域参与命中。
- Produces `ScreenshotPlatformDecision(platform, tier, matchedEvidence)`；`tier` 为 `STRONG`、`IMPORTANT_COMBINATION`、`OTHER`。

- [x] **Step 1: 写失败测试**

```kotlin
@Test fun merchantPlatformWinsOverAlipayContainer() {
    val decision = ScreenshotPlatformEvidenceClassifier.classify(
        listOf(
            line("账单详情", ORDER_HEADER),
            line("全部账单", ORDER_HEADER),
            line("收款方 京东商城", MERCHANT_OR_PAYMENT)
        )
    )
    assertEquals(ScreenshotPlatform.JD, decision.platform)
    assertEquals(PlatformDecisionTier.STRONG, decision.tier)
}

@Test fun recommendationPlatformWordIsIgnored() {
    val decision = ScreenshotPlatformEvidenceClassifier.classify(
        listOf(
            line("订单已完成", ORDER_HEADER),
            line("商品费用", ORDER_DETAIL),
            line("京东好物推荐", EXCLUDED)
        )
    )
    assertEquals(ScreenshotPlatform.OTHER, decision.platform)
}
```

补齐表驱动断言：支付宝直接词/强组合/`账单详情`单独；滴滴任一强词；京东、 高德、拼多多的重要依据两项；微信支付强组合；美团会员+配送组合；`京东白条`、`信用卡`映射；单个重要依据不归属；退款词不改变平台判定层级。

- [x] **Step 2: 运行失败测试，确认失败原因是分类器尚不存在**

Run: `./gradlew :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.screenshot.ScreenshotPlatformEvidenceClassifierTest --no-daemon`

Expected: 失败，提示 `ScreenshotPlatformEvidenceClassifier` 未解析；不得因编译环境中文路径的 runner 问题把它解释为断言结果。

- [x] **Step 3: 写最小实现**

```kotlin
internal object ScreenshotPlatformEvidenceClassifier {
    fun classify(lines: List<PlatformEvidenceLine>): ScreenshotPlatformDecision {
        val orderLines = lines.filter { it.area != PlatformEvidenceArea.EXCLUDED }
        // 先检查商家/支付区的直接平台词，再检查页面强组合，最后检查同平台重要词数量。
    }
}
```

实现必须把每项命中与其区域放入 `matchedEvidence`，不从金额、时间、商品地址或广告文字反推平台。不同平台同优先级的未来冲突返回 `OTHER`，保留命中证据，不能猜测。

- [x] **Step 4: 运行通过测试**

Run: `./gradlew :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.screenshot.ScreenshotPlatformEvidenceClassifierTest --no-daemon`

Expected: 指定测试通过；如中文路径 runner 无法进入断言，仅在物理 `C:` ASCII 镜像运行同一条命令，并在交接中分开记录。

- [x] **Step 5: 不提交**

当前工作树含大量用户未提交成果；保留变更，不暂存、不提交、不清理任何未知文件。

### Task 2: 将订单页提取器改用纯分类器（第二个独立验收任务）

**Files:**

- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidence.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidenceTest.kt`

**Interfaces:**

- Consumes Task 1 的 `ScreenshotPlatformDecision`。
- Produces既有 `ScreenshotOrderPageEvidence.platform`，但不改变金额、商家、时间或 `isCertified` 判定。

- [x] **Step 1: 写失败测试**

为“支付宝账单容器 + 当前订单收款方京东”写提取器回归，期望平台为 `JD`；再为“推荐区京东”写回归，期望不把订单误归京东。

- [x] **Step 2: 运行并观察失败**

Run: `./gradlew :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderPageEvidenceTest --no-daemon`

- [x] **Step 3: 最小接线**

仅从已识别的页眉、商家/支付、订单详情、结算字段创建 `PlatformEvidenceLine`；不把整页 OCR 直接交给分类器。无空间/区块归属的文本默认不作为强依据。

- [x] **Step 4: 定向通过**

Run: `./gradlew :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderPageEvidenceTest --no-daemon`

- [x] **Step 5: 停止检查点**

不接线协调器、不改变自动入账；由南烛枫审阅离线结果后再决定是否进入下一任务。

### Task 3: 自动录入接线与逐平台样本验证（后续，当前不执行）

此任务依赖 Task 2 和南烛枫对离线结果的确认。先完成当前交接规定的美团多样本真机验收；其他平台各自通过真实样本矩阵后，才允许接入自动账本。`SourceType` 的展示映射、`其他`平台显示、`京东白条`与信用卡旧值兼容也在此任务单独设计和测试，不能与纯规则模型混在一起修改。

## 计划自检

- 规则覆盖：Task 1 覆盖已批准的强/重要依据、优先级、区域排除、映射和其他兜底；Task 2 只接线订单页提取；Task 3 明确隔离生产账本和真机验证。
- 类型一致性：Task 1 公开的模型是 Task 2 唯一依赖；Task 2 不修改 `SourceType`。
- 范围：第一阶段只有一个纯 Kotlin 分类器与其单元测试，未把跨平台规则直接写进协调器。
