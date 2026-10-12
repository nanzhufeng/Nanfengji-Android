<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：南枫记

## 当前增量：累计修改保数据覆盖安装（2026-09-18）

- 用户明确“覆盖安装”，本次将前几轮累计修改统一安装到当前 OPPO PKH120，serial=3B157F009E800000。
- 包含：中央＋与月份汇总平面化、暗色导航/按钮统一、批量分类偏好记忆、紧凑灵动岛/层级回退、一键采集设置精简及服务详情直达。
- 构建：不可调试 Release 兼容更新；现装包使用历史 Android Debug 证书。普通 assembleRelease 的正式签名门禁按预期拒绝，随后用刚从现装包提取的证书摘要走项目已有兼容更新流程；不冒称正式生产证书。
- 构建命令：Android Studio JBR `./gradlew --max-workers=2 -Pnanfengji.compatibilityUpdateCertificateSha256=0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3 :app:assembleRelease`，通过。各增量已有定向回归/编译/Lint 证据，此次未重复无关测试。
- 安装包：`/Users/nanzhufeng/.codex/artifacts/nanfengji-consolidated-install-20260918/20260918_Nanfengji-Android_v1.0.14_CompatibilityUpdate.apk`，versionName=1.0.14 / versionCode=16，debuggable=false，大小 119369463 字节。
- SHA-256：`2c57382367f70c0e25d0a7988173536e4d7d742c2f096a3a9697fced52e995f2`；证书 SHA-256：`0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`。
- 显式序列号推送到单次临时路径，`pm install -r --user 0` 返回 Success，临时文件已清理。随后拉回 installed.apk：字节 SHA-256 与冻结安装包一致，签名再次核验一致。
- 安装前后 appId=10532、firstInstallTime=2026-07-09 00:49:35、CE inode=1663076、DE inode=1153036、dataDir 均未变；lastUpdateTime=2026-09-18 13:48:38。未卸载/清数据/自动启动 Activity/修改系统权限/运行设备测试。只核验数据目录标识，未进行业务数据库全量对比。
- 证据：`/Users/nanzhufeng/.codex/artifacts/nanfengji-consolidated-install-20260918`（before.json、artifact.json、install.txt、after.json、build.log、before.apk、installed.apk）。已冻结产物，勿再生成/重签后沿用旧摘要。
- [上一交接](2026-09-18-before-consolidated-install-handoff.md)。本轮未提交或上传 GitHub；安装不等同真机视觉、手势或模型验收。

## 持续边界

- 新一键采集仍为 P0 / WAITING_FOR_DEVICE_VALIDATION，P1 图像采集、P2 模型接入及 P4 真机全链路未完成；旧路径按用户最新要求提前停用，不能称新一键采集已可录入。
- 历史模拟器启动/渲染 ANR 仍无单一确定根因。真机完整动效、连续保存时延、新手势、真实模型与云同步未在此次安装中验收。
- 用户已删除“功能审阅”，不得重新加入设置。禁止 connected*AndroidTest、主设备 Debug/仪器测试、卸载或清数据。

## 停止范围

此次明确授权的覆盖安装已完成。后续仍先改效果，不把本次授权延伸为每轮自动安装；等待新的安装指令。
