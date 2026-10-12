<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：南枫记

> 截图录入长期规则的唯一正文已固化为 [截图模型录入规则合同](../screenshot-model-recording-contract.md)。本文件只记录当轮事实、验证和未完成项。

## 2026-09-15 设置“关于”页

- 设置根页新增“关于 → 南枫记”入口；二级页面按分段白卡展示软件说明、当前安装包 Android 版本、开发时间、开发者信息及 GitHub 仓库。版本从当前安装包读取，GitHub 链接为 `nanzhufeng/Nanfengji-Android` 并可直接打开；开发时间记录本轮实际修改时间 `2026-09-15 23:18`。GitHub 发布版本升为 `1.0.14` / code `16`，不覆盖已发布的 v1.0.13。
- 定向 JVM：`AboutScreenContractTest`、`SettingsRootInteractionContractTest` 通过；`JAVA_HOME=Android Studio JBR ./gradlew :app:lintRelease` 通过。
- `emulator-5592` 非本任务所有，未占用。`lintDebug` 仍被既有 `src/debug/.../OcrDiagnosticActivity.kt:266` 的 `UnrememberedMutableState` 阻断，与本增量无关。
- GitHub 源码 PR #18 已合并到 `main`（`631e00bbeab917d0963b7869aa8930651a200f10`）；[v1.0.14 兼容更新预发布包](https://github.com/nanzhufeng/Nanfengji-Android/releases/tag/v1.0.14) 已发布。附件 `20260917_Nanfengji-Android_v1.0.14_CompatibilityUpdate.apk` 为 119,211,994 bytes，SHA-256=`a105efa20189cf72e60e3d96da8d5899f60c9278fe6270af22c6fdcb76e67cfd`；GitHub 下载回读与本地一致。包为 `com.nanzhufeng.expensecapture` / `1.0.14` / code `16`，沿用兼容证书 `0f89bc92…fdf3`，故仅标为预发布兼容更新包。
- OPPO `3B157F009E800000` 已从 `1.0.13` / code `15` 以 `pm install -r --user 0` 同证书保数据覆盖为 `1.0.14` / code `16`。安装前后首装时间均为 `2026-07-09 00:49:35`，`ceDataInode=1663076`、`deDataInode=1153036` 未变；设备实际 base.apk 与 GitHub 附件 SHA-256 均为 `a105efa20189cf72e60e3d96da8d5899f60c9278fe6270af22c6fdcb76e67cfd`。未卸载、清数据、启动 App 或运行 connectedAndroidTest，设备临时安装文件已删除。

## 2026-09-13 自动截图双重筛选与动态模型配置

- 用户明确允许自动截图录入的 13 个应用：支付宝、淘宝、美团、京东、抖音、微信、中国银行、中国工商银行、招商银行、滴滴、高德地图、去哪儿旅行、携程。包名唯一正文 `ScreenshotSourceAppPolicy.applications`；13 个包已在 OPPO 安装清单中逐一核验。招商银行为 cmb.pb，不是建设银行 com.chinamworld.main；不扩展到同品牌其他应用、浏览器或分身包。
- 用户追加：名单内也只处理账单、订单详情、支付结果等交易页面；首页、推荐、聊天、广告不应随意弹提示。
- 已确认两个根因：自动监听缺少来源应用门禁；modelRequired 分支曾在 isLikelyTransaction 直接 return true，无条件提示。已修正为先系统来源应用、再页面结构筛选；筛选只决定是否进入自动链，字段仍由模型生成。
- `ScreenshotSourceAppAccess` 查询截图时间点的 UsageEvents，在本机判断来源；不持久化/上传使用历史。只有已确认的名单外来源才会永久拒绝；缺少足够窗口证据时写为待重扫，使用情况访问未授权时也显式暂缓，不写入已处理游标。文件、MediaStore、冷启动补扫都只会在允许来源启动预判；完整 OCR/私有复制前再次校验。被拒或待定图片不删除、不调用模型、不生成待核对。
- Android 新增 PACKAGE_USAGE_STATS 声明，设置“授权与导入 → 截图自动收录”显示“待授权”并可进入系统授权页；用户已在系统 UI 授予使用情况访问，未使用 shell AppOps 绕过。
- 用户追加模型规则：所有调用默认 DeepSeek，只有失败/无效才回退智谱、OpenRouter；每个平台都读取用户当前保存的模型，不能写死预设。已将路由改为 providersFor，移除截图和学习两个 forRoutedPreset 覆盖；保留接口地址/输入模式/型号的当前配置，模型变化参与缓存身份。已覆盖主备按当前配置调用、更新型号与旧缓存失效测试。
- 1.0.10 补漏：历史“指定单模型”选择曾能跳过 DeepSeek 与后备；截图独立进程曾额外依赖该选择桥，桥读取失败会阻止全部模型调用；设置页与升级迁移会把自定义新型号写回旧预设。现在真实调用始终按三段回退，独立进程只读取各平台即时快照，设置页可直接编辑模型标识，已有 DeepSeek/智谱配置在迁移中保留。

