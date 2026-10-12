<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](contracts/README.md)。

# 南枫记全盘修复包保数据覆盖安装（2026-10-10）

- 当前用户明确授权“覆盖安装”；目标为已连接的 OPPO PKH120 主设备，仅安装主 APK，未运行 connected Android 测试、Debug/仪器部署、卸载、清数据或主动启动。
- 产物：`/Users/nanzhufeng/CodexProjects/software-dev/ExpenseCaptureSystem/artifacts/delivery/20261010-overlay-01a12391/20261010_南枫记-Android_v1.0.15_兼容更新版_全盘修复.apk`，119697403 字节；v1.0.15 / code17，包名 `com.nanzhufeng.expensecapture`，不可调试 Release。
- 签名边界：沿用现装旧 Android Debug 证书的 **Release 兼容更新包**，不是正式签名。现装、用户级 Gradle App 命名空间配置、冻结包及安装回读包证书一致。构建使用已核验现装证书的 compatibilityUpdateCertificateSha256 门禁；未变更签名或绕过证书匹配。
- 证书 SHA-256：`0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`。
- 冻结 APK SHA-256：`db6a4a43c5d170e1c4638fea2ee6a3b17de48f59cb9563255a490b085088b21a`。先完成全部构建并冻结，再安装；安装后拉回实际 base.apk，字节哈希与冻结 APK 完全一致。冻结后未再次构建/重签。
- 源码 Git 基准：`57e7a1c73e9f3db810286f222d41ed8b35527715`，包含当前未提交成果；705 个源码/资源/测试/构建配置文件在构建期间指纹未变化，聚合 SHA-256 `1f3e4e85d407deb09dad4be0424612e8f34240bb7663fb8615a421f0e297e667`，明细在私有本地诊断目录。

## 本轮门禁

- JBR 执行 `./gradlew --no-daemon -Pksp.incremental=false -Pnanfengji.compatibilityUpdateCertificateSha256=<已核验现装证书> :app:testDebugUnitTest :app:lintRelease :app:assembleRelease`。
- 270 suites /1544 tests，0 failures/errors、1 skipped；1543 项通过。Release 构建与 Lint 成功（91秒），日志 `/tmp/nanfengji-overlay-20261010-01a12391/build-release.log`。跳过项仍是缺真实账单回放文件的 BillZipReviewReplayTest。
- 安装前再次核对设备型号、版本、原 APK 路径、首次安装时间及 CE/DE inode；一致后仅推送指定临时文件，执行 `pm install -r --user 0`，返回 `Success`；finally 精确清理临时 APK，随后核验路径不存在。

## 保数据证据

| 字段 | 安装前 | 安装后 |
|---|---|---|
| 版本 | 1.0.15 / 17 | 1.0.15 / 17 |
| firstInstallTime | 2026-07-09 00:49:35 | 2026-07-09 00:49:35 |
| lastUpdateTime | 2026-09-20 14:16:33 | 2026-10-10 10:33:43 |
| CE inode | 1663076 | 1663076 |
| DE inode | 1153036 | 1153036 |
| dataDir | /data/user/0/com.nanzhufeng.expensecapture | /data/user/0/com.nanzhufeng.expensecapture |
| stopped | false | false |

- 私有原始安装证据：`/tmp/nanfengji-overlay-20261010-01a12391`；冻结包旁有 `artifact-metadata.json`、`SHA256SUMS.txt`、`signature-verification.txt` 与 `install-evidence.json`，均位于 Git 忽略的 artifacts 目录。
- 本轮确认安装及数据目录标识保留；未读取用户账本逻辑哈希，也未以启动验证数据库迁移。系统自身可能恢复服务，未由本任务主动启动 App。
- 内外屏采集、真实模型识别、录入速度、前后台/编辑返回及真实云服务仍未逐项真机验收；宽松底部起手手势仍未实现。不能把安装 Success 当作业务效果全部通过。
