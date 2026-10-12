<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](contracts/README.md)。

# 旧截图入口停用 · 2026-09-18

用户要求删除“旧相册自动收录”“旧原图清理”和“最近截图处理”，不再沿用相册截图自动录入思路。本轮同时停用对应后台行为；不是只隐藏开关。

## 变更

- SettingsSourceScreen 删除两项开关、最近截图处理入口和弹窗，以及只服务旧监听的后台运行设置。清理该页来源应用权限探测和无用参数传递。保留手动图片/文件导入和已有待核对记录；历史备注整理入口随后也按用户要求移除，见 CURRENT_HANDOFF.md。
- SharedPreferencesScreenshotCapturePreferences 忽略旧开启值，并将旧开关、恢复意愿、原图自动清理值写为关闭。持久化失败时运行态仍关闭；旧调用、跨进程快照、旧备份无法重新开启。升级不删除原有流水、证据或已处理图片记录。
- Application 初始化取消遗留截图 Job 并停止旧前台服务。调度器的直接注册和重挂入口也检查关闭状态。
- 旧备份恢复不再要求相册/悬浮截图权限；已有备份字段继续可解码，账本恢复流程保留。
- 新一键采集仍仅 P0 手势验证，P1/P2 尚未接通，不能将旧入口停用写为新功能已经可录入。

## 验证

- 新增升级/恢复开关及 Job 清理行为测试：先得到两个预期断言失败，再实现停用并通过。
- 旧备份开启标记导致截图权限提示的回归先失败；修复后恢复结果不要求已退役权限。
- 采集、备份、设置和 P0 服务定向回归 **511 项通过，0 失败、0 跳过**。DeletedExpenseLearningRoundTripTest 采用隔离 Application 修复 WorkManager 启动干扰，实际 Room/云快照往返断言保留。
- Android Studio JBR：`./gradlew --max-workers=2 -Pnanfengji.compatibilityUpdateCertificateSha256=0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3 :app:testDebugUnitTest --tests '*data.screenshot.*' --tests '*data.backup.*' --tests '*ui.settings.*' --tests '*data.capture.*' :app:assembleRelease :app:lintRelease` 通过。git diff --check 通过。

## 覆盖与运行态

- 按本次会话已有授权保数据覆盖 OPPO PKH120，1.0.14 / 16，不可调试 Release 兼容更新包，沿用历史 Android Debug 证书。
- 推送后 `pm install -r --user 0` 返回 Success，临时 APK 已清理。安装后拉回 APK 与本地 SHA-256 一致：`f0cdb7f4534de97ac250cc68e06306bb2e9fa8eb0304ba01769b8ebd3d6d55c1`。
- appId 10532、首次安装时间 2026-07-09 00:49:35、数据目录及 CE/DE inode 均不变。未卸载、清数据或代理启动 Activity；未读取真实业务数据库逐项比对。
- 覆盖后只读查询：34111、34112、34113 三个旧截图 Job 均返回找不到，旧 ScreenshotCaptureForegroundService 查询为空。此为真实设备后台停用证据，不冒充新采集或模型验收。
- APK 与 before/after、运行态及红绿日志：`/Users/nanzhufeng/.codex/artifacts/nanfengji-retire-legacy-20260918`。产物冻结后未再构建；未提交或上传 GitHub。