## 已执行验证与安装

- 来源门禁回归先红：未启用门禁时名单外信号仍进入 OCR/提示；页面回归先红：模型模式普通页面无条件放行；修复后均绿。
- 来源政策、Android UsageStats / AppOps Robolectric、延迟扫描按截图时刻判定、分屏/自身/名单外排除、首页聊天推荐拒绝、订单银行支付页面放行均通过定向测试。
- 最终强制回归：`JAVA_HOME=Android Studio JBR ./gradlew :app:testDebugUnitTest :app:assembleRelease --rerun-tasks -Pnanfengji.compatibilityUpdateCertificateSha256=…`，1288 tests / 0 failures / 0 errors / 1 skipped；Release 签名校验和 lintVital 通过。模型补漏先红：旧指定智谱路由跳过 DeepSeek、已有 DeepSeek/智谱新型号在升级中被旧预设覆写；修复后绿。更新旧 UI 文案合同以匹配待授权和 13 应用交易页状态。
- OPPO 3B157F009E800000 已从 1.0.8 / 10 同签名保数据覆盖为 1.0.9 / 11。候选不可调试；历史兼容签名证书 SHA-256=0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3，证书 DN 是 Android Debug，仍仅称兼容更新包，不称独立正式签名。
- 候选与已安装 base.apk SHA-256 一致：41de926c2b96868b4bb2327062c41e9429a4b86458b963b5bf5f8734f6c89721。firstInstallTime=2026-07-09 00:49:35、ceDataInode=1663076、deDataInode=1153036 保持一致，已启动 stopped=false。无卸载/清数据/仪器测试/connectedAndroidTest/force-stop。
- APK /tmp/nfj-0913-install/Nanfengji-1.0.9-compatible.apk；安装证据同目录，手机设置页已实看“待授权”。手机当前显示当日 36.50 元，未在本轮修改流水。
- OPPO 已从 1.0.9 / 11 同签名保数据覆盖为 1.0.10 / 12；Release APK SHA-256=2ef01a272eb9acb70c6051115cfc5177dc95a53721f40e6f8270a1b94fa8a579，证书 SHA-256 与 1.0.9 相同。firstInstallTime=2026-07-09 00:49:35、ceDataInode=1663076、deDataInode=1153036 仍保持一致，stopped=false。临时设备 APK 已删除。
- 1.0.11 回归先红：UsageStats 未授权时旧代码把截图直接标为已处理；新 `ScreenshotSourceAdmission.DEFER_UNTIL_ACCESS_GRANTED` 保留待处理状态，只有确认名单外/来源不明才推进游标。定向回归加 3 项；全量 `:app:testDebugUnitTest` 实测 1291 tests / 0 failures / 0 errors / 1 skipped，Release 签名门禁通过。
- OPPO 已从 1.0.10 / 12 同签名保数据覆盖为 1.0.11 / 13；APK SHA-256=184512c9e93c8a92d61d2e8e6fb50d7c51c9127ee1aefbd16272674f5c22fa89，证书 SHA-256=0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3。firstInstallTime=2026-07-09 00:49:35、ceDataInode=1663076、deDataInode=1153036 保持一致，stopped=false；截图前台采集服务在覆盖后已重启。
- 本轮已建立本地 Git checkpoint：`2e9217b`，标签 `checkpoint/nanfengji-1.0.10-20260913`；其范围是 `ExpenseCaptureSystem` 的已验证增量。仓库根目录的独立 `AGENTS.md` 和 `.DS_Store` 不进入该 checkpoint。
- 开始时已有 99 项工作区变化，全部保留；未提交/推送/发布。模拟器 emulator-5592 非本任务拥有，未使用。

## 2026-09-13 冷态审计增量：当前事实与后续验收

