<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：全盘修复包已保数据覆盖 OPPO

## 当前结果（2026-10-10）

- 用户明确授权覆盖安装；OPPO PKH120 已成功执行同签名 `pm install -r --user 0`，设备临时 APK 已清理并核验不存在。未卸载、清数据、部署测试包或主动启动 App。
- 不可调试 Release 兼容更新包 v1.0.15 /code17；沿用现装旧 Android Debug 证书，**不是正式签名包**。安装后回拉 base.apk，哈希与冻结包字节一致。完整证据见 [覆盖安装记录](../overlay-install-2026-10-10-full-audit.md)。
- 冻结产物：`/Users/nanzhufeng/CodexProjects/software-dev/ExpenseCaptureSystem/artifacts/delivery/20261010-overlay-01a12391/20261010_南枫记-Android_v1.0.15_兼容更新版_全盘修复.apk`。
- SHA-256：`db6a4a43c5d170e1c4638fea2ee6a3b17de48f59cb9563255a490b085088b21a`；证书 SHA-256：`0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`。冻结后未再生成或重签产物。
- firstInstallTime `2026-07-09 00:49:35`、CE inode `1663076`、DE inode `1153036`、dataDir 均与安装前一致；lastUpdateTime 已更新到 `2026-10-10 10:33:43`，stopped=false。
- 本轮全量门禁：270 suites /1544 tests，0 failures/errors，1 skipped；1543项通过，assembleRelease、lintRelease成功（91秒）。日志 `/tmp/nanfengji-overlay-20261010-01a12391/build-release.log`。705 个源码/资源/测试/构建配置指纹在构建期间未变化；包包含当前未提交成果。

## 保留风险和停止点

- [全盘复查报告](../full-risk-audit-2026-10-10.md) 的12项代码修复已经装入手机；真实内外屏、截图模型、确认速度、编辑返回/前后台和云账号仍未逐项操作验收。
- 数据保留证据是包/签名/首次安装时间/数据目录标识；未读取用户账本或主动启动以检验迁移，不能声称账本内容和所有业务路径已验收。
- 宽松底部起手手势仍未实现。未发布GitHub、未调用付费Provider或真实云服务。安装任务达到门禁后停止，不自动启动或继续其他部署。
- 前轮交接保留在 [归档](2026-10-10-before-full-audit-overlay-handoff.md)。
