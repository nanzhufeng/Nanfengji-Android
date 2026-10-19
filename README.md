<!-- nanfengji-contract-role: reference -->
> 领域参考：不覆盖当前领域合同；[合同索引](docs/contracts/README.md)。

# 南枫记-Android

南枫记的 Android 独立源码仓库。支持手工记账、主动一键采集与模型识别、图片导入、流水搜索与统计、六套浅色与一套暗色皮肤、导出及完整备份。

## 参考南枫记开发文档

以后开发其他项目时，说“参考南枫记开发文档”即可从[南枫记开发参考母版](docs/development-reference/README.md)开始。母版会按任务继续路由到产品与架构、UI 设计、数据与自动化、质量与交付四个专题。

参考时默认继承经过验证的产品原则、架构所有权、设计方法和验收标准；南枫记专属的信息架构、六皮肤名称、精确色值和业务规则只能作为样本，不能不加判断地复制到其他产品。

## 界面预览（v1.0.19）

以下四页来自 v1.0.19/code21 的同一冻结 Release 兼容包，使用本轮独立 Android 15 模拟器，1140 × 2616 / 442dpi、标准字体、玄岩浮影皮肤。通过实际表格导入入口导入同一份 3 条合成账本，总支出 46.80 元；未登录，不含真实消费或账号数据。截图只证明对应模拟器页面，不能代替物理手势、触觉、长期 OEM 或真实模型／云验收。[截图与候选说明](docs/screenshots/README.md)。

| 首页 | 流水 |
|---|---|
| ![南枫记首页](docs/screenshots/home.png) | ![南枫记流水](docs/screenshots/ledger.png) |

| 图表 | 设置 |
|---|---|
| ![南枫记图表](docs/screenshots/reports.png) | ![南枫记设置](docs/screenshots/settings.png) |

## 技术栈

- Kotlin、Jetpack Compose、Material 3
- Room、WorkManager、Kotlin Coroutines
- ML Kit 中文与拉丁文字识别
- Android 10+（minSdk 29），targetSdk 35；主动窗口采集另需 Android 14+（API 34）

## 本地构建

需要 Android Studio、JDK 17 与 Android SDK 35。

1. 创建本机 `local.properties` 并配置 `sdk.dir`。
2. 配置完整的 `NANFENGJI_SIGNING_STORE_FILE`、`NANFENGJI_SIGNING_STORE_PASSWORD`、`NANFENGJI_SIGNING_KEY_ALIAS`、`NANFENGJI_SIGNING_KEY_PASSWORD` 环境变量；受控备用为用户级 `~/.gradle/gradle.properties` 中的 `nanfengji.signing.*` 命名空间。凭据不得提交，只配置部分环境变量会拒绝构建。
3. 执行正式门禁：

```bash
./gradlew :app:testDebugUnitTest \
  :app:compileDebugAndroidTestKotlin \
  :app:lintRelease \
  :app:assembleRelease
```

正式产物输出为：

```text
app/build/outputs/apk/nanfeng/日期_南枫记-Android_v当前版本_正式版.apk
# 显式核验现装兼容证书并传对应Gradle属性后，后缀为_兼容更新版.apk
```

版本以App构建配置为准，实际已安装包只看[项目状态](docs/PROJECT_STATUS.md)。兼容更新必须先核验现装证书，再按[交付合同](docs/contracts/build-and-delivery.md)传`nanfengji.compatibilityUpdateCertificateSha256`；不能把通用正式构建示例当作兼容签名授权。

## GitHub 发布

正式发布必须同时包含源码、README 当前界面截图和 GitHub Release APK。默认流程为“任务分支 → PR → 合并 `main` → 核验源码与冻结产物 → 新版本 Release”；已有同版本 Release 时必须升级版本，不覆盖旧标签或资产。已经安装并完成回读的冻结 APK 使用原文件发布；确认对应源码一致后，不为发布再次重签或生成不同字节。兼容包须在说明中如实披露历史签名，不冒充独立正式签名。脚本存在不等于可直接重放本次发布。先按[交付合同](docs/contracts/build-and-delivery.md)核对快照过滤、兼容签名和冻结产物；仅在已合并且本地与远端 `main` 同一提交时才考虑执行：

```bash
./scripts/publish-github-release.sh
```

当前开发工作区与 GitHub 仓库的 Git 历史、根目录不同，提交 Draft PR 必须从 GitHub `main` 建立干净快照，不能直接 push 工作区分支：

```bash
./scripts/prepare-github-draft-pr.sh
```

该脚本显式排除部分验收、构建及配置路径，但未完整防护未跟踪缓存；不得据此保证全目录同步安全，须先检查候选清单。使用 HTTP/1.1 与可见进度上传。每个本地 checkpoint 默认生成唯一发布分支，避免 squash 合并后复用旧分支造成冲突。正式 Release 脚本会拒绝缺少截图、README 未引用截图或正式 APK 不存在的发布，并在上传与下载回读时强制 HTTP/1.1，具体传输效果需按当前网络核验，不保证比其他协议更快；随后重新下载 APK 核对 SHA-256。正式安装包见 [GitHub Releases](https://github.com/nanzhufeng/Nanfengji-Android/releases/latest)。

## 项目文档

- [当前合同统一入口](docs/contracts/README.md)：领域权威正文、历史边界和维护检查。

- [`docs/development-reference/README.md`](docs/development-reference/README.md)：跨项目复用南枫记开发经验的唯一入口。
- [`docs/CURRENT_HANDOFF.md`](docs/CURRENT_HANDOFF.md)：当前实现、实际验证、风险与下一步。
- [`docs/project-problem-retrospective/README.md`](docs/project-problem-retrospective/README.md)：项目问题复盘总览及五个专题。
- [`docs/architecture-governance.md`](docs/architecture-governance.md)：业务概念、公开入口与架构所有权。
- [`docs/decision-log.md`](docs/decision-log.md)：按日期保留的历史决策；现行有效规则以合同索引为准。
- [`docs/app-development-experience-audit.md`](docs/app-development-experience-audit.md)：可复用开发经验和证据边界。
- [`design-qa.md`](design-qa.md)：按日期保留的历史视觉与交互验收记录。

## 隐私与验证资产

真实账单图片、包含真实消费数据的设备截图、验收数据库、签名密钥、本机配置、构建缓存和 APK 均不会进入源码提交。README 中的脱敏截图必须注明对应版本／候选；当前四图绑定本次冻结候选，历史截图说明保留在Git中，不能用同版本号推定其他候选等价。正式 APK 通过 GitHub Release 单独发布。

`verification/` 与 `artifacts/` 只属于本机验收层，不进入 GitHub 源码快照；公开仓库中的回归依据以测试代码、脱敏夹具和项目文档为准。

本地中文兼容更新包对应的本次GitHub附件为 `20261019_Nanfengji-Android_v1.0.19_CompatibilityUpdate.apk`，沿用历史兼容证书；非debuggable Release与独立生产签名身份分别说明。
