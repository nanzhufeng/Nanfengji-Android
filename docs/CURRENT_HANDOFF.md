# 当前交接：系统设置入口稳定性待真机验证

## 当前目标与已确认事实

- 用户要求“手势与按键”稳定进入手势/音量键勾选页，同时考虑内外屏，返回不得自动回跳；开关按真实系统状态显示，不出现“重试”。最新补充“快捷方式已开启”缩短为“已开启”针对 ColorOS 系统列表，应用源码无此文案，不能直接修改系统 Settings；应用按钮已为“采集开关 · 已开启/未开启”。
- 2026-09-19 实际现装 CaptureStatus 包在内屏 2248×2480、外屏 1140×2616 均停在 `AccessibilityDownloadedSettings`。只读导航结果 `SHORTCUTS / UNAVAILABLE / SERVICE`，点击被接受但未观察到下一页。两种屏幕有相同失败，不能归因于宽度。手动点服务行→快捷启用正常进入 `OplusEditShortcutsPreferenceFragment`，没有中间缺失步骤，未改开关或勾选；该手动路径不是应用入口验收。
- 用户本轮明确“覆盖安装”，2026-09-19 14:09:37 已通过 push + pm install -r --user 0 保数据更新为 `ed524bd12ac99a083be1f8d7bc9c26918b33e1a7afb9a43d6daaefe4d44855fe`，1.0.15/code17。安装后 APK 已拉回与冻结包哈希完全一致；appId=10532、首次安装 2026-07-09 00:49:35、CE/DE inode=1663076/1153036 未变。旧 9981a942 包已备份，设备暂存包已精确清理。没有自动启动 Activity、改系统设置或运行设备测试。服务已自行重连 connected/enabled/consent=true，导航 IDLE；本次安装授权已执行。

## 本轮实现与验证

- `CaptureSettingsNavigation.kt`：使用实际观察到的最深页面判断返回；只读可见标签，目标行位置连续稳定 400ms 后点击；点击投递不等于转场，1 秒仍无进展最多补点一次，随后停止。目标节点每次重新读取，几何变化重新等待；保留目标显示器、6 秒总时限、离开设置停止，不合成手势、不选权限控件。结构诊断记录步骤、目标类/资源 ID/几何和两次点击结果，不输出页面文字。
- `CaptureSettingsNavigatorTest.kt`：旧代码在 9 项导航测试中新增的“已接受但未转场”1 项失败；修复后导航 13 项通过。全套定向 35 项通过、0 失败/跳过，涵盖内外屏两种几何、移动目标、隐藏旧节点、一次补点及上限、拒绝点击、返回发生在目标页等待稳定期间、现有显示器/权限控制/真实状态/内屏取图回归。日志在下述证据目录。
- Release Lint/assemble 成功（69 秒）；候选 `20260919_Nanfengji-Android_v1.0.15_SettledSettingsNavigation_CompatibilityUpdate.apk` 已冻结在本轮证据目录，SHA-256 `ed524bd12ac99a083be1f8d7bc9c26918b33e1a7afb9a43d6daaefe4d44855fe`。1.0.15/code17、非 debuggable、同现装历史兼容证书 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`，不称独立正式签名。现装 APK 手机端 SHA-256 与原备份一致；门禁明细 package-verification.json。当前已按本轮授权覆盖，但尚未做新代码真机入口验收，不能报告根因及真机问题已完全解决。本轮发布使用从 GitHub main 派生的独立源码快照，开发工作区 WIP 保留；发布基线见 [v1.0.15](releases/v1.0.15.md)。

## 下一步与边界

- 本轮候选、门禁、授权覆盖及回读均已完成；安装证据 install-before/after.json、installed-before/after.apk、install-result.txt、install-cleanup.json 和 service-after-install.txt 位于证据目录。永久禁止 connected AndroidTest/主设备测试包。
- 下一步由用户从应用按钮验证内外屏最终都到“双指向上滑动/音量键”页，并连续返回不再进入。若仍失败，读取新结构诊断定位实际动作，不继续盲目重装。
- 原内屏底部装饰窗口修复已由实际 `windowCaptured=1`、结果“已记录”证明成功；本轮保留。采集真实状态/手势与按键命名及返回取消已在现装包。原宽范围双指上划未实现，只采用系统底部手势与上下音量键；Shizuku 路线已放弃，禁止重新接管触摸或开启触摸探索。
- 本轮证据：`~/.codex/artifacts/nanfengji-settings-target-20260919/`，含内外屏失败截图、联系表、Settings 目标活动结构、系统 APK 只读研究与红绿日志。安装未自动切换手机页面。
- 既有代码/文档 checkpoint 为 a08fc9e / 57e7a1c；开发工作区未追加本地 checkpoint；GitHub 发布通过独立 main 快照执行。实施合同见 [一键采集实施记录](one-shot-capture-implementation.md)；前序完整状态见 [本轮前快照](archive/2026-09-19-before-settings-settled-navigation.md)。
