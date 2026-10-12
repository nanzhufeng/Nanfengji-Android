<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](contracts/README.md)。

# 旧截图链路设备验收记录规则（历史）

旧相册自动采集已停用。以下仅用于解释历史验收结果，不授权启动、停止应用或重新启用旧服务。当前采集阶段见 [一键采集实施记录](one-shot-capture-implementation.md)。

- OPPO/ColorOS 的正式 Release 截图后台验收必须同时检查“设置 → 应用 → 自启动 → 南枫记”已开启，并分三层报告：①后台服务存活验收——平台订单页保持前台、南枫记 Activity 未打开，连续截图均须在 5 秒内提示并完成裁决；②冷进程系统 Job 唤醒验收——进程不存在时由 MediaStore Content Job 自然拉起，仍须在 5 秒内提示，且不得等到打开 App 才续跑；③显式用户停止边界——`cmd activity stop-app com.nanzhufeng.expensecapture` 在 ColorOS 日志中属于 `fully stop ... by user request`，会主动结束前台服务，不能等同于普通系统回收，只能作为更严苛的冷唤醒诊断。该命令执行后必须确认包仍为 `stopped=false`，且不允许把 OEM 拒绝显式停止后的自启动伪装成 App 可控结果。严禁用 `am force-stop` 做后台截图或发布验收：它会把包标记为 `stopped=true`，依法禁用 Receiver、Job 和 Service，直到用户主动打开 App；发布覆盖安装后必须显式启动一次并核对 `stopped=false`。若系统日志出现 `prevent start`，不得把问题归因于 OCR 或宣称后台已修复。
