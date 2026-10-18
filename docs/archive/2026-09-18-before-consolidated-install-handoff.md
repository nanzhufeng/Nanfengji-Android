<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：南枫记

## 当前增量：一键采集设置精简与系统授权指引（2026-09-18）

- 用户反馈页面文字多，进入系统无障碍后不知道如何操作。只改效果和逻辑验证，仍不安装。
- OneShotCaptureSettingsScreen 改成按实际状态显示当前缺失步骤和一个主按钮：开始设置/继续设置、开启南枫记服务、选择快捷手势、试一次动作、已收到次数。不再用应用内部 enabled 显示误导性的“已开启”。
- 首次确认用途后立即打开系统设置；已同意后暂停再开启不重复索取确认。应用只读自身连接状态，不自动开启系统授权。
- CaptureAccessibilitySetup 优先 AOSP ACCESSIBILITY_DETAILS_SETTINGS + Intent.EXTRA_COMPONENT_NAME 的 flattened service ComponentName；OEM 无页面/拒绝时回退 ACTION_ACCESSIBILITY_SETTINGS，失败提供手动路径。服务实际连接通过既有 probe StateFlow 更新。
- 配置长文与诊断默认收起到“设置帮助”“连接详情”；重置计数只在详情里显示。保留一条明显边界：当前仅验证快捷手势，尚不采集、识别或入账。
- 系统服务名称简化为“南枫记一键采集”，说明缩短且保留用途、数据与可关闭信息；“授权与导入”的入口状态从“待验收”改为“手势验证”。
- 测试覆盖状态提示、不误报就绪、服务详情 Intent 精确目标、OEM 回退及失败。24 项定向回归通过，0 失败/错误/跳过；Release Kotlin 编译、lintRelease、git diff --check 通过。
- 命令：`:app:testDebugUnitTest --tests '*CaptureAccessibilitySetupTest*' --tests '*ShortcutProbe*' --tests '*ScreenCaptureAccessibilityServiceTest*' --tests '*SettingsSkinCoverageContractTest*' :app:compileReleaseKotlin :app:lintRelease`；Android Studio JBR，max-workers=2。
- 证据：`/Users/nanzhufeng/.codex/artifacts/nanfengji-capture-setup-20260918`。未生成交付包/安装/启用系统权限；未验收 OPPO 系统设置直达或真机视觉，未提交/上传。
- 平台依据：Android AccessibilityService 官方 API Lifecycle 明确要求用户在设置启用；AOSP AccessibilityDetailsSettingsFragment 读取 Intent.EXTRA_COMPONENT_NAME 的字符串。直达动作非所有 OEM 都支持，已保留回退。
- [上一交接](2026-09-18-before-capture-setup-handoff.md)：此前紧凑灵动岛、分类记忆、暗色按钮等仍待用户明确安装指令。

## 持续边界

- 新一键采集仍为 P0 / WAITING_FOR_DEVICE_VALIDATION，P1 图像采集、P2 模型接入及 P4 真机全链路未完成；旧路径按用户最新要求提前停用，不能称新一键采集已可录入。
- 历史模拟器启动/渲染 ANR 仍无单一确定根因。真机完整动效、连续保存时延、新手势、真实模型与云同步未在此次安装中验收。
- 用户已删除“功能审阅”，不得重新加入设置。禁止 connected*AndroidTest、主设备 Debug/仪器测试、卸载或清数据。

## 停止范围

设置引导修改和定向验证完成，不覆盖安装。用户尚不能把 P0 手势验证当作实际采集入账使用。
