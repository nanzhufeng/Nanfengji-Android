<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记子项目 B：统一只读查询与大账本性能设计

> 日期：2026-07-15（Asia/Shanghai）
> 状态：待书面复核
> 上位设计：`2026-07-15-nanfengji-unified-ux-performance-stability-design.md`

## 1. 目标与任务契约

### 唯一目标

在不改变账本事实、写入规则、页面视觉和现有交互语义的前提下，建立流水只读查询的唯一所有者，使首页、流水、图表及图表详情不再长期持有或在 Compose 中遍历完整账本，并在现有约 13077 条流水基线上保持稳定、及时和有界的内存使用。

### 允许范围

- `ExpenseDao` 的只读查询、只读投影和必要索引。
- 新的 `LedgerQueryRepository`、查询合同、映射与精度对照。
- `HomeViewModel`、`LedgerViewModel`、`AnalyticsViewModel` 及页面专属结构化状态。
- 首页、流水、图表和图表详情的读取接线。
- `CapturePanelViewModel` 的全量流水职责收窄。
- 最后一个生产消费者迁移后，移除 `ExpenseRepository.observeExpenses()` 兼容入口。
- 与上述边界直接相关的定向测试、架构护栏和交接文档。

### 明确禁止

- 不改变 `LedgerMutationService`、截图裁决、导入、通知、订阅或恢复的写入语义。
- 不改写、删除、补造或迁移真实流水内容；数据库迁移只建立索引。
- 不改变首页、流水、图表及详情的视觉结构；饼图分类、扇区和点击语义保持不变。
- 不把分页重复、缺页或排序漂移用 UI `distinctBy`、缓存快照或静默回退掩盖。
- 不新增磁盘缓存，不让导航状态、Saveable 状态或单例长期保存完整流水。
- 不引入 Paging 3；如未来需要，仍只能作为 `LedgerQueryRepository` 内部实现并另行设计。
- 不顺带整理其他大文件、存储目录或未触及页面；这些属于 C、D 子项目。

### 停止条件

按 B0、B1、B2、B3、B4 顺序推进，每一阶段达到自己的最小验收后停止并检查工作区；同一失败边界两次最小修复无效时停止补丁，回查查询合同与真实数据流。

## 2. 当前事实与问题边界

### 已确认数据流

当前读取链路为：

`ExpenseDao.observeAll()`
`-> ExpenseRepository.observeExpenses()`
`-> CapturePanelViewModel / CapturePanelUiState`
`-> 首页、流水、图表共同消费完整 ExpenseEntity 列表`

其中：

- `CapturePanelUiState.fromRows()` 每次对完整列表拆分支出/非支出，计算今天、本周、本年、币种和来源状态。
- 首页再次对 `state.expenses` 求全部总额、日历分桶和当月逐日分桶。
- 流水页面把支出与其他事件重新合并，执行 `distinctBy`、日期/来源/分类筛选、排序和分组。
- 图表页面筛选完整列表后构造 `AnalyticsUiState`，再次执行分类、商户、来源和币种聚合。
- `ReportDrilldown` 当前直接持有 `List<ExpenseEntity>`，图表详情会把完整明细列表放入导航状态。
- 数据库 `expenses` 表当前没有为时间范围和稳定排序建立专用索引。

### 根因判断

问题不是单个 Composable 缺少 `remember`，而是读取概念没有唯一所有者：同一组筛选、排序和聚合规则同时存在于 ViewModel、首页、流水和图表。继续增加页面缓存只能延迟计算，无法限制完整实体列表、导航状态和长期内存占用。

## 3. 方案选择

### 采用方案：项目自有查询合同与游标窗口

- Repository 对外提供查询、摘要、分桶和稳定页面。
- 首页和图表只消费结构化摘要/分桶。
- 流水先加载轻量分组摘要，仅为当前展开分组加载明细窗口。
- 明细按 `(timestamp, id)` 游标分页，默认 50 条，内存最多 300 条。
- 图表详情导航只保存可恢复的查询描述，详情页面独立加载明细窗口。

### 不采用 Paging 3 的原因

当前流水不是单一连续平铺列表，而是“全部分组标题 + 同一时刻仅一个展开分组”。直接引入 Paging 3 仍需额外解决分组摘要、展开切换和窗口边界，并增加依赖与迁移面。自有游标合同更接近当前交互，且公开入口不绑定框架。

