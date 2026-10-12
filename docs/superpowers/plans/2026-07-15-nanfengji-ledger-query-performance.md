<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记统一只读查询与大账本性能实施计划

> **执行要求：** 使用 `superpowers:test-driven-development` 逐任务实施；每个任务先看到目标测试失败，再做最小实现。完成声明前使用 `superpowers:verification-before-completion`。不得并行代理，不得清理受保护工作区。

**目标：** 建立 `LedgerQueryRepository` 唯一只读入口，依次迁移首页、流水、图表及图表详情，移除页面全量账本消费，并把流水和详情的实体窗口限制在 300 条以内。

**架构：** Room 提供稳定游标明细、汇总和最小事实投影；Repository 统一解释 `LedgerQuery`、金额换算、有效分类和日期分桶；页面专属 ViewModel 输出结构化状态；Compose 只展示。写入仍唯一经过 `LedgerMutationService`。

**技术栈：** Kotlin 2.0.20、Jetpack Compose、Room 2.6.1、Coroutines/Flow、JUnit4、AndroidX instrumented tests。

**依据规格：** `docs/superpowers/specs/2026-07-15-nanfengji-ledger-query-performance-design.md`

---

## 执行保护与共同规则

- Git 根目录是上一级 `C:\Users\Administrator\Documents\软件开发`；每个任务开始和结束都检查 `git status --short`。
- 只暂存本计划明确列出的文件；`docs/CURRENT_HANDOFF.md`、`docs/next-codex-prompt.md` 和未跟踪的 A 计划均为受保护成果。
- 不执行 reset、restore、checkout、clean、stash，不删除未知文件。
- 不运行 `connectedDebugAndroidTest`，不操作模拟器、Find N5、截图或真实账本，除非南烛枫在对应阶段再次明确授权。
- B0–B4 各自形成检查点；上一阶段最小验证通过后才进入下一阶段。
- 页面迁移不得改变视觉；饼图保持不变。

## Task 1：固定查询值对象、游标和日期半开区间

**文件：**

- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/domain/ledger/query/LedgerQuery.kt`
- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/domain/ledger/query/LedgerDateRanges.kt`
- 新建测试：`app/src/test/java/com/nanzhufeng/expensecapture/domain/ledger/query/LedgerQueryTest.kt`
- 新建测试：`app/src/test/java/com/nanzhufeng/expensecapture/domain/ledger/query/LedgerDateRangesTest.kt`

**步骤：**

1. 写失败测试，覆盖空查询、日期/来源/分类/事件/纳入状态、规范商户、币种、有效分类及固定倒序。
2. 写失败测试，覆盖 TODAY/WEEK/MONTH/YEAR/CUSTOM 转换为 `[startInclusive, endExclusive)`，周一开始、跨年和目标 `ZoneId`。
3. 运行：

   `./gradlew testDebugUnitTest --tests "*LedgerQueryTest" --tests "*LedgerDateRangesTest"`

   预期：因类型尚不存在而失败。
4. 实现不可变的 `LedgerQuery`、`LedgerCursor`、`LedgerPageDirection`、`LedgerPageRequest`；限制单页最大 50。
5. 实现纯日期范围转换，不依赖 Compose 或 Room。
6. 重跑上述测试，预期通过。
7. 提交：`feat: 定义统一账本查询合同`

## Task 2：建立 SQL 生成边界与轻量投影

**文件：**

- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/data/db/LedgerQueryProjection.kt`
- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/data/repository/LedgerQuerySql.kt`
- 新建测试：`app/src/test/java/com/nanzhufeng/expensecapture/data/repository/LedgerQuerySqlTest.kt`

**步骤：**

1. 写失败测试，检查所有可下推条件都使用绑定参数，不拼接用户文本。
2. 覆盖首次页、向旧页、向新页、相同时间戳按 `id` 排序以及 `limit + 1` 终点探测。
3. 覆盖有效分类候选条件：已明确二级分类的记录按存储一级分类筛选；`OTHER_ABNORMAL` 或空二级分类进入 Repository 精确分类，不在 SQL 复制关键词规则。
4. 运行：

   `./gradlew testDebugUnitTest --tests "*LedgerQuerySqlTest"`

   预期失败。
5. 实现 `LedgerAmountFact`、`LedgerCategoryFact`、`LedgerSummaryRow`、`LedgerSourceStatusRow` 等最小投影。
6. 实现生成 `SimpleSQLiteQuery` 的内部构建器；只允许固定列名和枚举维度，所有值走参数。
7. 重跑测试，预期通过。
8. 提交：`feat: 建立账本查询 SQL 边界`

