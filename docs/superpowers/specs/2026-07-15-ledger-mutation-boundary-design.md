<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记 P1：流水变更统一边界设计

> 日期：2026-07-15<br>
> 状态：已确认方向，待实施<br>
> 上位约束：`docs/architecture-governance.md`、`docs/architecture-governance-sop.md`

## 1. 目标

让所有正常流水新增、修改、删除和证据关联只有一个公开业务入口，消除 UI、截图持久化、通知持久化、订阅和导入直接决定 Room 写法的分叉。

本阶段不改变现有分类、备注、退款、截图订单身份或去重语义；只收拢“已经作出业务决定以后，怎样安全地改变账本”。

## 2. 当前问题

当前 `ExpenseRepository` 已承载多数流水规则，但边界仍不完整：

- 手工新建由 UI 工厂直接构造 `ExpenseEntity`，保存时复用名为 `updateExpense` 的 upsert。
- 流水编辑、复制、手工退款和分类纠正通过 Repository，但返回结果不统一，调用方无法区分成功、重复和拒绝。
- 截图和通知的新流水通过 Repository，查重后再次查询关联流水却直接依赖 `ExpenseDao`。
- 截图历史自动修复直接 `ExpenseDao.insert(existing.copy(...))`。
- 订阅周期流水直接调用 `ExpenseDao.insert`。
- CSV/XLSX 解析直接生成 `ExpenseEntity`，由 `MainActivity` 逐行调用 Repository。
- 图片月份替换由 Repository 直接批量删写，属于正常业务入口但没有独立命令语义。
- 完整备份、便携账本恢复和用户确认的清空数据直接操作 DAO；它们与普通业务变更的规则不同，却未被明确登记为保真或管理通道。

这使“谁能写账、谁负责规范字段、谁返回重复关联、谁维护证据完整性”没有一个可机械检查的答案。

## 3. 方案比较

### 方案 A：在现有 Repository 上继续加方法

改动较小，但 Repository 会继续同时承担领域规则、实体映射、查询、批量替换、学习数据和持久化，最终变成更大的规则集合，无法阻止外围直接 DAO 写入。

### 方案 B：统一业务变更服务，Repository 退为存储端口（采用）

新增 `LedgerMutationService` 作为正常流水变更的唯一公开入口。输入端提交命令或领域草稿，服务统一返回结果；Room Repository 负责事务内查询和持久化。恢复与清空登记为独立特权通道。

优点是所有权清晰、可增量迁移、可契约测试；代价是需要调整现有调用和依赖注入。

### 方案 C：立即把 Room 实体、导入模型和领域模型全部重写

边界最彻底，但会同时吞并 P3 展示模型和 P5 导入导出契约，改动面过大，也会增加真实账本兼容风险，本阶段不采用。

## 4. 所有权与公开 API

### 4.1 唯一所有者

`LedgerMutationService` 是正常流水新增、编辑、复制、退款、删除、分类纠正、自动事件写入、订阅生成和已核对导入写入的唯一业务所有者。

它负责：

- 选择明确的变更命令；
- 规范变更结果；
- 调用现有分类、备注、商户规范化和去重规则；
- 保证需要的事务边界；
- 删除时维护证据关联完整性；
- 把重复结果连同既有流水 ID 返回调用方。

它不负责：

- OCR、截图平台识别、订单身份或最终截图动作；
- UI 表单状态与提示文案布局；
- 备份格式解析和历史字段重解释；
- CSV/XLSX 原始文件解析；
- 统计和展示格式。

### 4.2 命令

公开入口采用具名方法，内部以明确输入模型表达意图，不提供万能 `save(entity)`：

