<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](contracts/README.md)。

# 分类顺序与底部留白覆盖安装记录

日期：2026-10-10。用户明确授权“覆盖安装”。

- 当前共享支出分类选择器将“其他”放在末尾，其余项保持相对顺序；内容底部留白由12dp增至36dp。编辑流水与图表批量分类共用。
- 目标设备：OPPO PKH120，序列号 `3B157F009E800000`；包名 `com.nanzhufeng.expensecapture`。
- `pm install -r --user 0 /data/local/tmp/nanfengji-category-20261010-01a12391.apk` 返回 `Success`，仅执行一次。设备临时包已精确删除并核验不存在。
- v1.0.15 /code17，不可调试 Release 兼容更新包；沿用现装旧 Android Debug 证书，不能标为正式签名包。
- 产物：`/Users/nanzhufeng/CodexProjects/software-dev/ExpenseCaptureSystem/artifacts/delivery/20261010-category-overlay-01a12391/20261010_南枫记-Android_v1.0.15_兼容更新版_分类顺序与底部留白.apk`。
- SHA-256：`72ce10220176eec71f67ec4bce5f3ed421cf65046e94a62af03f4b624b0792ff`；大小：119697403字节。
- 证书 SHA-256：`0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`。
- 安装后回拉实际 base.apk，验签通过，哈希与冻结产物字节一致；冻结后未再构建或重签名。

## 本轮验证

- `JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew --no-daemon -Pksp.incremental=false -Pnanfengji.compatibilityUpdateCertificateSha256=0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3 :app:testDebugUnitTest :app:lintRelease :app:assembleRelease` 成功（102秒）。
- 270 suites /1544 tests：1543通过、0 failures/errors、1 skipped。跳过真实账单回放用例，未提供所需回放样本。
- 705个源码、资源、测试与构建配置文件指纹在构建期间未变。实际APK包名、版本、证书及不可调试边界均验证通过。签名配置遵循环境优先、用户级App专属Gradle命名空间备用；未输出或保存密钥口令。
- 完整诊断：`/tmp/nanfengji-category-overlay-20261010-01a12391`；产物旁有 `artifact-metadata.json`、`signature-verification.txt`、`SHA256SUMS.txt` 和 `install-evidence.json`。

## 安装前后数据保留证据

| 项目 | 安装前 | 安装后 |
|---|---|---|
| firstInstallTime | 2026-07-09 00:49:35 | 2026-07-09 00:49:35 |
| lastUpdateTime | 2026-10-10 10:33:43 | 2026-10-10 10:55:12 |
| dataDir | /data/user/0/com.nanzhufeng.expensecapture | /data/user/0/com.nanzhufeng.expensecapture |
| CE inode | 1663076 | 1663076 |
| DE inode | 1153036 | 1153036 |

未卸载、清数据、安装测试辅助包、主动启动App或读写流水。数据保留证据为包及数据目录元数据；未读取账本内容。本轮没有模拟器或真机页面视觉验收，分类末项、滚动和底部实际间距仍待用户使用核对。未发布或操作真实云服务。
