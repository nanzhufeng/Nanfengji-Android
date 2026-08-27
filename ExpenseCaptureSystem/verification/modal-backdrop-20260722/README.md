# 模态遮罩分层验证

- 目标：复现遮罩状态下中央圆球白边，并验证共享架构修复，而不是给单页或单皮肤补色。
- 设备：独立 Find N5 规格 AVD `emulator-5580`，`1140×2616 / 442dpi / font scale 1.0`。
- 架构：页面内容单独模糊；悬浮主导航与圆球只接受中性压暗；Dialog 前景保持清晰。
- 证据：`04-current.png` 为普通态，`05-settings-modal-current.png` 为皮肤 Dialog，`08-alert-modal-current.png` 为共享确认窗。
- 结果：两种遮罩下圆周均无白线、白底和亮像素外溢；未操作 OPPO，未保存或清除账目。
