<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 历史交接：入口架构复核前（部分结论已被后续实测否定）

本记录保留原始交接，不代表当前手机或代码状态。以 `../CURRENT_HANDOFF.md` 和 `../capture-entry-architecture-audit.md` 为准。

2026-09-18 用户指定“打开淘宝就是”的旧入口真实订单验收完成。实际手机上的系统双指触控注入 → 当前窗口取图 → 已配置模型 → 账本新增 27.50 元，分类饮食消费/外卖聚餐，平台与原订单时间核对一致。再次采集返回“已记录”，总条数与当日支出不再增长。详情见 [实施与验收](../one-shot-capture-implementation.md)。

- 已修复 onInterrupt 误注销回调，并接通窗口取图、私有证据、既有模型裁决和人工核对；新增 consent_v2，模型失败不本地补账，取消/超时/中断均保留复核。
- 当前全套 JVM 1387 项：1386 通过、1 旧夹具缺失跳过；Debug 构建与 Lint 通过。上一已安装版本的 Release 构建与 Lint 证据仍保留。未运行 connected AndroidTest。
- 1.0.15/code17 非 debuggable 兼容包已同签名保数据覆盖，拉回哈希一致；证据 `~/.codex/artifacts/nanfengji-one-shot-20260918/`。仍为历史兼容证书，不称生产签名。
- 当前代码将双指上划改为下方 45% 宽起手区，不要求贴底；无悬浮按钮。上下音量键快捷重新列入应用设置并保留系统快捷回调。
- 主动采集已取消 13 应用和交易页面限制：任意唯一前台应用窗口进入模型判断，只保留锁屏、密码键盘、多应用窗口及安全遮罩拒绝。
- 纯策略、服务配置、窗口范围和设置合同单测已通过；隔离模拟器确认新服务配置绑定，但 scrcpy 注入事件不进入 `TouchInteractionController` 回调，因此不能用该模拟器注入证明物理手势闭环。
- OPPO 当前仍是上轮已验包：服务已启用，旧包无悬浮按钮/音量键快捷。只读模型审计 DEEPSEEK/deepseek-flash/SUCCESS；费用本地估算。本轮未获“覆盖安装”授权，未更改主设备。
- 真机验证范围仍是旧包外屏和指定淘宝订单；并非用户物理手指测试。本轮宽手势、上下音量键、任意应用范围尚未覆盖安装验证；未证明内屏/折叠切换/长期系统回收。旧全局 ANR 也不据此宣布全部解决。
- 设备停留在流水列表，已显示新条目。临时 scrcpy 会话、端口转发和设备截图文件已清理。私密截图不进 Git。
- “关于”页 GitHub 仓库段已按南枫 AI 的链接样式改为主题色下划线，并只让 `GitHub · nanzhufeng/Nanfengji-Android` 响应点击；定向测试与 Release Kotlin 编译通过。OPPO 已验证该 HTTPS 地址由 Chrome 正常接管。仓库当前为私有，手机浏览器未登录时 GitHub 会返回 404，未擅自更改仓库可见性。
- 上一 checkpoint 代码 a08fc9e / 文档57e7a1c。本轮功能代码尚未提交；根 AGENTS/.DS_Store 是无关改动，未处理。不推送。

本次指定订单已完成验收，停止扩大范围。历史交接见 `archive/2026-09-18-before-complete-capture-handoff.md`。