- `createManual(draft)`：手工新增；默认备注为空。
- `updateUserFields(id, changes)`：只更新允许用户编辑的字段，覆盖备注而非拼接，保留原始证据。
- `duplicate(id)`：复制为当前时间的新流水，并生成新的去重身份。
- `markFullRefund(id)`：沿用现有手工全额退款语义。
- `applyImportedRefund(draft)`：尝试关联既有支出。
- `delete(id)`：事务内解除证据关联并删除流水。
- `correctCategory(id, category)`：流水分类和商户学习同事务更新。
- `recordAutomaticEvent(event, policy)`：供通知、截图和图片导入使用；`policy` 明确普通时间窗、截图时间窗或已由订单核心证明不同订单。
- `replaceReviewedImageMonths(events, monthKeys)`：保留当前“仅替换未人工纠正图片流水”的语义。
- `recordSubscriptionOccurrence(draft, occurrence)`：与订阅 occurrence 同事务创建，周期键继续作为幂等边界。
- `importReviewedRows(rows)`：批次执行已解析行，逐行返回新增、重复、退款已关联或拒绝结果。

具体 Kotlin 名称可在实施时按现有包结构微调，但不得退化成让调用方传任意实体的通用 upsert。

### 4.3 统一结果

所有正常入口返回 `LedgerMutationResult`：

- `Created(expenseId)`
- `Updated(expenseId)`
- `Deleted(expenseId, detachedEvidence)`
- `Duplicate(existingExpenseId)`
- `Rejected(reason)`

基础设施异常不伪装为业务拒绝，继续抛出并由现有上层错误通道记录。调用方不得通过再次直接查询 DAO 来猜测重复关联。

## 5. 数据与依赖边界

### 5.1 领域输入与 Room 实体

UI、订阅、截图、通知和导入调用方不再直接构造新的 Room `ExpenseEntity` 作为写命令。新建使用领域草稿，更新使用字段变更模型；实体映射集中在变更服务的持久化实现边界。

P1 迁移全部实际写入入口。CSV/XLSX 解析器暂时仍可输出兼容行对象，避免和 P5 格式治理混做；但 `MainActivity` 不再逐行直接调用 Repository，必须交给统一导入命令。P5 再把解析结果从 Room 实体彻底替换为专用导入 DTO。

### 5.2 Repository

读取能力保留在 `ExpenseRepository` 或拆为只读端口；正常生产调用方不再访问其写方法。Room 写实现只对 `LedgerMutationService` 和明确的特权通道可见。

允许直接访问 `ExpenseDao` 的生产位置仅限：

1. 统一变更服务的 Room 持久化实现；
2. 完整备份恢复存储；
3. 便携账本保真恢复适配器；
4. 用户明确确认的数据清空管理操作；
5. 数据库迁移和 Room DAO 自身。

历史自动备注清理属于维护型正常变更，必须通过统一更新端口或登记的维护方法，不能保留独立 DAO 写旁路。

### 5.3 备份恢复与清空

完整备份和便携账本恢复是历史保真通道：

- 保留快照中的备注、分类、来源、去重身份、时间与关联语义；
- 不重新套用当前自动分类、当前备注默认值或普通写入去重；
- 继续由 `LedgerMutationGate` 暂停并等待普通写入；
- 恢复事务、校验和回滚规则保持不变。

用户确认清空属于管理通道，不产生逐条业务删除结果，但必须持有同一个写入门闸并在一个事务内清理流水与对应证据。

## 6. 入口迁移矩阵

| 入口 | P1 处理 | 保持不变 |
|---|---|---|
| 手工记一笔 | UI 提交 `ManualExpenseDraft`，调用 `createManual` | 默认备注为空、既有表单交互 |
| 流水编辑 | 提交 `ExpenseUserChanges`，按 ID 更新 | 原始 OCR/通知证据不变 |
| 复制、退款、删除、分类纠正 | 改用具名变更方法和统一结果 | 现有业务含义 |
| 自动截图 | 核心决定动作，执行层调用 `recordAutomaticEvent` | `ScreenshotOrderDecisionCore` 唯一裁决不变 |
| 截图历史修复 | 改用受限的自动流水修复命令 | 仅自动截图且未人工修改才允许 |
| 通知 | 调用普通自动事件策略并直接取得重复关联 ID | 通知仍为辅助通道 |
| 手动图片导入 | 已核对事件通过统一入口写入或按月替换 | 原图、OCR 和人工复核流程 |
| CSV/XLSX | 整批交给 `importReviewedRows` | 行级诊断、无效行不中止整批 |
| 订阅 | occurrence 与流水由统一入口在同事务创建 | `(planId, periodKey)` 幂等 |
| 完整备份恢复 | 明确保真旁路 | 字段保真、事务、回滚 |
| 便携账本恢复 | 明确保真旁路 | 既有 importEvidence/dedup 匹配 |
| 清空数据 | 明确管理旁路并持有写入门闸 | 必须用户确认 |
| 列表、图表、导出 | P1 不改 | P3/P5 后续治理 |