- 新的可恢复根因证据：16:10:57 淘宝订单截图已经进入 MediaStore（ID `1000161562`，非回收站）；当时南枫记截图进程没有运行。用户之后打开南枫记后，16:12:16 补扫才发现该截图，但日志没有后续来源、预判、OCR、模型或终态记录。因此必须区分“冷态没有接收到系统唤醒”和“收到候选后在管线中丢失”，不能再把用户之后手动移入回收站当成原因。
- 当前分支 `fix/screenshot-cold-start-audit` 已提交 `9bc0c0e`、`c330344`。Room 已升到 v28，新增仅存状态码与时间的 `screenshot_pipeline_stage`；不存截图、OCR 全文、商户、账号或 API Key。所有候选会记录发现、来源、预判、浮层、OCR、模型、终态；五分钟无终态会写 `TERMINAL_DEADLINE_EXCEEDED`。Release 可只读查询 `content://com.nanzhufeng.expensecapture.audit/stage`。
- 独立截图进程不再把本地 SharedPreferences 缓存当作开关真值；它每次读设置时会向默认进程私有 Provider 取得最新启用/水位线快照，启用、关闭和游标写入使用同步提交。AI 配置和 Keystore 密钥原本已通过另一私有 Provider 从默认进程读取。
- 全量本地单测：`JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew :app:testDebugUnitTest` 已通过（1294 项，1 项跳过）。未执行 connectedAndroidTest、未在模拟器或主设备部署 Debug 包。
- OPPO `3B157F009E800000` 当前未出现在 adb 设备列表，所以尚未基于本增量做同签名覆盖，也不能声称冷态问题已修复。候选 Release 必须用现装证书 `0f89bc92…fdf3` 做 `adb install -r --user 0` 覆盖；不卸载、清数据、强启应用或修改 AppOps。覆盖后清空 logcat、只在淘宝订单页截图且不打开南枫记，再读取 Provider、Job/Service/进程和日志，才能判断恢复广播、Content Job、FGS 或候选管线实际卡点。
- 旧的 `is_trashed=1` 归因与“已确认冷态监听正常”的表述已经过时，不能再据此关闭本问题。名单内真实订单页的端到端模型和字段质量也仍须在此次冷态链路恢复后实测；模型失败必须停在待核对，不能由本地规则补写。

## 2026-09-13 模型直送与修正学习优先级闭环

- 自动截图仅以截图时刻的前台应用判断 13 个已允许应用；来源判断不再读取截图文字交叉猜测。名单内也必须是交易页才进入链路。
- 自动截图已移除本地 OCR 预检和本地字段补写：原图直接发送到当前 DeepSeek 配置；无有效结果才依次回退智谱、OpenRouter。失败保留待核对，不自动入账。
- 用户修正学习分两层：匹配“商户＋商品/服务语义”的已生效规则直接覆盖模型分类；未精确命中时，模型接收修正样本和规则，按用户分类思路结合原图完成分类。交易时间、页面时段、优惠文案、金额均不得作为分类依据；特别不再用时间猜“早餐”。
- 模型响应仍只负责交易事实（商户、商品/服务、金额、时间等）；自动截图最终分类会再次进入同一分类核心，并记录 `personal-category-learning` 审计证据。模型提示身份升级为 `screenshot-transaction-v11-learning-authoritative`，旧缓存不会作为新规则结果复用。
- 模型设置仅显示当前可接收图片的模型；DeepSeek 当前选择为 `deepseek-flash`，按已保存配置动态刷新。原有白底供应商选择面已保留，未再暴露任意模型标识文本输入。
- 验证：`JAVA_HOME=Android Studio JBR ./gradlew :app:testDebugUnitTest :app:assembleRelease -Pnanfengji.compatibilityUpdateCertificateSha256=…` 实测 1300 tests / 0 failures / 0 errors / 1 skipped；Release 签名校验通过。
- OPPO `3B157F009E800000` 已同签名保数据覆盖当前 Release：证书 SHA-256 `0f89bc92…fdf3`，`ceDataInode=1663076`、`deDataInode=1153036` 未变，未卸载、清数据、启动应用或运行仪器测试。真实外部模型响应会在用户正常使用截图录入时进入现有调用审计；构建与安装不替代该服务验证。

## 2026-09-13 截图处理提示提前

- OPPO 会在原图完全可读前发布 MediaStore 行；自动截图现在先用该行的截图时刻与允许前台应用完成来源判定。判定为允许应用后，立即挂“正在识别”，随后仍等待原图可读才私有保存并发送模型，不恢复 OCR。
- 只有来源允许的截图会提前显示；未完成落盘、目录不符或不再合格时会撤销该提示并释放处理权。模型判定为非交易页时照常静默收起。
- 验证：`JAVA_HOME=Android Studio JBR ./gradlew :app:testDebugUnitTest :app:assembleRelease -Pnanfengji.compatibilityUpdateCertificateSha256=…` 实测 1300 tests / 0 failures / 0 errors；Release 同签名覆盖 OPPO，`ceDataInode=1663076`、`deDataInode=1153036` 未变。

