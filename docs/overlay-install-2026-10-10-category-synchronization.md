<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](contracts/README.md)。

# 最新分类同步修复覆盖安装记录

日期：2026-10-10。南烛枫本轮明确授权“覆盖安装”。

## 结果与产物

- OPPO PKH120，序列号 `3B157F009E800000`，包名 `com.nanzhufeng.expensecapture`；版本v1.0.15 /code17。
- `pm install -r --user 0 /data/local/tmp/nanfengji-category-sync-20261010-01a12391.apk`仅执行一次，返回`Success`；临时APK精确删除并确认不存在。
- 不可调试Release兼容更新包，沿用已核验现装的旧Android Debug证书；这不是正式发布签名。未安装Debug或仪器辅助包。
- 冻结产物：`/Users/nanzhufeng/CodexProjects/software-dev/ExpenseCaptureSystem/artifacts/delivery/20261010-category-sync-overlay-01a12391/20261010_南枫记-Android_v1.0.15_兼容更新版_分类同步修复.apk`。
- SHA-256：`3a27e34c2d271bd01402d1652425446d378e4d303fe7c16ba592f0b028e30940`；大小：119730171字节。
- 证书SHA-256：`0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`。推送前后哈希一致；安装后回拉实际base.apk，验签通过，哈希与冻结包字节一致。
- 产物旁保存`artifact-metadata.json`、`signature-verification.txt`、`SHA256SUMS.txt`、`install-evidence.json`；诊断目录`/tmp/nanfengji-category-sync-overlay-20261010-01a12391`。

## 本轮交付门禁

- Android Studio JBR，原中文路径：`./gradlew --no-daemon -Pksp.incremental=false -Pnanfengji.compatibilityUpdateCertificateSha256=0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3 :app:testDebugUnitTest :app:lintRelease :app:assembleRelease`成功（2分33秒）。
- 272测试套件 /1557项测试：1556通过，0失败/错误，1项缺少真实账单ZIP样本跳过。完整Release lint已通过；lintVital任务自身标为SKIPPED，不能另算一套验收。
- 708个源码、资源、测试与构建配置文件的指纹在构建期间未变。签名凭据由用户级App专属Gradle命名空间提供（环境变量未设置），未输出、保存或导出口令和私钥。冻结后没有重新构建或重签名。
- 修复范围与真实Room行为验证见 [分类同步检查](category-synchronization-audit-2026-10-10.md)。

## 安装前后保留证据

| 项目 | 安装前 | 安装后 |
|---|---|---|
| firstInstallTime | 2026-07-09 00:49:35 | 2026-07-09 00:49:35 |
| lastUpdateTime | 2026-10-10 10:55:12 | 2026-10-10 17:31:59 |
| dataDir | /data/user/0/com.nanzhufeng.expensecapture | /data/user/0/com.nanzhufeng.expensecapture |
| CE inode | 1663076 | 1663076 |
| DE inode | 1153036 | 1153036 |

- 系统采集服务启用列表、总开关、双指手势、音量键快捷目标、悬浮按钮快捷目标五项脱敏指纹安装前后一致；没有改写这些设置或使用层次读取工具。
- 未卸载、清数据、主动启动App、触发真实采集/模型调用、编辑流水或发布。安装保留证据来自包管理元数据，未读取用户账本，不能替代真实账本迁移结果或分类页面验收。
- 31→32迁移及分类同步已通过本地Room测试；本轮没有核验手机实际账本升级后的记录数量/金额/分类，不能宣称真机业务闭环已完成。
