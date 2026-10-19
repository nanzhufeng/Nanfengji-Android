<!-- nanfengji-contract-role: state -->
> 当前能力与验证快照；旧阶段原文见[归档](archive/2026-10-19-before-contract-refresh-PROJECT_STATUS.md)，规则见[合同索引](contracts/README.md)。

# Project Status

## Verified

- Last verified: 2026-10-19T22:38:40.686371+08:00；本轮完成v1.0.19发布与远端回读；应用门禁另于20:07重新执行，旧checkpoint及主设备证据日期保留。
- Branch: fix/screenshot-cold-start-audit；App目录ExpenseCaptureSystem，Git根为父目录software-dev。
- Code baseline: `91f3ea37a98b47131e03736e256cbcfc0cb669b0`；Verification scope: COMMIT，792项应用输入逐项核对，见[发布输入](releases/v1.0.19-source-inputs.json)。后续文档提交不改此基线。
- Status: Active；代码checkpoint纳入全部17个新增核心文件及旧OCR诊断页删除，GitHub独立历史不混推。

## Current

本地优先账本、手工／主动窗口采集／图片与表格导入／人工复核、分类、统一查询图表、订阅、导出备份和可选账号云已有实现。通知仅保留解析兼容，Release不注册实时监听；退役相册自动采集、自动删图、自动备注整理、功能审阅和Shizuku实验保持退役。准确行为由[14领域合同](contracts/README.md)持有。

本次固化此前已完成的设置重组与四项导入入口、导出先选后提交、明暗表面、指定图标和16色图表，以及分类编辑状态／稳定身份修复；不新增业务功能。规则、根因及增量证据见[checkpoint记录](contracts/checkpoint-experience-audit-2026-10-19.md)。

| 产物身份 | 最近有效证据及边界 |
| --- | --- |
| 本轮正式发布，主设备未安装 | 1.0.19／code21，schema33；SHA-256 `4a58ee8f1b92d1c605c359605df657d2f086472dbba14237e20a0d7122cc1bf2`，非debuggable、沿用已核验历史兼容证书，非独立生产签名。[发布验证与冻结信息](releases/v1.0.19-verification.json) |
| 最近实际安装，2026-10-19 | Find N5／PKH120回读6413b914…候选，与本轮源码输入相同但APK字节不同；14095条账单、74条分类及审计、旧修正／恢复记录、首装身份、CE／DE inode和5项无障碍设置保持。[安装回执](../verification/category-edit-overlay-20261019-work/overlay-receipt.json) |
| 最近远端发布回执，2026-10-19 | v1.0.19包4a58ee8f…／792项应用输入；源码PR29已合并，1230项过滤快照与README四图逐项回读；正式Release仅保留APK，下载与冻结SHA及兼容证书一致。[发布回执](releases/v1.0.19-publication.json) |

## 当前发布增量

用户明确要求打包上传GitHub。版本1.0.19／code21，应用功能不变；最新完整回归／Release构建验签通过，独立模拟器实际导入3条合成记录并核对四页46.80元。源码PR29已合入main，正式Release已发布，APK实际下载／验签与冻结字节一致；84个传输分块及临时远端分支均已清理。源目录与独立GitHub历史分开，原标签／附件不覆盖。

## In Progress / Blocked

代码固化、合同整理、完整复盘、五类Skill与本次正式发布已完成；复盘检查范围见[复盘汇总](contracts/project-retrospective-2026-10-19.json)。没有继续实施新功能。学习原历史核验因上轮手机断开仍未完成，不在本轮重放设备动作。

## Tests

| 检查 | 结论与适用范围 |
| --- | --- |
| 本地全量单测（2026-10-19 20:07，发布门禁新执行） | 296 suites／1726项：1725通过，0失败／错误，1项既有私密ZIP夹具缺失跳过；含14项真实Compose→提交→Room→重开回归 |
| Android测试源码 | 编译PASS；未执行仪器／connected测试，永久禁用该类执行 |
| Release Lint／构建／验签 | 2026-10-19 20:07：99 Warning、5 Information、0 Error；Release构建及验签PASS，99个任务中45实际执行、54 up-to-date，见[发布验证](releases/v1.0.19-verification.json)；[旧checkpoint回归](contracts/checkpoint-regression-2026-10-19.json)保留原日期 |
| 本轮文档维护 | 原完整复盘和五类Skill按[复盘摘要](contracts/project-retrospective-2026-10-19.json)保留日期；本次仅增量核对发布回执／状态、合同注册、链接／锚点及792项输入保真，不重做已完成的应用回归 |
| 模拟器／远端 | v1.0.19冻结包独立模拟器实际CSV导入3/3、四页46.80元；源码／四图／Release下载回读PASS，模拟器与临时传输资源已清理 |
| 主设备／真实模型／云 | 本次发布NOT RUN；旧主设备安装和真实服务不刷新日期 |

## Verification Gaps

- 学习核对PARTIAL：上轮安装后事件452→453，453为HISTORICAL_BACKFILL；后续另见454／revision2／PERSONAL_HISTORY。严格门禁保留STOPPED；仅排除453仍含后来新增454，不能证明旧记录被改写。断连后未完成原学习组完整一致性核对，也不宣称该组不变。
- 原启动ANR及采集开关随机关闭根因未闭环；诊断／恢复代码、安装成功和本地回归不代替原故障验收。
- 饮食新分类尚未命名／实现；69条缺原分类不猜改。岛外点击收回未实现。
- 完整皮肤×页面×字体、物理折叠／手势／触觉、长期OEM及真实模型／账号云未全验收。导出面板固定白底、选中文字按皮肤对比度解析，与全暗色／不要蓝色目标的全状态符合性仍欠验证。
- 大文件、Room exportSchema=false、Manifest旧说明、旧UI启发式及发布过滤／强制清理风险保持登记，不借文档整理重构。

## Sync & Safety

- Code/docs: 源码过滤快照已通过PR29合入独立GitHub main，Release指向d3591b9db6dea9da8b2b0e35ade68c8363219d8a；792项应用输入一致。本回执／状态随后走独立文档PR，不混推父仓库历史。
- Git working tree: 写入本状态前，项目干净，父仓库HEAD为db19ba75b08b9709f1957098dfd005b5339b8c8f；当前分支无upstream。仅本次发布回执与状态文档待提交，其他项目WIP不动。
- Rollback point: 代码历史保留652926d旧checkpoint及本轮完整代码提交；不是设备回滚或历史数据恢复授权。
- Secrets/config risk: 未读取私密配置值；公开提交排除verification、APK、账本与凭据。本轮检查限显式候选，未做整仓历史秘密审计。

## Next

1. 后续仅按用户新任务处理上述验证缺口；不自动安装、重试学习核对或调用真实服务。
2. 后续发布重新核对独立Git根／远端和新候选，不覆盖任何已发布标签或资产。
