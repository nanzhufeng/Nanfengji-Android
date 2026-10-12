<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记 P4 超大文件职责拆分 Implementation Plan

**Goal:** 保持行为不变，把平台组合、编辑输入规则与图片解析公开 API 从超大实现中分离。

## Task 1：先建立失败契约

- [x] 新增 `ResponsibilityBoundaryContractTest`。
- [x] 证明旧结构仍由 `MainActivity` 直接持有文件转换、编辑页持有金额表达式、解析器公开门面与算法混在同一对象。

## Task 2：拆 MainActivity 数据转换与导航视觉

- [x] 新增 `MainActivityDataTransfer`，迁移表格/图片预览、提交与导出序列化。
- [x] `MainActivity` 只保留 Activity Result、生命周期、页面接线和结果状态。
- [x] 把底栏视觉组件迁到 `ui/navigation/MainBottomBar.kt`。

## Task 3：拆编辑金额规则

- [x] 新增纯 Kotlin `ExpenseAmountInputPolicy` 并迁移追加、表达式求值和初始金额文本。
- [x] 编辑页只调用策略，不再私有实现同一规则。

## Task 4：建立图片解析薄门面

- [x] `ImageTextExpenseParser` 只保留兼容公开方法。
- [x] 算法实现迁到包内 `ImageTextExpenseParsingEngine`。
- [x] 契约禁止生产代码绕过门面直接依赖引擎。

## Task 5：验证与交接

- [x] 重跑架构、编辑金额、图片解析、图片导入和布局定向 JVM 测试。
- [x] 运行 `:app:compileDebugKotlin :app:assembleDebug`。
- [x] 运行职责扫描和 `git diff --check`。
- [x] 更新所有权地图、交接与本计划，明确未做设备验证。
