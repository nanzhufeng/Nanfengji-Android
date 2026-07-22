# 南枫记：ChatGPT 项目开发上下文与经验文档

> **文档状态（2026-07-14）**：本文只提供稳定产品背景与历史经验，不保存当前任务。新对话先读 `AGENTS.md`、`docs/CURRENT_HANDOFF.md`、`docs/next-codex-prompt.md`；本文中的阶段、优先级、Room 版本和设备结论若与当前交接冲突，一律视为历史。

> 更新时间：2026-07-13  
> 用途：这是给 ChatGPT / Codex 延续理解 `南枫记` 的项目级上下文文档。未来给南烛枫提供 App 开发建议、排错、设计取舍或实现方案前，应先阅读本文件，再结合项目内专项文档和南烛枫的长期偏好记忆。  
> 使用原则：本文是“理解项目和用户开发方式”的入口，不替代源代码、最新交接文档和设备验证记录。若本文与日期更新的“优先”交接段冲突，以当前代码和最新验证事实为准。

> ## 2026-07-13 当前优先事实
>
> - 先读 `docs/CURRENT_HANDOFF.md`：它是下一轮唯一动态事实；本文及其余文档保留产品背景和历史。
> - Find N5 已实际创建一份非加密 `nanfeng-full-backup` ZIP。此前失败根因是两条截图证据指向已删除流水；导出快照现会保留证据、解除无效关联并改为待核对，删除流水的新链路也会先解除证据关联。
> - 备份与恢复页已按已批准设计下移（40dp 顶部、12dp 卡片间距），最新 APK 已覆盖安装 Find N5 并只做页面核对。
> - 截图 + OCR 仍是唯一需要继续做深的自动收录路径；通知仅保留兼容诊断，不再以补齐真实通知样本作为当前工作。
> - Room 当前为 v16：本轮只新增截图 `analysisSummary` 的 v15→v16 迁移；交易日汇率快照仍仅有设计，未落地。不要仅迁移字段或安装半成品；必须完成快照、统计、待补提示和兼容链路后再上真机。
> - 截图统一分析器已进入代码，但最新同一美团订单的新截图仍未入账。此前“商户行漏箭头”回退只有镜像回归通过；下一轮先按 `CURRENT_HANDOFF.md` 只读采集新证据的实际失败断点，不能把该回退写成真机修复。

## 1. 项目一句话定位

`南枫记` 是南烛枫个人长期使用的 **Android 本地优先、证据优先、可解释的个人账本 App**。

它不是模板化记账 SaaS，也不是单纯手动记账工具。它的核心目标是把手动记账、CSV/XLSX/旧便携账本导入、图片 OCR、支付页截图、平台通知辅助、定期扣款、私有证据库和完整备份恢复，统一到一个能长期维护、能回溯证据、能人工修正、能安全迁移的本地账本里。

## 2. 当前工程事实

| 项目 | 当前事实 |
| --- | --- |
| 项目路径 | `C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem` |
| 项目类型 | Android Kotlin + Jetpack Compose + Room |
| 包名 | `com.nanzhufeng.expensecapture` |
| 产品名 / APK 名 | `南枫记` |
| 主要版本 | AGP 8.5.2、Kotlin/Compose 2.0.20、Room 2.6.1、minSdk 29、targetSdk 35、Java 17 |
| 交付 APK | `app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk` |
| 当前状态 | 功能快速扩展后的脏工作区，存在大量未提交/未跟踪成果；禁止重置、清理或覆盖未知改动。 |

默认工作环境是 Windows PowerShell。不要使用 `Y:` 映射盘。中文路径下 Gradle 构建和 APK 打包可用，但 JVM runner 曾因路径编码出现 `ClassNotFoundException`；需要跑 JVM 断言时，使用物理 `C:` ASCII 镜像，并把镜像测试结果和原中文工作区构建结果分开记录。

## 3. 当前开发阶段

`南枫记` 已经不是产品设想或静态原型。主导航、手动记账、导入导出、图片 OCR、截图自动收录、通知辅助、定期扣款、私有证据和完整备份恢复 v1 都已经进入代码。

当前阶段应理解为：