## Task 3：新增 Room 只读入口和 18→19 索引迁移

**文件：**

- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseEntity.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseDao.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt`
- 新建测试：`app/src/androidTest/java/com/nanzhufeng/expensecapture/data/db/LedgerQueryDaoInstrumentedTest.kt`
- 修改测试：`app/src/androidTest/java/com/nanzhufeng/expensecapture/data/db/ExpenseDatabaseMigrationInstrumentedTest.kt`
- 修改所有显式实现 `ExpenseDao` 的 JVM/Android 测试桩，使其实现新增只读方法；不改变测试语义。

**步骤：**

1. 先写 Android 测试源码：插入同时间戳、混合来源/分类/事件记录，验证双向游标无重复无遗漏。
2. 在迁移测试中增加 18→19：迁移前后行数和样本字段一致，并存在四个设计索引。
3. 运行：

   `./gradlew compileDebugAndroidTestKotlin`

   预期：新增 DAO/迁移尚未实现而失败。
4. 在 `ExpenseDao` 增加 `@RawQuery(observedEntities = [ExpenseEntity::class])` 的页面、汇总、事实投影观察方法，以及来源状态聚合。
5. 为 `ExpenseEntity` 声明 `(timestamp,id)`、`(source,timestamp,id)`、`(l1Category,timestamp,id)`、`(eventType,includedInSpending,timestamp,id)` 索引。
6. 数据库版本升至 19；`MIGRATION_18_19` 只执行 `CREATE INDEX IF NOT EXISTS`，并加入 `MIGRATIONS`。
7. 修复受影响的显式 DAO 测试桩，仅返回空 Flow/受控结果。
8. 重跑 Android 测试源码编译，预期通过。此任务不运行设备测试。
9. 提交：`feat: 增加账本查询索引与 Room 入口`

## Task 4：实现 `LedgerQueryRepository` 与精度对照

**文件：**

- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/data/repository/LedgerQueryRepository.kt`
- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerQueryRepository.kt`
- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/data/repository/LedgerQueryAggregation.kt`
- 新建测试：`app/src/test/java/com/nanzhufeng/expensecapture/data/repository/LedgerQueryAggregationTest.kt`
- 新建测试：`app/src/test/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerQueryRepositoryTest.kt`

**步骤：**

1. 写失败测试，对照现有 `amountInCny()`：人民币/港币/美元、退款后净额、收入、排除项和零净额。
2. 写失败测试，对照 `CategoryClassifier.effectiveExpenseCategory()`：已存二级分类、OTHER、空二级分类及商户/备注推断。
3. 写失败测试，覆盖日期/分组/分类/商户/来源/币种分桶及商户前 10 稳定排序。
4. 写失败测试，覆盖页面结果 `limit <= 50`、双向游标、`endReached`、同时间戳稳定性。
5. 运行：

   `./gradlew testDebugUnitTest --tests "*LedgerQueryAggregationTest" --tests "*RoomLedgerQueryRepositoryTest"`

   预期失败。
6. 实现 Repository。SQL 汇总先按 Region 保留原币净额，Repository 只调用 `Money.toCny()`；有效分类只调用 `CategoryClassifier`。
7. 有效分类详情使用候选轻量投影逐批扫描并筛选，单次只物化最多 50 个完整实体；不把完整实体列表放入状态。
8. 聚合运行在注入的后台 Dispatcher，测试使用受控 Dispatcher。
9. 重跑测试，预期通过。
10. 提交：`feat: 实现统一账本只读仓库`

## Task 5：注册唯一读取所有者并加边界护栏（B0 完成）

**文件：**

- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- 新建测试：`app/src/test/java/com/nanzhufeng/expensecapture/architecture/LedgerQueryBoundaryContractTest.kt`
- 修改：`docs/architecture-governance.md`

**步骤：**

1. 写失败的源码契约：UI/Composable 不得引用 DAO；新增页面 ViewModel 只能依赖 `LedgerQueryRepository`；兼容入口暂时允许仅出现在现有 `CapturePanelViewModel`。
2. 在 Application 构造唯一 `RoomLedgerQueryRepository`，不建立第二个 DAO 或缓存所有者。
3. 在所有权地图登记“流水只读查询与聚合”，状态标为“B0 已建立，页面迁移中”。
4. 运行 Task 1–4 JVM 测试、边界契约和 `compileDebugAndroidTestKotlin`。
5. 预期全部通过后提交：`docs: 登记统一账本读取所有者`

