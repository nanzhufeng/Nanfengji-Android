<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](contracts/README.md)。

# 最终 checkpoint · 2026-10-11

## 冻结与提交范围

代码checkpoint：`5eb1410de5ecaf7ef615c753d31093b461db7bcf`，分支 `fix/screenshot-cold-start-audit`；222个代码/测试/脚本/缓存忽略路径已提交，57个核心新增源码、测试和脚本纳入Git。Debug输入实验源码只作为历史/隔离回归资产保存，不代表生产宽范围手势能力，也不部署到主设备。当前716个已验证输入与提交blob逐文件一致。根级其他合同修改、系统缓存、APK、签名、构建缓存和原始账单证据不在提交内。文档checkpoint在后续独立提交保存，本文件基线持续指向已验证代码，不追求自身提交SHA。

## 本轮最终回归

- `:app:testDebugUnitTest --rerun-tasks` 实际重跑：276套件1592测试，1591通过、0失败/错误、1跳过；Android Studio JBR，1分40秒。跳过项是缺显式真实ZIP夹具，不读取用户账本替代夹具。
- `python3 -m unittest discover -s scripts -p test_category_migration_recovery.py`：13通过。
- 716个构建输入未变、冻结APK未变；复用10月10日Release/Lint通过证据，不再assemble、重签或安装。重跑Debug单测不部署Debug包。
- 文档审计通过38个本地链接，12个权威入口链接通过；源码693文件/文档218文件秘密模式扫描无命中，差异格式和Skill校验通过，工作流硬错误0。既有全局AGENTS体积软警告与8个GSAP UI元数据警告保留，没有为本任务改无关规则。
- [可复核统计](checkpoints/2026-10-11/verification.json)、[逐文件输入](checkpoints/2026-10-11/source-inputs.json)、[脱敏真机摘要](checkpoints/2026-10-11/device-verification.json) 入Git；原始运行日志和商业证据仍只在私有目录。

## 本次增量固化

- 接入 [PROJECT_STATUS](PROJECT_STATUS.md)，按代码基线和验证范围维护整体能力；[CURRENT_HANDOFF](CURRENT_HANDOFF.md) 只留任务接续。更新项目合同、context和开发母版路由，历史结果保留日期。
- 分类身份、精确退役名称、自建同名保真、最新修正优先、有效来源和已修正记录保护进入既有分类合同及所有权表。用户口径为“分类、平台、备注”；内部主体称“交易对象”。
- 增量更新 [经验审计](app-development-experience-audit.md) 与 [决策](decision-log.md)。共享功能产品合同新增持久分类/偏好/事故修正第9节；不新建竞争Skill或复制项目数字、类别名、设备尺寸。
- 不更新长期记忆；用户本轮未明确要求写入记忆。未重跑已完成的全皮肤、模型、云同步、截图矩阵、设备覆盖或GitHub发布。

## 保留的数据与风险边界

现装v1.0.15/code17、非debuggable Release兼容包SHA256 `cf6375dca89f6185dee7de8186e3939add83f0ca12bb4661e2509f6c353ae6d1`；沿用历史Android Debug证书，不称正式生产签名身份。10月10日21:32:06实际包回读一致，14070条账单身份/分类/修改时间、263条修正、74项目录及5项采集系统设置一致；10086条已恢复仍逐笔匹配。剩余69条缺原值，9条旧来源均无关联，新补丁0，本轮未写账。

本轮没有设备动作、自动启动UI、connected*AndroidTest、Debug/仪器部署、付费服务调用、卸载、清数据、整库恢复或新完整备份。真机界面、物理手势、内外屏/折叠、长期运行、真实模型/账号/同步仍按各自证据单独验收。只有当前明确授权的本地checkpoint，不推送远端。
