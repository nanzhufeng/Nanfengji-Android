<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 交易日人民币参考汇率快照实施计划

> **执行方式：** 本计划按单主代理、一次一任务执行；执行前使用 `superpowers:executing-plans`。不得派发子代理、不得在未完成整条闭环前安装到 Find N5。

**目标：** 用每笔流水保存的交易日人民币参考汇率快照取代固定汇率，使历史人民币统计不会因后续汇率变化而改变。

**架构：** `expenses` 保存不可变快照，`daily_exchange_rates` 只作按币种和交易日的网络缓存。新建或导入流水先写确定的 CNY 快照，或以 `PENDING` 落库；后台唯一 WorkManager 任务补齐待补外币。所有统计只读流水快照，绝不读取当天汇率或固定常量。

**技术栈：** Kotlin、Room 2.6.1、WorkManager 2.10.5、kotlinx.serialization、`HttpsURLConnection`、Frankfurter v2（固定 `providers=ECB`）。

## 全局约束

- 仅支持 `CNY`、`USD`、`HKD`；人民币永远写入 `1.0 / CNY_SELF / RESOLVED`。
- 外币无缓存、离线、接口失败、旧数据或旧文件缺快照时写 `PENDING`；不得回退 `HKD 0.866`、`USD 6.79`，不得伪造人民币总额。
- 周末和节假日允许保存“交易日早于实际参考日”的 ECB 最近工作日报价；参考日不得晚于交易日，汇率必须为正且有限。
- 已 `RESOLVED` 的流水快照不可被后台、导入、恢复、编辑或重复补齐覆盖；原币金额、币种、分类、备注与证据也不可因补齐改变。
- CSV/XLSX、旧版便携账本、完整备份与恢复必须兼容缺少新增字段的旧格式；缺字段的外币保留 `PENDING`，人民币补为已解析本币快照。
- 不运行 `connectedDebugAndroidTest`；不做 Find N5 的 Replace、MERGE、证据清理或破坏性导入。最终设备检查仅用隔离 AVD 的合成外币流水。
- 原中文工作区只做编译和 APK 打包；JVM 断言只在新建的物理 `C:` ASCII 镜像执行，并单独记录镜像路径、命令与 XML 结果。

---

### Task 1：建立快照数据模型与 Room 15 → 16 迁移

**文件：**

- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseEntity.kt`
- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/data/db/DailyExchangeRateEntity.kt`
- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/data/db/DailyExchangeRateDao.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/data/db/DailyExchangeRateEntityTest.kt`
- 测试：`app/src/androidTest/java/com/nanzhufeng/expensecapture/data/db/ExpenseDatabaseMigrationInstrumentedTest.kt`

- [ ] 先为 `RateStatus { RESOLVED, PENDING }`、`RateSource { CNY_SELF, ECB_FRANKFURTER }` 与日缓存实体写单元测试；缓存主键固定为 `(currencyCode, requestedEpochDay)`。
- [ ] 将 `ExpenseEntity` 增加可空 `cnyRate`、可空 `rateReferenceEpochDay`、可空 `rateSource`、非空 `rateStatus`；将 `DailyExchangeRateEntity` 加入 Room 实体和 DAO。
- [ ] 将数据库版本升为 16，并实现 `MIGRATION_15_16`：先加四个流水字段和缓存表，再把 `CNY` 行更新为 `1.0`、交易日的 epoch day、`CNY_SELF`、`RESOLVED`；`USD/HKD` 与未知币种保持 `PENDING` 和空快照。
- [ ] 在 `ExpenseCaptureApplication` 的 `.addMigrations(...)` 链加入 `MIGRATION_15_16`，不使用 destructive migration。
- [ ] 验收：迁移夹具同时包含 CNY、USD、HKD；断言 CNY 补齐，外币没有旧常量且为 `PENDING`，缓存表可插入并以复合主键去重。

### Task 2：把固定汇率统计改为“可空快照”语义

**文件：**

- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/domain/finance/Money.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelViewModel.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/AnalyticsViewModel.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarData.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/domain/finance/MoneyTest.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/AnalyticsViewModelTest.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelUiStateTest.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarDataTest.kt`