- **已实现不少核心能力**：不是从零设计。
- **正在进入可信闭环验收**：尤其是截图、OCR、完整备份恢复、证据清理、权限恢复和真实设备表现。
- **不能用“代码存在”替代“真实设备已验证”**。
- **不能为了自动化率放宽证据门槛**，尤其不能猜金额、按总额差补账、按同金额判重或静默删除用户数据。

## 4. 已落地能力与边界

### 4.1 基础账本

已具备首页、流水、图表、设置、记一笔、分类管理、日历与统计视图。系统返回/手势返回要保留页面状态，底部导航才是显式重置边界。

分类语义是长期底座：

- L1 是生活行为。
- L2 是具体场景。
- 商户只是辅助线索，不作为主分类树。
- `TRANSFER` 不计入生活支出。
- 收入、退款、非消费和生活支出要隔离。
- 白条/月付发生消费时可入账；偿还款排除，避免重复统计。

### 4.2 表格和历史导入

CSV、XLSX、旧版便携账本和随手记历史数据导入已经具备。CSV/XLSX 行级诊断链路已接通，能够保留文件类型、工作表、行号和拒绝原因。

禁止重复犯的错误：

- 不用数量差反推失败行。
- 不用总额差补明细。
- 不改金额凑总额。
- 不固定删行。
- 坏行应跳过或诊断，不能让整个文件不可控地失败。

### 4.3 图片 OCR 与长图导入

图片 OCR 已实现，并有样本回归和诊断链路；但不能写成“完全成熟”。正确表述是：

- 已实现 ML Kit 识别、多候选、长图分块、诊断和候选仲裁。
- 对部分真实样本、长图和合成图做过验证。
- 任意真实截图/长账单的候选仲裁、误读、去重、逐日复核仍需继续积累样本。

OCR 原则：

- 证据不足就待核对或阻止导入。
- 不根据 `175` 猜 `17.5`。
- 不把繁简误读、拉丁 OCR 伪日期或总额差当作可以自动修正的理由。
- 用户可见备注只保留核心语义；完整 OCR、URI、图片路径、诊断原因属于证据层。

### 4.4 截图优先收录

当前产品方向是 **截图优先，通知辅助**。

用户在支付成功页或订单详情页截图，是主入口。普通截图静默跳过；交易截图写入 `screenshot_evidence`，OCR 后根据金额、商户、完成状态、订单页结构和具体内容进行裁决。

已确认的重要事实：

- 后台截图自动处理已在 Find N5 上有真实回归记录。
- 支付宝等平台可能只在 App 内消息显示付款成功，不投递 Android 系统通知，所以不能把通知当成唯一主通道。
- 截图结果必须先留证据，再决定入账、重复、待核对或拒绝。
- 成功或确认重复的截图，只有在授权和证据状态允许时才可清理；待核对/拒绝图片不得自动删除。

去重原则：

- 订单号优先。
- 无订单号时结合精确金额、件数、订单页结构、内容相似度。
- 禁止只按金额、商户 OCR 或扩大时间窗判重。
- 同一订单多截图不能重复入账；真实同商户同金额重复消费也不能被误吞。

### 4.5 通知辅助

通知是可选辅助，不是使用前置条件。当前关注六个平台包：微信、支付宝、京东商城、京东金融/白条、美团、中国银行。

通知规则：

- 只处理受支持平台包。
- 未知格式的受支持平台通知可以保留诊断。
- 无关系统通知不应污染 `notification_evidence`。
- “已接入”不等于“已验证交易通知”。
- 只有真实系统通知证据才能证明通知通道有效。

### 4.6 定期扣款计划

定期扣款计划已落地，支持月/年、日期钳制、暂停/恢复/归档、幂等执行记录、WorkManager 补记、草稿保留和真实 L1/L2 分类。

它不是“会员订阅”的单一分类。手机话费、AI 订阅、会员、云服务等都应按真实用途归类。

输入框长期规则：

- 优先复用“记一笔”已验证的原生输入模式。
- 保留系统长按选择、Cut / Copy / Paste。
- 不要额外塞笨拙复制按钮。
- 如果弹层中系统复制菜单失效，先检查窗口层级，不要反复叠加 Compose/EditText 参数。

