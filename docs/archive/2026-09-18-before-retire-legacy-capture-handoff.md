<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：南枫记

## 当前增量：移除功能审阅（2026-09-18）

- 用户明确要求删除截图中的“功能审阅”。设置首页的暗色皮肤/批量分类审阅整块，以及一键采集设置里的同类审阅说明均已删除；实际功能和原入口保留。
- 最新用户决定优先：不得因通用功能审阅规则重新加入这类产品内说明。相关 dark-skin、batch-category-editing、one-shot-capture-implementation 文档已同步。
- Release 构建与 lintRelease 通过；主源码全文检索无“功能审阅”，git diff --check 通过。简单删除没有新增测试或重复整套业务回归。
- 沿用本次会话覆盖安装授权，以不可调试 Release 兼容更新包覆盖 OPPO PKH120，版本 1.0.14 / 16。pm install -r --user 0 返回 Success，安装后 APK 字节回读一致；appId、首次安装时间、CE/DE 数据目录 inode 不变。
- 签名沿用历史 Android Debug 证书，不能称独立正式签名。未卸载/清数据、未启动 Activity、未验证真实业务数据库内容。
- APK SHA-256：`cd7f23cbb6937188791e412d784c1575958106259742eec2d5f227afe3ddd731`。本机产物及 before/after/build 证据：`/Users/nanzhufeng/.codex/artifacts/nanfengji-remove-feature-review-20260918`。冻结后没有再打包。
- [上一交接](2026-09-18-before-remove-feature-review-handoff.md)，此前采集、配色和暗色等成果保留；未提交或上传 GitHub。

## 持续边界

- 新一键采集仍为 P0 / WAITING_FOR_DEVICE_VALIDATION；P1 图像采集、P2 模型接入、P3 旧入口退役、P4 真机验收未完成。
- 历史模拟器启动/渲染 ANR 尚未确定单一根因；不宣称修复。
- 真机交互手感、连续保存时延、后台唤醒、真实模型和云同步没有在本次安装中验收；系统数据目录保持不变不能替代全表数据哈希。
- 禁止 connected*AndroidTest、主设备 Debug/仪器测试、卸载或清数据。后续正式更新继续执行同签名保数据门禁。

## 停止范围

移除、构建与保数据覆盖回读完成，停止设备操作。
