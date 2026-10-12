<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 美团平台分类边界 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让截图自动收录在平台已识别为美团时，永不把账单自动归入出行交通，并让平台、分类在同一最终事件入口裁决。

**Architecture:** `CategoryClassifier` 增加可选的 `SourceType` 上下文，保持既有调用默认行为。截图协调器在最终写入前统一解析/保留来源，再用该来源重新计算分类；美团来源若分类候选为交通，降级为“其他 / 其他消费”，而不是猜测为其他食品或购物。平台与商品语义都明确时，商品语义仍正常产生食品、购物等类别。

**Tech Stack:** Kotlin、JUnit4、Jetpack Compose/Room 现有领域模型、ASCII 镜像 Gradle JVM 测试。

## Global Constraints

- 美团自动账单只按外卖、闪购、跑腿及其中实际商品/服务语义分类。
- 美团不归入任何“出行交通”二级分类：`打车公交`、`地铁高铁`、`飞机出行`、`加油停车`、`共享出行`。
- 分店、商场、地址和地名不能单独触发分类。
- 历史流水不静默重写；Find N5 仅允许 `adb install -r`，不得清数据、删除证据或修改未指定流水。
- 当前工作区很脏；不得 reset、restore、checkout、clean、stash 或提交混入其他人的改动。

---

### Task 1: 为平台分类边界建立失败用例

**Files:**
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalogTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt`

**Interfaces:**
- Consumes: `CategoryClassifier.classifyExpense(..., sourceType: SourceType = SourceType.UNKNOWN)`（本任务先按该目标签名编写测试）。
- Produces: 美团交通硬边界的领域回归和截图主链路回归。

- [ ] **Step 1: 添加领域失败用例**

```kotlin
@Test
fun `Meituan dairy branch with high speed rail location stays food`() {
    val result = CategoryClassifier.classifyExpense(
        merchant = "艾炒酸奶(苏州高铁吾悦店)",
        note = "商品费用",
        sourceType = SourceType.MEITUAN_MONTHLY_PAY
    )

    assertEquals(L1Category.FOOD, result.l1)
    assertEquals("饮料咖啡", result.l2)
}

@Test
fun `Meituan text never becomes transport even with rail words`() {
    val result = CategoryClassifier.classifyExpense(
        merchant = "美团闪购测试商户",
        note = "高铁票 G1234 车次 乘车",
        sourceType = SourceType.MEITUAN_MONTHLY_PAY
    )

    assertEquals(L1Category.OTHER_ABNORMAL, result.l1)
    assertEquals("其他消费", result.l2)
}
```

- [ ] **Step 2: 添加非美团正向对照**

```kotlin
@Test
fun `rail ticket remains transport outside Meituan`() {
    val result = CategoryClassifier.classifyExpense(
        merchant = "中国铁路12306",
        note = "高铁票 G1234 车次 乘车",
        sourceType = SourceType.UNKNOWN
    )

    assertEquals(L1Category.TRANSPORT, result.l1)
    assertEquals("地铁高铁", result.l2)
}
```

- [ ] **Step 3: 添加截图协调器端到端失败用例**

```kotlin
assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
assertEquals(SourceType.MEITUAN_MONTHLY_PAY, store.savedEvents.single().sourceType)
assertEquals(L1Category.FOOD, store.savedEvents.single().l1Category)
assertEquals("饮料咖啡", store.savedEvents.single().l2Category)
```

测试 OCR 文本必须包含：`黑金会员`、`安心闪购`、`已送达`、`艾炒酸奶（苏州高铁吾悦店）>`、`实付款 ¥24.70` 和 `订单信息`，避免依赖单独的“美团”字样。

- [ ] **Step 4: 在 ASCII 镜像运行失败测试**

Run:
```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME='C:\Users\Administrator\AppData\Local\Android\Sdk'
.\gradlew.bat :app:testDebugUnitTest --tests 'com.nanzhufeng.expensecapture.domain.model.CategoryCatalogTest' --tests 'com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest' --no-daemon
```

Expected: 新增的 `sourceType` 参数尚不存在或美团样本仍被归为交通，测试失败。

### Task 2: 让领域分类器接收并执行美团边界

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalog.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalogTest.kt`

**Interfaces:**
- Consumes: `SourceType`、现有 merchant/note/amount 文本语义。
- Produces: `fun classifyExpense(..., sourceType: SourceType = SourceType.UNKNOWN): CategoryChoice`。

- [ ] **Step 1: 扩展权威分类函数签名**

```kotlin
fun classifyExpense(
    primaryCategory: String = "",
    secondaryCategory: String = "",
    merchant: String = "",
    note: String = "",
    amount: Double? = null,
    sourceType: SourceType = SourceType.UNKNOWN
): CategoryChoice
```

默认值必须保留所有非截图旧调用的当前行为。