## Task 6：首页 ViewModel 与结构化日历数据（B1）

**文件：**

- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/HomeViewModel.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarData.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCard.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- 新建/修改测试：`app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/HomeViewModelTest.kt`
- 修改测试：`app/src/test/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarDataTest.kt`
- 保留并重跑：`app/src/test/java/com/nanzhufeng/expensecapture/ui/home/HomeInteractionContractTest.kt`

**步骤：**

1. 写失败测试：今天/本周/本年/全部摘要、日历日期范围变更、月趋势和 Loading/Ready/Empty/Error。
2. 把日历聚合输入从 `ExpenseEntity` 改成按 LocalDate 的结构化金额，不改变日/周/月/年生成、百分比和两位金额语义。
3. 实现 `HomeViewModel`，只观察摘要和所需日期分桶；无 `List<ExpenseEntity>` 字段。
4. `HomeScreen` 改接 `HomeUiState`；今天、本周、本年、全部顺序与四个点击回调保持不变。
5. MainActivity 注册并收集 HomeViewModel；消费日历筛选变化通过明确方法更新查询。
6. 运行首页、日历、金额展示和导航定向测试。
7. 运行 `compileDebugAndroidTestKotlin assembleDebug`；不安装设备。
8. 提交：`refactor: 首页改用结构化账本摘要`

## Task 7：流水分组摘要与 300 条双向窗口引擎

**文件：**

- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/LedgerWindow.kt`
- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/LedgerViewModel.kt`
- 新建测试：`app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/LedgerWindowTest.kt`
- 新建测试：`app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/LedgerViewModelTest.kt`

**步骤：**

1. 写失败测试：首次 50 条、向旧/向新加载、重复页拒绝、同键稳定、达到 300 条后按浏览方向淘汰远端窗口。
2. 写失败测试：日期/来源/分类/分组变化取消旧查询并清空游标；旧 Flow 迟到结果不得混入新查询。
3. 写失败测试：分组摘要跨明细窗口连续，只能展开一个分组，错误保留现有窗口并可重试。
4. 实现纯 `LedgerWindow`，在加入页面前按 `id` 和稳定游标验证；重复或顺序漂移抛出结构化实现错误，不静默 `distinctBy`。
5. 实现 `LedgerViewModel`，持有筛选、分组摘要、展开项、窗口和加载状态；日期根状态由 MainActivity 从 `AppNavigationState` 同步。
6. 运行两个定向测试，预期通过。
7. 提交：`feat: 建立流水有界窗口状态`

## Task 8：流水页面迁移（B2）

**文件：**

- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelViewModel.kt`
- 新建测试：`app/src/test/java/com/nanzhufeng/expensecapture/ui/capture/LedgerReadBoundaryContractTest.kt`
- 修改相关流水 UI/导航测试。

**步骤：**

1. 写失败源码契约：`CapturePanelScreen` 不得读取 `CapturePanelUiState.expenses/nonExpenseEvents`，不得对完整账本调用 `distinctBy/filter/sorted/groupBy`。
2. 页面改接 `LedgerUiState`，沿用现有分组卡、日标题、流水卡和筛选弹层；只渲染分组摘要及展开组窗口。
3. 列表接近较旧/较新边界时调用 ViewModel 加载；加载和错误提示不遮挡已有数据。
4. 编辑、复制、退款、删除回调保持原路径，仍调用 `LedgerMutationService`。
5. MainActivity 注册 LedgerViewModel；底栏显式选择时同时重置 ViewModel 筛选，系统返回不重置。
6. 运行 LedgerWindow、LedgerViewModel、导航、流水变更和边界契约测试。
7. 运行 `compileDebugAndroidTestKotlin assembleDebug`。
8. 提交：`refactor: 流水页改用有界查询窗口`

## Task 9：图表结构化状态和轻量详情描述

**文件：**

- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/AnalyticsViewModel.kt`
- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/ReportDetailViewModel.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/ui/navigation/AppNavigationState.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/AppNavigationViewModel.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- 修改测试：`app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/AnalyticsViewModelTest.kt`
- 新建测试：`app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/ReportDetailViewModelTest.kt`
- 新建测试：`app/src/test/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsReadBoundaryContractTest.kt`

**步骤：**