### 4.7 私有证据库与完整备份恢复

`nanfeng-full-backup` v1 已实现，目标是同一用户换机和灾备，不是普通表格导入。

完整备份范围：

- 九张 Room 表。
- 分类与商户学习。
- 定期扣款与草稿。
- 可迁移设置。
- 截图/通知证据元数据。
- 仍可读取的私有原图。

不迁移：

- 旧设备 `contentUri`。
- MediaStore ID。
- 水位线和 seen IDs。
- Android 系统授权和设备状态。

恢复流程固定为：

`inspect -> stage -> preview -> restore`

Replace/MERGE 前应暂停截图与定期扣款写入，并创建可校验的内部回滚快照。MERGE 只以非空 `importEvidence` 或 `dedupGroupId` 判重，禁止同金额判重。

## 5. 已验证事实、镜像验证与待验证项

### 5.1 已确认事实

- 原中文工作区多次成功编译并生成 Debug APK。
- Debug APK 可通过 `adb install -r` 覆盖安装到可视模拟器和 Find N5，不应卸载或清数据。
- Find N5 已有真实后台截图入账/重复识别、支付宝账单详情、定期扣款输入复制和部分折叠屏页面检查记录。
- 在独立测试 AVD `NanfengBackupRestore_API35` / `emulator-5556`，完整备份 v1 已完成设备端 `create -> inspect -> preview -> Replace/MERGE` 闭环。
- AES ZIP 密码验证、错误密码拒绝、正确密码预览、Replace、MERGE 和恢复后重新授权提示，已在隔离测试 AVD 上验证。
- 恢复日志 `DB_COMMITTED` 风险窗口强杀 App 后，冷启动能通过回滚快照恢复到中断前状态；这是隔离 AVD 的设备级中断验证。
- `DCIM/Screenshots/` 在隔离 AVD 上通过合成支付成功图和媒体扫描验证，能够收录为 `IMPORTED`。
- 真实京东订单截图在隔离 AVD 上验证：首次入账，第二次同订单识别为 `DUPLICATE`，没有按金额单独判重。

### 5.2 仅镜像或编译验证

- 同源码物理 `C:` ASCII 镜像通过过完整归档/AES、备份仓库、恢复、旧版分流、恢复 UI 文件流和证据清理等目标 JVM 套件。
- 这些通过不能等同于原中文路径 JVM runner 已修好，也不能等同于真实 Find N5 账本恢复已验证。
- 当前中文路径直接运行部分 JVM runner 仍可能 `ClassNotFoundException` 初始化失败；这是环境问题，不是业务断言失败。

### 5.3 仍待验证

- 含真实私有原图的 Replace/MERGE/清理闭环。
- Find N5 真实账本恢复；未经南烛枫再次明确授权不得执行。
- 恢复后的实际重新授权操作。
- 更多真实平台截图/通知样本的 OCR、订单指纹、重复识别和诊断稳定性。
- 真实证据图片清理闭环。
- Find N5 展开内屏的剩余页面审计：流水、记一笔、设置其余页、导入报告等。

## 6. UI 与交互经验

### 6.1 视觉方向

南枫记的视觉方向是明亮、系统功能感、灰色承托底、白色内容卡片、清晰分组和克制图标。不要做营销首页、传统工具软件、花哨 3D、无意义渐变或割裂的新样式。

新同类界面优先复用已被用户认可的“记一笔”或设置页信息结构，而不是重新设计一套未经验证的模式。

### 6.2 折叠屏规则

Find N5 展开内屏不是简单放大：

- 额外空间用于完整金额、更多明细、合理触控间距和稳定比例。
- 饼图最大 380dp。
- 日历 `>= 440dp` 显示完整千分位金额。
- 日历格内间距按 `1 : 0.8 : 1`。
- 底栏选中与非选中位置必须一致，选中只改变样式。

### 6.3 输入与复制

所有可编辑输入框默认使用原生输入行为。若出现“可选中但没有复制菜单”，优先排查 Activity / Popup / ModalBottomSheet 的窗口层级，而不是堆叠更多输入参数或加复制按钮。

## 7. 数据与安全底线

