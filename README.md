# 南枫记-Android

南枫记的 Android 独立源码仓库。核心能力包括手工记账、截图 OCR 自动收录、多图账单导入、流水搜索与统计、六套视觉皮肤、导出及完整备份。

## 技术栈

- Kotlin、Jetpack Compose、Material 3
- Room、WorkManager、Kotlin Coroutines
- ML Kit 中文与拉丁文字识别
- Android 10+（minSdk 29），targetSdk 35

## 本地构建

需要 Android Studio、JDK 17 与 Android SDK 35。

1. 创建本机 `local.properties` 并配置 `sdk.dir`。
2. 复制 `signing.properties.example` 为 `signing.properties`，填入本机稳定签名路径与凭据。签名文件和凭据不得提交。
3. 执行正式门禁：

```bash
./gradlew :app:testDebugUnitTest \\
  :app:compileDebugAndroidTestKotlin \\
  :app:lintRelease \\
  :app:assembleRelease
```

正式产物输出为：

```text
app/build/outputs/apk/nanfeng/日期_南枫记-Android_v1.0.0_正式版.apk
```

## 项目文档

- [`docs/CURRENT_HANDOFF.md`](docs/CURRENT_HANDOFF.md)：当前实现、实际验证、风险与下一步。
- [`docs/project-problem-retrospective/README.md`](docs/project-problem-retrospective/README.md)：项目问题复盘总览及五个专题。
- [`docs/architecture-governance.md`](docs/architecture-governance.md)：业务概念、公开入口与架构所有权。
- [`docs/decision-log.md`](docs/decision-log.md)：仍有长期影响的设计与工程决策。
- [`docs/app-development-experience-audit.md`](docs/app-development-experience-audit.md)：可复用开发经验和证据边界。
- [`design-qa.md`](design-qa.md)：当前视觉与交互验收记录。

## 隐私与验证资产

真实账单图片、设备截图、验收数据库、签名密钥、本机配置、构建缓存和 APK 均不会进入源码提交。真实设备证据只保存在受控的本地验收环境；正式 APK 通过 GitHub Release 单独发布。

`verification/` 与 `artifacts/` 只属于本机验收层，不进入 GitHub 源码快照；公开仓库中的回归依据以测试代码、脱敏夹具和项目文档为准。
