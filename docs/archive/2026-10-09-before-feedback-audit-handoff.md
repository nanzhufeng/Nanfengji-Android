<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：通用账单录入、确认快路径与移除商户输入

## 本轮结果（2026-10-09）

- 用户要求正常账单快速录入，并明确删除所有用户侧商户选项。模型已返回明确商品/服务、但缺分类时，现在按结构化语义与当前目录唯一映射补齐；饮用水、停车、饮品小票、餐饮行业覆盖。模型有效分类和修正学习优先，歧义仍核对，不从 OCR 或品牌白名单猜写。
- 模型合同明确整笔最终金额、优惠/支付渠道不重复计数、明确应付账单不因未支付拒绝；追加可选真实订单号用于强身份，升级分析规则版本使旧缓存失效。空主体不参与同名模糊合并，多主体候选不任取首项。
- 待核对、流水编辑、图片导入的商户输入与必填校验统一删除；商户图表选择、搜索提示和岛内详情同步移除。UI/viewmodel/feedback 中文商户残留检查为零。内部数据字段保留兼容、学习与去重。
- 人工确认立即显示录入状态、防重提交，写账在 IO 执行；手工分类不再被自动学习覆盖，也不扫描自动分类学习。真实 Room 验证缺商户可确认、保存人工值、userCorrected 与同任务幂等。分类旧名称在持久化边界统一。
- 红灯：/tmp/nanfengji-general-admission-red.log。最终 /tmp/nanfengji-general-admission-final.log：13 suites / 131 tests，0 failures/errors/skipped；assembleDebug、lintRelease 通过（44 秒），源码差异检查通过。四类样本已增强为裁决到 IMPORTED 和实际事件写入断言。
- 未覆盖安装、未发布、未调用外部模型识别真实图片。OPPO 仍是先前只读确认的 v1.0.15/code17；真实截图识别和确认延迟须安装正式验签包后验证。测试夹具成功不等于真机闭环。唯一规则正文：docs/screenshot-model-recording-contract.md。

# 上一增量：DeepSeek 首选、学习兼容与 GPT-6 Luna

## 本轮结果（2026-10-09）

- 用户指出费用页旧 OpenRouter 模型访问被拒绝，以及 DeepSeek 学习“未生成规则”。截图日期为 9 月 19–25 日；只读 OPPO 元数据确认现装 v1.0.15/code17 最后更新 2026-09-20 14:16:33，尚未安装本线程后续源码。未读取密钥、业务数据库或操作设备。
- 识别边界按统一路由重排配置：DeepSeek → 智谱 → OpenRouter；设置顺序同步。DeepSeek 字段完整或学习可补齐时立即停止备用调用。乱序快照回归先失败后通过。
- 用户明确要求替换 Terra。OpenRouter 默认改为 `openai/gpt-6-luna`，旧 Terra 配置自动升级且保留端点、启用状态与凭据；旧调用记录保真，历史 Terra 价格保留。Luna 价格独立登记，依据 OpenRouter 2026-10-09 官方模型页。配置迁移回归先失败后通过。
- 学习回归捕获旧“正餐”与新“早中晚餐”被误判为不同目标的问题；模型规则校验和本地两样本归纳统一旧名称别名，保留证据约束。学习提示采用与分类目录一致的一级标签。
- 截图请求已返回但字段不完整时记录 `INCOMPLETE`、缺失字段与回退原因，保留 token／费用；学习空规则保持样本、按等待更多证据展示。费用页模型请求计数覆盖实际失败、部分结果和空规则响应，不再只把 SUCCESS 数量称为真实调用。
- 最终 8 suites / 49 tests，0 failures/errors/skipped；`assembleDebug`、`lintRelease` 与差异检查通过。日志 `/tmp/nanfengji-deepseek-luna-final.log`；红灯 `/tmp/nanfengji-deepseek-route-red.log`。
- OpenRouter 历史错误属于模型权限拒绝类别；未取得当次原始响应，不能进一步断定白名单、组织权限或 Guardrail 哪项导致。客户端不能保证该 Key 对 Luna 已授权，真实服务权限仍待新包实际调用验证。未覆盖安装、未发布、未外发用户账单或提取 Key。下一步仅按用户明确授权安装并核对真实调用。