## 2026-09-13 截图录入收口：商户组学习与提示时延

- 已从 OPPO 的只读分类审计确认历史错误根因：模型原图调用已完成、个人学习开关开启、21 条有效修正存在；模型返回的商户带有门店/描述附加文本，旧代码仍在一个入口要求规范商户完全一致，导致零条命中并回落到模型的“饮料咖啡”。
- 修正学习所有实际入口现在共享 `resolveLearningMerchantIdentity`：先按规范商户匹配，再只接受唯一、明确的商户主名称匹配；不再按原始整段文字或商品名完全一致。商户组只有一个人工分类时直接应用；同组存在多个分类时才用商品/服务词区分，无法唯一分开时不自动覆盖。交易时间、金额、页面时段不参与分类。
- 模型结构化协议新增 `merchantAliases`：原图同时出现的品牌、门店或并列名称会作为同一商户组别名传递到学习匹配。`湘当有饭` 与 `湖南下饭菜` 任一作为主商户、另一作为别名时，都会命中同一组学习记录；不是二选一，也不写死该商户。
- 自动截图模型路径仍为 `modelFirst`：本地 OCR 不执行，原图直接按 DeepSeek → 智谱 → OpenRouter 的当前配置调用；无有效模型结果保留待核对。
- 提示延迟根因是 `ScreenshotSourceAppAccess` 过去每张图扫描 24 小时 UsageEvents 才允许挂“正在识别”。现改为只读取截图前后 10 秒的前台切换，来源仍限定白名单应用；允许来源在模型请求前立刻显示“正在识别”，模型结束后原位更新终态。
- 验证：全量 `JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew :app:testDebugUnitTest` 通过，1307 项、0 失败、1 跳过；Release 签名门禁通过，APK 证书 SHA-256 为 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`。
- OPPO `3B157F009E800000` 已同签名保数据覆盖该 Release，安装后版本仍为 `1.0.13` / code 15，`ceDataInode=1663076`、`deDataInode=1153036` 保持不变；未启动、卸载、清数据或运行 connectedAndroidTest。实际模型服务和提示时延须在用户正常完成下一张允许应用的交易页截图时由现有无前端只读审计确认，不能用构建或覆盖安装冒充真实外部调用验收。

## 2026-09-13 历史错误分类安全回填

- 只读设备审计已证明历史错误记录在当前 21 条有效修正中已有唯一商户组命中（`matchingCorrectionCount=1`、`matchingCategoryCount=1`），旧账仍为模型分类仅因其在修复前已写入。
- 已增加后台分类回填：仅自动截图、且未被用户编辑的流水，命中当前个人学习后只更新一级/二级分类及决策来源 `PERSONAL_LEARNING_RECONCILED`。金额、商户、时间、原始证据、来源、备注和去重身份均不变；用户编辑记录在持久层被拒绝。
- 任意后续系统截图信号会并行安排该回填，不等待用户打开 App，也不阻塞本张截图的“正在识别”、原图模型调用或终态提示。审计 Provider 只返回状态码 `HISTORICAL_PERSONAL_LEARNING_RECONCILED`，不暴露交易内容。

## 2026-09-13 截图模型录入最终固化与 checkpoint

- 长期规则唯一正文：[截图模型录入规则合同](../screenshot-model-recording-contract.md)。开发参考、项目 Context 与本交接只链接该合同；后续涉及来源、页面筛选、原图模型、修正学习、费用或审计的变更必须同时更新合同和对应回归。
- 实机只读回读：最新截图模型调用为 `DEEPSEEK/deepseek-flash`，状态成功，输入与输出 token 均存在，服务端未返回实际费用但本地估算可用；最新自动截图的学习分类与保存分类均为 `FOOD/零食水果`。截图前台服务处于运行状态。
- 最终回归已执行：`JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew :app:testDebugUnitTest :app:packageRelease :app:verifyReleaseSigningIdentity -Pnanfengji.compatibilityUpdateCertificateSha256=0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`，通过。当前候选 Release SHA-256：`0fd3d0cb03436bcc6c5847ec19e6b0c7cda6f7db1e527407e1b56b1d161764a6`；签名证书 SHA-256 与已安装版本一致。
- 本轮 checkpoints：`fe8ffb8`（学习保存与费用估算）、`e44a218`（调用金额诊断）、`92fbfb9`（规则合同）；本条交接更新与其后 checkpoint 共同构成最终可回滚状态。