1. 写失败测试，对照现有图表总额、日趋势、分类、商户前 10、来源和币种结果。
2. 写失败导航契约：`ReportDrilldown` 只能含标题和 `LedgerQuery`，不得含 `ExpenseEntity` 或 List。
3. 实现真实 AnalyticsViewModel，持有范围、图表模式、维度、结构化摘要/分桶和读取状态。
4. `AnalyticsScreen` 只渲染结构化数据；饼图代码、分类数量、扇区顺序和点击语义不变。
5. 实现 ReportDetailViewModel，复用 `LedgerWindow`，详情数量来自摘要，实体最多 300 条。
6. `ReportDetailScreen` 改接详情状态，保留现有卡片写入回调。
7. 运行图表、详情、导航、金额和边界契约测试。
8. 运行 `compileDebugAndroidTestKotlin assembleDebug`。
9. 提交：`refactor: 图表与详情改用结构化查询`

## Task 10：移除全量生产读取兼容路径（B4）

**文件：**

- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepository.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepositoryImpl.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseDao.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelViewModel.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- 修改受影响测试桩和 `ExpenseRepositoryImplTest.kt`。
- 修改：`app/src/test/java/com/nanzhufeng/expensecapture/architecture/LedgerQueryBoundaryContractTest.kt`

**步骤：**

1. 用 `rg` 枚举 `observeExpenses()`、`observeAll()` 和 `CapturePanelUiState.expenses/nonExpenseEvents` 的全部生产消费者；先保存结果作为删除依据。
2. 写失败契约，要求上述全量 Flow 在生产源码不存在；允许备份使用明确的 suspend `listAll()` 保真通道。
3. `CapturePanelViewModel` 只保留通知来源设置、聚合来源状态和现有写入动作，不再持有实体列表。
4. 删除 `ExpenseRepository.observeExpenses()`、实现和 DAO `observeAll()`；修复测试桩。
5. 重跑首页、流水、图表、详情、来源状态、写入边界和模块边界测试。
6. 运行 `compileDebugAndroidTestKotlin assembleDebug`。
7. 提交：`refactor: 移除页面全量账本读取`

## Task 11：B 阶段静态、构建和文档收口

**文件：**

- 修改：`docs/architecture-governance.md`
- 修改：`docs/CURRENT_HANDOFF.md`（仅追加 B 阶段事实，保留现有受保护内容）
- 新建：`docs/superpowers/design-qa/2026-07-15-ledger-query-performance.md`

**步骤：**

1. 更新所有权状态为 B 已统一，记录兼容入口已移除。
2. QA 文档逐项记录：完成定义、测试命令、实际结果、未做设备验证和已知警告。
3. 在新的唯一 ASCII 镜像执行最小充分验证：

   `./gradlew testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug --rerun-tasks`

4. 检查 JVM 测试数、失败数、Android 测试源码编译和 APK 生成；计算 APK SHA-256。
5. 只在能精确隔离本轮追加内容时暂存 `CURRENT_HANDOFF.md`；否则保留为受保护未提交成果并在 QA 文档引用。
6. 提交其余可隔离文档：`docs: 记录大账本查询阶段验证`

## Task 12：模拟器只读功能与性能验收

**前置门槛：** 必须再次获得南烛枫对 `emulator-5554` 的明确授权。未授权则本任务保持“待验证”，不得把构建结果写成模拟器通过。

**步骤：**

1. 记录目标设备、当前包和新 APK 哈希。
2. 仅执行 `adb install -r`，不得卸载、清数据或改变数据库。
3. 核验首页四入口、消费日历、流水筛选/分组/展开、图表外围、饼图和图表详情返回。
4. 对现有约 13077 条账本执行只读性能采样：页面反馈时延、流水连续滚动 10 秒、gfxinfo 帧分布和最长冻结帧。
5. 通过调试只读指标或测试日志证明流水/详情实体窗口不超过 300；不得导出或改写账本制造条件。
6. 更新 QA 与 CURRENT_HANDOFF，分别记录功能、帧数据、证据限制和 Find N5 未验证边界。
7. 提交：`docs: 记录大账本模拟器验收`

## B 阶段完成审计

逐项检查规格第 12 节八条完成定义。任何一项只有间接证据、缺少测试覆盖或设备结果未获授权时，都不得宣称 B 完成；应明确标为待验证并继续取得证据。B 完成并形成检查点后，才进入子项目 C 的独立详细规格。