## 上一增量：灵动岛采集生命周期与主动展开

## 本轮结果（2026-10-09）

- 按 Downloads《南枫系手机应用_灵动岛交互设计建议》落地南枫记当前真实链路。处理器发布保存证据、模型识别、核对记录节点；`CaptureIslandFeedback` 只翻译状态，不影响记账裁决、不虚构百分比。
- 内外屏默认 100×30dp 短岛；点击主动展开看阶段或最终结果。采集可取消；成功约 2 秒自动收起，保留薄荷绿圆环勾和一次轻回弹。展开暂停计时，收回短岛后重新计时；阶段更新保持展开，终态回到短岛。处理浅蓝、识别浅紫、等待暖金、错误浅红，系统关闭动画时静态呈现。
- 成功与重复详情从已保存的 Room 流水读取，展示金额、商户、分类、时间；修改打开相同流水的既有编辑器。隐私账本不外显详情，也不允许通过该 Intent 打开。待核对展开实际原因与人工核对／稍后动作，记录继续持久保存。可信结果直接自动写账，未增加逐笔确认或自动跳页。
- 最终定向 10 suites / 45 tests，0 failures/errors/skipped；覆盖实际处理节点、显示失败仍正常写账、取消与授权失效、去重、结果读取、隐私隔离、展开暂停计时和窗口生命周期。`assembleDebug`、`lintRelease` 通过；相关差异检查通过。最终日志 `/tmp/nanfengji-island-design-final-stable.log`。前一构建期间源码快照导致 Lint 行号偏移，固定源码后重跑通过，未添加抑制或放宽门禁。
- 未覆盖安装或操作 OPPO，未做当前内外屏视觉验收。其他应用与跨 App 多任务中心未改动；当前实现继续复用本项目 IslandNotice／Islet，文档中其他产品建议作为独立后续范围。交互合同见 `docs/dynamic-island-feedback.md`。

## 上一增量：分类调整与一级分类管理

## 本轮结果（2026-10-09）

- 早餐与正餐合并为早中晚餐；饮料咖啡改为烟酒茶；加油停车改为充电加油停车。新增金融保险及投资亏损、赔偿罚款、缴税、贷款；其他新增意外损失。
- 一级分类由固定枚举改为兼容旧存储名称的稳定标识，支持自定义 UUID 标识；管理分类增加新增一级、修改一级入口。一级改名保持流水关联，新增一级及其默认二级一次写入，二级自定义键加入 UUID 避免同毫秒覆盖。
- 30→31 数据迁移归并流水、订阅、修正学习的旧二级名称；目录播种保留用户改名与停用状态。运行时目录、图表、序列化、文件导入导出与全量备份适配自定义一级标识，非法标识仍拒绝。
- 实际验证：15 suites / 116 tests，0 failures/errors/skipped；包含真实 Room 30→31 升级、分类新增改名重读、分类裁决、学习迁移、批量修改、全量备份与可回导备注协议。`compileReleaseKotlin`、`lintRelease` 和相关差异检查通过。日志 `/tmp/nanfengji-category-final-20261009.log`。初始新目录测试按预期红灯；新增二级同毫秒覆盖由测试捕获并修复。旧批量分类测试补齐已存在的收支类型、币种、备注学习快照期望。
- 未操作 OPPO、未覆盖安装或发布；管理页真机交互仍待验证。下一步只按用户明确授权交付安装。

## 上一增量：内外屏采集灵动岛尺寸统一

## 本轮结果（2026-10-09）

- 采集短岛统一为默认 100×30dp；外屏不再因摄像头系统避让矩形的高度增加而撑厚。保留宽开孔的两侧图标安全空间，普通文字消息继续适应字体与开孔高度。
- `IslandLayoutPolicy.compactHeightDp` 统一拥有高度规则，`IsletIsland` 使用该规则；既有测试新增内外屏开孔及大字体采集高度回归。`*DynamicIsland*Test` 与 `compileReleaseKotlin` 通过（20 秒），相关差异检查通过。未覆盖安装，真机效果待验证。

## 上一增量：首页内屏封面高度

## 本轮结果（2026-10-09）

