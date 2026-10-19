<!-- nanfengji-contract-role: state -->
> 当前能力与验证快照；旧阶段原文见[归档](archive/2026-10-19-before-contract-refresh-PROJECT_STATUS.md)，规则见[合同索引](contracts/README.md)。

# Project Status

## Verified

- Last verified: 2026-10-19T19:56:07.762955+08:00；本轮仅完整复盘与文档维护复核；应用回归仍为2026-10-19 19:35 +08:00原回执，设备／服务仍引用原日期。
- Branch: fix/screenshot-cold-start-audit；App目录ExpenseCaptureSystem，Git根为父目录software-dev。
- Code baseline: `91f3ea37a98b47131e03736e256cbcfc0cb669b0`；Verification scope: COMMIT，792项应用输入逐项核对，见[发布输入](releases/v1.0.19-source-inputs.json)。后续文档提交不改此基线。
- Status: Active；代码checkpoint纳入全部17个新增核心文件及旧OCR诊断页删除，GitHub独立历史不混推。

## Current

本地优先账本、手工／主动窗口采集／图片与表格导入／人工复核、分类、统一查询图表、订阅、导出备份和可选账号云已有实现。通知仅保留解析兼容，Release不注册实时监听；退役相册自动采集、自动删图、自动备注整理、功能审阅和Shizuku实验保持退役。准确行为由[14领域合同](contracts/README.md)持有。

本次固化此前已完成的设置重组与四项导入入口、导出先选后提交、明暗表面、指定图标和16色图表，以及分类编辑状态／稳定身份修复；不新增业务功能。规则、根因及增量证据见[checkpoint记录](contracts/checkpoint-experience-audit-2026-10-19.md)。

| 产物身份 | 最近有效证据及边界 |
| --- | --- |
| 本轮发布候选，主设备未安装 | 1.0.19／code21，schema33；SHA-256 `4a58ee8f1b92d1c605c359605df657d2f086472dbba14237e20a0d7122cc1bf2`，非debuggable、沿用已核验历史兼容证书，非独立生产签名。[发布验证与冻结信息](releases/v1.0.19-verification.json) |
| 最近实际安装，2026-10-19 | Find N5／PKH120回读6413b914…候选，与本轮源码输入相同但APK字节不同；14095条账单、74条分类及审计、旧修正／恢复记录、首装身份、CE／DE inode和5项无障碍设置保持。[安装回执](../verification/category-edit-overlay-20261019-work/overlay-receipt.json) |
| 最近远端发布回执，2026-10-18 | v1.0.18公开包56dd1565…／776项旧输入；源码PR27已合并，文档PR28另行固化。本轮没有查询／更新远端，不能称新checkpoint已发布。[发布回执](releases/v1.0.18-publication.json) |

## 当前发布增量

用户明确要求打包上传GitHub。版本1.0.19／code21，应用功能不变；最新完整回归／Release构建验签通过，独立模拟器实际导入3条合成记录并核对四页46.80元。源码候选待PR合并与Release上传回读；未将旧发布事实当本次完成证据。源目录与独立GitHub历史分开，原标签／附件不覆盖。

## In Progress / Blocked

代码固化、最终本地回归及合同整理已由前轮完成；本轮仅完整复盘、更新档案和五类Skill，检查范围见[复盘汇总](contracts/project-retrospective-2026-10-19.json)。没有继续实施新功能。学习原历史核验因上轮手机断开仍未完成，不在本轮重放设备动作。

## Tests

| 检查 | 结论与适用范围 |
| --- | --- |
| 本地全量单测（2026-10-19 19:35，本轮复用） | 296 suites／1726项：1725通过，0失败／错误，1项既有私密ZIP夹具缺失跳过；含14项真实Compose→提交→Room→重开回归 |
| Android测试源码 | 编译PASS；未执行仪器／connected测试，永久禁用该类执行 |
| Release Lint／构建／验签 | 2026-10-19 19:35原回执为99 Warning、5 Information、0 Error；Release构建及验签PASS，99个任务实际执行（本轮未重跑），见[回归回执](contracts/checkpoint-regression-2026-10-19.json) |
| 本轮文档维护 | 完整盘点、结构／Git历史与关键路径复核、Skill元数据、全量注册／链接／锚点和输入保真；新执行范围见[复盘摘要](contracts/project-retrospective-2026-10-19.json)，前轮[语义审计](contracts/audit-2026-10-19.md)日期保留 |
| 设备／模型／云／远端 | 本轮NOT RUN；旧安装／模拟器／真实服务结果不刷新日期，也不合并冒充新候选验收 |

## Verification Gaps

- 学习核对PARTIAL：上轮安装后事件452→453，453为HISTORICAL_BACKFILL；后续另见454／revision2／PERSONAL_HISTORY。严格门禁保留STOPPED；仅排除453仍含后来新增454，不能证明旧记录被改写。断连后未完成原学习组完整一致性核对，也不宣称该组不变。
- 原启动ANR及采集开关随机关闭根因未闭环；诊断／恢复代码、安装成功和本地回归不代替原故障验收。
- 饮食新分类尚未命名／实现；69条缺原分类不猜改。岛外点击收回未实现。
- 完整皮肤×页面×字体、物理折叠／手势／触觉、长期OEM及真实模型／账号云未全验收。导出面板固定白底、选中文字按皮肤对比度解析，与全暗色／不要蓝色目标的全状态符合性仍欠验证。
- 大文件、Room exportSchema=false、Manifest旧说明、旧UI启发式及发布过滤／强制清理风险保持登记，不借文档整理重构。

## Sync & Safety

- Code/docs: LOCAL ONLY；本轮仅建立本地代码和文档checkpoint，当前分支无upstream，未push／PR／发布。
- Git working tree: 开始本轮时项目干净，HEAD为bf48388277afb92354d38d86cf37782fcb7cdb8d；当前仅本轮文档／Skill为未提交LOCAL ONLY。
- Rollback point: 代码历史保留652926d旧checkpoint及本轮完整代码提交；不是设备回滚或历史数据恢复授权。
- Secrets/config risk: 未读取私密配置值；公开提交排除verification、APK、账本与凭据。本轮检查限显式候选，未做整仓历史秘密审计。

## Next

1. 后续仅按用户新任务处理上述验证缺口；不自动安装、重试学习核对或调用真实服务。
2. 如需发布，重新核对独立Git根／当前远端和候选，不覆盖已发布v1.0.18标签或资产。
