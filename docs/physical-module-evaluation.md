<!-- nanfengji-contract-role: history -->
> 历史证据：全文中的“当前／最新”、版本、旧命令和能力描述只属于各自记录日期，不提供现行规则或操作授权；[合同索引](contracts/README.md)。
> 当前实现与维护请从[现行入口](architecture-governance.md)和[项目状态](PROJECT_STATUS.md)读取。原证据正文不改写。

# 南枫记物理模块评估

> 初评日期：2026-07-15；最新复评：2026-07-19。本文记录物理 Gradle 模块决策；业务所有权仍以 `docs/architecture-governance.md` 为准。

## 结论

**本轮决策：暂不拆分 Gradle 模块。**

当前保留单一 `:app`，用源码依赖契约先固定真实层次。原因不是模块化没有价值，而是现有跨层模型尚未稳定到可以低风险搬迁；此时增加空壳模块不能消除循环，只会扩大 P1–P5 尚未设备回归的迁移面。

## 2026-07-19 量化复评

### 规模与构建

| 指标 | 当前测量 | 判断 |
|---|---:|---|
| 生产 Kotlin 文件 | 227 | 已不是小型 App，但仍可由明确包边界治理 |
| JVM 测试文件 | 179 | 测试资产充足，未来可支撑渐进搬迁 |
| 生产 Kotlin 总行数 | 42,286 | 大文件治理比立即增加 Gradle 模块更迫切 |
| 包分布 | data 138 / ui 49 / domain 25 / viewmodel 10 | data 体量最大，不能整体一次搬迁 |
| 完整 `compileDebugKotlin --rerun-tasks` | 18.47 秒 | 有优化空间，但尚未形成阻塞开发的构建瓶颈 |
| 无改动 `compileDebugKotlin` | 0.94 秒 | 当前日常 no-op 成本很低 |

测量使用当前机器、当前提交和 Android Studio JDK；没有执行 `clean`，不把单次峰值外推为长期基线。

### 依赖边界

| 方向 | 当前测量 | 复评结论 |
|---|---:|---|
| data -> UI/ViewModel/Activity | 0 | 已满足单向依赖基础，继续用合同保护 |
| domain -> data | 2 个文件 | `Money`、`LedgerRemarkPolicy` 仍直接消费 `ExpenseEntity`，纯 Kotlin domain 尚不能独立 |
| UI -> data | 20 个文件 | 其中 7 个 UI 文件直接使用 `ExpenseEntity`；稳定读取模型尚未完成 |
| ViewModel -> UI | 2 个文件 | 导航、日期筛选和报表参数仍由 UI 包拥有 |
| 设备回归 | 已完成 | 原复评门槛第 4 项现已满足，但不抵消前三项依赖债务 |

### 收益与成本判断

- **构建收益：中低。** Room/KSP 隔离后可能减少 UI 改动的重编译，但当前完整 Kotlin 重编译不足 20 秒、no-op 不足 1 秒，尚无证据证明物理模块能显著缩短主要等待时间。
- **架构收益：中。** `core-domain` 最终有价值，但只有在实体和导航合同解耦后才是真边界；现在拆分只会把已有循环改成 Gradle 循环或复制 DTO。
- **迁移风险：高。** Room/KSP、Compose、导航、后台 Service/Worker、稳定签名和 900+ 测试同时受影响，且不会直接改善用户功能。
- **当前优先级：低于搜索正确性、后台截图和数据闭合。** 本轮不建立空壳模块，也不批量移动源码。

### 执行结论

**本轮决策：暂不拆分 Gradle 模块。** 这不是延期占位，而是已执行量化复评后的否决结论。继续保持单 `:app`，并按以下前置顺序减债：

1. 让 `Money` 与 `LedgerRemarkPolicy` 消费领域输入，清零 domain -> data。
2. 建立稳定 `LedgerItemReadModel` / 设置读取模型，逐步清零 UI 对 Room Entity 的直接引用。
3. 把导航、日期筛选和报表参数迁到 presentation contract，清零 ViewModel -> UI。
4. 完成前三项后先只提取 `:core-domain`，重新测量完整编译、增量编译和全量测试；只有收益成立才继续 `:data` 与 `:presentation`。

## 当前证据

| 方向 | 当前事实 | 对物理拆分的影响 |
|---|---|---|
| Gradle | `settings.gradle.kts` 只有 `include(":app")` | 尚无可独立构建边界 |
| domain -> data | 25 个领域生产文件中，`Money.kt`、`LedgerRemarkPolicy.kt` 直接引用 `ExpenseEntity` | 立即建立纯 `:domain` 会先要求拆金额扩展和备注输入模型 |
| data -> presentation | 数据层没有导入 UI、ViewModel 或 `MainActivity` | 已具备可保护的单向边界 |
| UI -> data | 首页、流水、图表、设置等仍直接消费部分 Room Entity 和数据层展示 DTO | 建立 `:presentation` 前需先形成稳定读取模型 |
| ViewModel -> UI | `AppNavigationViewModel` 使用 UI 导航与报告参数 | 单独拆 ViewModel/presentation 会形成包级反向依赖 |
| 验证状态 | P1–P5 已有 JVM、构建、模拟器与 Find N5 真实设备证据 | 设备门槛已满足；剩余阻塞是实际依赖债务，不是缺截图 |

## 本轮已落实的边界

`ModuleDependencyBoundaryContractTest` 自动限制：

1. `data` 不得依赖 `ui`、`viewmodel` 或 `MainActivity`；
2. `domain` 不得依赖 UI/ViewModel，domain -> data 只允许上表登记的两个 `ExpenseEntity` 债务点；
3. UI 可以暂时消费只读实体/DTO，但不得导入 DAO、`AppDatabase`、Room 具体服务或 `RepositoryImpl`；
4. 新跨层依赖不得静默增长，必须先更新评估和所有权地图。

这是一条可执行的逻辑模块边界，不等同于已完成物理模块化。

## 复评门槛

只有以下条件同时满足，才开始建立真实 Gradle 模块：

1. `Money` 与 `LedgerRemarkPolicy` 改为消费领域输入模型，domain -> data 导入归零；
2. UI/ViewModel 改为消费稳定读取模型，页面不再直接读取 Room Entity；
3. 导航、报告参数和页面状态迁到明确的 presentation contract，消除 ViewModel -> UI 包依赖；
4. P1–P5 对同一 APK 至少完成一次模拟器或 Find N5 设备回归；
5. 单独安排可回滚的源码搬迁窗口，并逐模块保持 JVM 测试与 APK 构建通过。

## 推荐拆分顺序

满足门槛后按以下顺序实施，不一次拆完：

1. `:core-domain`：纯 Kotlin 金额、分类、订阅、流水命令与裁决规则；
2. `:data`：Room、导入导出、备份、截图/通知适配器，单向依赖 `:core-domain`；
3. `:presentation`：读取模型、导航状态、ViewModel 和统一展示策略；
4. `:app`：Activity、Service、Worker、系统权限和 Compose 组合根。

停止条件：任何一步出现领域模块反向依赖 Android/Room、需要同时改业务规则，或两次最小迁移仍不能构建，立即停止拆分并回到所有权图定位。
