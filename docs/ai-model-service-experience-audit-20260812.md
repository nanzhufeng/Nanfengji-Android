<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](contracts/README.md)。

# AI 模型服务与选择面经验审计（2026-08-12）

## 冻结基准

- 基准代码：当前工作树的 AI 服务、截图主备路由、修正学习和统一选择面实现。
- 基准产物：`app/build/outputs/apk/nanfeng/20260812_南枫记-Android_v1.0.0_正式版.apk`，SHA-256 `8ae6952d8871bdb8ac8206d09fa415d44c7700249b40348e6c29f91d4400a76b`。
- 真机事实：OPPO `PKH120` 同签名覆盖后设备 `base.apk` 哈希一致；`ceDataInode=1663076`、`stopped=false`。未卸载、未清数据、未保存设置、未调用真实模型服务。
- 排除：早期灰色默认菜单、被金色兜底的直连服务卡、固定满高短列表、旧截图对比图和失败的 Material 参数尝试，均不代表最终设计。

## 反馈—原因—实现—验证矩阵

| 用户真实诉求 | 首个根因 | 最终实现 | 自动验证 | 设备/服务验证 | 尚存风险 |
|---|---|---|---|---|---|
| 所有 App 自有选择面白底，灰色只在外层遮罩 | 模型预设与截图路由分别使用自定义 Popup 和默认 `DropdownMenu` | `NanfengWhiteSelectionPopup` 成为 AI 设置选择面的唯一承载，白色面、圆角、外点关闭、阴影缓冲和滚动统一所有 | `NanfengAiSettingsPresentationContractTest` 禁止遗留 `DropdownMenu` | Release 已覆盖安装 | 最新统一面尚缺短、长列表同视口真机截图对照 |
| DeepSeek、千问短列表紧凑且不遮挡触发框 | 统一满高居中弹层不区分项数 | 少量模型列表按内容收紧，锚定在模型框下方；长 OpenRouter 列表居中限高滚动 | 合同测试锁定少量列表分支和锚点偏移 | 已构建、已覆盖安装 | 需在 OPPO 打开两类列表确认实际锚点与阴影 |
| 卡片浅底、文字深且各服务颜色不同 | 直连模型名不含聚合渠道的 `/` 前缀，落到金色兜底 | DeepSeek/千问直连与聚合命名均命中供应商色板；浅色卡与深文字/色条分离 | 直接预设色板断言 | 用户截图证实旧问题；修正包已安装 | 当前实现仍从模型标识推断服务商，后续应让预设直接携带 `providerId` |
| 三家模型启用时，实际调用顺序可解释 | 路由曾隐含在预设顺序中 | `ScreenshotAiProviderRouting` 唯一持有主模型、备用模型 1、备用模型 2；按保存顺序串行尝试，首个可用结果停止 | 路由单测与契约测试 | OPPO 实看排序控件，未保存配置 | 未做真实三服务故障降级调用 |
| 修正学习必须保留，但姓名、地址不能外发，历史数据不补传 | 学习输入若读整份编辑历史，会扩大数据边界 | 默认关闭；只读取开启后首次保存的自动截图修正；允许商户与过滤商品语义，排除姓名、地址、截图、订单号、金额、日期和完整备注 | 隐私与 HTTPS/重定向/响应上限契约 | 未外发真实数据 | 真实服务解析与收费行为待独立授权验证 |
| 覆盖安装不丢真实账本 | 测试/安装流程容易误卸载或清数据 | 正式包同签名 `pm install -r --user 0`；核验 APK、签名、数据 inode 和 stopped 状态 | Release 构建、差异检查 | OPPO 哈希与 inode 已核对 | 不等于已验收每条 AI 功能链路 |

## 分类后的沉淀

### A. 项目专属事实

- 南枫记截图录入默认主备顺序、分类目录、修正学习字段合同、OPPO 包名与数据 inode 只保留在本项目交接、决策和代码中。
- 直连服务目前仍以模型字符串判断色板；这是当前实现约束，不升级为通用架构标准。

### B. 跨项目可复用规则

- AI 设置页的选择面只能有一个承载所有者；业务选择器不能各自新建菜单、主题覆盖、阴影或滚动。
- 浅色 App 的选择内容面必须纯白；短列表锚定在触发框下方，长列表居中限高滚动；阴影必须有透明缓冲区。
- 供应商颜色由稳定的服务商身份决定；彩色卡必须用浅底和深色文字/色条分层。
- 路由顺序是用户可见、可持久化的领域状态；服务商显示、颜色、模型预设和调用顺序各有唯一所有者。
- 视觉结论必须来自同视口、同状态的真实渲染；源码、构建、安装不等于视觉通过。

### C. 经授权的长期偏好

- 保持既有长期偏好：南枫浅色 App 的所有自有 Dialog、Popup、DropdownMenu、picker 和选择面均为纯白；灰色只用于外部 scrim。
- 新增可复用偏好：同类选择面要先统一底层承载组件，再实现业务列表；不接受“外面套白壳、里面保留旧菜单”的修补。

### D. 平台约束

- 当前 Compose Material3 版本不提供所需的下拉容器色参数，不能假设新版本 API 存在；先编译或检查 API，再决定实现方式。
- OPPO 真机只允许同签名主 APK 覆盖与黑盒验收；自动化 instrumentation 保留给显式空闲的模拟器。

### E. 尚未验证的推测

- 最新共享选择面在 OPPO 上的短列表锚点、OpenRouter 长列表阴影、外点关闭仍需同视口截图复验。
- 修正学习的真实第三方服务请求、费用、服务限流与解析质量未验证，不得宣传为真实服务完成。

## 失败经验与防回归

1. 只改一个菜单的颜色不能解决体系问题；必须删除第二个选择面入口，并用源码契约禁止回流。
2. “模型字符串前缀”不是可靠的供应商身份；聚合与直连模型命名不同，当前应双格式覆盖，后续数据模型应带 `providerId`。
3. “代码写了提亮/白色”不代表画面已达到目标；每次视觉修改必须以用户截图和同状态真机截图对照。
4. 不应假定依赖版本支持某个 Material 参数；先让最小编译验证 API，再继续实现。

## 可复制资产与后续验收

- 共享入口：[南枫 AI 模型服务 Skill](/Users/nanzhufeng/.codex/skills/nanfeng-ai-model-service/SKILL.md)。
- 规则正文：[AI 选择面合同](/Users/nanzhufeng/.codex/skills/nanfeng-ai-model-service/references/selection-surface-contract.md)。
- 需求模板：[AI 选择面需求合同](/Users/nanzhufeng/.codex/skills/nanfeng-ai-model-service/templates/ai-selection-surface-requirement.md)。
- 项目回归：[NanfengAiSettingsPresentationContractTest.kt](../app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/NanfengAiSettingsPresentationContractTest.kt)。
- 下轮最小验收：不保存配置，在 OPPO 同一视口打开 DeepSeek、千问和 OpenRouter 的选择面，检查白底、锚点、阴影、色差与外点关闭；随后才可写“视觉通过”。