- 首页顶部封面卡片在展开宽度分支中，高度调整为原来的 `2/3`。720dp 宽卡片约由 288dp 降至 192dp；外屏保持 148dp。复用原有居中文字、标签与右下角标识布局。
- 修改 `HomeScreen.kt` 并同步既有 `UiLayoutMetricsTest` 的内外屏期望值。定向 `UiLayoutMetricsTest`、`HomeSkinLayoutContractTest` 和 `compileReleaseKotlin` 通过（12 秒）；相关文件 `git diff --check` 通过。未覆盖安装，真实内屏视觉仍待验证。

## 上一增量：采集成功灵动岛勾号

## 本轮结果（2026-10-09）

- 采集成功的短灵动岛图标改为黑色岛内的薄荷绿圆环（`#39F5A5`）和浅色勾（`#E5FFF1`），不再把单个白色勾统一染成暖金色。成功态文字也使用同一薄荷绿；处理中、重复、人工核对与错误态未改变。
- 图标资源为两层 VectorDrawable；成功态以 `Image` 直接绘制，避免 Compose 的共享 `Icon` tint 压平圆环和勾的两种颜色。新增 `DynamicIslandSuccessIconContractTest` 固定此资源和渲染契约。
- 已通过专项红绿验证，以及 `*DynamicIsland*Test` 共 23 项（0 failures/errors/skipped）。`compileReleaseKotlin` 与 `lintRelease` 已生成无 issue 的报告；`assembleRelease` 因当前环境缺少稳定签名身份而被 `verifyReleaseSigningIdentity` 正确拒绝，未降级使用 Debug 证书，也没有安装或触碰 OPPO。

## 上一增量：关于页构建 Git Commit 信息

## 本轮结果（2026-09-20，14:16 Android 已保数据覆盖）

- “关于 → 版本信息”新增可复制的“构建基准 Commit：<短 SHA>”与“开发时间：<构建时间>”。两项均由 Gradle 写入 `BuildConfig`，不再手工维护；无 Git 元数据时诚实显示“未知”。
- 构建源码存在未提交修改时，页面明确显示“含未提交修改”，避免仅凭基准 Commit 误认为安装包是纯净提交快照。
- 定向 `AboutScreenContractTest` 已由红灯（缺少 Commit 标签）转绿；生成的当前 Debug `BuildConfig` 为 `57e7a1c73e9f3db810286f222d41ed8b35527715`，状态为 dirty。
- 用户授权双端覆盖安装后，Android 非调试兼容 Release 已核验同签名并在 OPPO PKH120 通过 `pm install -r --user 0` 保数据覆盖。手机 APK 与冻结产物的 SHA-256 均为 `ee7048a4a6a7979a55252e43fbe758d5710dd625287f43e0cca81e77a876abc8`；首装时间 `2026-07-09 00:49:35`、数据路径与 CE/DE inode `1663076/1153036` 前后一致。未卸载、清数据、自动打开应用或运行 connected AndroidTest。
- 冻结 Android 包：`/Users/nanzhufeng/GitHub/20260920_南枫记-Android_v1.0.15_关于页构建基准Commit_兼容更新版.apk`；证据：`/Users/nanzhufeng/.codex/artifacts/nanfengji-about-commit-overlay-20260920/`。
- 未找到南枫记 macOS 工程、可安装 `.app`、DMG 或已安装 bundle，因此桌面端没有执行覆盖安装；不会用其他产品的桌面包替代。Android 成功不代表双端交付完成。

## 上一增量：平台、币种、备注修正学习

## 本轮结果（2026-09-19，23:24 已保数据覆盖 OPPO）

用户要求平台、币种、备注和分类/收支类型一样参与学习，人工再次修改也必须记住。已完成同一条纵向链路：编辑保存 → 可恢复修正事件 → 本地记忆/归纳 → 截图唯一裁决 → Room 自动写账；不新增设置或模型调用。

