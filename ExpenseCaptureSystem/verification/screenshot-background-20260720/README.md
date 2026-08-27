# 2026-07-20 平台截图后台提示回归

## 验收目标

- 受支持平台订单页保持前台，南枫记 Activity 不得被打开。
- 截图后 5 秒内必须出现“正在录入”提示，完整 OCR 与最终裁决继续在后台完成。
- 前台服务暖运行与进程不存在的系统 Job 冷唤醒都必须通过。
- 测试使用明确标注的未完成订单夹具；不得写入账本，真实流水不得删除或修改。

## 根因链

1. Application、前台服务、内容 Job 和健康 Job 曾同时重挂/取消两枚 Content URI Job，同一截图会让 Job 互相替换并取消 OCR。
2. 完整 OCR 曾绑定在 `JobService` 作用域；ColorOS 约 4 秒后停止 Content Job 时，协程随之取消，直到用户打开 App 才由全量扫描恢复。
3. 进程冷启动时，系统可能在截图文件已经完成写入后才拉起 App。新注册的 `FileObserver` 看不到过去的 `CLOSE_WRITE`，而 MediaStore 约 5 秒后才发布最终记录，快速提示因此超过硬窗口并成为 `SILENT_TIMEOUT`。

## 最终实现

- `ScreenshotCaptureTriggerScheduler` 是内容监听唯一调度所有者；双 Job ID 只做交替重挂，不全量取消正在执行的 Job。
- `ScreenshotContentJobRunGate` 合并 external / external_primary 的重叠唤醒。
- `ScreenshotCaptureJobService` 只负责唤醒和交接；OCR 进入 App 级作用域，Job 立即归还系统。
- 前台服务、健康 Job 和 Application 不再在冷启动同一时点重复调度内容 Job。
- 前台观察器首次注册时补扫提示窗口内的最新截图文件，按截图身份合并 `.pending` 与最终文件，并在文件长度稳定后执行快速 OCR。

## OPPO Find N5 Release 证据

| 场景 | 轮次 | 预判命中 | Overlay 挂载 | 前台页面 | 结果 |
|---|---:|---:|---:|---|---|
| 后台服务存活 | 1 | 798ms | 808ms | 系统相册 | 通过 |
| 后台服务存活 | 2 | 321ms | 808ms | 系统相册 | 通过 |
| 冷进程自然 Job 唤醒 | 1 | 1277ms | 1302ms | 系统相册 | 通过 |
| 冷进程自然 Job 唤醒 | 2 | 1347ms | 1370ms | 系统相册 | 通过 |
| 冷进程自然 Job 唤醒 | 3 | 1353ms | 1376ms | 系统相册 | 通过 |

- 修复前同一冷进程条件可稳定复现 `SILENT_TIMEOUT`，完整 OCR 约 5.2 秒后才开始；修复后 3/3 在 1.4 秒内挂载提示。
- 每轮截图前南枫记 Activity 均未在前台；冷进程轮次的进程由 `ScreenshotCaptureJobService` 自然拉起。
- 未出现本 App 的 `JobCancellationException`、`No response to onStartJob` 或打开 App 后才续跑。
- 测试时段的流水页没有测试商户、测试金额或测试时间记录；活跃待核对入口为 0。

## 自动门禁

- `ScreenshotWatchPathsTest`：只补扫近期截图，忽略旧文件/普通图片，并合并 pending rename。
- `ScreenshotContentJobRunGateTest`：重叠 Job 只执行一轮，下一代可重新获取门禁。
- `ScreenshotBackgroundLifecycleContractTest`：固定唯一调度所有者、App 级 OCR 交接、冷启动补扫和三层 Release 验收语义。
- JVM：928 项，0 失败、0 错误、1 条件跳过。
- Android 测试源码、Release Lint、Release APK 构建与 `git diff --check` 通过。

## 平台边界

`cmd activity stop-app` 在 ColorOS 中属于 `fully stop ... by user request`，会主动结束前台服务，不能冒充普通系统内存回收。本轮把它作为更严苛的冷进程诊断；日常完成标准仍以“平台页前台、南枫记 Activity 未打开、后台服务或系统 Job 自动处理”为准。`am force-stop` 会令包进入 stopped 状态，不属于 App 可绕过的后台场景。
