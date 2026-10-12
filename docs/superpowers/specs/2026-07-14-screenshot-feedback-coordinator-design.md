<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记截图首提示唯一协调器设计

> 状态：方案 A 已由南烛枫于 2026-07-14 确认。本文只设计截图首提示链路，不修改 OCR 最终字段、订单身份、去重、分类、证据或账本规则。

## 1. 当前失败事实

- Find N5 当前安装包 SHA-256 为 `D8F0BBA7B26387F020C313459F5765C2B3BE8DBF8A3B34EBE5604F2E0D342DA9`。
- 最新美团截图 MediaStore `1000153176` 于 `2026-07-14 16:31:14.081` 生成，证据 `234` 于 `16:31:21.554` 完成裁决，总耗时 `7473ms`。
- 该图正确识别 `¥32.93` 和商户，最终为 `DUPLICATE`，账本总数仍为 `13195`；南烛枫实际未看到 0.8 秒内的“正在录入”提示。
- OPPO 未稳定派发 `FileObserver` 完成事件；当前 MediaStore 兜底仍位于串行 `reconcile()` 录入队列中，并使用媒体图片时间创建提示窗口。
- 当前轻量预判与完整 OCR 并行启动，会争用图片解码、ML Kit 中文识别器和设备算力。
- 当前回归只验证 `ScreenshotProcessingFeedbackWindow` 的时间运算，没有覆盖“无 FileObserver → ContentObserver → MediaStore 行 → 预判 → WindowManager”的实际链路，因此测试通过不能证明 OPPO 首提示可见。

## 2. 产品不变量

1. 从系统截图完成时间起，必须在 `800ms` 内完成“显示处理中提示 / 全程静默”的裁决。
2. 确认是消费截图时，必须在该窗口内显示“南枫记正在录入消费记录…”。
3. 普通图片、无法在窗口内可靠判断的图片全程静默；完整识别结束后只显示最终结果。
4. 配送、完成、取消等状态不参与提示资格、录入或去重。
5. 首提示不得决定商户、金额、订单身份、分类、去重或最终事件；这些仍只由 `ScreenshotOrderDecisionCore` 裁决。
6. 最终 `IMPORTED / DUPLICATE / REQUIRES_REVIEW` 提示必须替换处理中提示，不得叠加两个并行浮层。
7. 相同截图的文件事件、媒体事件和扫描兜底只允许启动一次预判。

## 3. 架构

新增唯一 `ScreenshotFeedbackCoordinator`，由它独占首提示的状态、时钟、预判优先级和浮层调用。

### 3.1 输入信号

`FileObserver` 与 `ContentObserver` 不再直接决定是否展示，只提交统一信号：

- `captureKey`：优先使用 MediaStore `_DISPLAY_NAME`，文件事件使用同一文件名；缺失时回退到媒体 ID 或规范路径。
- `source`：`FILE_COMPLETED` 或 `MEDIA_INSERTED`。
- `signalAtMillis`：回调实际到达时间。
- `capturedAtMillis`：可信的 MediaStore `DATE_TAKEN`；文件事件暂缺时为空。
- `open`：只读打开已完成图片的函数。

MediaStore 的 item URI 到达时，直接查询该行的路径、名称和拍摄时间并提交协调器，不再先进入完整录入队列。5 秒脉冲只负责漏单补扫，不得补发迟到的处理中提示。

### 3.2 唯一状态机

每个 `captureKey` 只允许以下单向状态：

`OBSERVED → PROBING → PROMPTED | SILENT_IRRELEVANT | SILENT_TIMEOUT → FINAL`

- 文件和媒体信号使用同一 key 合并；第二个信号只补齐 URI、时间等信息，不重启预判。
- 状态至少保留到最终录入完成，避免媒体更新、删除回调或周期扫描重复触发。
- `FINAL` 到达时取消尚未展示的任务，并让最终提示替换现有处理中浮层。

### 3.3 时钟