- [ ] 先写失败测试：已解析 USD/HKD 仅按自身 `cnyRate` 换算；待补外币没有人民币值；CNY 仍为原额；退款、原金额与净额共用同一快照率。
- [ ] 删除 `HKD_TO_CNY`、`USD_TO_CNY` 和按 `Region` 换算的统计路径，改为 `ExpenseEntity.cnyAmountOrNull()`、`originalCnyAmountOrNull()`、`refundCnyAmountOrNull()`；仅当 `rateStatus == RESOLVED` 且快照字段完整合法时返回数值。
- [ ] 将所有人民币聚合从 `sumOf { amountInCny() }` 改为过滤非空快照后求和，并在 UI state 中携带 `pendingForeignRateCount`；任何待补记录不得默认为 0 或计入总额。
- [ ] 在首页、流水汇总、图表和日历显示统一文案：`N 笔外币待补汇率，人民币统计暂未计入`；单笔仍优先显示原币与币种，不把快照信息拼进备注。
- [ ] 验收：混合 CNY、已解析 USD、待补 HKD 的测试中，总额只包含前两笔；各页面的待补数一致，既有纯 CNY 回归保持不变。

### Task 3：实现缓存命中、Frankfurter 获取与不可变补齐

**文件：**

- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/data/exchangerate/ExchangeRateSnapshotService.kt`
- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/data/exchangerate/FrankfurterExchangeRateClient.kt`
- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/data/exchangerate/ExchangeRateRefreshWorker.kt`
- 新建：`app/src/main/java/com/nanzhufeng/expensecapture/data/exchangerate/ExchangeRateRefreshScheduler.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseDao.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- 修改：`app/src/main/AndroidManifest.xml`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/data/exchangerate/ExchangeRateSnapshotServiceTest.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/data/exchangerate/FrankfurterExchangeRateClientTest.kt`

- [ ] 为缓存命中、周末回退参考日、HTTP/JSON/币种校验失败、只更新 `PENDING`、以及同键唯一任务写失败测试。
- [ ] 实现快照服务入口：新 CNY 流水同步生成本币快照；外币先读日缓存，命中后在同一数据库事务写入快照，未命中则写 `PENDING` 并请求补齐。
- [ ] 固定 HTTPS 请求为 Frankfurter v2、`providers=ECB`、`from=USD|HKD`、`to=CNY`、目标交易日期；只接受响应币种匹配、正有限汇率、且 `referenceEpochDay <= requestedEpochDay` 的结果。
- [ ] 写缓存后用 DAO 仅更新相同币种/交易日且仍为 `PENDING` 的流水；失败写可读的错误摘要和获取时间，不改流水原始业务字段。
- [ ] 以 `NetworkType.CONNECTED` 约束创建按 `(currencyCode, requestedEpochDay)` 去重的 one-time WorkManager 请求；复用项目已有 Worker 的重试语义，不创建周期性实时行情任务。
- [ ] 在 Manifest 增加 `android.permission.INTERNET`，仅为此固定 HTTPS 请求；验收假客户端覆盖周末、离线、错误 JSON 和重复运行，确保已解析快照未被覆盖。

### Task 4：让所有新建、编辑与导入流水走统一快照入口

**文件：**

- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepository.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepositoryImpl.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionCoordinator.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/RoomScreenshotCapturePersistence.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporter.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxImporter.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepositoryImplTest.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionCoordinatorTest.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporterTest.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/XlsxImporterTest.kt`

- [ ] 先写跨入口测试：手动、截图、通知、定期扣款、CSV 与 XLSX 的 CNY 都得到本币快照；外币旧格式或无缓存时统一为 `PENDING`。
- [ ] 使仓库的 `saveExpense`、去重保存、复制、更新和解析事件保存都经同一个快照服务；编辑已解析流水不能重取汇率，复制一笔流水以复制后的交易日重新解析或标为待补。
- [ ] 让 CSV/XLSX 读取可选的 `cnyRate`、`rateReferenceEpochDay`、`rateSource`、`rateStatus`：字段齐全且合法时保留；缺字段时按币种安全初始化；冲突/非法快照列记录行级拒绝原因。
- [ ] 验收：导入缺列的 USD 不得出现 6.79；含合法快照的 USD 导出后再导入保持相同人民币统计；非法参考日晚于交易日的行被诊断拒绝而非静默修正。

