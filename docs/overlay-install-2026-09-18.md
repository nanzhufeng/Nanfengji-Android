<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](contracts/README.md)。

# OPPO 保数据覆盖安装 · 2026-09-18

- 用户授权：覆盖安装。目标 OPPO PKH120 / Android 16。
- 包名 `com.nanzhufeng.expensecapture`；版本仍为 1.0.14 / 16，包含当前暗色皮肤、全局配色、批量分类、灵动岛及采集缺陷修复。
- 复用上一轮 113 套 / 718 项通过的定向回归；本轮 Android Studio JBR 下 `./gradlew --max-workers=2 -Pnanfengji.compatibilityUpdateCertificateSha256=0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3 :app:assembleRelease :app:lintRelease` 通过。
- 签名边界：历史 Android Debug 证书，构建类型 Release，`debuggable=false`；明确标为兼容更新包，不称独立正式签名。不含 Debug 诊断入口。
- 安装采用推送到 `/data/local/tmp/` 后 `pm install -r --user 0`，返回 Success；安装临时文件已清理。没有卸载、清数据、主设备 Debug/仪器测试或代理启动 Activity。
- 覆盖前后证书 SHA-256 均为 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`。
- 本地冻结 APK 与安装后拉回 APK SHA-256 均为 `c5eef2e50477bed8dfcafde3623b40b4ab2d26e107728b3ac242429e7463c93d`；大小 119418779 字节。冻结后未再打包。
- appId 10532、首次安装时间 2026-07-09 00:49:35、数据目录、CE inode 1663076 / DE inode 1153036 均保持不变；安装后 `stopped=false`，更新于 2026-09-18 10:49:56。
- 数据保留证据限于系统包与数据目录身份；未读取或比较真实业务数据库内容，未把安装成功视为真实采集、模型或动画验收。
- APK：`/Users/nanzhufeng/.codex/artifacts/nanfengji-overlay-install-20260918/20260918_Nanfengji-Android_v1.0.14_CompatibilityUpdate.apk`。
- 本机证据：`/Users/nanzhufeng/.codex/artifacts/nanfengji-overlay-install-20260918`，含构建日志、覆盖前后包信息、安装返回值和拉回 APK。
- 一键采集 P0 与历史 ANR 的未完成边界继续保留，见 [采集检查记录](capture-audit-2026-09-18.md)。本次未提交、未上传 GitHub。