- [ ] **Step 2: 将现有 `when` 结果先保存为 `candidate`**

```kotlin
val candidate = when {
    // 保留现有全部语义分支。
    else -> CategoryChoice(L1Category.OTHER_ABNORMAL, "其他消费")
}
return if (sourceType == SourceType.MEITUAN_MONTHLY_PAY && candidate.l1 == L1Category.TRANSPORT) {
    CategoryChoice(L1Category.OTHER_ABNORMAL, "其他消费")
} else {
    candidate
}
```

不要在此处把美团交通候选改猜为食品、购物或其他细分类；只有已有商品/服务语义优先命中时保留其正常结果。

- [ ] **Step 3: 在 ASCII 镜像运行领域测试**

Run:
```powershell
.\gradlew.bat :app:testDebugUnitTest --tests 'com.nanzhufeng.expensecapture.domain.model.CategoryCatalogTest' --no-daemon
```

Expected: `BUILD SUCCESSFUL`，新增美团硬边界和非美团高铁票对照同时通过。

### Task 3: 在截图最终事件中先确定平台、再调用分类器

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinator.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt`

**Interfaces:**
- Consumes: `ParsedExpenseEvent.sourceType` 与 `CategoryClassifier.classifyExpense(..., sourceType)`。
- Produces: 每个截图事件在 `withCaptureLedgerNote` 返回前使用最终来源重算 `l1Category/l2Category`。

- [ ] **Step 1: 保留结构化订单页已确认的平台来源**

在 `toCertifiedExpenseEvent` 中先建立：

```kotlin
val resolvedSource = platform.toSourceType()
```

并在创建 `ParsedExpenseEvent` 时写入 `sourceType = resolvedSource`。分类调用传入同一 `resolvedSource`。

- [ ] **Step 2: 让旧页面回退和支付详情路径也在最终封装处重算分类**

将 `withCaptureLedgerNote(rawText)` 调整为：

```kotlin
val resolvedSource = if (rawText.contains("美团")) {
    SourceType.MEITUAN_MONTHLY_PAY
} else {
    sourceType
}
val category = CategoryClassifier.classifyExpense(
    merchant = merchant,
    note = rawText,
    amount = amount,
    sourceType = resolvedSource
)
return copy(
    l1Category = category.l1,
    l2Category = category.l2,
    sourceType = resolvedSource,
    ledgerNote = rawText.toCaptureLedgerNote()
)
```

这使结构化订单页保留其已识别的美团来源，而旧文本明确含“美团”时同样进入边界；不得把 `SourceType.IMAGE` 覆盖已确认的美团来源。

- [ ] **Step 3: 运行截图协调器回归**

Run:
```powershell
.\gradlew.bat :app:testDebugUnitTest --tests 'com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest' --no-daemon
```

Expected: `BUILD SUCCESSFUL`，新增艾炒酸奶端到端用例与既有美团时间、判重、金额小数点用例均通过。

### Task 4: 构建、Find N5 安全安装和真实复验边界

**Files:**
- Modify: `docs/CURRENT_HANDOFF.md`（仅在全部代码验证和安装成功后记录结果）

**Interfaces:**
- Consumes: Task 2/3 的通过结果与 Debug APK。
- Produces: 可区分 JVM、安装和真机截图复验的交接事实。

- [ ] **Step 1: 构建 Debug APK**

Run:
```powershell
.\gradlew.bat :app:assembleDebug --no-daemon
```

Expected: `BUILD SUCCESSFUL`。

- [ ] **Step 2: 仅覆盖安装 Find N5**

Run:
```powershell
adb -s 3B157F009E800000 install -r C:\nfg-ecs-screenshot-evidence-phase1-20260713\app\build\outputs\apk\debug\app-debug.apk
```

Expected: `Success`。不得使用卸载、清数据、`pm clear`、Replace/MERGE 或真实证据清理。

- [ ] **Step 3: 等待南烛枫在外部美团手工截图后，读取南枫记结果**

验收字段：该笔新截图的金额、商户、时间、平台为美团、分类不为出行交通；复截图不得新增重复流水。不得静默重写旧 `艾炒酸奶（苏州高铁吾悦店）` 流水。

- [ ] **Step 4: 更新动态交接**

仅记录实际执行过的 JVM 结果、安装结果、真机截图结果与历史流水未变更事实；不要把“安装成功”写成“真机新截图已通过”。

## Plan Self-Review

- 设计中的五条验收均对应 Task 1 至 Task 4：美团酸奶、含铁路词的美团、非美团铁路票、协调器终态断言和 Find N5 复验。
- 计划没有依赖新数据库、迁移或历史批量重算；范围限于统一分类入口与截图最终封装。
- 不使用提交步骤，原因是当前工作区包含大量受保护的未提交成果，不能创建混杂提交。
