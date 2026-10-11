# Project Status

> 工程事实以当前代码与适用验证为准。独立GitHub仓库与本地monorepo历史不同，代码等价由逐文件输入证明。

## Verified

- Last verified: 2026-10-11 13:40 +08:00
- Verified branch: main（GitHub独立源码仓库）
- Code baseline: 1495d7baa12b5b1163c9f3af0d0930a01d096e41
- Verification scope: COMMIT；716个源码与构建输入与v1.0.16最终APK精确匹配，发布后的文档提交不改变这些输入。[输入摘要](releases/v1.0.16-source-inputs.json)。
- Verified by: Codex
- Status: Active

## Current

- Android本地账本，统一分类、写入、读取、编辑、文件及自动采集入口；当前目录、自建同名项、旧名兼容与学习来源防护通过Room/JVM回归。
- v1.0.16/code18已正式发布到GitHub，源码main、README四图、标签及APK下载完成回读。[发布记录](releases/v1.0.16.md)。
- 同一最终Release包在独立Android15模拟器实际安装；3条合成CSV通过现有UI导入，首页、流水及统计均46.80元，未登录、未调用模型服务。
- 主设备仍此前v1.0.15/cf6375dc；10月10日10086条证据还原与14070条安装保留事实继续作为历史证据，本轮未覆盖或写账。

## In Progress

- 无新的业务实现任务。发布与回读完成，最终状态文档同步到main。

## Blocked

- 69条原分类缺逐笔证据；旧9条修正均未关联。不能安全逆推，只有新增身份/时间匹配的原值事实才可继续。

## Tests

| 检查 | 结论 | 时间 / 平台 / 范围 | 证据 |
| --- | --- | --- | --- |
| JVM | PASS | 2026-10-11 / JBR、独立源码1495d7b | 276套件1592项：1591通过、1缺真实ZIP回放夹具跳过、0失败/错误 |
| Android测试源码编译、Release Lint/构建 | PASS | 同一源码、SDK35 | 无connected*AndroidTest或仪器部署；[脱敏记录](releases/v1.0.16-verification.json) |
| 分类纠错脚本 | PASS（既有证据复用） | 2026-10-11 / 本地checkpoint | 13项，源码未变 |
| 模拟器UI与合成导入 | PASS（定向） | 当前APK / 独立Android15、1140×2616/442dpi | 实际导入3行及四页一致；不代替全皮肤或真机 |
| GitHub源码、标签、APK | PASS | 2026-10-11 13:40 +08:00 | main/四图/标签/正式附件元数据与下载SHA核验 |
| 主设备v1.0.16 / 真实模型 / 云同步 | NOT RUN | 本轮未执行 | 旧包安装证据不冒充新版本验收 |

## Verification Gaps

- 69条原分类仍缺证据。
- 新版主设备、物理手势、折叠及长时间运行、真实模型/账号/云同步未重验。
- 历史截图与Release不充当本轮全皮肤或全部业务完成证据。

## Sync & Safety

- Sync checked at: 2026-10-11 13:40 +08:00；最终状态文件提交前的观察。
- Code / docs sync: OK（本次发布范围）；旧checkpoint单独保留为历史。
- Git working tree: DIRTY（仅最终状态/发布证据文档，准备独立提交；716构建输入未变）。
- Remote sync: PUSHED；构建源码 `1495d7baa12b5b1163c9f3af0d0930a01d096e41` 与发布提交 `849e04a2ca000b326b74e16571602b99ec521c1f` 已在main，v1.0.16附件及下载已核验；本状态摘要以随后文档提交同步，不递归改自身SHA。
- Rollback point: 1495d7baa12b5b1163c9f3af0d0930a01d096e41（源码基准；不替代真实账本逐笔纠错）。
- Secrets/config risk: NONE（本次源码快照及秘密模式检查范围）；验收目录、原始账单、APK、配置与凭据未进Git。

## Next

1. 用户授权后才覆盖主设备v1.0.16并独立核验业务体验。
2. 仅在新增原值证据时核查69条，不自动再分类或整库恢复。