1. 自动化必须可解释、可人工修正、可回滚。
2. 不确定数据进入诊断或待核对，不直接写账。
3. 不用总额差、数量差、金额大小或时间窗猜事实。
4. Codex 不直接删除用户真实流水，修正必须通过 App 内能力。
5. 真实账本的 Replace、MERGE、证据清理、权限恢复和 `connectedDebugAndroidTest` 都属于高风险操作，必须有明确授权和测试数据边界。
6. 默认覆盖安装，不卸载、不清数据、不 `pm clear`、不 `-wipe-data`。
7. 文档必须区分：代码已有、真实设备已验证、镜像测试通过、设计方向、待验证风险。

## 8. 构建与安装命令

```powershell
cd C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME='C:\Users\Administrator\AppData\Local\Android\Sdk'
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
.\gradlew.bat :app:compileDebugUnitTestKotlin :app:compileDebugAndroidTestKotlin :app:assembleDebug --no-daemon
```

可视模拟器覆盖安装：

```powershell
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s emulator-5554 install -r app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s emulator-5554 shell am start -n com.nanzhufeng.expensecapture/.MainActivity
```

Find N5 覆盖安装：

```powershell
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s 3B157F009E800000 install -r app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s 3B157F009E800000 shell am start -n com.nanzhufeng.expensecapture/.MainActivity
```

## 9. 未来 ChatGPT / Codex 工作协议

未来建议或执行前，应先做四件事：

1. 读取 `docs/CURRENT_HANDOFF.md` 和本文。
2. 阅读 `docs/dev-handoff.md`、`docs/product-brief.md`、`docs/user-preference-rules.md`、`docs/decision-log.md`、`docs/local-build-and-device-check.md`。
3. 扫描当前 `git status --short` 和相关代码。
4. 把“已确认事实 / 合理推测 / 设计方向 / 待验证点”分开说。

执行建议：

- 一次只做一件最小可验收任务。
- 先在可视模拟器和明确测试数据上验证，再考虑 Find N5。
- 两次修复无效后停止堆补丁，回到证据链和架构分析。
- 文档更新应在原有文档上增量更新，不要复制出一堆相互冲突的新文档。
- 旧文档历史可以保留，但必须标注冲突，不要静默覆盖或把历史待办当当前事实。

## 10. 下一轮推荐优先级

1. 用更多真实且可脱敏的平台截图/通知样本，完善订单指纹、OCR 仲裁、重复识别和诊断回归。
2. 在隔离测试环境继续验证含真实私有原图的备份恢复和证据清理，不触碰 Find N5 真实账本。
3. 完成 Find N5 展开内屏剩余页面审计。
4. 持续修复中文路径 JVM runner 问题，但不要让它阻塞原工作区编译与 APK 交付。
5. 将 App 内错误修正能力完善为用户可操作流程，而不是依赖 Codex 直接改数据库。

## 11. 应优先读取的项目资料

1. `docs/CURRENT_HANDOFF.md`：最新动态起点。
2. `docs/dev-handoff.md`：完整开发交接、代码热点、验证边界和冲突记录。
3. `docs/product-brief.md`：产品定位与边界。
4. `docs/user-preference-rules.md`：南烛枫的交互、视觉、数据和安全偏好。
5. `docs/decision-log.md`：历史决策、取舍和不能轻易推翻的原因。
6. `docs/local-build-and-device-check.md`：构建、安装、设备验证和风险边界。
7. `docs/category-system.md`：分类语义和映射规则。
8. `docs/validation-notification-samples.md`：真实通知样本与平台格式边界。
9. `docs/next-codex-prompt.md`：下一轮可复制提示词。

## 12. 给 ChatGPT 的长期建议

为南烛枫开发 App 时，不要给泛泛的“做成云同步/加 AI/加会员/重构架构”建议。更适合他的建议通常是：

- 本地优先。
- 证据独立保存。
- 自动化保守且可解释。
- 用户可以人工修正。
- UI 复用已验证模式。
- 设备验证清楚区分模拟器、镜像测试和真实手机。
- 高风险操作先说明影响范围并获得授权。
- 每轮开发留下能直接接手的交接文档和验证口径。