### Task 5：完成 CSV/XLSX、旧版便携账本与完整备份兼容

**文件：**

- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvExporter.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxExporter.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchive.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupModels.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupEntityMapper.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRepository.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRestoreCoordinator.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/backup/RoomFullBackupRestoreStore.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/CsvExporterTest.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/XlsxExporterTest.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchiveTest.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/data/backup/FullBackupArchiveTest.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRepositoryTest.kt`

- [ ] 先写 round-trip 测试，覆盖已解析 USD、待补 HKD、旧 CSV/XLSX/便携账本、旧完整备份与包含同键日缓存的新完整备份。
- [ ] 为表格导出追加四个快照列，并让导入保持向后兼容；旧文件的 CNY 自动补本币快照、外币安全待补。
- [ ] 为便携账本的 expenses CSV 使用可选尾随列，不改变既有表头读取时对旧格式的接受；所有新写格式保留快照。
- [ ] 在完整备份快照和 manifest 中增加汇率缓存；Restore 的 Replace/MERGE 仅恢复归档内已解析快照和缓存，不发网络请求，不重估旧流水。
- [ ] 旧完整备份没有缓存表或字段时仍能 inspect/preview/restore；恢复后外币保持或降为 `PENDING`，由后续补齐任务处理。
- [ ] 验收：所有旧格式读入成功且不猜汇率；新格式 round-trip 保持快照值、参考日与状态，完整备份的恢复路径不出现网络调用。

### Task 6：补齐设置页的计价可追溯信息与待补反馈

**文件：**

- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreenLayoutTest.kt`
- 测试：`app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/ExchangeRateSettingsStateTest.kt`

- [ ] 先写 state 测试：空缓存、仅 USD、USD+HKD、存在待补、网络失败摘要五种状态都不泄露固定常量。
- [ ] 在设置中新增“计价口径”卡：显示 ECB/Frankfurter 数据源、每种已缓存外币的实际参考日、待补数量与可读失败摘要；沿用现有设置卡片层级，不挤入备注或流水第二行。
- [ ] 把手动“立即补齐”实现为仅调度唯一任务；无网络时页面保持待补与失败原因，不阻塞使用或误报导入失败。
- [ ] 验收：宽窄屏布局测试保持可读；待补提示与 Task 2 的首页/流水/图表统计口径一致。

### Task 7：分层验证、构建与设备安全收尾

**文件：**

- 修改：`docs/CURRENT_HANDOFF.md`
- 修改：`docs/local-build-and-device-check.md`
- 新建：`verification/exchange-rate-snapshot-validation-2026-07-13.md`

- [ ] 在原中文工作区执行 `./gradlew.bat :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon`；记录实际结果，不把它写成 JVM 断言通过。
- [ ] 将当前源码复制到新的物理 ASCII `C:` 验证镜像（不使用 `Y:`），在镜像执行仅本计划的迁移、快照、导入导出、备份与 UI-state JVM 类；保存 Gradle XML 报告路径与通过数。
- [ ] 只在隔离 AVD 准备合成 CNY/USD/HKD 流水，覆盖安装后核对：CNY 立即计入、待补外币不计人民币总额、已解析外币显示原币且统计稳定；不执行 Restore、Replace、MERGE 或真实证据清理。
- [ ] 不安装到 Find N5，直到 Task 1–6 的迁移、快照、统计、提示和全部兼容链路均通过定向验收；完成后更新交接，分别写明原工作区编译、ASCII JVM、隔离 AVD 与 Find N5 的实际边界。

## 实施前复核

- 计划覆盖了设计中的字段迁移、只读快照统计、`PENDING`、网络缓存、导入导出、完整备份恢复、设置提示与分层验证。
- 不包含固定汇率回退、历史重估、同金额推断、用户手工汇率、实时行情、更多币种或 Find N5 半成品安装。
- 每一项写入都有对应定向测试或验证边界；不存在未指定落点的实现项。
