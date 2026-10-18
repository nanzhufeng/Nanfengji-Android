<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：v1.0.15 已发布，关于页本地改动已完成

## 关于页复制与 GitHub 链接（2026-09-19）

- `AboutScreen.kt` 已按参考图将开发者信息固定为“开发者 → 联系邮箱 → 源码与更新 → 版权所有”的顺序。`源码与更新：` 保持正文色，`GitHub · nanzhufeng/Nanfengji-Android` 使用固定橙色 `#F47A20` 和下划线，不随六套皮肤切换。
- 普通设置文字已置于 `SelectionContainer`；GitHub 单击打开真实仓库 URL，长按复制完整 URL。定向契约测试与 Debug assemble 通过，Release Lint 通过；独立 Android 15 模拟器 1140×2616 / 442dpi 已回看最终排版，并观察到浏览器收到 GitHub `ACTION_VIEW`。
- 用户随后明确要求“覆盖安装”。已用现装证书约束生成 1.0.15/code17、非 debuggable 的兼容更新包，并于 2026-09-19 21:07:40 通过 `push + pm install -r --user 0` 保数据覆盖到 OPPO PKH120；未自动启动 Activity、未卸载、未清数据、未运行设备测试。
- 安装候选及手机拉回 APK 的 SHA-256 均为 `cc3c0a761107df7ce0fc015d0f69eaca75df57ebf276efa1992ff211ef795cb6`，逐字节一致；证书仍为已核验的历史兼容证书 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`。UID 10532、首次安装时间 2026-07-09 00:49:35、CE/DE inode `1663076 / 1153036` 安装前后不变，临时 APK 已精确删除。本次未上传 GitHub，既有 v1.0.15 Release 未改变；证据在 `~/.codex/artifacts/nanfengji-about-install-20260919/`。

## GitHub 交付完成（2026-09-19）

- 用户要求“打包上传 GitHub”，已按完整交付完成 [PR #21](https://github.com/nanzhufeng/Nanfengji-Android/pull/21) 合并，main 提交 `c3c125f1798f78cb6e71ffd3a2e5ae8bf439bf43`；发布快照从远端 main 独立准备，运行时 377 文件与构建工作区逐一相同，没有提交开发工作区中的原暂存区或其他项目历史。
- [v1.0.15 Release](https://github.com/nanzhufeng/Nanfengji-Android/releases/tag/v1.0.15) 已发布（非草稿、非预发布，说明保留历史兼容签名与内外屏入口待验边界）。标签指向上述准确提交。附件为 `20260919_Nanfengji-Android_v1.0.15_CompatibilityUpdate.apk` 和同名 `.apk.sha256`；来源固定为 `/Users/nanzhufeng/GitHub/` 根目录核验文件。
- 两附件从 GitHub 下载回读通过，APK 119,467,875 bytes、SHA-256 `ed524bd12ac99a083be1f8d7bc9c26918b33e1a7afb9a43d6daaefe4d44855fe`，与 OPPO 14:09:37 覆盖包字节相同；包名、1.0.15/code17、非 debuggable 与证书回读通过。签名仍为历史兼容证书，不称独立正式签名。
- 发布全量 JVM/Robolectric：259 suites / 1454 tests，1453 通过、1 个既有缺失样本跳过、0 failures/errors。未重新生成或重签冻结 APK。README 首页/流水/图表/设置四页更新为同一 Release 包在独立 Android 15 模拟器的空账本预览，1140×2616 / 442dpi；未登录、不含真实数据。专用 NanfengjiRelease20260919 / emulator-5598 已结束，其他模拟器与 OPPO 未操作。
- 上传首个 curl 连接吞吐异常，已终止并删除本次未完成附件；改用 Python HTTPS 直传成功。最终证据位于 `~/.codex/artifacts/nanfengji-settings-target-20260919/` 的 github-release-final.json、github-release-verification.json、github-readback/ 和 release-tests-summary.json。

## 当前目标与已确认事实

- 用户要求“手势与按键”稳定进入手势/音量键勾选页，同时考虑内外屏，返回不得自动回跳；开关按真实系统状态显示，不出现“重试”。最新补充“快捷方式已开启”缩短为“已开启”针对 ColorOS 系统列表，应用源码无此文案，不能直接修改系统 Settings；应用按钮已为“采集开关 · 已开启/未开启”。
- 2026-09-19 实际现装 CaptureStatus 包在内屏 2248×2480、外屏 1140×2616 均停在 `AccessibilityDownloadedSettings`。只读导航结果 `SHORTCUTS / UNAVAILABLE / SERVICE`，点击被接受但未观察到下一页。两种屏幕有相同失败，不能归因于宽度。手动点服务行→快捷启用正常进入 `OplusEditShortcutsPreferenceFragment`，没有中间缺失步骤，未改开关或勾选；该手动路径不是应用入口验收。
- 用户本轮明确“覆盖安装”，2026-09-19 14:09:37 已通过 push + pm install -r --user 0 保数据更新为 `ed524bd12ac99a083be1f8d7bc9c26918b33e1a7afb9a43d6daaefe4d44855fe`，1.0.15/code17。安装后 APK 已拉回与冻结包哈希完全一致；appId=10532、首次安装 2026-07-09 00:49:35、CE/DE inode=1663076/1153036 未变。旧 9981a942 包已备份，设备暂存包已精确清理。没有自动启动 Activity、改系统设置或运行设备测试。服务已自行重连 connected/enabled/consent=true，导航 IDLE；本次安装授权已执行。

## 本轮实现与验证

- `CaptureSettingsNavigation.kt`：使用实际观察到的最深页面判断返回；只读可见标签，目标行位置连续稳定 400ms 后点击；点击投递不等于转场，1 秒仍无进展最多补点一次，随后停止。目标节点每次重新读取，几何变化重新等待；保留目标显示器、6 秒总时限、离开设置停止，不合成手势、不选权限控件。结构诊断记录步骤、目标类/资源 ID/几何和两次点击结果，不输出页面文字。
- `CaptureSettingsNavigatorTest.kt`：旧代码在 9 项导航测试中新增的“已接受但未转场”1 项失败；修复后导航 13 项通过。全套定向 35 项通过、0 失败/跳过，涵盖内外屏两种几何、移动目标、隐藏旧节点、一次补点及上限、拒绝点击、返回发生在目标页等待稳定期间、现有显示器/权限控制/真实状态/内屏取图回归。日志在下述证据目录。
- Release Lint/assemble 成功（69 秒）；候选 `20260919_Nanfengji-Android_v1.0.15_SettledSettingsNavigation_CompatibilityUpdate.apk` 已冻结在本轮证据目录，SHA-256 `ed524bd12ac99a083be1f8d7bc9c26918b33e1a7afb9a43d6daaefe4d44855fe`。1.0.15/code17、非 debuggable、同现装历史兼容证书 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`，不称独立正式签名。现装 APK 手机端 SHA-256 与原备份一致；门禁明细 package-verification.json。当前已按本轮授权覆盖，但尚未做新代码真机入口验收，不能报告根因及真机问题已完全解决。开发工作区 WIP 保留；GitHub 已通过独立发布快照合并，见上方交付记录。