### 不采用后台全量缓存的原因

把完整列表移到后台线程只能降低主线程阻塞，仍会长期保留全部 `ExpenseEntity`、原始文本和导航明细，无法满足内存上限和长期稳定目标。

## 4. 唯一所有者与公开合同

### 4.1 `LedgerQueryRepository`

`LedgerQueryRepository` 是 App 流水只读查询的唯一业务入口。页面、ViewModel 和共享 UI 不得直接访问 `ExpenseDao`。

公开能力限定为：

- `observePage(query, pageRequest)`：观察一个稳定明细页。
- `observeSummary(query)`：观察数量、支出、收入、净额及必要币种小计。
- `observeBuckets(query, dimension)`：观察按日期、流水分组、分类、商户、来源或币种组织的结构化分桶。
- `observeSourceStatuses()`：观察设置页所需的来源计数和最新时间，不返回完整流水。
- `findExpense(id)`：为编辑入口按标识读取单条真实记录。

实现可以使用 Room 编译期查询和轻量投影；若某个现有领域规则无法在 SQL 中精确保真，可在 Repository 的后台调度器中对轻量投影聚合，但不得把完整实体交回页面。

### 4.2 `LedgerQuery`

查询对象承载：

- `startInclusive` 与 `endExclusive`；页面日期始终转换成半开区间，避免一天末尾毫秒和精度歧义。
- 来源、一级分类、事件类型、`includedInSpending` 状态。
- 图表详情使用的规范商户、币种或有效分类条件。
- 排序；本阶段生产排序固定为 `timestamp DESC, id DESC`。

空条件表示不过滤。查询对象是不可变值；ViewModel 负责从页面筛选状态生成它，Composable 不得再次解释同一条件。

### 4.3 页面请求与游标

- `LedgerPageRequest` 包含 `limit`、可空锚点游标和 `OLDER / NEWER` 方向；首次请求没有锚点。
- `LedgerCursor` 只包含上一页最后一条记录的 `timestamp` 与 `id`。
- 向旧记录读取的条件为：`timestamp < cursor.timestamp OR (timestamp = cursor.timestamp AND id < cursor.id)`；向新记录读取使用严格相反条件，并在 Repository 返回前恢复统一倒序。
- 页面结果包含明细、较新/较旧两端游标和对应的 `endReached`，不得依赖页码或 OFFSET。
- `limit` 默认 50，单次最大 50；ViewModel 最多保留最近 300 条。
- 达到 300 条后继续浏览时丢弃距离当前视口最远的窗口；返回被丢弃区域时用保留的边界游标按相反方向重新读取，不能无限增长。

## 5. 精度与结构化读取模型

### 5.1 金额

- 所有净额继续使用 `(amount - max(refundAmount, 0)).coerceAtLeast(0)`。
- 汇率只由 `Money.toCny()` 持有；SQL 不复制 HKD/USD 汇率常量。
- SQL 可以先按维度和 `Region` 汇总原币净额，Repository 再调用 `Money.toCny()` 合并成人民币结果。
- 收入、支出、退款后净额和 `includedInSpending` 的现有含义保持不变。

### 5.2 分类

图表分类继续以 `CategoryClassifier.effectiveExpenseCategory()` 为唯一有效分类规则。若 SQL 无法复现该规则，查询层读取最小分类事实投影，在后台调用该领域规则；不得只按数据库 `l1Category` 聚合造成展示变化。

### 5.3 日期与时区

- ViewModel 使用当前 `ZoneId` 将日、周、月、年和自定义日期转换为 epoch 半开区间。
- 周起点继续为星期一。
- 日期分桶必须使用同一 `ZoneId`；跨日、跨月、跨年和夏令时边界均用契约样本验证。
- 不用格式化后的显示文本参与排序或查询。

### 5.4 分组连续性

- 流水分组摘要返回稳定 `groupKey`、标题所需起止时间、记录数、收入和支出。
- 分组标题来自完整查询范围的分桶，不依赖当前明细页，因此不能因分页重复或消失。
- 当前展开分组会作为附加日期范围进入明细查询；一个明细窗口不会跨越其他分组。
- 同时间戳记录按 `id DESC` 保持稳定顺序。

## 6. 页面状态与迁移

### 6.1 B0：查询基础

建立查询模型、投影、Repository 实现、索引迁移和精度对照，不接页面。此阶段保留 `observeExpenses()` 兼容入口。

