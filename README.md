# 南枫记-Android

南枫记的 Android 独立源码仓库。核心能力包括手工记账、截图 OCR 自动收录、多图账单导入、流水搜索与统计、六套视觉皮肤、导出及完整备份。

## 技术栈

- Kotlin、Jetpack Compose、Material 3
- Room、WorkManager、Kotlin Coroutines
- ML Kit 中文与拉丁文字识别
- Android 10+（minSdk 29），targetSdk 35

## 项目文档

- [当前交接与已验证事实](docs/CURRENT_HANDOFF.md)
- [项目上下文](docs/context.md)
- [架构治理与唯一所有者](docs/architecture-governance.md)
- [关键决策日志](docs/decision-log.md)
- [开发经验审计](docs/app-development-experience-audit.md)
- [设计 QA](design-qa.md)
- [验证证据的 GitHub 隐私边界](verification/README.md)

## 本地构建

需要 Android Studio、JDK 17 与 Android SDK 35。

1. 创建本机 `local.properties` 并配置 `sdk.dir`。
2. 复制 `signing.properties.example` 为 `signing.properties`，填入本机稳定签名路径与凭据。签名文件和凭据不得提交。
3. 执行正式门禁：

```bash
./gradlew :app:testDebugUnitTest \
  :app:compileDebugAndroidTestKotlin \
  :app:lintRelease \
  :app:assembleRelease
```

正式产物输出为：

```text
app/build/outputs/apk/nanfeng/日期_南枫记-Android_v1.0.0_正式版.apk
```

## 隐私与验证资产

真实账单图片、设备截图、验收数据库、签名密钥、本机配置、构建缓存和 APK 均不会进入源码提交。真实设备证据只保存在受控的本地验收环境；正式 APK 通过 GitHub Release 单独发布。
