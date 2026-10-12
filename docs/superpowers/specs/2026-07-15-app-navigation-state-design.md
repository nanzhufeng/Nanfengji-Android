<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记 P2 导航与页面状态统一设计

## 目标

将 `MainActivity` 中的根标签、流水日期参数和多个页面布尔开关收拢到单一导航状态所有者，保持既有产品规则：系统返回只退一层并保留下层页面状态，点击底部导航是显式重置目标页。

## 当前问题

- `selectedTab`、`ledgerDateFilter`、编辑、报告详情、分类、订阅和备份分别由局部变量决定，页面优先级隐含在多个 `when/if` 的排列顺序中。
- 打开“报告详情 -> 编辑”或“编辑 -> 分类”时，调用者需要同时维护多个变量，新增页面容易形成不一致组合。
- 页面离开组合树后，内部 `rememberSaveable` 状态缺少统一稳定 key；返回是否恢复依赖具体页面实现。
- 既有 `FoldableStateContractTest` 只扫描变量是否用了 `rememberSaveable`，不能证明返回和底栏语义一致。

## 选择方案

不引入新的 Navigation Compose 图，也不修改页面视觉或业务状态模型。新增：

- `MainTab`：根标签的统一类型。
- `AppOverlay`：编辑、报告详情、分类、订阅和备份等覆盖页的显式类型。
- `AppNavigationState`：根标签、流水日期参数和覆盖页栈。
- `AppNavigationViewModel`：唯一导航状态所有者和公开动作入口。

`MainActivity` 继续作为平台交互组合根，只根据 `AppNavigationState` 渲染页面并转发用户动作，不再保存导航布尔开关。

## 状态与动作

- `selectBottomTab(tab)`：清空覆盖页栈并进入目标根标签；进入流水时把日期筛选重置为“全部”。页面自己的默认状态由目标页面状态所有者重置。
- `navigateToLedger(filter)`：用于首页、订阅等业务跳转；清空覆盖页栈，保留调用方给出的日期范围，不套用底栏重置。
- `openEditor/openReportDetail/openCategoryManager/openSubscriptionManager/openBackupRestore`：压入一层覆盖页。
- `back()`：有覆盖页时只弹出最上层；没有覆盖页且不在首页时回首页，但不重置首页或来源页状态；首页根部返回交给系统。
- `updateLedgerDateFilter`：流水日期参数只在导航状态中更新。

根标签和流水日期参数写入 `SavedStateHandle`；覆盖页栈只在 ViewModel 生命周期保存，不把编辑草稿、报告行或备份状态写入持久化状态。备份口令继续不保存。

## 页面状态连续性

`MainActivity` 使用一个 `SaveableStateHolder`，以根标签和覆盖页实例 key 包裹现有页面：

- 系统返回时，下层页面 key 不变，页面内部的筛选、滚动和未保存输入恢复。
- 底栏点击时，先移除目标根页面的保存状态，再调用该页面明确的 `resetToDefaults`（若存在）。
- 覆盖页真正退出时移除对应 key，下一次新会话不会恢复上一次未提交内容。

## 不变边界

- 不改 `MainActivity` 的折叠屏 `configChanges`。
- 不改日历、流水、报告、编辑、分类、订阅和备份的业务逻辑或视觉。
- 不保存备份口令，不执行数据库写入，不安装设备。
- P2 只统一导航位置和页面存续；页面展示模型与金额格式留给 P3，文件拆分留给 P4。

## 验收

- ViewModel 单元测试覆盖覆盖页栈、系统返回、底栏重置、业务跳转和 `SavedStateHandle` 恢复。
- 架构契约证明 `MainActivity` 不再声明旧导航布尔状态，并只通过导航 ViewModel 执行动作。
- 既有折叠状态、日历状态、编辑草稿、流水状态相关 JVM 测试通过。
- `compileDebugKotlin` 与 `assembleDebug` 通过；不声明模拟器或 Find N5 验证。