数据库从 18 升至 19，仅增加以下只读索引：

- `(timestamp, id)`：默认时间窗口和稳定排序；SQLite 可反向扫描以满足倒序查询。
- `(source, timestamp, id)`：来源筛选。
- `(l1Category, timestamp, id)`：分类筛选。
- `(eventType, includedInSpending, timestamp, id)`：支出汇总和图表范围。

迁移不得更新任何行内容；迁移测试核对索引存在、行数不变和抽样记录不变。

### 6.2 B1：首页

新增 `HomeViewModel`，其状态只包含：

- 今天、本周、本年、全部支出摘要。
- 当前消费日历所需日期范围分桶。
- 当前月逐日趋势分桶。
- `Loading / Ready / Empty / Error` 与可选刷新失败提示。

`HomeScreen`、`SpendingCalendarCard` 和月趋势卡只消费结构化结果，不接收 `ExpenseEntity` 列表。四个首页入口仍分别发送 `TODAY / WEEK / YEAR / ALL`，顺序和视觉保持 A 阶段结果。

### 6.3 B2：流水

新增 `LedgerViewModel`，持有：

- 从 `AppNavigationState` 接入的日期范围，以及页面自己的来源、分类和分组模式。
- 当前查询的总数量/汇总、完整分组摘要、当前展开分组。
- 当前展开分组的有界明细窗口、加载更多状态和可重试错误。

`LedgerInteractionState` 继续保存列表位置、筛选控件和展开选择；根日期仍由 `AppNavigationState` 持有，不建立第二份导航事实。

筛选、分组或展开项改变时取消旧查询并重置窗口。Compose 只渲染结构化分组与当前窗口，不再执行全量 `distinctBy`、筛选、排序或 `groupBy`。

### 6.4 B3：图表与详情

现有空壳 `AnalyticsViewModel` 改为真实页面状态所有者，持有范围、图表模式、维度、摘要和结构化分桶。

- 饼图、柱状图和总额卡消费 Repository 结果，视觉与排序语义保持不变。
- 商户榜仍只显示前 10 项。
- 点击总额、分类、商户、来源或币种时，生成 `ReportDrilldown(title, query)`。
- `ReportDrilldown` 不再携带 `List<ExpenseEntity>`。
- `ReportDetailViewModel` 按查询描述加载 50 条明细并有界翻页，详情数量来自摘要。
- 导航返回后详情 ViewModel 和窗口可释放；导航状态仅保留小型可恢复查询值。

### 6.5 B4：兼容入口收尾

首页、流水、图表、详情及设置来源状态全部迁移后：

- `CapturePanelViewModel` 只保留采集来源设置、来源状态和现有写入动作协调，不再暴露完整流水。
- 移除 `CapturePanelUiState.expenses/nonExpenseEvents` 及其全量算法。
- 确认没有生产消费者后删除 `ExpenseRepository.observeExpenses()` 与 `ExpenseDao.observeAll()`；`listAll()` 仅可保留给明确登记的备份/保真通道。
- 更新架构所有权表，静态护栏禁止页面和 ViewModel 重新消费全量观察入口。

## 7. 加载、错误与刷新

页面读取统一表达：

- `Loading`：首次查询，100ms 内出现骨架、进度或现有页面加载反馈。
- `Ready(data)`：结果可用。
- `Empty`：查询成功但无记录。
- `Error(reason, retry)`：首次查询失败，没有伪造空数据。

已有有效数据后刷新失败时保留旧数据并显示“刷新失败，可重试”，明确其为旧结果。不得在 Composable 中捕获异常后退回全量列表。

分页加载失败只影响下一页，当前窗口保持可操作；重试必须复用相同查询和游标。

## 8. 生命周期、缓存与内存边界

- 页面 ViewModel 使用 `SharingStarted.WhileSubscribed(5_000)` 或等价生命周期边界；页面长期不可见后停止查询流。
- 首页只持有有限日期分桶；图表只持有摘要和分桶；流水和详情各最多持有 300 条实体。
- 导航、SavedState、Composable `remember` 和 Application 单例不得保存完整账本。
- 本阶段不创建文件缓存、数据库缓存表或预计算快照，因此不会增加需要清理的持久缓存。
- Repository 可以有进程内、小型、按值复用的纯查询结果，但必须有明确上限并随无消费者释放；第一版默认不建立跨页面缓存。

