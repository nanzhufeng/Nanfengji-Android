<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：南枫记

## 当前增量：OPPO 保数据覆盖安装（2026-09-18）

- 按用户授权，将当前修改构建成 Release 兼容更新包并覆盖安装到 OPPO PKH120 / Android 16；包名 com.nanzhufeng.expensecapture，版本 1.0.14 / 16。
- 现装与更新包同为历史 Android Debug 证书，APK 不可调试、无 Debug 诊断入口；不能称独立正式签名包。
- 本轮 assembleRelease、lintRelease 通过；上一增量 113 套 / 718 项定向回归通过的证据复用。
- pm install -r --user 0 返回 Success。安装后 APK 回拉 SHA-256 与冻结包一致；appId、首次安装时间、CE/DE 数据目录 inode 保持一致，stopped=false。未卸载/清数据，未代理启动 Activity，未读取真实业务数据库作验证。
- 安装、证书、哈希及产物详见 [覆盖安装记录](../overlay-install-2026-09-18.md)。证据目录 `/Users/nanzhufeng/.codex/artifacts/nanfengji-overlay-install-20260918`。
- 采集缺陷修复见 [检查记录](../capture-audit-2026-09-18.md)；[上一交接](2026-09-18-before-audit-overlay-install-handoff.md)。此前工作区成果保留，未提交、未发布 GitHub。

## 持续边界

- 新一键采集仍为 P0 / WAITING_FOR_DEVICE_VALIDATION；P1 图像采集、P2 模型接入、P3 旧入口退役、P4 真机验收未完成。
- 历史模拟器启动/渲染 ANR 尚未确定单一根因；不宣称修复。
- 真机交互手感、连续保存时延、后台唤醒、真实模型和云同步没有在本次安装中验收；系统数据目录保持不变不能替代全表数据哈希。
- 禁止 connected*AndroidTest、主设备 Debug/仪器测试、卸载或清数据。后续正式更新继续执行同签名保数据门禁。

## 停止范围

授权覆盖安装及回读已完成，停止设备操作。