## 7. 事务与错误处理

- `LedgerMutationGate` 继续作为恢复期间阻断普通写入的总门闸；统一服务持有写许可，内部同 Job 的嵌套许可保持兼容。
- 单条删除：证据解除关联和流水删除必须同一 Room 事务。
- 订阅生成：occurrence 占位、流水创建和 occurrence 回填必须同一 Room 事务；任何一步失败整体回滚。
- 批量导入：每行给出独立业务结果；数据库异常中止批次并上抛，不把部分失败伪装成重复。
- 图片月份替换：只接受已经完成月份核对的事件集合；删除旧行和插入新行保持一个事务。
- 重复不是错误，必须返回既有流水 ID；无法找到声称重复的流水属于实现缺陷，不能用 `0` 或泛化提示掩盖。

## 8. 测试与机械约束

### 8.1 领域契约

- 手工新增生成规范商户、空备注、明确来源与唯一去重身份。
- 用户编辑只覆盖允许字段，并保留 `rawText`、创建时间和未编辑证据字段。
- 自动事件三种策略分别保持现有 10 分钟、截图 1 小时和已证明不同订单语义。
- 删除返回解除的截图与通知证据数量。
- 统一结果可区分新增、更新、删除、重复和拒绝。

### 8.2 入口契约

增加源码契约测试，扫描生产 Kotlin：

- 允许清单之外不得出现 `expenseDao.insert/delete/deleteAll/deleteUncorrectedBySourceAndPeriod/updateRawTextIfUncorrected`。
- UI、截图持久化、通知持久化、订阅和 `MainActivity` 不得调用旧 Repository 写方法。
- 新 `ExpenseEntity(...)` 只允许出现在 Room 映射、读取测试夹具和保真恢复映射；生产输入适配器不得新增实体构造。

契约检查按迁移完成后的最终边界设置，不以临时兼容路径降低验收标准。

### 8.3 回归验证

最小充分验证包括：

1. 新变更服务单元测试；
2. Repository 既有去重、退款、删除证据和图片月份替换测试迁移后通过；
3. 截图/通知持久化、订阅和导入定向测试通过；
4. 源码契约测试通过；
5. `:app:compileDebugKotlin` 与 `:app:assembleDebug` 通过；
6. `git diff --check` 通过。

P1 是架构接线，不默认安装 App 或操作真实账本；只有南烛枫另行要求时才做模拟器或 Find N5 验证。

## 9. 非目标

- 不修改截图字段提取、订单身份和去重规则。
- 不重新设计导航、金额格式、列表展示或模态 UI。
- 不改变数据库 schema 或迁移真实账本。
- 不在 P1 完成 CSV/XLSX/备份格式字段统一；该项属于 P5。
- 不为追求目录整齐同时拆分 `MainActivity`、`ExpenseEditScreen` 或图片解析器；该项属于 P4。

## 10. 完成标准

P1 只有同时满足以下条件才算完成：

1. 所有正常流水写入入口均通过 `LedgerMutationService`；
2. 备份恢复、便携恢复和清空数据是文档与契约明确的特权通道；
3. 删除证据完整性、重复关联 ID、订阅事务和图片替换语义有定向测试；
4. 生产源码不存在未登记的 `ExpenseDao` 写旁路；
5. 架构所有权地图和动态交接已更新；
6. 定向测试、编译和空白检查实际通过。
