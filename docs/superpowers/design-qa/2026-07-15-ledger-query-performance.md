<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 统一账本查询与大账本性能 QA

## 完成定义

- `LedgerQueryRepository` 是页面只读查询、汇总、分桶和来源状态的唯一公开入口。
- 首页、流水、图表、图表详情和设置来源状态不再订阅或遍历完整账本。
- 流水与图表详情只保留分页实体窗口，统一上限为 300 条。
- 完整账本快照不作为页面常驻状态；导出按用户动作临时读取，备份、恢复和完整性维护保留明确的批处理入口。
- 本阶段不改变金额、分类、备注、筛选、分组、图表、导入导出或写账语义。

## 静态边界核验

- 首页通过汇总查询读取今天、本周、本年和全部金额。
- 流水通过分组汇总与分页查询读取；展开和连续滚动合并到 `LedgerWindow`，默认最多保留 300 条。
- 图表通过汇总、日期趋势和当前所选维度读取；未改变饼图分类及扇区绘制规则。
- 图表详情复用结构化 `LedgerQuery` 与分页窗口，不再接收页面预先拼出的完整明细。
- 设置来源状态通过聚合查询读取；`CapturePanelViewModel` 不再持有流水或非消费实体列表。
- `ExpenseRepository.observeExpenses()`、其实现和 `ExpenseDao.observeAll()` 已移除。
- `ExpenseRepository.listAll()` 是显式挂起快照；当前页面层仅在用户确认导出后临时调用。完整备份、恢复、证据完整性维护中的 DAO 快照属于登记的批处理边界，不是页面连续订阅。
- UI 与 ViewModel 没有直接访问 `ExpenseDao`；模块边界契约会阻止重新引入上述旧路径。

## 本地验证证据

- 验证副本：`C:\nfg-ecs-ledger-query-b-20260715-135632`。该 ASCII 副本仅用于规避中文路径下的 Android/JVM 工具链问题，不是源码真源。
- 命令：`gradlew.bat testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug --rerun-tasks`
- 结果：`BUILD SUCCESSFUL`，57 个任务全部重新执行。
- JVM：664 个测试，0 failure，0 error，0 skipped；共 120 个测试结果文件。
- Android 测试：`compileDebugAndroidTestKotlin` 通过，仅证明测试源码可编译，未执行设备测试。
- Debug APK：`C:\nfg-ecs-ledger-query-b-20260715-135632\app\build\outputs\apk\debug\app-debug.apk`
- APK 大小：89,611,910 bytes。
- APK SHA-256：`AE5A95C98DC9A1F76552A2F61F1F1998ABE0CE6812658910D99EEEA45739DB62`

## emulator-5554 只读验收

- 南烛枫明确授权后，仅向 `emulator-5554` 执行 `adb install -r`；未卸载、未清数据、未改数据库、未导入/导出、未写账或删除流水。Find N5 虽在线但没有被操作。
- 首页四入口分别到达“今天流水”“本周流水”“本年流水”“全部流水”；前三者当前为 0 条，全部流水为 13077 条。通过系统返回回到首页，消费日历、日期选择器和金额/百分比入口可用。
- 首轮发现页头把分组摘要总数误写成“已显示 13077 条”。根因是 `visible` 使用 `state.groups.sumOf(recordCount)`，并非实体窗口失效。补充失败契约后改为 `state.window.items.size`，检查点为 `97a93b9`。
- 修正版运行时显示“已显示 35 条 / 共 13077 条”；切换按年后显示 50 条，折叠为 0 条、再次展开为 50 条。来源筛选和本年范围筛选均可用，当前数据下结果为 0 条。
- `LedgerWindowTest.exceedingThreeHundredRowsEvictsTheFarEdgeInBrowseDirection` 与 `ReportDetailViewModelTest.detailCountComesFromSummaryAndRowsStayWithinThreeHundred` 通过；运行时详情“居住生活”为 229 条。上述证据共同证明流水与详情实体窗口没有超过 300。
- 图表在 2 秒与 12 秒的受控复查中均保持图表页；总支出 `¥1079481.00`、12988 条消费流水、分类顺序、比例和小扇区保持原样。点击“居住生活”进入 229 条详情，页面返回后仍回到图表。
- 图表截图：`C:\Users\Administrator\.codex\visualizations\2026\07\15\019f6401-91b4-7293-93cc-2137b2784733\nanfengji-b-analytics.png`。

