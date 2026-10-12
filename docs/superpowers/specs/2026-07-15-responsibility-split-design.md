<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记 P4 超大文件职责拆分设计

## 目标

在不改变界面、解析规则、导入结果或设备状态的前提下，把三个持续膨胀文件的公开入口与实现职责分开，并用源码契约防止职责重新回流。

## 边界

- `MainActivity` 继续是 Android 平台组合根，负责 Activity Result、生命周期和 Compose 页面接线；表格/图片的数据转换、批量提交和文件序列化迁到 `MainActivityDataTransfer`。
- 编辑页继续拥有页面编排；金额表达式与输入规则迁到纯 Kotlin `ExpenseAmountInputPolicy`，底部导航视觉组件迁到导航 UI 文件。图标资产暂不重绘，避免无关视觉回归。
- `ImageTextExpenseParser` 保持现有公开 API，变成稳定薄门面；复杂 OCR 算法由包内 `ImageTextExpenseParsingEngine` 持有。生产消费者不得直接依赖实现引擎。

## 不做


- 不改金额、商户、时间、分类、候选仲裁、账本日合计和备注规则。
- 不改 CSV/XLSX/图片/备份格式；格式契约属于 P5。
- 不改编辑页布局、图标、键盘交互或保存语义。
- 不安装 APK，不运行设备测试，不读写真实账本。

## 验收

- 新架构契约先在旧结构上失败，迁移后通过。
- 编辑金额、图片解析、图片导入、MainActivity 布局相关定向 JVM 测试通过。
- `compileDebugKotlin` 与 `assembleDebug` 通过，源码扫描不存在实现反向依赖。
