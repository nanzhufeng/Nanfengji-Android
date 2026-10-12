<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：南枫记

## 当前增量：旧截图入口与后台停用（2026-09-18）

- 按用户明确要求删除“旧相册自动收录”“旧原图清理”“最近截图处理”及弹窗，旧监听专属后台设置一起移除。手动导入、历史流水/证据、人工核对保留。
- 旧持久开关、备份恢复、跨进程快照和兼容调用均不能开启旧相册监听或自动删除原图；升级取消旧 Job 并停止前台服务。旧备份也不再提示相册截图权限。
- 511 项采集/备份/设置/P0 定向回归通过；Release 构建、Lint 和 git diff --check 通过。
- 已同签名保数据覆盖 OPPO，版本 1.0.14 / 16，不可调试 Release 兼容更新包。安装回拉字节相同，appId、首次安装时间和数据目录 inode 不变；未卸载/清数据或启动 Activity。
- 真机只读回查旧 Job 34111/34112/34113 均不存在，旧截图前台服务为空。实际业务数据库未逐项比对。
- 最新 APK SHA-256：`f0cdb7f4534de97ac250cc68e06306bb2e9fa8eb0304ba01769b8ebd3d6d55c1`。证据与产物 `/Users/nanzhufeng/.codex/artifacts/nanfengji-retire-legacy-20260918`。签名边界仍是历史 Android Debug 证书。
- [详细记录](../legacy-capture-retirement.md)，[上一交接](2026-09-18-before-retire-legacy-capture-handoff.md)。当前修改未提交或上传 GitHub。

## 持续边界

- 新一键采集仍为 P0 / WAITING_FOR_DEVICE_VALIDATION，P1 图像采集、P2 模型接入及 P4 真机全链路未完成；旧路径按用户最新要求提前停用，不能称新一键采集已可录入。
- 历史模拟器启动/渲染 ANR 仍无单一确定根因。真机完整动效、连续保存时延、新手势、真实模型与云同步未在此次安装中验收。
- 用户已删除“功能审阅”，不得重新加入设置。禁止 connected*AndroidTest、主设备 Debug/仪器测试、卸载或清数据。

## 停止范围

本轮删除、后台停用、回归及覆盖回读完成，停止设备操作。