- 对外验收仍以系统截图 `capturedAtMillis + 800ms` 为硬截止，不把应用处理变慢包装成新的起点；预判必须在截止前预留现有 `48ms` 主线程余量，`overlay_attached` 必须实际发生在 800ms 内。
- `signalAtMillis` 单独记录，用于判断发现链路是否已经错过 SLA，不能覆盖可信的截图时间。
- MediaStore 的 `DATE_TAKEN > 0` 且不晚于信号时间 2 秒时作为截图时间；否则回退解析 OPPO 标准截图文件名中的毫秒时间。两者都不可用时才临时使用文件完成信号时间，并标记 `CAPTURE_CLOCK_UNKNOWN`，该样本不得用于宣称 800ms 真机验收通过。
- 文件事件暂时没有媒体时间时，以文件完成回调为临时截止起点；媒体信号随后只补齐测量数据，不延长已建立的截止时间。
- 若首个可信信号到达时外部 800ms 已过，必须静默并记录 `DISCOVERY_LATE`，禁止迟到补弹。

### 3.4 OCR 优先级

- 预判只运行一次中文缩小图 OCR，并复用由服务生命周期持有、启动后预热的识别器。
- 预判开始后，完整 OCR 最多等待到 800ms 硬截止，避免两套 OCR 同时争用资源。
- 预判提前完成后立即释放完整录入；预判超时则静默并立即继续完整 OCR。
- 预判文本仍交给现有 `ScreenshotEvidenceCoordinator.isLikelyTransaction` 判断，不新增平台关键词或第二套业务规则。

### 3.5 可观测性

每张截图用同一 `captureKey` 记录以下无敏感正文的结构化日志：

- `signal_received`：来源、截图时间、信号时间；
- `probe_started / probe_finished`：预算、耗时、命中或静默原因；
- `overlay_requested / overlay_attached / overlay_failed`：实际 WindowManager 结果；
- `final_decision`：最终动作和总耗时。

日志必须同时给出“距截图时间”和“距信号时间”的耗时，使文件发现、媒体发现、OCR 和浮层四个边界能被分别裁决。

## 4. 错误处理

- item URI 暂不可读：在剩余窗口内做一次短重试；仍不可读则 `SILENT_TIMEOUT`，完整录入队列继续处理。
- 预判异常：记录具体异常类型并静默，不影响最终 OCR。
- 缺少浮层权限或 `addView` 失败：记录 `overlay_failed`，最终结果仍照常持久化；用户提示层不得伪称已展示。
- 服务或队列取消：清理该 key 的预判任务，不删除外部截图或证据。

## 5. 自动回归

实施前先建立失败测试，至少覆盖：

1. OPPO 不派发 FileObserver、仅 ContentObserver item URI 到达时，仍立即启动一次预判。
2. MediaStore 图片时间与回调时间不同，不能互相覆盖；外部 800ms 截止保持不变。
3. 文件事件和媒体事件属于同一文件名时，只运行一次预判。
4. 录入队列繁忙时，反馈协调器不被 `reconcile()` 阻塞。
5. 预判进行期间完整 OCR 不并行启动；完成或超时后才继续。
6. 美团真实去标识化候选在窗口内命中提示；普通截图候选全程静默。
7. 799ms 可展示，800ms 及以后禁止展示。
8. 最终重复提示替换处理中提示，账本数量和统计不增加。

## 6. Find N5 验收

1. 使用 `adb install -r` 覆盖安装，禁止卸载、清数据和仪器化重装。
2. App 退到后台，美团订单页截图；结构化日志必须证明发现、预判和 `overlay_attached` 均未晚于截图后 800ms。
3. 同一订单最终仍为 `DUPLICATE`，证据关联可解释，账本数量与统计不增加。
4. 普通截图必须有发现与 `SILENT_IRRELEVANT/SILENT_TIMEOUT` 证据，屏幕全程无处理中提示。
5. 美团首提示和最终结果通过后，再按既有平台矩阵逐项验证首次录入与同单重复；未取得真机证据的平台不得标为完成。

## 7. 修改边界

允许修改：截图观察、反馈协调器、提示窗口、预判识别器生命周期、相关测试和动态交接文档。

禁止修改：商户/金额提取、平台分类、订单身份、配送或完成状态规则、去重窗口、分类目录、账本修复和既有证据。

停止条件：Find N5 美团同页同时通过“800ms 首提示、最终重复、账本不增加、普通截图静默”后结束本阶段，继续既有 OPPO 平台矩阵；任何自动测试或安装成功均不得替代真机可见验收。