## 9. 入口与消费者影响矩阵

| 入口 / 消费者 | 影响 | 唯一入口与边界 |
|---|---|---|
| 首页摘要、日历、月趋势 | 迁移 | `HomeViewModel -> LedgerQueryRepository` |
| 流水筛选、分组和明细 | 迁移 | `LedgerViewModel -> LedgerQueryRepository` |
| 图表及详情 | 迁移 | `AnalyticsViewModel / ReportDetailViewModel -> LedgerQueryRepository` |
| 设置来源状态 | 迁移查询方式 | 聚合状态，不返回完整流水 |
| 编辑、复制、退款、删除 | 写入不变 | 继续调用现有 `LedgerMutationService` |
| 手工、截图、通知、导入、订阅 | 不受影响 | 写入所有者不变 |
| 备份、恢复、导出 | 保真/协议不变 | 不改其快照与协议读取；不强行改成页面分页 |
| 导航与系统返回 | 小型描述替换大列表 | 根标签和流水日期仍由 `AppNavigationState` 持有 |
| Find N5、外部消费 App、截图链 | 不在本阶段 | 不自动操作或继承旧验收 |

## 10. 测试与验收

### 10.1 领域与 Repository 契约

- 混合人民币、港币、美元的净额与现有 `amountInCny()` 完全一致。
- 收入、退款、排除支出、普通支出和零净额结果一致。
- 日期半开区间覆盖日/周/月/年、自定义边界和相同时刻记录。
- 有效分类、商户、来源、币种分桶及商户前 10 排序与当前算法一致。
- 游标分页无重复、无遗漏；相同时间戳按 `id DESC` 稳定。
- 分组标题跨页面连续，切换筛选后旧页不能混入新查询。
- 18 -> 19 迁移只增加索引，行数和抽样行内容不变。

### 10.2 页面与入口契约

- 首页不接收完整实体列表，四个入口及金额语义不变。
- 流水 Composable 不执行完整账本的筛选、排序、去重或分组。
- 图表 Composable 不构造全量 `AnalyticsUiState`，详情导航不持有列表。
- 已迁移 ViewModel 不调用 `observeExpenses()` 或 DAO。
- 写入动作仍全部经过 `LedgerMutationService`。

### 10.3 构建

- 运行受影响 JVM 定向测试。
- 编译 Android 测试源码。
- 组装 Debug APK。
- 重跑受影响的流水变更、导航、金额展示、职责和模块依赖护栏。
- 中文路径出现工具链问题时新建唯一 ASCII 镜像，并把结果单独标注。

### 10.4 模拟器性能

在再次获得设备授权后，仅对 `emulator-5554` 使用 `adb install -r`，保留现有约 13077 条账本：

- 首页、流水、图表和图表详情可进入、返回并保持既有筛选语义。
- 页面切换后 100ms 内出现内容或加载反馈。
- 流水连续滚动 10 秒，95% 帧不超过 32ms，且没有超过 700ms 的冻结帧。
- 通过只读诊断确认页面窗口不超过 300 条，不制造、删除或修改账本数据。
- Find N5 结果另行授权和记录，不由模拟器替代。

## 11. 提交与回滚

- B0、B1、B2、B3、B4 分别形成小型检查点，不把全部迁移压成一个不可审查提交。
- 每阶段开始前确认受保护工作区；只暂存该阶段明确文件。
- 回滚只断开该阶段新读取接线并恢复上一兼容入口，不回退数据库内容、不删除用户数据。
- 18 -> 19 迁移只增索引；即使功能接线回退，索引保留也不改变业务数据。

## 12. 完成定义

子项目 B 只有同时满足以下条件才算完成：

1. `LedgerQueryRepository` 成为首页、流水、图表、详情和来源状态的唯一生产读取入口。
2. 三个主页面和图表详情均不持有或遍历完整账本。
3. 流水及详情明细内存窗口都有 300 条硬上限。
4. 所有金额、分类、日期、筛选、排序和明细结果通过对照契约。
5. `observeExpenses()` 与 `observeAll()` 没有生产消费者并已移除。
6. 定向测试、Android 测试源码编译和 Debug 构建通过。
7. 经单独授权后完成模拟器现有大账本的只读功能与性能采样。
8. 架构所有权和动态交接已更新，未验证的 Find N5 边界明确保留。
