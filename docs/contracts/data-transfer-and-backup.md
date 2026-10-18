<!-- nanfengji-contract-role: contract -->
> 当前领域合同：适用范围以合同索引为准；[合同索引](README.md)。

# 文件、证据与完整备份合同

## 输入与协议

CSV/XLSX原分类/备注先保真解析，写入时依据当前有效目录精确兼容；未知自建名保留，空值与未设置分开。可读报告和可回导协议不是同一格式。手动图片列表逐条裁决，可信项导入、重复跳过、失败/冲突/对账差异独立复核，不用月度总额否定可信明细或直接替换整月。人工确认经既有写入门，不重做自动学习覆盖。

## 所有导出的保存目录

- CSV、Excel、单张流水图片、分页图片ZIP及完整备份共用`RememberedExportDirectory`；Activity通过`RememberedExportFilePicker`复用同一入口，不再每次创建文件时弹选择器。设备本地保存目录URI及持久读写授权，应用重建后继续复用，不进入可迁移备份或云账号设置。
- 设置“数据→导出保存位置”是唯一目录选择入口，显示当前目录并允许更换；取消或授权失败保留原设置，设置目录不生成导出文件。所有导出只消费此设置，首次导出也不启动目录选择器；无目录、多个无法判定的旧授权、授权失效或不可写时只提示去统一设置处理。已保存有效目录或唯一既有可写目录授权可继续沿用，不猜父目录或其他位置。
- 每次新建导出文件；同名追加编号，不覆盖已有导出。失败或取消只清理本次新建文档，清理失败单独说明或保留无路径诊断；不改账本、不删除旧文件、不保存备份密码。

## 记录导出

设置“数据→导出记录”进入独立二级页SettingsPage.EXPORT，范围及来源位置由可保存状态维持；不是根页展开面板。CSV／XLSX／图片复用原ExportActionsPanel和DataTransfer回调，页面路由不另立格式或保存目录规则。

- 可读CSV/Excel与图片消费同一公开来源命名及账本最终备注，保留用户明确清空；便携协议继续保存协议身份，不把展示名写回历史数据。
- 图片按页输出全部记录，长备注完整换行并按内容扩高；单图入口不能截掉超出容量的记录。单页完整内容超过安全图像尺寸时明确要求改用CSV/Excel，不静默截断；原金额与退款金额分别展示。图片人民币汇总复用`LedgerQueryAggregation`与已锁定汇率状态，待确认汇率不能入合计，缺汇率单独提示，明细保留原币。
- ZIP输出流由ZIP写入器关闭一次，调用方不得二次关闭文档提供方；成功需已完成写入，不以进度100%代替终态。

## 备份与恢复

- 完整备份与旧便携v2/v3分开标明；旧格式不冒充完整应用恢复。
- 用户导出的完整备份包含可迁移账本、目录、学习、订阅/设置和证据文本记录，不包含截图原图及原图资源索引；只解除导出副本对原图资源的引用，不改手机账单、证据或原图。预览/恢复根据资源计数如实说明是否含原图；沿用原归档字段结构，旧归档仍可读取。内部恢复回滚快照继续包含可用私有原图，不把用户导出策略套到数据回滚。证据/原图来源以`EvidenceAssetSource`为唯一枚举所有者，包含主动一键采集`ONE_SHOT_WINDOW`；保留严格未知值校验，不跳过证据或把来源改成旧值。
- 个人分类规则来源区分旧修正`legacy-correction`与当前修正事件`correction-event`；旧裸数字按两张真实来源表解析，数字重合时以`either-correction`保留双重可能，不猜表、不删规则。恢复先分配规则身份，再创建事件并回填映射后的来源引用；账单和现有规则不因导出而重写。未知、格式非法或真实缺失的来源仍拒绝。
- 用户选择密码时采用既有ZIP AES-256保护；无密码与有密码如实区别，不保存口令或在日志输出。
- 恢复先检查、预览和明确确认。非空账本替换的内部回滚快照属于完整恢复流程，不能据此自动为分类事故建整库备份或替换全库。
- 合并按明确身份和冲突规则，不按同金额猜重复；失败、容量不足、阶段证据和回滚结果分别记录。
- 不迁移旧系统授权、设备媒体URI/ID及发现水位；恢复数据不意味着系统权限恢复。
- 删除按linkedExpenseId解绑证据；原图清理须沿当前主动确认流程，不复活旧自动删图。

## 依据

[数据转换](../../app/src/main/java/com/nanzhufeng/expensecapture/MainActivityDataTransfer.kt)、[格式合同测试](../../app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/OptionalTextFieldContractTest.kt)、[恢复协调](../../app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRestoreCoordinator.kt)、[存储实现](../../app/src/main/java/com/nanzhufeng/expensecapture/data/backup/RoomFullBackupRestoreStore.kt)、[证据关联](../../app/src/main/java/com/nanzhufeng/expensecapture/data/evidence/EvidenceLinkIntegrityService.kt)。历史过程见[导出备份专题](../project-problem-retrospective/04-export-backup-and-delivery-timeline.md)，实机验证范围只读[状态](../PROJECT_STATUS.md)。