## 下一步与边界

- 本轮候选、门禁、授权覆盖及回读均已完成；安装证据 install-before/after.json、installed-before/after.apk、install-result.txt、install-cleanup.json 和 service-after-install.txt 位于证据目录。永久禁止 connected AndroidTest/主设备测试包。
- 下一步由用户从应用按钮验证内外屏最终都到“双指向上滑动/音量键”页，并连续返回不再进入。若仍失败，读取新结构诊断定位实际动作，不继续盲目重装。
- 原内屏底部装饰窗口修复已由实际 `windowCaptured=1`、结果“已记录”证明成功；本轮保留。采集真实状态/手势与按键命名及返回取消已在现装包。原宽范围双指上划未实现，只采用系统底部手势与上下音量键；Shizuku 路线已放弃，禁止重新接管触摸或开启触摸探索。
- 本轮证据：`~/.codex/artifacts/nanfengji-settings-target-20260919/`，含内外屏失败截图、联系表、Settings 目标活动结构、系统 APK 只读研究与红绿日志。安装未自动切换手机页面。
- 既有代码/文档 checkpoint 为 a08fc9e / 57e7a1c；开发工作区未追加 checkpoint，GitHub main 已合入本轮独立发布快照。实施合同见 [一键采集实施记录](../one-shot-capture-implementation.md)；前序完整状态见 [本轮前快照](2026-09-19-before-settings-settled-navigation.md)。