## 性能采样

- 13077 条账本的流水页连续向下滚动 10.261 秒，共执行 28 次滑动；`gfxinfo` 记录 609 帧、22 个 deadline jank（3.61%）。
- 帧分位：P50 15ms、P90 34ms、P95 36ms、P99 48ms；deadline missed 22。系统保留的 120 个详细 framestats 样本中最长为 65.03ms，未观察到长冻结帧。
- 暖态首页进入图表的 UI 层级可用上界为 2227ms；该数字包含一次约 2 秒的 `uiautomator dump`，不是渲染微基准。对应小样本为 34 帧、3 个 deadline jank，P50 14ms、P90 17ms、P95 36ms、P99 250ms。
- 图表详情的 UI 层级可用上界为 3146ms，其中包含主动等待 1 秒和层级抓取时间。首页四入口的同口径上界为 2073–2223ms。
- 完成图表、详情和筛选核验后的单点内存：TOTAL PSS 186,658KB、TOTAL RSS 218,540KB、TOTAL SWAP PSS 77,097KB。它只说明当前模拟器时点占用，不等同长期泄漏结论。

## 已知警告与证据边界

- 构建继续出现已知的 `android.overridePathCheck=true` 实验性选项警告。
- ML Kit 原生库 `libmlkit_google_ocr_pipeline.so` 无法剥离符号，构建按原样打包；不影响本次构建成功结论。
- 截图反馈协调器测试存在既有 `ExperimentalCoroutinesApi` opt-in 编译警告，本阶段未修改该模块。
- 一次高频滚动后进入图表时，Windows 宿主的 `qemu-system-x86_64.exe` 以 `0xc0000005` / `StackHash_2264` 崩溃；Windows 事件记录显示前一日同一 qemu 构建已有相同 StackHash。App 日志中没有 FATAL 或 ANR。随后以 `-no-snapshot-load -no-snapshot-save` 冷启动同一 AVD，恢复现有 userdata 并完成图表复测；因此此项记录为模拟器宿主稳定性风险，不归因于 App 已证实缺陷。
- Quick Boot 曾恢复旧快照并暂时显示空账本；未通过导入、恢复或数据库操作制造条件。冷启动直接读取原 userdata 后重新出现 `¥1079481.00` 和 13077 条账本。
- Find N5 未安装、未验证，不继承历史包或历史设备结果。
- `docs/CURRENT_HANDOFF.md` 与 `docs/next-codex-prompt.md` 有进入本阶段前即存在的受保护改动。本轮只向 `CURRENT_HANDOFF.md` 末尾追加 B 阶段事实，不暂存整份受保护文档；`next-codex-prompt.md` 保持原样。

## 阶段检查点

- B0 查询合同、SQL、索引、Room 入口和边界护栏：`aa1645c`、`39e2dd5`、`d2f72fd`、`0bc162e`、`41328a8`。
- B1 首页汇总迁移：`bb273f9`。
- 分页实体窗口：`b104d77`。
- B2 流水迁移：`9103340`。
- B3 图表与详情迁移：`f1010d7`。
- B4 移除页面全量账本读取：`e23aeaf`。
- 模拟器发现并修复真实窗口数量文案：`97a93b9`。

## 结论

B0–B4 的代码边界、664 项 JVM 契约、Android 测试源码编译、Debug 构建和 `emulator-5554` 只读大账本验收已经收口。当前未发现 App 级崩溃、窗口越界或功能语义变化；Find N5 与长期内存趋势仍不在本阶段证据范围内。
