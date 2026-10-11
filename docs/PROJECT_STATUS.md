# Project Status

> 当前状态摘要；代码与适用验证证据优先。基线变化触发范围复核，不直接推翻全部历史证据。

## Verified

- Last verified: 2026-10-11 12:56 +0800
- Verified branch: fix/screenshot-cold-start-audit
- Code baseline: 5eb1410de5ecaf7ef615c753d31093b461db7bcf
- Verification scope: COMMIT；716个已验证源码/构建输入与代码提交逐文件相同，详见 [输入摘要](checkpoints/2026-10-11/source-inputs.json) 与 [验证记录](checkpoints/2026-10-11/verification.json)。
- Verified by: Codex
- Status: Active
- Release source baseline: 1495d7baa12b5b1163c9f3af0d0930a01d096e41（GitHub发布快照，716输入精确匹配）；版本1.0.16/code18，原checkpoint单独保留。

## Current

- 南枫记Android本地账本；保存、分类、图表、文件及自动采集消费统一领域和账本入口。当前目录保真、迁移及学习来源防护通过真实Room/JVM回归；详情见 [分类体系](category-system.md)。
- 一键采集接通系统快捷动作、当前窗口原图、配置模型、统一裁决和账本写入。10月10日两个设置按钮目的地现场恢复并实测；物理手势及折叠全链路另列缺口。[实施](one-shot-capture-implementation.md) / [入口恢复](capture-entry-restoration-2026-10-10.md)。
- 当前分类复查包cf6375dc于10月10日21:32:06同签名覆盖，实际APK回读一致；14070条账单、原修正事件、目录及5项系统采集设置保留。本轮复核证据，未重复安装。
- 已凭逐笔证据还原10086条分类并核对仍一致；69条原值未找回，缺证据行未猜改。

## In Progress

- v1.0.16 GitHub发布：源码快照、完整门禁、APK冻结和当前合成预览已完成，待合并main、上传Release及下载回读；详见 [发布验证](releases/v1.0.16.md)。

## Blocked

- 69条历史分类还原缺原值证据；9条旧修正记录均未关联，无法安全逆推。解锁条件为新增可匹配身份/时间的逐笔原分类事实，不按描述重跑分类。

## Tests

| 检查 | 结论 | 时间 / 平台 / 范围 | 命令或证据 |
| --- | --- | --- | --- |
| JVM最终回归 | PASS | 2026-10-11T12:52:28+08:00 / Android Studio JBR、本地COMMIT字节 | `:app:testDebugUnitTest --rerun-tasks`；276套件1592项，1591通过、1条件跳过、0失败/错误 |
| 分类纠错脚本 | PASS | 2026-10-11 / 本地Python | `python3 -m unittest discover -s scripts -p test_category_migration_recovery.py`；13项通过 |
| Release构建 / Lint | PASS（复核复用） | 2026-10-10 / 同716输入；本轮未重打包 | [分类复查](category-second-audit-2026-10-10.md)、cf6375dc冻结产物 |
| Room迁移 / 事务 / 来源边界 | PASS | 包含于本次JVM回归 | 自建别名、最新禁用偏好、来源碰撞、文件往返、重复修正、后续编辑与失败回滚 |
| 真机同签名覆盖及数据保留 | PASS（历史证据复核） | 2026-10-10 21:32:06 / OPPO Find N5 | [脱敏安装摘要](checkpoints/2026-10-11/device-verification.json)；本轮无设备动作 |
| 模拟器 / 真机界面 / 外部模型及云同步 | NOT RUN | 本轮未执行 | 不以单测、构建或覆盖安装替代这些验收 |

已知失败：本轮回归0失败。1跳过为未显式提供真实ZIP回放夹具；不为跑绿读取真实账本。

## Verification Gaps

- 69条原分类缺证据；名称在当前目录中不能证明逐笔语义正确。
- 最新包实际界面体验、用户物理手势、内外屏/折叠切换和长期稳定性未在本轮重验。
- 本轮未调用付费模型、真实账号/云同步或回读GitHub Release。历史截图和旧Release不充当当前版本全链路证据。

## Sync & Safety

- Sync checked at: 2026-10-11 12:56 +0800；本轮状态写入前。
- Code / docs sync: OK（本轮分类、入口、基线与沉淀范围）；旧记录保留日期并作为历史，不覆盖当前状态。
- Git working tree: DIRTY；状态写入前56项，代码已提交，文档待本轮固化；根级合同和系统缓存属于本次排除范围。最终快照见checkpoint记录。
- Remote sync: LOCAL ONLY；当前分支无upstream，checkpoint阶段未推送；本轮GitHub发布验证见v1.0.16记录。
- Rollback point: 5eb1410de5ecaf7ef615c753d31093b461db7bcf（已验源码checkpoint；不替代账本逐笔纠错证据或整库恢复）。
- Secrets/config risk: NONE（本次源码、脚本与新增文档扫描范围）；构建包、签名凭据、缓存及真实业务证据不入Git，用户级签名配置未改。

## Next

1. 仅在新增逐笔原值证据时继续核查69条，不重复执行旧修正清单。
2. 用户提出具体体验问题时再做独立界面/物理输入验收；不自动重复主设备动作。