- 单独修改三项中的任意一项都会记录；再次修改保留原始自动值到最新人工值的关系，停用引用该条旧版本的归纳规则；改回原值不会继续套用旧目标。空串表示用户明确清空备注。
- 同商户/商品语义匹配后应用；币种要求原平台与币种匹配；备注还要求原备注和商品语义匹配，禁止将旧数字直接复制到不同交易。已有历史流水不会批量改写。
- 修复两个真实链路问题：编辑地区未同步币种代码；唯一裁决尾部重新用模型备注覆盖已学到的备注。跨币种也不再沿用旧币种汇率，名义金额不变。
- 修复本地规则归纳把无门店括号的商品文字当作商户名，导致规则生成后无法命中的问题。AI 只接收脱敏备注语义，规则字段必须对应人工确认样本；同一流水外发上下文采用最新修正。
- 学习事件、旧样本和规则增加原/修正平台、币种、备注；编辑恢复快照、学习列表、备份恢复和云快照贯通。数据库 29→30 增加可空列，28→29→30 迁移保留原流水及既有类型学习；不虚构旧字段历史。

## 实际验证

- Android Studio JBR：`:app:testDebugUnitTest` 定向 23 suites / 302 tests，0 failures/errors/skipped；`:app:assembleDebug :app:lintRelease` 通过。最终应用接线调整后再次构建/Lint 通过（45 秒），见 `nanfengji-fields-build-final.log`。`git diff --check -- app docs` 通过。
- 真实 Room/Robolectric：平台单改、币种单改、二次备注修正、三项联合截图正常入账（待核对 0 条）、清空备注、改回原值、跨平台/商品及数字误用隔离；规则归纳到下一笔应用；备份、恢复、云编码、脱敏、28/29 升级到 30。
- 汇总和日志：`/Users/nanzhufeng/.codex/artifacts/nanfengji-personal-fields-20260919/`，`test-summary.json` 和 `nanfengji-fields-final-check.log`。首轮缺失行为红灯保留在 `nanfengji-personal-fields-red.log`；三字段最终实际写账绿灯见 `nanfengji-fields-chain.log`。全部为隔离自动测试，没有真实 Provider 调用或 OPPO 手工验收。
- 主要修改文件：`PersonalFieldPreference.kt`、`CorrectionLearningWriter.kt`、`RoomLedgerMutationService.kt`、`LedgerLearningCoordinator.kt`、`ScreenshotOrderDecision.kt`、`ScreenshotEvidenceCoordinator.kt`、`ExpenseCaptureApplication.kt`；对应实体/DAO/迁移、备份映射、学习 UI 和定向回归。
- 长期合同：[截图模型录入合同](../screenshot-model-recording-contract.md#422-平台币种备注与再次人工修正2026-09-19)。用户早前要求的双指上划汇总已交付 Downloads 中的 `南枫记_底部双指上划_需求与开发问题全记录_给Claude_2026-09-19.md`；本轮没有修改手势。

## 安装与边界

- 用户本轮明确授权“覆盖安装”。已构建非调试兼容 Release，核验与 OPPO PKH120 现装包同签名后执行 `pm install -r --user 0`，返回 Success；未卸载、清数据或自动打开应用，未运行 connected AndroidTest，未上传 GitHub 或提交现有 WIP。
- 手机现为本轮三个新增学习字段更新包，v1.0.15/code17，更新时间 `2026-09-19 23:24:05`。安装后手机 APK SHA-256 与冻结产物一致：`75db7b349e1e6576e8643129d0e930e5d34c82d347927726f53a56a72b9200f3`。首装时间 2026-07-09 00:49:35、数据路径、CE/DE inode 1663076/1153036 前后一致。手机临时安装包已清理。
- 冻结安装包 `/Users/nanzhufeng/GitHub/20260919_南枫记-Android_v1.0.15_平台币种备注修正学习_兼容更新版.apk`（119582563 bytes）；证据 `/Users/nanzhufeng/.codex/artifacts/nanfengji-fields-overlay-20260919/` 的 artifact.json、install-verification.json、build-release.log。签名沿用现装 Android Debug 证书（`0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`），APK 本身非调试；如实标记兼容更新，不冒充新正式签名身份。旧安装与 UI 证据保留于 [本轮前交接](2026-09-19-before-personal-field-learning.md)。
- 新增币种学习只覆盖现有编辑器支持的 CNY/USD/HKD。真实服务速度、主设备实际操作未验证，不把自动测试或构建通过当作安装或真机闭环。
- 本轮覆盖安装已完成；未自动打开应用，新增功能和数据库迁移的主设备运行结果仍待用户实际使用确认。安装验证不替代功能真机闭环。完成后停止，不自动发布。
