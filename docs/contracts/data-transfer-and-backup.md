<!-- nanfengji-contract-role: contract -->
> 当前领域合同：适用范围以合同索引为准；[合同索引](README.md)。

# 文件、证据与完整备份合同

## 输入与协议

CSV/XLSX原分类/备注先保真解析，写入时依据当前有效目录精确兼容；未知自建名保留，空值与未设置分开。可读报告和可回导协议不是同一格式。手动图片列表逐条裁决，可信项导入、重复跳过、失败/冲突/对账差异独立复核，不用月度总额否定可信明细或直接替换整月。人工确认经既有写入门，不重做自动学习覆盖。

## 备份与恢复

- 完整备份与旧便携v2/v3分开标明；旧格式不冒充完整应用恢复。
- 完整备份包含可迁移账本、目录、学习、订阅/设置、证据元数据及可用私有原图；不可读原图记缺失，不虚构哈希。
- 用户选择密码时采用既有ZIP AES-256保护；无密码与有密码如实区别，不保存口令或在日志输出。
- 恢复先检查、预览和明确确认。非空账本替换的内部回滚快照属于完整恢复流程，不能据此自动为分类事故建整库备份或替换全库。
- 合并按明确身份和冲突规则，不按同金额猜重复；失败、容量不足、阶段证据和回滚结果分别记录。
- 不迁移旧系统授权、设备媒体URI/ID及发现水位；恢复数据不意味着系统权限恢复。
- 删除按linkedExpenseId解绑证据；原图清理须沿当前主动确认流程，不复活旧自动删图。

## 依据

[数据转换](../../app/src/main/java/com/nanzhufeng/expensecapture/MainActivityDataTransfer.kt)、[格式合同测试](../../app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/OptionalTextFieldContractTest.kt)、[恢复协调](../../app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRestoreCoordinator.kt)、[存储实现](../../app/src/main/java/com/nanzhufeng/expensecapture/data/backup/RoomFullBackupRestoreStore.kt)、[证据关联](../../app/src/main/java/com/nanzhufeng/expensecapture/data/evidence/EvidenceLinkIntegrityService.kt)。历史过程见[导出备份专题](../project-problem-retrospective/04-export-backup-and-delivery-timeline.md)，实机验证范围只读[状态](../PROJECT_STATUS.md)。
