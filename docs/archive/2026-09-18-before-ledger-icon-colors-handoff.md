<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：南枫记

## 当前增量：删除整理自动备注（2026-09-18）

- 按用户要求移除“整理自动备注”入口、预览/确认弹窗、状态和回调；移除 Application 注入及独立 AutomaticLedgerRemarkCleanup 执行器。对应已退役功能测试移除，没有执行真实备注清理。
- 设置相关 69 项已有测试通过；Release 构建、lintRelease、git diff --check 通过；主源码无该入口文案及执行器引用。
- 已同签名保数据覆盖 OPPO PKH120，1.0.14 / 16，不可调试 Release 兼容更新包（沿用历史 Android Debug 证书）。安装 Success，拉回包字节与本地一致，appId、首次安装时间及 CE/DE 数据目录 inode 不变。未卸载、清数据或启动 Activity，未逐项读取真实账本。
- 最新 APK SHA-256：`905ea53a45353f91f33fc01c978a93f6d8cc4407ec8ced6ba3d39836bcef1801`；冻结产物、构建日志与前后证据：`/Users/nanzhufeng/.codex/artifacts/nanfengji-remove-auto-remark-20260918`。
- 旧相册监听/原图自动删除仍停用，历史流水、备注、证据和人工核对保留。[上一交接](2026-09-18-before-remove-auto-remark-handoff.md)。未提交或上传 GitHub。

## 持续边界

- 新一键采集仍为 P0 / WAITING_FOR_DEVICE_VALIDATION，P1 图像采集、P2 模型接入及 P4 真机全链路未完成；旧路径按用户最新要求提前停用，不能称新一键采集已可录入。
- 历史模拟器启动/渲染 ANR 仍无单一确定根因。真机完整动效、连续保存时延、新手势、真实模型与云同步未在此次安装中验收。
- 用户已删除“功能审阅”，不得重新加入设置。禁止 connected*AndroidTest、主设备 Debug/仪器测试、卸载或清数据。

## 停止范围

功能删除、定向验证和保数据覆盖回读完成，停止设备操作。
