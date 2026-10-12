<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：南枫记

## 2026-08-29 费用与用量增加逐条及累计金额估算（代码/定向 JVM/Release Kotlin/OPPO 覆盖已验证）

- **实现：** “AI 调用记录”保留服务商返回的真实金额，并新增与南枫 AI 同口径的版本化本地 Token 价目表兜底。服务商没有返回实际金额、且调用记录同时具备输入／输出 Token 时，每条记录显示“金额估算：≈ $… USD”，顶部“本机累计”同步显示所有此类调用的估算总额。真实金额与估算金额始终分开，不跨币种混加。按南烛枫后续要求，已删除“尚无可用费用数据”和“本地修正与真实模型调用分开记录；未外发不会伪装成调用。”两段提示文案。
- **覆盖范围：** 当前价目表仅覆盖南枫记可选模型中已有南枫 AI 价目依据的 `openai/gpt-5.6-terra`、`deepseek-v4-pro`、`qwen3.7-plus`。无 Token 或无已登记价目的历史调用保持无金额，不伪造估算；例如旧 `qwen3.7-max` 仍只在服务商返回实际金额时显示金额。
- **调用审计：** 修正学习新调用现将服务端返回的 Token／费用元数据写入既有 `ai_usage_records`，因此后续同样可逐条估算；未保存提示词、响应正文或 API Key，旧历史记录不迁移、不修改。
- **人民币显示：** 费用页的服务商实际金额与本地 Token 估算现均只显示人民币。CNY 原额直接使用；USD 统一按 `1 USD = ¥6.72494`（2026-08-29 本地显示汇率版本）折算后再做累计，原币种审计字段不被改写。未知币种仍不伪造折算金额。
- **自动验证：** `:app:testDebugUnitTest --tests ScreenshotAiCostEstimatorTest --tests NanfengAiSettingsPresentationContractTest --tests LedgerLearningCoordinatorTest` 通过；`:app:compileReleaseKotlin` 与 `:app:assembleRelease -x :app:verifyReleaseSigningIdentity` 通过。未执行仪器测试。
- **OPPO 覆盖：** 候选和已装包均为 `com.nanzhufeng.expensecapture 1.0.4 / 6`、`DEBUGGABLE=false`，证书 SHA-256 均为 `0f89bc92…fdf3`；使用 `pm install -r --user 0` 覆盖。最终候选与设备实际 `base.apk` SHA-256 均为 `b9e5425b25d427cdbb619244d535cef355f17ef73c9427d424ae4d37b223ce21`，大小 `119,015,226` bytes。覆盖前后 `firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 不变，`stopped=false`；不把南枫记前台状态作为本次已验证事实。设备临时 APK 已删除。尚待南烛枫在“费用与用量”实看逐条／累计人民币金额估算与两段提示文案均已消失。

## 2026-08-27 最终回归与本地 checkpoint（未再次安装）

- **范围：** 本 checkpoint 收口本轮 AI 服务二级页/分段记录、两条一致修正的本地窄规则、编辑分类保存即时状态、窗口订阅稳定性、图标随字号缩放及相应契约。已完成的历史模块不重新声明或重测。
- **最终回归：** `env JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew :app:testDebugUnitTest :app:assembleRelease -x :app:verifyReleaseSigningIdentity` 通过；JVM `1,237` 完成、`0` 失败、`1` 跳过，Release lint 通过。此前 4 项全局契约失败已修正为当前 `ExpenseCaptureTheme(..., fontSize = selectedFontSize)` 签名，并将 AI 橙色迁入共享 `SuishoujiColors`，避免页面结构色旁路。
- **产物边界：** 最终候选为 `app/build/outputs/apk/release/app-release.apk`，`1.0.4 / 6`、`118,998,842` 字节、SHA-256 `47f33370f72fb1c0950fbdf2f8d760978ad81bd8b5f2fa134733c591f8f462ac`、证书 `0f89bc92…e12fdf3`、`DEBUGGABLE=false`。本轮仅构建与校验，未再次安装；OPPO 当前仍是上一已回读候选 `e42449d5443d63888152ba1886147951183f298864cc2d565f7656f310d01064`，其 `firstInstallTime=2026-07-09 00:49:35` 与数据目录保持不变。
- **正式沉淀：** 已增量更新 `docs/app-development-experience-audit.md`、`docs/context.md` 和 `docs/decision-log.md`；只记录本轮已验证事实与待验风险，未写入密钥、账号或真账本数据。

## 2026-08-27 AI 二级页改为胶囊切换与深色分割线（OPPO 已覆盖）

- **实现：** “模型设置”与“费用与用量”顶部切换统一为紧凑白色胶囊：外层仅比内部选项高 6dp，白底、橙色选中态、按压轮廓均共用胶囊形状。两个页面其余内容均移除白卡承托，改为直接的设置/历史行；模型选择、密钥、修正学习开关、调用记录与学习记录均由更明显的 `outline 78%` 分割线隔开。
- **底部可达性：** 两个页面的滚动容器统一使用 `SettingsBottomContentInset`，末条内容可滚动到主导航上方，未改主导航位置或数据内容。
- **自动验证：** `NanfengAiSettingsPresentationContractTest` 与 Release 构建通过；未运行仪器测试。
- **OPPO 覆盖：** 已同签名执行 `pm install -r --user 0` 覆盖 `3B157F009E800000`；候选和设备实际 `base.apk` SHA-256 均为 `e42449d5443d63888152ba1886147951183f298864cc2d565f7656f310d01064`，证书为 `0f89bc92…e12fdf3`，`DEBUGGABLE=false`。`firstInstallTime=2026-07-09 00:49:35` 与数据目录未变，`MainActivity` 已为 top-resumed，临时 APK 已删除；待南烛枫真机实看长列表末项与新分割线密度。

## 2026-08-27 费用与用量改为顶部双段记录切换（OPPO 已覆盖）

- **实现：** 保持“费用与用量”页面的累计费用、真实模型调用、修正学习状态和历史条目原样不删不改；页面顶部改为与模型设置一致的白色分段切换：`AI 调用记录` 与 `修正学习记录`。前者只展示费用与真实外发记录，后者只展示本地修正学习记录；切换不写入、不清空任何历史数据。
- **自动验证：** 更新后的 `NanfengAiSettingsPresentationContractTest` 与 Release 构建通过；未运行仪器测试。
- **OPPO 覆盖：** 已同签名执行 `pm install -r --user 0` 覆盖 `3B157F009E800000`；候选和设备实际 `base.apk` SHA-256 均为 `05cf2e02517ab3cd421191e866a8cf56f3b279ff7f0bbbed79abd79620c3e4fb`，证书为 `0f89bc92…e12fdf3`，`DEBUGGABLE=false`。`firstInstallTime=2026-07-09 00:49:35` 与数据目录未变，`MainActivity` 已为 top-resumed；安装临时 APK 已删除。

## 2026-08-27 AI 模型服务操作色统一为橙色（OPPO 已覆盖）

- **实现：** AI 模型服务入口图标、模型页服务商分段选中态、模型下拉箭头、服务启用开关、修正学习与记忆两个开关、保存按钮统一为 `#F47A20` 橙色。成功、失败、费用和学习状态仍保留原有绿／红／金额语义色，不把业务状态误做成按钮色。
- **自动验证：** `NanfengAiSettingsPresentationContractTest` 与 Release 构建通过；未运行仪器测试。
- **OPPO 覆盖：** 已同签名覆盖 `3B157F009E800000`，设备实际 `base.apk` 与候选 SHA-256 均为 `afb4116509878caf4819817e9f3a259182f110f555ba7f4accd137f68d4d2df7`，`DEBUGGABLE=false`，首装时间仍为 `2026-07-09 00:49:35`。临时 APK 已删除，`MainActivity` top-resumed。

## 2026-08-27 模型设置收敛为三段服务商切换（OPPO 已覆盖）

- **修复：** 旧实现把 OpenRouter、Qwen、DeepSeek 做成三张可展开卡，和南烛枫指定的参考结构不符。现在模型设置顶部只有一个白色分段模块；切换其中一项时，下方唯一白色配置模块同步切换为该服务商的启用开关、该服务商可选模型、API Key 和保存操作，不再叠出另外两家服务商或学习规则说明。
- **边界：** 每个服务商仍保存各自独立的启用状态、模型与加密 API Key；保存所选服务商的模型时，同步更新既有全局路由选择，未改调用记录、修正学习、同步或密钥存储边界。
- **自动验证：** `NanfengAiSettingsPresentationContractTest`、Debug Kotlin 编译、南枫记 UI 基线审计（19/19）和 Release 构建通过；未运行仪器测试。
- **OPPO 覆盖：** 已对 `3B157F009E800000` 同签名执行 `pm install -r --user 0`；设备实际 `base.apk` 与候选 SHA-256 均为 `39194c41fa69ca856a203cbaaf4dd6527bd4312679d57e87358687004fbfdcba`，`DEBUGGABLE=false`，证书为 `0f89bc92…e12fdf3`。首装时间仍为 `2026-07-09 00:49:35`，临时 APK 已删除，`MainActivity` top-resumed。待南烛枫实看三段切换与对应内容是否符合参考图。

## 2026-08-27 两条相同修正即生成本地规则（JVM / Release 已验证）

- **根因：** 耐久学习链路过去只把整批修正交给模型；模型没有返回通过“同商户＋关键词”校验的提案时，即便批内已有多条相同的修正，也把所有未被提案引用的事件标为“等待更多一致修正”。旧的 `RETAINED_FOR_MORE_EVIDENCE` 只有新修正写入时才重新入队，更新规则实现后也可能继续停留。
- **修复：** 同一商户、相同商品语义、相同目标分类达到两条时，直接生成带至少两个共同商品关键词的窄 `ACTIVE` 本地规则；它只能匹配后续同商户且命中关键词的自动录入。模型继续负责生成更宽泛的规则，但不能阻塞这条两样本本地规则。对应记录显示“两条相同修正已生成本地规则”。应用冷启动也会重新调度保留事件，无需再做一笔无关修正。
- **边界：** 不按“同一目标分类”粗暴生成商户兜底规则；不同商户、商品语义没有两个共同关键词、或目标分类冲突时仍不会自动改写，避免把同一商户的不同消费混为一类。
- **自动验证：** 新增 `LedgerLearningCoordinatorTest`：两条完全同商户／商品／目标分类且模型返回空提案时，必须生成一条 `ACTIVE`、`evidenceCount=2` 的本地规则并将两条事件置为 `ANALYZED`。定向 `LedgerLearningCoordinatorTest`、`CorrectionLearningWriterTest` 与 Release 构建通过；未运行仪器测试，未操作 OPPO。
- **OPPO 覆盖：** 已对 `3B157F009E800000` 执行同签名 `pm install -r --user 0` 覆盖；候选与设备实际 `base.apk` SHA-256 均为 `e6d1859005dd27767b6ec9b123d27292440cbd280b7f4ad0cb289194591e71f5`，证书均为 `0f89bc92…e12fdf3`，`DEBUGGABLE=false`。`firstInstallTime=2026-07-09 00:49:35` 未变，临时 APK 已删除，`MainActivity` 已为 top-resumed。系统未给 shell 读取私有数据目录 inode 的权限；尚待在真实联网条件下确认既有保留样本被重新处理并显示“已生成本地规则”。

## 2026-08-27 保存返回保持展开窗口，消除列表跳位/闪屏（已覆盖，等待真机复验）

- 保存后出现“从 8 月展开行跳到 7 月未展开位置、画面闪一下”的真实日志原因已确认：写后 `observeWindow` 已立即发出新分类，但汇总/分组的 Room Flow 接连重发，旧逻辑每次都取消窗口、清空展开行并重新分页。LazyColumn 仅保留数值索引，展开行消失后该索引便落到更早的未展开月份；连续两次清空/重建即为闪屏。
- `reloadVisibleWindowAfterLedgerMutation` 现只在窗口为空且没有初始分页任务时补发读取；已有窗口继续使用自身的 Room Flow 更新。这样不清空已展开行、不递增 generation、不重建列表，保留可见行与 LazyListState 的位置。新增平铺/分组回归：基础读取重发后可见行必须保留，且不得创建第二个分页 Flow。
- 定向 JVM `LedgerViewModelTest`、`UnifiedFormBoundaryContractTest`、`RoomLedgerMutationServiceTest` 通过。已同签名覆盖 OPPO：候选和 `base.apk` SHA-256 均为 `b6b4e6bcae96a4c66e5467ecd3547d70e133bba69d647e8f56eb42e846de2380`；`firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 不变，临时包已删除，Logcat 已清空。待南烛枫从 8 月展开行编辑并保存，确认位置与视觉无跳动。

## 2026-08-27 一级分类保持弹层，二级分类才关闭（OPPO 覆盖完成）

- 按南烛枫明确交互：编辑页分类弹层中，点击一级分类只更新一级分类与当前推荐的二级默认值，弹层保持打开；只有点击具体二级分类才执行 `closeSheet()`。未改变保存、账本窗口或学习路径。
- 将原来反向要求“一级分类选中即关闭”的 `UnifiedFormBoundaryContractTest` 更新为：一级回调片段不得含 `closeSheet()`，二级回调保留确认触感与关闭动作。该定向契约及 `ExpenseEditInteractionPolicyTest` 通过；Release 构建成功。
- 已同签名覆盖 OPPO `3B157F009E800000`：候选和设备 `base.apk` SHA-256 均为 `f6b50c6a04c40491dfb3c1f5eb27e103f72eb2d69ce0cdb9e02c1df824209c85`，`firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 不变，临时 APK 已删除，`MainActivity` top-resumed。仍待南烛枫实看一级后可继续选二级；A–D 保存诊断日志也仍保留在此包内。

## 2026-08-27 保存失败 A–D 诊断包（已覆盖安装，等待真实操作日志）

- 南烛枫完成一次真实操作后的 `NZF_SAVE` 证据：没有 A（选中二级分类）日志；B 为 `id=14813 l1=SHOPPING l2=日用百货`，C 为 `rows=1` 且回读同为 `SHOPPING/日用百货 corrected=true`，D 的第 2、3 代分页/窗口也均为 `14813/日用百货`。所以本次不是 DAO 写入失败，也没有“新值被旧窗口覆盖”；编辑页在点击保存时根本没有收到“零食水果”的二级分类意图。下一轮只需围绕二级分类点击是否真的触发 `onL2` 定位，不能再改数据库或学习路径。
- 二次诊断已加 A 的一级记录：`A l1 id=… l1=…` 与既有二级 `A pick id=… l1=… l2=…` 分开输出，仍不改变交互或保存逻辑。已覆盖 OPPO：候选和设备 APK SHA-256 均为 `77d587290f7595db9e98c9d3803c7cf5550b9703798f8aa0c66e8a6ca35980dd`；首次安装时间与两个数据 inode 不变，Logcat 已清空等待同一次“一级 → 二级 → 保存”操作。
- 第二次真实操作已确认：`A l1 id=14813 l1=FOOD` 出现，但 B 仍为旧 `SHOPPING/日用百货`，说明一级状态确实改变，而保存按钮复用了初次组合时计算的展示快照。现已将 `saveCurrentDraft` 改为在点击瞬间直接读取 `category`、`l2Category` 与 `entryType`，以 `saveCategory/saveL2Category` 构造草稿；不再使用 `effectiveCategory/effectiveL2`。新增源契约防止回归，相关单测通过。
- 修复候选已覆盖 OPPO：候选和设备 `base.apk` SHA-256 均为 `a3135a3f73334fdc875918fce09786b527bb520a2cee9163a87dd45a1d673d52`，首次安装时间与数据 inode 未变，临时 APK 已删除，Logcat 已清空，等待同一操作确认 B/C/D。
- 第三次真实操作已闭环：B 为 `id=14813 l1=FOOD l2=零食水果`；C 为 `rows=1` 且写后回读同为 `FOOD/零食水果 corrected=true`；D 先在原窗口、后在第 4 和第 5 代分页/窗口都显示 `14813/零食水果`。因此本次用户选择、SQLite 持久化与列表再读取均已真实通过，没有旧快照回退。A 的二级点击日志本次未出现，但一级分类切换产生的默认二级正是“零食水果”，不影响该保存闭环结论；如需验证二级独立点击，再单独执行一次非默认二级选择。
- 按南烛枫提供的方案，未再修改一级分类交互或保存/窗口结构；仅在四处加入 `NZF_SAVE` 诊断：A 为编辑页选中二级分类，B 为点击保存后生成的 `ExpenseEditorDraft`，C 为 DAO `@Update` 行数与写后回读，D 为分页和可见窗口的每次发射。JVM 下 `Log.i` 以无副作用方式降级，真机 Release（未启用 shrink）保留 Logcat。
- 定向 JVM：`LedgerViewModelTest`、`RoomLedgerMutationServiceTest`、`ExpenseEditInteractionPolicyTest` 通过。`assembleRelease -x :app:verifyReleaseSigningIdentity` 成功；该项目按南烛枫明确的存量签名例外继续使用与 OPPO 一致的 Android Debug 证书，但 Release 变体仍为 `DEBUGGABLE=false`。
- 已覆盖 OPPO `3B157F009E800000`：候选及实际 `base.apk` SHA-256 均为 `8ff064d62509f797e2df7f164cb5dc0bd6ed3dfc67e02623506a7f9d92d6ca2b`；`firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 未变，临时 APK 已删除，`MainActivity` top-resumed。已清空 Logcat；等待南烛枫在同一笔自动流水执行一次“选零食水果 → 保存”，再读取 `NZF_SAVE` 判定表定位断点。

## 2026-08-27 回退账本窗口订阅改动（按南烛枫指示）

- 南烛枫确认编辑页点击一级分类后收起的是既有 `ExpenseEditScreen` 行为，不是本轮要修的问题；禁止据此改动分类弹层。
- 已仅回退本轮对 `LedgerViewModel.reloadVisibleWindowAfterLedgerMutation` 的“保留窗口订阅、阻止重分页”改动及其新增回归，恢复此前的 Room 重发后刷新平铺/展开窗口逻辑。编辑页、分类保存、学习和其他既有脏工作区改动均未触碰。
- 待重新执行定向单测和 Release 构建后，按现有同签名、`DEBUGGABLE=false` 的存量项目覆盖约定安装 OPPO；后续须从真实现象另行定位问题根因，不能再把分类菜单收起当作原因。

## 2026-08-27 分类保存后窗口回退止血（代码与定向 JVM 回归通过；未安装）

- 根据南烛枫提供的方案重新审计当前源代码后确认：`RoomLedgerMutationService` 已先用 `@Update` 原地写入，并在分类变化时回读校验；编辑页只在 `LedgerMutationResult` 成功后关闭。自动流水修正学习也已经只在“自动来源且分类实际变化”时入队，并与账单保存解耦。因此没有重复引入 `revision` 字段或把学习事件改成“每账单仅一条”，避免破坏已有的顺序修正审计。
- 新确认的 UI 竞争在 `LedgerViewModel.reloadVisibleWindowAfterLedgerMutation`：汇总/分组的 Room Flow 每次重发都会取消当前窗口订阅并重新分页。编辑保存与此重建交错时，较早分页快照可能短暂重新写回界面。现改为保留已经建立的 `observeWindow` 热订阅；只有窗口为空且没有进行中的初始分页时才补发读取。组消失仍会清空展开状态，首次读取失败后的恢复路径仍保留。
- 新增回归：平铺和分组窗口在汇总重发后均断言不创建第二个分页 Flow，并由原窗口订阅接收更新后的“零食水果”行。已执行 `LedgerViewModelTest`、`RoomLedgerMutationServiceTest`、`RoomLedgerMutationServiceRoomTest`、`CorrectionLearningWriterTest`、`ExpenseEditInteractionPolicyTest`，均通过；未执行 `connected*AndroidTest`、未安装或操作 OPPO。
- 尚缺真实业务闭环：南烛枫需在 OPPO 对同一条自动截图流水执行“饮料咖啡 → 零食水果 → 保存 → 返回列表 → 再打开”，确认分类没有回退；同时确认仅改备注的自动流水不会新增修正学习记录。本轮没有运行诊断 SQL、没有读取或修改任何真实用户账本数据。
- 2026-08-27 覆盖安装预检：新代码的 Release 构建被 `verifyReleaseSigningIdentity` 拒绝，因为当前 `signing.properties` 指向 `CN=Android Debug` 证书；它与 OPPO 已装包证书相同（SHA-256 `0f89bc92…e12fdf3`），但不能作为新的正式 Release。用户级可用的“南枫 AI”稳定证书 SHA-256 为 `6d1d56ec…8661f8`，与 OPPO 不同，直接覆盖必然失败。故未安装、未卸载、未清数据；需要同一稳定签名链的正式密钥或南烛枫明确决定后续迁移方式。
- 南烛枫随后明确：该正式签名限制仅适用于未来新软件，不限制此存量开发项目。遂仅跳过该签名身份检查，仍用 `release` 变体生成 `DEBUGGABLE=false`、同一 Android Debug 证书的候选；未使用 `assembleDebug`，未部署测试包。已推送至 `/data/local/tmp/nanfengji-ledger-window-2e5999a1.apk` 并执行 `pm install -r --user 0`，安装成功后已删除临时文件。
- 覆盖后候选和 OPPO 实际 `base.apk` SHA-256 均为 `2e5999a1fdf229c6beb3c5ebdaec1934d589636bd4a771d89cd77805802899d8`；`firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 均未改变，`stopped=false`。已启动 `MainActivity`，为 top-resumed。安装和数据保留已验证；分类保存、窗口不回退与学习不误入队仍需南烛枫在真实数据上手动验证。

## 2026-08-27 AI 服务入口合并与图标缩放 OPPO 覆盖（数据保留）

- 已按南烛枫明确授权将本轮候选覆盖安装至 OPPO `3B157F009E800000`。候选与安装前包均为 `com.nanzhufeng.expensecapture 1.0.4 / versionCode 6`，v2 签名证书 SHA-256 同为 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`；候选 `DEBUGGABLE=false`。未卸载、未清数据、未部署测试包，也未执行 `connected*AndroidTest`。
- 候选和覆盖后设备实际 `base.apk` SHA-256 均为 `31c8e721d0e9d849cbfadd7bc9d89319fdb0956f7e55a7afb522203964148eff`。覆盖前后 `firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 不变，`stopped=false`；已显式启动 `MainActivity`，其为 top-resumed。
- 设备临时安装包 `/data/local/tmp/nanfengji-ai-service-card-31c8e721.apk` 已删除并回读确认不存在。此次安装证明包与数据保留，不替代同视口实看“AI 模型服务”分割线大卡和三档图标缩放的视觉验收。

## 2026-08-27 AI 模型服务入口合并为分割线大卡（代码与构建通过；未安装）

- 按南烛枫要求，AI 模型服务页原本独立的“模型设置”和“调用记录”两张卡已合并为一张亮白动作卡；两条入口通过从图标右侧起始的低对比分割线分区。两行分别保留原有图标、摘要、点击目标与可访问语义，模型配置、API Key、修正学习与调用历史的数据路径不变。
- 复用已验证的 `SettingsActionGroup` 卡片、描边、阴影和分割线，而非新建视觉配方。自动验证：`JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew :app:testDebugUnitTest --tests 'com.nanzhufeng.expensecapture.ui.settings.NanfengAiSettingsPresentationContractTest' --no-daemon` 通过；`:app:packageRelease --no-daemon` 通过。未执行 `connected*AndroidTest`。
- 未安装 OPPO、未使用模拟器，故尚无同视口可见验收；后续实看应确认两行独立点击、分割线与白卡层级。

## 2026-08-27 软件内字体大小同步缩放图标（代码与构建通过；未安装）

- 按南烛枫要求，设置 → 外观 → 字体大小的三档现同时缩放 App 内可见图标：较小 `0.80x`、标准 `1.00x`、较大 `1.12x`。根级 `LocalAppIconScale` 与字号共用同一 `AppFontSize`，自绘 `FlatIcon` 和 Material 图标均消费该令牌；系统通知、桌面图标、卡片几何和最小触控范围不变。
- 自动验证：`JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew :app:testDebugUnitTest --tests 'com.nanzhufeng.expensecapture.ui.theme.AppTypographyTest' --tests 'com.nanzhufeng.expensecapture.ui.theme.AppSkinRootWiringContractTest' --no-daemon` 通过；`:app:packageRelease --no-daemon` 通过。未执行 `connected*AndroidTest`。
- 未安装 OPPO、未清数据、未使用模拟器，故还没有同视口的可见验收；实际视觉效果待南烛枫切换三档确认。

## 2026-08-26 字体大小辅助小字移除与 OPPO 覆盖（数据保留）

- 按南烛枫要求，已删除字体大小相关的全部辅助小字：外观页仅保留左上标题“字体大小”和“当前：较小/标准/较大”；选择弹层三项仅显示“较小 / 标准 / 较大”，不再显示解释性副标题。`AppFontSize` 也已移除不再消费的 description 字段，避免后续重新出现同类文案。
- 自动验证：`AppTypographyTest`、`SettingsRootInteractionContractTest`、`AppSkinRootWiringContractTest`、`GroupedActionLayoutPolicyTest` 通过；`:app:packageRelease` 成功。未执行 `connected*AndroidTest`；隔离模拟器不可用，未做可见截图验收。
- 已按本轮持续覆盖授权安装 OPPO `3B157F009E800000`：候选与已装包均为 `1.0.4 / versionCode 6`，同 v2 证书 SHA-256 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`，候选未标记为 `DEBUGGABLE`。临时 APK `/data/local/tmp/nanfengji-font-copy-d7a4.apk` 已删除；未卸载、未清数据。
- 覆盖后设备实际 `base.apk` 与本地 `app/build/outputs/apk/release/app-release.apk` SHA-256 均为 `d7a4ef96d4e9c57b58197a79dde54b49ec3fc5347708bddc11c5ca2672374780`；`firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 不变，`stopped=false`，`MainActivity` 已为 top-resumed。

## 2026-08-26 字体大小收口与首页四方格 OPPO 覆盖（数据保留）

- 用户明确要求首页“今天 / 本周 / 本月 / 本年消费”始终恢复为两列两行四方格，不能随系统字体或软件内三档字体跳为纵向四行。已在共享 `GroupedActionCard` 按 OPPO Find N5 外屏真实可用宽度收口：当前设备 `1140×2616 / 520dpi`，首页统计卡实际只有约 `319dp`，故两列门槛由错误的 `320dp` 改为 `300dp`；在 `fontScale ≤ 1.5` 维持两列。四格状态统一使用紧凑日期，避免辅助文字把卡片撑高；超大无障碍字体仍保留单列降级。
- “较小”字体从 `0.90x` 调整为明显可感的 `0.80x`；“标准 / 较大”维持 `1.00x / 1.12x`。设置页外观区现为左上独立标题“字体大小”，其下只显示“当前：较小/标准/较大”，已删除“仅影响南枫记内文字”等无价值说明；弹层标题同样为“字体大小”。
- 自动验证：`GroupedActionLayoutPolicyTest`、`GroupedActionCardContractTest`、`HomeInteractionContractTest`、`AppTypographyTest`、`AppSkinRootWiringContractTest`、`SettingsRootInteractionContractTest` 通过；`:app:packageRelease` 成功。未执行 `connected*AndroidTest`；隔离模拟器不可用，未得到同视口截图验收。
- 已按本轮持续覆盖授权安装至 OPPO `3B157F009E800000`：候选与已装包均为 `1.0.4 / versionCode 6`，v2 签名证书 SHA-256 为 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`，候选未标记为 `DEBUGGABLE`。使用 `/data/local/tmp/nanfengji-font-grid-3b2b.apk` 和 `pm install -r --user 0`；未卸载、未清数据，临时 APK 已删除。
- 覆盖后设备 `base.apk` 与本地 `app/build/outputs/apk/release/app-release.apk` SHA-256 均为 `3b2b5186030c3cd3d24e2e224c086134ff19012719ff2b580965762612435878`；`firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 保持不变，`stopped=false`，`MainActivity` 已为 top-resumed。真实可见布局仍需南烛枫在 OPPO 切换系统字体及“设置 → 外观 → 字体大小”三档确认。

## 2026-08-26 软件内字体大小三档与 OPPO 覆盖安装（数据保留）

- 设置首页的“皮肤”分组已更名为“外观”，新增“软件内字体大小”入口。选择“较小 / 标准 / 较大”任一选项会立即作用于整棵 Compose 树并持久化到仅本机的 `AppFontSizePreferenceStore`；不进入账本、备份、恢复或云同步。`标准`等于此前当前效果；三档系数为 `0.90 / 1.00 / 1.12`，同时继续保留系统放大字体的 70% 增量策略。
- 自动验证：`AppTypographyTest`、`AppSkinRootWiringContractTest`、`SettingsRootInteractionContractTest`、`GroupedActionLayoutPolicyTest` 通过；`:app:packageRelease` 成功。未执行 `connected*AndroidTest`；隔离模拟器仍不可用，未做可见截图验收。
- 已按南烛枫授权覆盖 OPPO `3B157F009E800000`：候选与原安装均为 `1.0.4 / versionCode 6`，v2 签名证书 SHA-256 同为 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`，候选未标记为 `DEBUGGABLE`。使用 `/data/local/tmp/nanfengji-font-size-9bdf.apk` 与 `pm install -r --user 0`；未卸载、未清数据、未部署测试包，临时 APK 已删除。
- 覆盖后设备实际 `base.apk` 与本地 `app/build/outputs/apk/release/app-release.apk` SHA-256 均为 `9bdf6578360ea9b1173a585a09df7f4aeefa475b2ff91f0a05406299e962626d`；`firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 未变，`stopped=false`，`MainActivity` 已为 top-resumed。真实可见性仍待南烛枫在“设置 → 外观 → 软件内字体大小”切换三档确认。

## 2026-08-26 全局字体缩放收敛（代码与定向 JVM 回归通过；未安装）

- 用户要求软件整体字体适当缩小。已在 `ExpenseCaptureTheme` 的唯一根密度入口实施全局策略，故 Material 排版和页面中直接使用的 `sp` 均一致生效；`dp` 几何、点击区和系统密度不变。
- 策略不关闭系统字体：`1.0x` 及以下完全尊重系统设置；大于 `1.0x` 的增量按 70% 计入 App。例如系统 `1.3x → 1.21x`、`1.4x → 1.28x`、`2.0x → 1.70x`，在保留无障碍可读性的同时减轻首页、流水和表单的整体拥挤。
- 已新增 `appFontScale` 纯函数回归，并执行 `:app:testDebugUnitTest --tests AppTypographyTest --tests GroupedActionLayoutPolicyTest --tests HomeSpendingRangeLabelsTest --tests AppSkinRootWiringContractTest`，结果 `BUILD SUCCESSFUL`。未执行 `connected*AndroidTest`，未安装到 OPPO，隔离模拟器仍不可用，尚缺可见验收。

## 2026-08-26 首页系统字体缩放适配（代码与定向 JVM 回归通过；隔离模拟器不可用）

- 用户截图中的首页统计卡由原两列变为四行单列，根因已确认是共享 `GroupedActionCard` 在 `fontScale > 1.3` 时无条件降为一列；这会把消费日历整体推到悬浮底栏之后，造成原有首页节奏明显变化。
- 已调整为“先保留有足够宽度的两列，再压缩辅助日期”：卡片可用宽度至少 `360dp` 时，系统字体至 `1.5x` 仍保持两列；较窄屏或超过 `1.5x` 才退为一列。字体超过 `1.2x` 时，统计卡日期从完整范围切为不丢时间语义的紧凑文本（如 `8/24—8/30`、`2026年8月`），金额、标题与点击入口保持不变。
- 已新增布局策略与日期文本回归，并执行 `:app:testDebugUnitTest --tests GroupedActionLayoutPolicyTest --tests HomeSpendingRangeLabelsTest --tests HomeInteractionContractTest --tests HomeSkinLayoutContractTest`，结果 `BUILD SUCCESSFUL`。未执行 `connected*AndroidTest`，未覆盖或操作 OPPO；隔离视觉模拟器 `emulator-5580` 当前不存在，故尚无同视口可见截图，不能宣称视觉验收完成。

## 2026-08-25 给 Claude 的分类保存与修正学习未闭环档案

- 南烛枫在 OPPO 的真实操作仍确认失败：既有截图流水从“饮料咖啡”改为“零食水果”并点保存后，列表和再次打开仍是旧分类。因此此前的单测、Release 构建、同签名覆盖与 APK 字节核验只能证明候选代码被装上，不能证明业务链路已打通。
- 已整理可直接交给 Claude 的完整诊断档案：`docs/南枫记-分类保存与修正学习问题开发档案.md`。档案区分了已做的两阶段事务改造、真实 Room 回归与未证明项，追溯到 `601f656` 将学习副作用放入账单事务的回归点，并给出按优先级核查 UI 状态、运行时 DI、写后覆盖、Room 查询快照和真实迁移的任务书。
- 当前必须按该档案从真实运行路径定位，不得再仅凭本地测试或界面推断宣称修复；不得对 OPPO 执行卸载、清数据、数据库注入或 `connected*AndroidTest`。

## 2026-08-25 编辑分类保存根因修复覆盖安装（OPPO；数据保留，真实分类操作待用户验收）

- 已将包含“账单先保存、学习后补偿”、真实 Room 防回退测试对应实现和分类写后回读校验的 Release 候选覆盖安装到 OPPO `3B157F009E800000`（PKH120）。安装方式为推送至 `/data/local/tmp/nanfengji-category-e91.apk` 后执行 `pm install -r --user 0`；未卸载、未清数据、未执行 `connected*AndroidTest`。设备临时 APK 已删除。
- 覆盖前后均为 `1.0.4 / versionCode 6`；候选与旧包的 v2 签名证书 SHA-256 均为 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`，候选 `DEBUGGABLE=false`。首装时间仍为 `2026-07-09 00:49:35`，`ceDataInode=1663076`、`deDataInode=1153036` 均未变，启动后 `stopped=false`，`MainActivity` 为 top-resumed。
- 本地候选与设备实际 `base.apk` SHA-256 均为 `e91d0221a148aaaf48f2c10ccd150b08ad4b951266570090d607922ab1c8d650`。本次没有修改真实账单、截图或模型配置；仍需南烛枫实际执行“饮料咖啡 → 零食水果 → 保存”，确认列表立即显示并重新打开同一笔仍为“零食水果”。

## 2026-08-25 编辑分类保存回归根因与真实 Room 防回退验证（代码/Release 构建通过；未覆盖 OPPO）

- 历史追溯结论：`3d5c6f4`（2026-07-19）编辑流水仅保存 `expenses`；`601f656`（2026-08-11）接入修正学习时，将 `recordFirstAutomaticCorrection` 纳入同一 `database.withTransaction`，从此学习表、截图证据关联或学习任务任一异常都可回滚人工分类。`a49c4e3`（2026-08-21）扩展学习闭环，但不是首次把编辑保存与学习副作用绑定的提交。
- 当前实现保持两阶段边界：第一事务仅以 Room `@Update` 原地保存账单及恢复快照；第二独立事务写修正事件、个人记忆与任务。第二阶段和 WorkManager 调度失败只保留 `correctionLearningPending` 供回填，绝不将“饮料咖啡 → 零食水果”回滚。旧的商户权重兼容写入同样移至账单提交后并吞掉失败。分类变更后还会从同一 DAO 回读一级/二级分类；不一致即以“分类保存校验失败，请重试”阻止编辑页关闭，禁止伪报成功。
- 新增 `RoomLedgerMutationServiceRoomTest`，使用 Robolectric + Room 生成 DAO + 实际 SQLite（不是 Fake DAO）：①截图流水编辑时强制学习写入失败，断言 `零食水果` 仍持久化且恢复快照完整；②快捷分类时强制旧商户学习读取失败，断言新分类仍持久化；③真实 SQLite 执行 `26 → 27` 恢复快照列迁移。此前只有 Fake DAO/伪事务测试，不能证明这一风险。
- 实际执行：`testDebugUnitTest`（新真实 Room 测试、`RoomLedgerMutationServiceTest`、`LedgerViewModelTest`、`UnifiedFormBoundaryContractTest`、`PrivateLedgerMigrationTest`）通过；`:app:packageRelease --rerun-tasks` 通过。本地候选 `app/build/outputs/apk/release/app-release.apk` SHA-256 为 `e91d0221a148aaaf48f2c10ccd150b08ad4b951266570090d607922ab1c8d650`。未执行 `connected*AndroidTest`，未覆盖 OPPO、未读取或修改真实账单；尚未获得真实用户“编辑分类后立即显示并重新打开仍正确”的验收。

## 2026-08-25 编辑分类保存后的可见值刷新热修复（OPPO 已覆盖；真实账单待用户确认）

- 用户报告的准确现象是：将“饮料咖啡”改为“零食水果”后已点保存，但列表和再次打开同一笔流水仍显示旧分类；这不是单纯的点击交互问题。
- 根因是 `LedgerViewModel` 的分组展开窗口只在首次展开时读取一次。Room 在账单更新后虽已重新发出分组摘要，但未重新加载该展开窗口，界面继续持有旧 `ExpenseEntity` 快照，故会把旧分类重新带回编辑页。现已在有效账本读取重新发出后刷新当前可见的平铺/分组窗口；新增 `groupedWindowReloadsAfterLedgerDatabaseReemits` 回归覆盖“旧分类 → 新分类”实体更新。
- 同时保留此前两项必要修复：已有流水用 `@Update` 原地保存，避免 `INSERT OR REPLACE` 的删除重插；一级分类选中后立即关闭分类弹层，防止弹层吞掉保存按钮点击。编辑表单不再出现“商户 / 项目”输入栏，手动编辑项目语义统一取备注。
- 已执行定向 JVM 回归：`LedgerViewModelTest`、`UnifiedFormBoundaryContractTest`、`RoomLedgerMutationServiceTest`，全部通过；未执行 `connected*AndroidTest`。
- 已从新鲜 `:app:packageRelease --rerun-tasks` 产物覆盖 OPPO `3B157F009E800000`。设备为 `1.0.4 / 6`，`MainActivity` 已启动；`firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 保持不变，`stopped=false`。设备 `base.apk` SHA-256 为 `b948c5037eca6370eb4aca7c3a0816709d1e059d46d027bfe2f322a94f96f879`，设备临时 APK 已删除。本次未为验收修改真实账单；须由南烛枫实际执行一次“饮料咖啡 → 零食水果 → 保存”确认真实业务结果。

## 2026-08-25 分类原地保存与编辑表单收敛（OPPO 覆盖；业务操作待用户验收）

- 已移除编辑流水中的“商户 / 项目”重复输入栏。自动流水继续保留识别到的商户作为内部归属；手动账单仅以“备注”作为可编辑项目文本，修正学习优先使用该备注语义，备注为空才使用自动原始文字。
- 已将已有 `expenses` 的持久化从 `INSERT OR REPLACE` 改为 Room `@Update` 原地更新；前者会先删除再插入，可能破坏截图与学习关联，后者保留同一账单主键及其关联事实。定向 JVM 回归通过：`RoomLedgerMutationServiceTest`、`ExpenseRepositoryImplTest`、`CorrectionLearningWriterTest`、`UnifiedFormBoundaryContractTest`。
- 已以 `:app:packageRelease --rerun-tasks` 重建并覆盖 OPPO。DEX 主类门禁通过，设备 `MainActivity` 为 top-resumed；首装时间与 `ceDataInode=1663076`、`deDataInode=1153036` 未变，设备 APK 与本地 SHA-256 均为 `d45dbb5e25d4b8c9ec2e4f23cca0d2ef327961fdd3598c3faa3f752b8f26855c`。未为验收修改真实账单；“自动流水改分类 → 保存”待南烛枫实际操作确认。

## 2026-08-25 v1.0.4 启动热修复覆盖（OPPO；数据保留、冷启动通过）

- 前一份同为 `1.0.4 / 6` 的命名 Release 产物是陈旧 APK，启动时缺失 `ExpenseCaptureApplication` 主类，已确认导致 `ClassNotFoundException` 并退出桌面。不得再使用 `20260825_南枫记-Android_v1.0.4_正式版.apk` 作为安装候选。
- 已以 `:app:packageRelease --rerun-tasks` 强制重建 `app/build/outputs/apk/release/app-release.apk`；DEX 验证 `classes3.dex` 定义了 `ExpenseCaptureApplication`。覆盖 OPPO 后 `MainActivity` 为 top-resumed，启动耗时 `795ms`，未再退出。
- 数据保留核验：`firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 均未变，`stopped=false`。设备实际 `base.apk` 与本地修复包 SHA-256 同为 `5d839f357ebe06c7f81553d37a7ee01e37b495551d8f6db1330bb44da100408a`；设备临时 APK 已删除。未编辑账单、未触发截图录入或模型。

## 2026-08-25 v1.0.4 数据保留覆盖安装（OPPO；未触发业务链路）

- 已将 `app/build/outputs/apk/nanfeng/20260825_南枫记-Android_v1.0.4_正式版.apk` 覆盖安装到 OPPO `3B157F009E800000`（`PKH120`）。安装前为 `1.0.3 / 5`，安装后为 `1.0.4 / 6`；使用设备临时目录与 `pm install -r --user 0`，未卸载、未清数据、未执行 `connected*AndroidTest`。
- 数据保留核验：`firstInstallTime=2026-07-09 00:49:35` 未变，`ceDataInode=1663076`、`deDataInode=1153036` 未变，启动后 `stopped=false`。设备临时 APK 已删除。
- 设备实际 `base.apk` 与本地候选 SHA-256 同为 `365c4131828450b1e8e088fc65d357da68a663d5c49ac0d66f95b82a5a920950`。本次仅完成安装、启动、数据保留与字节一致性核验；未编辑账单、未触发截图录入或真实模型。

## 2026-08-25 P0/P1 修正学习、备份恢复与发布门禁（当前事实）

### 当前任务

- 目标：使“截图录入 → 用户编辑分类并保存 → 本地学习/AI 归纳 → 后续截图录入”在备份、替换恢复与云结构化同步中保持同一学习事实，且学习故障不能回滚用户账单。
- 已修改范围：`FullBackupSnapshot`/归档格式升级为 v3；学习事件、个人记忆、学习任务、当前/历史分类规则的导出、替换恢复、合并恢复、外部 ID 重映射、恢复校验、云快照排序与失效观察；Android 10–12 图片权限、回填 Worker 退避重试、学习状态文案、恢复权限提示、截图恢复 Receiver 可见性、自动删图权限；版本 `1.0.4 / 6`。
- 未修改且受保护：未对 OPPO 安装、卸载、清数据、写入真实账单、触发真实模型或执行 `connected*AndroidTest`；未上传 GitHub。

### 验证等级

- 已实现：完整备份格式 v3 以稳定归档 ID 保存学习图谱；恢复时将账单、截图、规则、任务、事件和记忆全部映射至新的本地 ID，旧 `usageId` 和过期运行租约不跨设备复用。v1/v2 仍可读取，但不含历史备份本来就没有的学习表；替换恢复会清空目标设备旧学习表，避免旧规则残留误命中。
- 定向契约通过：新增归档 v3 学习图谱往返与恢复 ID 重映射测试；全量 JVM `:app:testDebugUnitTest` 结果为 `1215` 通过、`1` 按条件跳过、`0` 失败。
- 构建通过：`lintRelease` 与 `assembleRelease` 均通过；APK 包名 `com.nanzhufeng.expensecapture`，版本 `1.0.4 / 6`。
- 模拟器或集成环境验证：未执行。当前 ADB 仅发现 OPPO `3B157F009E800000`，没有隔离模拟器，因此未把迁移或截图回归放到主设备执行。
- 真实设备、真实文件、真实服务或真实用户路径验证：未执行；尤其尚未实际验证 `v26 → v27` 升级、备份替换恢复、云同步冲突、截图录入后近似学习命中和真实模型调用。
- 发布阻断：本地 `assembleRelease` 产物的 v2 签名证书为 `CN=Android Debug`。它不是可发布或可覆盖安装的正式包；不得上传 GitHub Release，必须先提供/定位南枫记稳定签名身份并重新构建、验签。

### 下一步

- 唯一候选任务：在隔离模拟器以无敏感样本验证 `v26 → v27` 升级和“截图录入 → 改分类保存 → 后续相似截图命中”；正式发布前另行解决稳定签名证书门禁。
- 开始前必须读取：`AGENTS.md`、本节、`docs/architecture-governance.md`、`app/src/main/java/com/nanzhufeng/expensecapture/data/backup/`、`app/src/main/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationService.kt`。

## 2026-08-25 修正学习不再污染流水保存结果（JVM / Debug 构建通过；未安装设备）

- 新发现并修复两个独立断点：学习事件提交后，`LedgerLearningScheduler` / `CorrectionLearningBackfillScheduler` 的 WorkManager 调度异常曾直接传回编辑页，使已落库的账单被显示为“保存失败”；快捷改分类则把旧商户权重写入置于账单事务中，旧表失败会回滚分类。
- 现在编辑页和快捷改分类均先提交 `expenses` 与 `correctionLearningPending` 恢复快照；修正事件、个人记忆、AI job 仍在独立的单个学习事务中保持原子性。学习写入、取消、调度或旧权重任一失败只保留 pending 快照并等待 Worker / 下次冷启动回补，绝不能反转账单保存结果。
- 回归新增覆盖学习表失败、恢复调度失败、学习调度失败、旧商户学习表失败四条故障路径；执行 `:app:testDebugUnitTest` 与 `:app:assembleDebug` 均通过。未运行 `connected*AndroidTest`，未连接安装或写入 OPPO 数据。

## 2026-08-25 编辑分类保存与修正学习事务解耦（JVM / Release 构建通过；未覆盖安装）

- 已确认并修复根因：旧 `RoomLedgerMutationService` 将“编辑流水保存”与 `RoomCorrectionLearningWriter` 的事件、记忆、AI job 写入放进同一 Room transaction。学习链中任一 DAO 异常会回滚人工选择，造成“分类可选但点保存后不生效”。现在拆为两个原子阶段：先提交账单和用户分类；再独立提交学习写入。学习异常不再抛回编辑 UI，也不能回滚账单。
- Room 由 `26 → 27`：`expenses` 新增 `correctionLearningPending` 与原分类/来源快照。自动流水改分类时先持久化快照；独立学习事务成功后清除。若失败、未写入或进程中断，`CorrectionLearningBackfillWorker` 会立即被调度，用该快照补建准确的“原分类 → 用户分类”事件与本地近似记忆，并标为 `RECOVERED_AFTER_SAVE` / `RECOVERED_NEEDS_SEMANTIC`。这既防止学习丢失，也不伪造 AI 调用记录。
- 备份、恢复和数据库迁移均已同步该恢复状态；新增回归覆盖“学习写入故障时分类仍保存、恢复任务被请求、原分类保留”与“成功学习后清除快照”。
- 实际执行：`JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew :app:testDebugUnitTest :app:assembleRelease --no-daemon`，JVM 结果目录 0 failed XML、Release APK 已生成。未执行 `connected*AndroidTest`，未覆盖安装 OPPO、未写入真实账单或调用模型；真机验证须在南烛枫明确要求覆盖安装后进行。

## 2026-08-25 修正学习近似命中 Release 覆盖安装（OPPO / 数据保留已核验）

- 已将本轮正式签名 Release `app/build/outputs/apk/release/app-release.apk` 覆盖安装至 OPPO `3B157F009E800000`（`PKH120`），使用设备临时目录与 `pm install -r --user 0`。未卸载、未清数据、未运行 `connected*AndroidTest`；设备临时 APK 已删除。
- 安装前为 `1.0.2 / versionCode 4`，安装后为 `1.0.3 / versionCode 5`。目标与原包 v2 签名证书 SHA-256 均为 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`。
- 数据保留：安装前后 `ceDataInode=1663076`、`deDataInode=1153036` 均未变化；覆盖后明确启动一次，`stopped=false`。
- 设备回读 `base.apk` 与本地 Release 均为 `118,835,030` bytes、SHA-256 `2db371115e2d77e123451655c03d6d0a28d5b8c6dd024f1ec19dd2065760265e`。本次仅完成安装、启动与数据保留核验；未录入真实账单、未触发真实模型调用或截图学习闭环。

## 2026-08-24 AI 模型服务胶囊卡覆盖安装（OPPO / 数据保留已核验）

- 已将包含 AI 模型服务两张入口胶囊白卡的最新 Debug APK 同签名覆盖安装到 OPPO `3B157F009E800000`（`PKH120`）；采用设备临时目录 + `pm install -r --user 0`，安装成功后已移除设备临时 APK。未卸载、未清数据、未运行 `connected*AndroidTest`。
- 安装前后均为 `v1.0.2 / versionCode 4`、`DEBUGGABLE`、v2 签名证书 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`；数据 `ceDataInode=1663076`、`deDataInode=1153036`、`stopped=false` 均保持不变。
- 设备回读 `base.apk` 大小 `140,875,383` bytes，SHA-256 `d8e714829078663a0897ddad7e55ebbd382d5ea0704be96d7886ec76c15b24e6`，与本地候选逐字节一致。仅完成安装与数据保留核验，未打开 AI 页面、未写入账单或触发模型；本地回读副本已移入废纸篓。

## 2026-08-24 AI 模型服务入口卡片收敛（代码 / 定向 UI 契约 / Debug 构建通过；未新增设备验收）

- `NanfengAiSettingsScreen` 的“模型设置”“调用记录”两张入口卡不再使用独立 Material `shadowElevation=5dp` 与重边框。现完全复用设置页已验证的白卡配方：`calendarSurface`、`whiteCardShadow`、低对比 outline 和零 Material elevation；因此阴影短而柔和，边缘不再出现重黑线。
- 两卡均改为 `RoundedCornerShape(percent = 50)` 胶囊；卡片表面、描边、阴影和点击反馈使用同一形状所有者，业务入口、文案、触控范围、模型配置和调用记录逻辑不变。
- 实际执行 `JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew :app:testDebugUnitTest --tests 'com.nanzhufeng.expensecapture.ui.settings.NanfengAiSettingsPresentationContractTest' :app:assembleDebug`，通过。未执行 `connected*AndroidTest`，未覆盖安装、未写入账本或调用模型；视觉实看待下一次明确授权的设备覆盖安装。

## 2026-08-24 修正学习 Debug 覆盖安装（OPPO / 数据保留已核验）

- 已将本轮已验证的 `app/build/outputs/apk/debug/app-debug.apk` 同签名覆盖安装到 OPPO `3B157F009E800000`（`PKH120`），执行方式为推送至设备临时目录后 `pm install -r --user 0`；未卸载、未清数据、未运行 `connected*AndroidTest`，设备临时 APK 已移除。
- 安装前为 `v1.0.1 / versionCode 3`，安装后为 `v1.0.2 / versionCode 4`，`DEBUGGABLE`，包名 `com.nanzhufeng.expensecapture`；候选与现装 APK 的 v2 签名证书 SHA-256 均为 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`。
- 数据保留：安装前后 `ceDataInode=1663076`、`deDataInode=1153036`、`stopped=false`，权限状态未变。设备回读 `base.apk` 大小 `139,264,111` bytes、SHA-256 `f069d1150feae8f1757e72818a996e7c711c42e035c442a17d14f4d7214013b2`，与本地候选逐字节一致。
- 本次只完成覆盖安装与包/数据不变核验；未打开截图录入、不写入账单、不触发真实模型。修正学习真实端到端验收仍须使用隔离环境的非敏感样本。

## 2026-08-24 修正学习五层核心链路落地（JVM / Debug 构建通过；未触发真实模型、未安装设备）

- 以 [修正学习方案审阅与实施裁决.md](../修正学习方案审阅与实施裁决.md) 为约束，Room 升至 `25 → 26`：`expenses` 保存自动决策来源及应用的 rule/memory ID；新增 append-only `correction_learning_events`、可撤销 `personal_category_memories` 与 durable `learning_jobs`。编辑自动流水保存时，流水、修正事件、旧中间态折叠、记忆贡献和 AI job 在同一 Room transaction 中提交；无截图证据、第二/第三次修正、未配模型或关闭 AI 均不再静默丢失用户真实选择。
- L0 已接入实际自动截图写入路径：仅“非聚合规范商户 + 安全商品指纹”的记忆会作用于后续 `recordAutomaticEvent`，并在流水上留 `PERSONAL_MEMORY` / memory ID provenance；微信支付、支付宝、美团、淘宝、京东等聚合商户绝不因一次修正变成商户级自动覆盖。个人记忆和 AI 外发为两个独立开关；关闭本地记忆不会阻断已明确同意的 AI 归纳。
- L2/L3 已接线：事件与 job 关联，job 具备 CAS 领取、10 分钟 lease 恢复、失败退避和真实 `ai_usage_records` 关联。设置内“学习与调用记录”明确分为“修正学习记录（本地）”与“AI 调用记录（真实外发）”，未外发事件不会伪造调用。AI 输出只能生成经过本地分类、商户、关键词与来源集校验的规则；低于两条独立来源的规则为 `SHADOW`，不自动改写流水。
- L4 已实现最小反向纠错：规则记录 evidence/applied/overridden 计数、状态、禁用原因与版本；用户修改由规则自动分类的流水会回写该 rule，低证据规则立即 `DISABLED`，高证据规则降为 `SHADOW` 复审。个人偏好在核心裁决中仅位于强语义之后、模型猜测之前，避免压过组织会费等确定事实。
- 自动验证：`JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew :app:testDebugUnitTest :app:assembleDebug` 通过，`1205` tests、`0` failures、`0` errors、`1` skipped。未执行 `connected*AndroidTest`；未安装、覆盖、清理 OPPO；未发起任何真实模型请求。Debug APK 仅本地构建，尚未作为发布产物。
- 仍未宣称完整产品验收：完整备份/恢复尚未纳入新学习表，规则/记忆的用户管理页与“单笔不参与 AI 归纳”操作尚未实现；真实模型和“截图录入 → 人工改类 → 同类截图再次命中”必须在隔离环境用可外发的非敏感样本复验后，才可称端到端完成。

## 2026-08-21 v1.0.2 GitHub 正式发布完成

- 因 GitHub 已存在正式 `v1.0.1`，当前增量已按通用发布规则升级为 `1.0.2 / versionCode 4`。Draft PR #9 已合并到 `main`（提交 `16d220304c6d1ecb89f765a251b44216920c2a99`），正式 [Release v1.0.2](https://github.com/nanzhufeng/Nanfengji-Android/releases/tag/v1.0.2) 已发布。
- 从合并后 `main` 的干净检出实际执行 `JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleRelease --rerun-tasks --no-daemon`：1199 tests、0 failures、0 errors，Release lint/build 通过。正式 APK 为 `20260821_Nanfengji-Android_v1.0.2_Release.apk`，大小 `118,687,574` bytes，SHA-256 `43dc28d8ba87ce47e639bb6c30ecc008afac745f5b4148c07416143a62ab71fa`，包名 `com.nanzhufeng.expensecapture`，v2 签名证书 SHA-256 为 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`；GitHub 下载回读的大小与 SHA-256 一致。未执行 `connected*AndroidTest`，未安装/覆盖/清理 OPPO，也未触发真实模型服务。
- 发布脚本已收敛为安全正式流程：只能在与远端一致的 `main` 运行，标签必须与 `versionName` 对齐，既有 Release 立即拒绝并要求升版；脚本只创建新 Release、上传后下载回读 SHA-256/大小/标签/目标提交/资产状态，不再覆盖资产或强制移动已有标签。
- 已查明原工作区分支与 GitHub `main` 没有共同提交历史，且项目源码位于工作区 `ExpenseCaptureSystem/` 子目录、GitHub 仓库以项目根目录发布。直接 push 会错误传送 209 个提交、约 334 MiB 历史对象，并使目录层级和 PR 合并基线失真；未继续盲目重推。
- 新增 `scripts/prepare-github-draft-pr.sh`：从 GitHub `main` 创建干净临时工作树，将当前项目源码同步到正确根目录，排除 `verification/`、`artifacts/`、构建产物和私密配置；以 HTTP/1.1、`--progress` 推送并创建/更新 Draft PR。分析时可发布的代码和文档仅约 1.16 MiB；本机验收图片继续保留在工作区。
- `scripts/prepare-github-draft-pr.sh` 已实测创建 [Draft PR #9](https://github.com/nanzhufeng/Nanfengji-Android/pull/9)：基线 `main`，分支 `codex/nanfengji-v1-0-2-release-20260821-publish`，21 个文件、945 新增/359 删除，上传约 11 秒、实际传输包 30.49 KiB；随后已合并并完成正式 Release。
- GitHub CLI 的 Release 大文件 HTTP/2 上传在本机透明代理下会降至约 6 KB/s；已验证 libcurl/HTTP/1.1 可恢复稳定吞吐。`publish-github-release.sh` 已改为上传和下载回读均强制 HTTP/1.1，并已由 [PR #11](https://github.com/nanzhufeng/Nanfengji-Android/pull/11) 合并到 `main`（`4470d7197f8f79740b1a6c843ab4a885feece11a`）。正式 Release 已发布不等于 OPPO 已验收。

## 2026-08-21 ChatGPT 项目上下文与长期建议路由（文档/记忆更新待应用）

- [chatgpt-project-context.md](../chatgpt-project-context.md) 已从过期的 Windows/Debug 历史说明重写为当前项目理解入口：明确源码/交接优先级、产品定位、核心所有者、修正学习闭环、OPPO 安全门禁、验证等级、真实服务缺口和建议方式。它只保存稳定理解与文档路由；版本、哈希、设备状态、测试数和下一任务仍只看本交接顶部。
- 已按南烛枫明确授权写入一份个人长期记忆更新说明，沉淀“建议先读当前项目事实、分层陈述证据、一个最小可验收增量、真实设备隔离”的跨项目工作方式。记忆系统状态为“待应用”，所以当前对话可引用该说明，但不得宣称 `MEMORY.md` / 摘要已经完成合并。
- 本项只改项目说明文档与记忆更新说明；未改生产代码，未运行 App 构建、测试、模拟器、OPPO 或外部模型调用。

## 2026-08-24 修正学习产品合同复核（文档；未改生产代码）

- 新增 [南枫记完整开发档案.md](../南枫记完整开发档案.md)，供 Claude 或后续开发者接手。源码复核结论：当前实现确实具备“首次、关联截图证据仍存在的自动分类修正 → 模型归纳 → 规则应用”的窄链，但不满足“编辑流水保存的真实分类选择都必须可追溯学习并改善后续截图录入”的产品合同。
- 根因不是简单漏写调用历史：第二次修正、缺少 imported evidence、学习关闭/同意时间截断等情况会静默不建样本；没有实际 HTTP 请求时 `ai_usage_records` 正确地不会产生伪调用行。改造必须引入事务性 learning event/outbox、可见阻塞状态、与真实调用的关联、规则 provenance 和反向纠错，不能仅扩大调用记录 UI。
- 本项仅新增文档并核对源码；未运行构建、测试、模拟器、OPPO 或真实模型服务。

## 2026-08-24 修正学习五层方案裁决（文档；未改生产代码）

- 已审阅用户提供的漏洞清单与五层方案，完整裁决见 [修正学习方案审阅与实施裁决.md](../修正学习方案审阅与实施裁决.md)。L0 本地记忆、事务事件/outbox、逐笔状态与真实调用关联、AI 受约束泛化、规则 provenance/反向纠错均为后续实现的绑定合同。
- 两项安全修订同样是绑定合同：首次修正必须立即被本地记住，但不得以单一聚合商户一次修正全局改写；多次编辑保留 append-only 审计但本地聚合只使用当前有效最终修正，不能累计中间态。真实调用要可恢复幂等，不能伪称网络请求 exactly-once。
- 实施从“数据基础 + L0”开始，而非先补 UI；在同一 Room transaction 中写流水、事件、有效贡献和 provenance 后，才可发布第一个离线即时生效增量。未运行构建、测试、模拟器、OPPO 或真实模型服务。

## 2026-08-21 修正学习闭环与可诊断状态（JVM / Release / OPPO 覆盖通过；未触发真实模型）

- 修正学习协调器现由稳定源码唯一持有：真实模型请求会写入既有“调用记录”，成功显示“修正学习”，失败保留安全错误类别；模型返回但未生成可用规则会显示“未生成规则”，不伪造成成功。
- 未发起模型请求的事实不再伪装成调用记录：修正学习设置内新增“功能审阅”状态，明确显示关闭、未配置可用模型、等待合格的自动截图首次分类修正、处理中、已生成规则、样本保留或网络重试。状态只保存诊断与规则数，不保存账单、样本、模型原文或密钥。
- 模型无可用提案时，待学习修正保留为 `PENDING`，不会再被静默标记为 `ANALYZED`；只有实际生成规则所引用的修正才标记完成。下一笔修正会携带保留样本再次归纳。运行时规则仍只覆盖后续自动录入，要求规范商户和商品语义唯一命中，手工/CSV/XLSX 不会被静默覆盖。
- `RoomLedgerMutationServiceTest` 锁定首个自动截图账单的分类修正会调用学习记录器、持久化截图证据关联并调度学习；同一测试还锁定已学习规则在真正的 `recordAutomaticEvent` 截图录入路径生效。`LedgerLearningCoordinatorTest` 锁定“样本 → 模型规则 → 调用记录 → 下一笔自动录入命中”、无规则保留、未配置模型不伪造调用记录；隐私与 AI 设置展示契约同步回归。
- 实际执行 `JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew :app:testDebugUnitTest :app:lintRelease --rerun-tasks --no-daemon` 通过（1198 tests、0 failures、0 errors，Release lint 通过），并在不重打正式产物的前提下复核 `:app:assembleRelease` 通过；未执行任何 `connected*AndroidTest`，未读写账本、未触发外部模型。Release `app/build/outputs/apk/release/app-release.apk`（1.0.1 / versionCode 3）v2 签名证书 SHA-256 为 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`，候选与 OPPO `PKH120` 实际 `base.apk` SHA-256 同为 `18e4747475fe12761f80be4eb131f045e4c26b796819bf7df974ecce5473537b`；已用 `pm install -r --user 0` 同签名覆盖，安装前后 `ceDataInode=1663076`、`stopped=false`，已启动主界面并移除设备临时安装包。未卸载、未清数据、未修改账本或配置。正式增量审计已更新至 [app-development-experience-audit.md](../app-development-experience-audit.md)。真实验收仍需在隔离环境以可外发的非敏感截图完成“首次自动录入 → 人工改分类 → 规则生成 → 同类再次自动录入”。

## 2026-08-20 显示偏好扁平验证、完整显示关闭与皮肤卡边缘（Debug / OPPO 已覆盖）

- 高级入口和页面统一使用中性名称“显示偏好”，没有“私密”或“隐藏”等直白文案；页面标题通过状态栏安全区，设置页不再保留小字提示。默认状态只显示“打开完整显示”入口；它会请求验证后才显示完整账单。完整显示时，在页面标题下方显示独立、满宽的“关闭完整显示”按钮；它唯一职责是恢复默认显示。
- 系统指纹／锁屏凭据与 Google Authenticator 现在是两条独立的解锁路径：已配置动态码后，验证弹层会让用户任选其一，任一验证成功均可显示全部，不存在长期切换或相互依赖。Google Authenticator 直接位于显示偏好页，可直接配置或更换，不要求先进入完整视图；已删除无业务意义的“系统验证”中间页；TOTP 种子仅以 Android Keystore 加密后保存在本机。
- Google Authenticator 配置弹层把二维码放在居中主视觉位，密钥置于独立只读输入框并提供“复制”，动态码明确为当前 6 位码。二维码链接经过 JVM 可验证的 UTF-8 编码，新增配置链接契约测试。
- Google Authenticator 的当前 6 位动态码输入框改为全宽单行，空态提示、输入内容与光标均居中显示，并以较高数字层级突出码值；`GoogleAuthenticatorSetupDialogContractTest` 锁定居中、单行和宽度约束。
- 显示偏好默认只有页面中央的“打开完整显示”主操作，已删除独立的 Google Authenticator 第二入口；已设置时保留“系统验证／Google Authenticator”二选一入口，选择后者显示原有小验证窗，六码内容居中。尚未设置时，这一个主操作直接进入二维码／密钥首次配置；首次确认成功后，后续回到二选一入口与小验证窗。`PrivateLedgerTotpPromptContractTest` 锁定该路径。
- 图一小验证窗已删除标题下方说明小字；居中输入框的唯一提示为“请输入6位动态码”。
- 设置顶部皮肤预览卡已移除浅色描边，改为同圆角短阴影；图片边缘不再出现白线，未改动皮肤资产或选择逻辑。
- 编辑／记一笔右上角的“从列表移除”确认弹窗已删除“这不会删除账单。”说明小字，只保留标题和“移除／取消”操作；菜单动作名不变。确认“移除”或直接点“恢复到列表”都会立即走保存链路并返回列表，不能再只改编辑草稿而要求用户二次点保存；`ExpenseEditRemoveFromListContractTest` 锁定两条即时持久化路径。
- 指纹／锁屏和 Google Authenticator 任一成功后，完整显示会话最长为 30 分钟；到期、应用退后台或点“关闭完整显示”都会立即恢复默认显示。`PrivateLedgerAccessControllerTest` 锁定 30 分钟常量，避免回归。
- 实际执行 `:app:testDebugUnitTest :app:assembleDebug --no-daemon`：1192 tests、0 failures、0 errors、1 skipped。Debug APK SHA-256 `b28f7d9eef20e6ba3964ca5e702949ecc3946b598ad29e03b690ce3e2120bad3`，v2 签名证书 SHA-256 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`；已用 `pm install -r --user 0` 同签名覆盖 OPPO `3B157F009E800000`，设备 `base.apk` 哈希一致、`ceDataInode=1663076`、`stopped=false`。未录入账单、未配置动态码、未触发模型调用。

## 2026-08-16 GitHub v1.0.0 发布完成（源码与唯一正式 APK 已远端回读）

- 脱敏源码快照已推送到 GitHub `main`；Release 标签 `v1.0.0` 与其指向同一提交。Release 只保留 `20260816_Nanfengji-Android_v1.0.0_Release.apk`，旧的签名、哈希和说明附件已在 APK 上传并验证后清理。
- 本地冻结候选与从 GitHub Release 下载的 APK 均为 118,097,746 bytes，SHA-256 同为 `2a89496ac42b20c5daaf30d5799f46c896df88a1674363e4a0006e685677b43d`；未重新构建、重签名或替换产物。
- 自动门禁已通过：`:app:testDebugUnitTest`、`:app:lintRelease`、`:app:assembleRelease`。本轮 OPPO `PKH120` 未在线，故该 2026-08-16 同字节候选未新增实机覆盖证据；此前同一 SHA-256 候选的 OPPO 数据保留覆盖证据仍保留，但不代替本轮在线状态验收。

## 2026-08-14 AI 截图录入超时与 OpenRouter 403 根治（Release / OPPO 已覆盖，真实服务待一张非敏感截图复验）

- 已确认当前 `qwen3.7-plus`、`deepseek-v4-pro`、`openai/gpt-5.6-terra` 及三家固定兼容端点仍在官方目录；失败不是模型名整体过期。千问 3.7 Plus 与 DeepSeek V4 Pro 默认启用思考，而旧适配器未显式关闭，非流式请求又统一使用 12 秒读取超时，因此调用记录稳定出现 `timeout`。OpenRouter 的 403 属权限、模型白名单、Guardrail 或内容过滤类别，但旧代码丢弃服务端错误分类，只留下无行动价值的 `HTTP 403`。
- `OpenAiCompatibleScreenshotAiProvider` 现统一为结构化短任务关闭思考：千问发送 `enable_thinking=false`，DeepSeek 发送 `thinking.type=disabled`，OpenRouter 发送 `reasoning.effort=none`；连接 / 读取预算改为 8 / 30 秒，连接始终在 `finally` 释放，OpenRouter 标题头改用 ASCII 安全值。截图与修正学习共用同一策略，不改变 API Key、模型选择、截图准入、最终裁决或账本写入。
- HTTP 与网络失败现结构化区分：无效 Key、余额不足、模型不可用、权限 / Guardrail、服务端超时、限流、5xx、DNS、连接、TLS 和本地 30 秒超时分别给出中文可执行提示；只读取错误类别，不保存可能回显 OCR 或敏感内容的原始响应。调用记录新增真实耗时。分析身份升级为 `screenshot-transaction-v5-non-thinking-transport`，让旧身份已达两次上限的失败截图能按新传输策略重新尝试。
- 新增 `OpenAiCompatibleScreenshotAiProviderTest` 覆盖三家关闭思考参数、统一策略接线、30 秒预算、OpenRouter 权限 / Guardrail 脱敏分类、限流和本地超时。全量 `:app:testDebugUnitTest :app:assembleRelease` 通过：1182 tests、0 failures、0 errors、1 skipped。期间发现 `ReleaseDeliveryContractTest` 仍要求已废弃的 `SHA256SUMS.txt` Release 附件，已按当前“Release 只留正式 APK、下载回读后本地核对 SHA-256”规则修正测试；未修改或执行发布脚本。
- 当前正式 APK 为 `app/build/outputs/apk/nanfeng/20260814_南枫记-Android_v1.0.0_正式版.apk`，118,097,746 bytes，SHA-256 `2a89496ac42b20c5daaf30d5799f46c896df88a1674363e4a0006e685677b43d`，签名证书 SHA-256 `0f89…fdf3`。已同签名覆盖 OPPO `PKH120`，安装前后 `ceDataInode=1663076`，设备回拉 `base.apk` 哈希一致，`stopped=false` 且主进程已启动；未卸载、未清数据、未触发模型、未写真实账本。
- 尚未达到的唯一门槛是真实服务复验：需由南烛枫在已安装版本上使用一张允许外发的非敏感交易截图，确认千问不再超时；若自动回退到 OpenRouter，新调用记录将明确显示 403 的权限 / Guardrail 类别，再按对应控制台设置处理。没有这一步不得宣称三家真实服务全部成功。

## 2026-08-14 AI 全局模型选择与任务路由（JVM / Release 已通过，真实服务待验）

- 模型设置已从“服务商模型 + 截图主/备/备 + 修正学习服务”三套选择收敛为唯一的“模型选择”。可选项为自动、OpenAI GPT-5.6 Terra、DeepSeek V4 Pro、千问 Qwen 3.7 Max、千问 Qwen 3.7 Plus；每项在选择面第二行说明其对南枫记截图录入、中文消费语义、修正学习或疑难核对的适用场景。已移除第三方 `openrouter/auto`、Flash、Claude 等没有当前业务价值的入口。
- 自动路由为本机规则：截图录入依次为千问 Plus → Terra（DeepSeek 不支持图片，不再进入截图自动路由）；修正学习依次为千问 Max → DeepSeek Pro → Terra。只会串行使用已启用且已有本机 Key 的服务；具体模型手选后会同时覆盖两条路径且不做隐式回退。各服务的启用状态和 Key 留在“服务密钥”折叠项中，不再承担模型选择职责。
- 模型设置弹窗已删除除“修正学习”外的所有小字；修正学习下唯一的说明改为分行展示“截图录入：千问 Plus → Terra”及修正学习 1. 千问 Max、2. DeepSeek Pro、3. Terra 的优缺点。模型选择与服务密钥均只保留标题/名称，模型弹层也只展示模型名。
- 服务密钥三项已恢复“已启用 · 已保存密钥／未启用或尚未保存密钥”状态小字。修正学习开关独立呈现；原路由提示移到其下方单独的“自动选择规则”卡，完整说明截图自动路由、修正学习的 1/2/3 推荐和手动模型同时覆盖两类任务的规则。
- 独立截图进程经私有 `ContentProvider` 读取同一份全局选择；旧版保存过截图主模型的安装会迁移为对应的手选模型，新安装默认自动。API Key 仍经 Android Keystore 加密，未写入数据库、备份、调用记录或日志。
- 自动截图路由定向测试、模型设置展示契约与 `:app:assembleRelease` 通过。当前 `20260814_南枫记-Android_v1.0.0_正式版.apk` SHA-256 为 `66f259a4b50f9c8e7afaf30eea65d1c6eb87f90968288e94131f9fb018b8cd6a`，v2 签名证书 SHA-256 为 `0f89…fdf3`。已同签名覆盖 OPPO `PKH120`，安装前后 `ceDataInode=1663076`、`stopped=false`，设备实际 `base.apk` 哈希一致；未改真实账本、未发生真实模型外发。后续真实验证需在用户确认的非敏感截图上分别覆盖自动截图、手选模型和修正学习，不能以构建结果代替服务成功。
- GitHub Release 附件今后只保留已核验的正式 APK；源码通过 `main` 的脱敏快照交付，SHA-256、签名、发布说明和完整开发包只保留本地核验或归档，不再作为 Release 附件。

## 2026-08-12 AI 选择面统一与经验沉淀（构建/覆盖完成，视觉复验待补）

- AI 模型预设与“截图录入模型”不再使用两套底层菜单：`NanfengWhiteSelectionPopup` 是当前设置页的唯一选择面承载，拥有白色内容面、圆角、外点关闭、阴影缓冲和滚动上限。浅色 App 内容面固定纯白；灰色只属于外部 scrim。短 DeepSeek / 千问列表按内容收紧并从触发框下方悬浮，长 OpenRouter 列表居中限高滚动。
- 已修复直连 DeepSeek / 千问模型名未带聚合渠道斜杠时误落入金色兜底的问题；当前蓝卡深蓝字、紫卡深紫字的回归由 `NanfengAiSettingsPresentationContractTest` 覆盖。该测试同时禁止重新引入 `DropdownMenu` / `DropdownMenuItem` 作为第二套 AI 选择面。
- `:app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.ui.settings.NanfengAiSettingsPresentationContractTest` 与 `:app:assembleRelease` 已通过。`20260812_南枫记-Android_v1.0.0_正式版.apk` 与 OPPO `PKH120` `base.apk` SHA-256 均为 `8ae6952d8871bdb8ac8206d09fa415d44c7700249b40348e6c29f91d4400a76b`；覆盖前后 `ceDataInode=1663076`、`stopped=false`。未卸载、未清数据、未保存设置、未调用真实模型服务。
- 最新共享选择面尚缺 OPPO 同视口实看截图：分别打开 DeepSeek、千问短列表和 OpenRouter 长列表，确认锚点、白底、阴影自然淡出、色差和外点关闭。完成前不得报“视觉完成”。完整审计见 [AI 模型服务与选择面经验审计](../ai-model-service-experience-audit-20260812.md)。

## 2026-08-12 截图模型主备顺序（Release 与 OPPO 实看已验证）

- 截图录入的模型顺序现由 `ScreenshotAiProviderRouting` / `SecureScreenshotAiSettings` 唯一持有，默认保持 OpenRouter → DeepSeek → 千问。模型设置新增“截图录入模型”区，可交换主模型、备用模型 1、备用模型 2；保存后独立截图进程通过应用私有配置桥读取同一顺序，不再从服务商预设列表隐式决定优先级。
- 交易页只按已保存顺序串行尝试已启用且有 Key 的服务；未启用、未填 Key、失败、超时、无有效字段或重试上限都会继续下一位，首个可用候选即停止。没有模型投票、三路并行或按费用自动路由。修正学习仍只使用用户明确选定的单一服务，不受截图顺序影响。
- 定向与全量 `:app:testDebugUnitTest`、`:app:assembleRelease` 均通过（1175 tests、0 failures、0 errors）。Release 已同签名数据保留覆盖 OPPO `PKH120`，安装前后 `ceDataInode=1663076`、`stopped=false`；已实看模型设置中的新顺序控件，未保存模型设置、未改账本、未调用真实模型服务。
- 修正学习的服务单选项已修复为点击后立即刷新选中态：此前实际选择会写入本机，但弹层没有订阅该选择，导致用户误以为“千问 / DeepSeek / OpenRouter”不可点击。当前弹层以局部可见状态即时反馈，并沿用原有本机保存逻辑；定向 UI 合同测试与 Release 构建通过，最终包 SHA-256 `a3a9e9796b1bf172e3b98373592609e12433574f6c14c38f797fb434fbf2d615` 已同签名覆盖 OPPO，`ceDataInode=1663076`，未改变现有模型选择或账本。

## 2026-08-11 自动录入修正学习（JVM 与 Debug 构建已验证）

- 数据安全：修正学习默认关闭；每次开启只处理开启时刻之后的新修正，历史待处理记录会在本机标为不具备外发同意。学习服务由用户在多个已启用模型中明确选择；仅有一个服务时才自动采用它，避免多个第三方之间的隐式路由。外发内容允许商户名称与已过滤商品语义，不含姓名、地址、截图、订单号、金额、日期、完整备注、账号、Cookie、Token 或 API Key；本地学习规则可随“清除学习数据”一并清除。
- 自动截图流水首次在编辑页或快捷分类中保存人工修改时，现会在本机记录“自动值 → 人工值”、关联截图证据 ID、最小化商户 / 商品语义及字段差异；不记录逐字编辑过程，不上传原始截图、订单号、金额、日期、完整备注或账号信息。金额、时间、来源的修改只作为识别质量观察，不参与自动改写。
- 设置 → 南枫 AI 新增默认关闭的“修正学习”。启用且已有用户选择的模型后，WorkManager 批量提交脱敏分类差异；商户名称可外发，用户备注永不外发，OCR 中含姓名、联系人、地址、手机号、账号或订单标记的行会被丢弃。模型只能给出带来源修正 ID、商户与商品关键词的窄规则。本地只接受当前分类目录、同商户、关键词全部来自样本、且与人工最终分类一致的提案；规则可清除，模型失败或离线不影响记账。
- 已移除原先“只按商户累计偏好就覆盖分类”的自动应用路径。后续自动截图必须同时匹配个人规则的规范商户与商品语义；多条规则冲突时保持原裁决，走既有可编辑链路。会员分类中，明确的 `API / Token / 模型调用` 与其他大模型消费归 `AI`；`ChatGPT`、`Claude` 会员订阅仍自动命中各自既有分类；只有 `OpenRouter` 新增为独立二级分类。
- Android Studio JBR 下已通过 `:app:testDebugUnitTest :app:assembleDebug`。本轮同步修复手机号认证增量的穷尽状态、后台 Worker 等待态和绑定弹窗参数，并补齐新增截图证据 DAO 查询的 3 个测试桩；截图 OpenRouter 草稿、会员目录与模型/API 分流回归均通过。尚未进行模拟器、OPPO、真实短信或真实模型服务验收，也未发生任何外部模型上传。
- 安全复查后已新增学习隐私与网络收敛：`LedgerLearningPrivacyContractTest` 覆盖姓名/地址/联系方式过滤与 HTTPS 地址限制；AI 请求禁止自动重定向，并将响应体上限固定为 512 KiB。该修复已通过定向 JVM 契约；尚未用真实第三方模型服务验证。
- 设置入口已统一为“AI 模型服务”：首页只保留“模型设置”与“调用记录”两张入口卡；模型设置按南枫默认服务商顺序提供 OpenRouter、DeepSeek、千问及对应用途预设，固定官方 OpenAI 兼容端点，普通界面不再提供自定义模型、接口地址或余额接口。默认仅发送 OCR 文字；API Key 继续由 Android Keystore 加密并只保存在本机。修正学习保持原有功能、隐私边界和服务选择，只移动到“模型设置”内。全量 `:app:testDebugUnitTest :app:assembleDebug` 已通过；尚未进行模拟器、真机或真实模型服务验收。
- 上述 AI 模型服务 Release 已同签名覆盖 OPPO `PKH120`：候选与设备实际 `base.apk` 的 SHA-256 同为 `58a0103f5aac14bf916108759593a67a20f0c2c6c304f7c20ec7d4c287e545c3`，签名证书 SHA-256 为 `0f89…fdf3`；安装后 `ceDataInode=1663076`、`stopped=false`。设备临时安装包已移除；本次只启动 App 核对覆盖与数据保留，未调用真实模型服务，也未完成设置页交互或截图识别的真机验收。
- 后续已按南烛枫指示将该设置整段替换为南枫八字同源实现，而非沿用南枫记旧的配置行：服务菜单、总配置弹窗、OpenRouter / DeepSeek / 千问三段选择、白色模型下拉、品牌色条预设、密钥显隐与调用记录弹窗均按八字结构复刻；修正学习仅作为原有业务区嵌入总配置弹窗，功能与隐私合同不变。新的 Release 已再次同签名覆盖 OPPO `PKH120`；候选与设备 `base.apk` SHA-256 同为 `5029009d818052da663e28d099c96dc2a6377ddcc255f395b39142d8b842ca25`，`ceDataInode=1663076`、`stopped=false`。已在真机打开服务菜单、模型设置与 OpenRouter 全量模型下拉；未保存配置、未改账本、未调用真实模型服务。
- “AI 模型服务”入口页已按南烛枫确认的居中参考图调整：保留标准返回栏，两张白色入口卡在标题栏与底部导航之间的可用内容区垂直居中；“模型设置”总配置弹窗、模型选择下拉及修正学习保持上述南枫八字同源实现不变。Release 已同签名覆盖 OPPO `PKH120`，候选与设备 `base.apk` SHA-256 同为 `16990550754ec7acc3d41ac4a5b3a036843099bc6bbd805855ae29c19fc619bc`，签名证书 SHA-256 为 `0f89…fdf3`，`ceDataInode=1663076`。已在真机实看入口页居中布局；未保存配置、未改账本、未调用真实模型服务。
- 设置首页已按南烛枫最终确认的层级调整为：皮肤第一；其后是分组“南枫云”中的“Google 账号与同步”，再后是分组“AI 服务”中的“AI 模型服务”。账号与模型服务不再分别混在“数据”与“高级”中；两项仍复用原有导航回调，未改账号、同步、模型配置或修正学习的业务逻辑。Release 已同签名覆盖 OPPO `PKH120`，候选与设备 `base.apk` SHA-256 同为 `276c1d9a372650cb9975b6c403768b03d9ce78cfd75a64073d0c9e22232fd3ac`，签名证书 SHA-256 为 `0f89…fdf3`，`ceDataInode=1663076`；未保存配置、未改账本、未调用真实模型服务。
- 南枫账号页的同步卡已删除没有业务意义的“版本 N”尾标，只保留同步标题、上次同步时间、状态与手动同步操作；不改变云端版本、冲突处理或同步协议。Release 已同签名覆盖 OPPO `PKH120`，候选与设备 `base.apk` SHA-256 同为 `41c6994e52d7372dfb753ac3a1a139aa33476ed7595429ddff3d789b97448df6`，签名证书 SHA-256 为 `0f89…fdf3`，`ceDataInode=1663076`；设备当前可访问文本未发现“版本 N”标签，未保存配置、未改账本、未触发同步。
- GitHub 交付前已修复两项全量测试门禁：AI 模型设置与调用记录弹层接入共享遮罩协议，模型品牌色收敛到共享颜色令牌；全量 `:app:testDebugUnitTest :app:assembleRelease` 通过（1172 tests、0 failures、1 skipped）。最终 Release 已同签名覆盖 OPPO `PKH120`，候选与设备 `base.apk` SHA-256 同为 `82fdfe418e6c2d8f6c983b501f6c5e290700bdf15036d0a7d4e2fd921cb14556`，大小 `118,081,362` bytes，签名证书 SHA-256 为 `0f89…fdf3`，`ceDataInode=1663076`；设备临时安装包已移除，未改账本或配置。
- OPPO `PKH120` 已完成当前 Release 的同签名数据保留覆盖安装：安装前后版本均为 `1.0.0 (versionCode 2)`、签名证书 SHA-256 均为 `0f89…fdf3`、`ceDataInode` 均为 `1663076`、`stopped=false`。候选与设备实际 `base.apk` 的 SHA-256 同为 `79cd0766fa0c0c5cc919e5b2b1d051582ffa02a9baa4778a5692444dc50de0d2`，设备临时安装包已移除；本次只启动 App 确认覆盖与数据保留，未做短信、模型或截图完整功能链路验收。
- 安全修复后的 Release 已再次同签名覆盖 OPPO `PKH120`：候选与设备实际 `base.apk` 的 SHA-256 同为 `6bb1e7a887b4e43001836479736851f60a4297a476d362922ba6adb97a4bdcda`；签名证书仍为 `0f89…fdf3`，安装后 `ceDataInode=1663076`、`stopped=false`。设备临时安装包已移除；本次同样只启动 App 核对覆盖与数据保留，未发生真实模型外发，也未验收短信或截图完整链路。

## 2026-08-11 App 开发经验正式沉淀（当前事实）

- 已将 [正式经验审计](../app-development-experience-audit.md) 的唯一最终基准更新为 8 月 11 日正式 APK、OPPO 同签名数据保留覆盖和 GitHub `v1.0.0` 远端资产。旧 APK、设计对比图、失败实验及早期统计均明确排除；远端资产本轮只做名称与大小复核，历史 SHA-256 下载核验保留为冻结记录。
- 当前本地分支的手机号认证增量（10 个已修改受跟踪文件、1 个未跟踪契约测试）仍未在本机编译、模拟器、OPPO 或真实短信服务中验证。它保持默认关闭，不进入正式版本、交付或完成声明；后续需依次完成短信供应商 / 成本边界、构建、隔离模拟器、真实账号和 OPPO 验收。
- 本轮只更新审计、项目参考、决策与共享沉淀规则；未改生产功能、未安装 APK、未操作真实账号或账本。审计结构、链接、占位符和疑似秘密扫描已通过。

## 2026-08-11 截图录入直接完成（当前事实）

- 对单笔、字段完整且裁决为可写入的截图，现直接沿用既有去重与账本写入路径完成录入；不再先创建“自动入账草稿”、倒计时或“修改/暂不入账”界面。商户、金额、分类或交易状态不确定时，仍会保留证据并进入真正的“待核对”，不静默写入。
- 成功终态统一为“南枫记录入成功”，显示 2 秒后自动消失；处理中最短可见时长仍为 1.2 秒，避免状态闪烁。重复流水继续显示为未重复录入，不误报成功。
- 专项 JVM 回归 `ScreenshotEvidenceCoordinatorTest`（70 项）及 `RoomCaptureReviewRepositoryTest`（4 项）均为 0 failures、0 errors；`lintRelease` 为 0 errors（80 条既有警告），`assembleRelease` 通过。正式 APK 为 `app/build/outputs/apk/nanfeng/20260811_南枫记-Android_v1.0.0_正式版.apk`，117,917,522 字节，SHA-256 `0b39d84e5e1727536108bf131d37a7d9b2027e652463924934041e776172ebde`，签名 SHA-256 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`。已同签名覆盖安装并启动 OPPO，`ceDataInode=1663076`、`stopped=false`，未清数据；没有为验证而录入或改写真实账本。
- GitHub PR #6 已合并至 `main`。`v1.0.0` 的 `20260810_Nanfengji-Android_v1.0.0_Release.apk` 已替换为上述 117,917,522 字节正式包，并已从 GitHub 重新下载，以 `SHA256SUMS.txt` 校验通过。

## 2026-08-10 Google 账号真实头像、账号切换与安全退出（当前事实）

- 设置入口已改为“Google 账号”。登录态页面读取 Google 已验证资料中的显示名和头像地址，显示账号头像、姓名与邮箱；“切换 Google 账号”通过 Credential Manager 清除候选记忆后重新选择。新账号不会直接接管本机账本，必须先选择“保留本机并更新新账号”或“用新账号云端数据覆盖本机”；后者仅在目标云端有数据时启用，并仍须恢复码解锁和校验。
- Google 头像直连在 OPPO 当前网络下 30 秒仍会超时，已部署 Supabase Edge Function `google-avatar` 作为受限代理。函数必须带当前登录 JWT、再次以 Supabase Auth 验证用户，只允许 `googleusercontent.com` 的 HTTPS 子域、限制三次同域跳转和 2 MB 图像上限，不写入 Storage 或数据库；匿名探测实际返回 401。OPPO 重新进入页面后已显示真实 Google 头像，未再显示字母占位。
- 退出 Google 账号不再默认清本机数据。首层确认框将“仅退出，保留本机数据”与红色警示的“退出并清空本地数据”固定并排；清空路径仍有第二次确认，且只会在云端会话确实退出后清除本机账本、学习、自定义分类、导入报告和订阅。OPPO 实看后点击“取消”返回，账号、头像、云端版本与本机数据保持。
- 完整门禁：JVM `1159` 项，0 failures、0 errors、1 条件跳过；`lintRelease`、`assembleRelease` 均通过。当前正式 APK 为 `app/build/outputs/apk/nanfeng/20260810_南枫记-Android_v1.0.0_正式版.apk`，`117,933,906` 字节，SHA-256 `93102b0454ad91b1fffef01ec4cd0f3dbd4509433a933fba5aa017c88e60063e`，签名 SHA-256 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`。同签名覆盖 OPPO 前后 `ceDataInode=1663076`；未卸载、未清数据、未退出真实账号。
- Google 头像现在优先读取应用私有的、按头像 URL SHA-256 隔离的磁盘缓存；首次/刷新仍走受 JWT 保护的 `google-avatar` 代理，代理暂时失败时保留上次已验证图片，不再回退为字母占位。直连仅作短 8 秒兜底，不再以 30 秒超时拖慢页面。当前 OPPO 已同签名覆盖安装并在 Google 账号页实际显示图片头像；安装前后 `ceDataInode=1663076`，未退出账号或清数据。
- 该稳定性修复已通过设置页合同测试与 Release 构建，GitHub PR #4 已合并到 `main`。`v1.0.0` 正式 Release 的 `20260810_Nanfengji-Android_v1.0.0_Release.apk` 已替换为 117,933,906 字节，SHA-256 `95a80f352de3acfd6d5d7b3b939b729d3e50f4202bdd0fdfb53274fff63ab85c`，并已从 GitHub 重新下载校验。

## 2026-08-10 南枫云 Google 默认登录与免费云部署（当前事实）

- 南枫账号唯一身份所有者为 Supabase Auth：Android 默认使用 Credential Manager 的“使用 Google 账号登录”，邮箱密码折叠为备用入口，不使用 ChatGPT 账号。Google ID Token 带随机 nonce，仅提交给 Supabase 验证，不进入本地持久化、日志或仓库。
- 结构化账本继续以本机 Room 为真值；云端只保存 AES-GCM 端到端加密快照、账号密钥封装和原子递增版本。Google 首次登录生成一次性恢复码；新设备即使通过 Google 身份验证仍需恢复码解锁，Supabase 和 Google 均不能读取账本明文。原始截图、附件、AI Key 和系统权限不上传。
- `supabase/migrations/202608090001_nanfeng_cloud_foundation.sql` 已部署到 Supabase 免费项目 `NanFengCloud`（新加坡区）。云端只读核验确认 `nanfeng_account_keys`、`nanfeng_sync_documents` 和 `nanfeng_commit_sync_document` 均存在，两张表的 RLS 均为启用；匿名零权限、按 `auth.uid()` 隔离和带 advisory lock 的乐观版本提交 RPC 已生效。应用侧已实现注册/登录、恢复码、Keystore 凭据、手动及周期同步、上传回读哈希、远端预览、合并/替换和双端冲突停写。
- Google 原生接入使用 `androidx.credentials` 1.5.0 与 `googleid` 1.1.1，以兼容当前已接受的 AGP 8.5.2；Google Web Client ID、Supabase URL 和 Publishable Key 均只从本机 `local.properties` 注入公开客户端配置。不得把 Google Client Secret 或 Supabase service_role 写入客户端。
- Google Cloud 免费项目 `NanFengCloud`（项目 ID `nanfeng-cloud`）已建立，未启用付费试用。OAuth 品牌为“南枫云”、外部受众保持 Testing；Web OAuth 客户端登记 Supabase 回调，Android OAuth 客户端登记包名 `com.nanzhufeng.expensecapture` 与稳定发布签名 SHA-1。首次在 OPPO 选择 Google 账号后静默返回的根因是缺少 Android OAuth 客户端；补齐并等待配置传播后，Google ID Token 交换、Supabase 会话建立和一次性恢复码展示均在 OPPO 真机成功。Google Client Secret 只提交给 Supabase，未写入客户端、仓库或日志；Supabase Google Provider 的 nonce 检查保持启用，不允许无邮箱账号。
- 南烛枫已在 OPPO 保存一次性恢复码并点击确认；恢复码不写入项目文档、日志或云端明文。恢复码卡片的“复制恢复码”现在提供明确完成态：按钮改为“已复制恢复码”，并显示已复制到系统剪贴板、需要粘贴确认的提示；新增 UI 合同防止再次退化为无反馈复制。
- OPPO 已使用当前真实 Room 账本执行一次“立即同步”。页面依次显示端到端加密上传、回读校验完成和“云端版本 1”；Supabase 只读元数据核验为 1 个 Auth 用户、1 条账号密钥、1 条 `nanfengji.android / structured-state` 同步文档，修订号与 schema 版本均为 1，加密载荷 `1,162,019` 字节，编码长度 `1,549,359`，密文 SHA-256 字段形态有效。未读取或输出密文、账本明文、账号地址或恢复码。
- 自动同步现在由 `NanfengCloudSyncCoordinator` 保持唯一裁决：进入加密结构化快照的 9 张 Room 表，以及可迁移的截图授权意愿、通知来源设置和订阅编辑草稿发生变化后，共用一个有网约束的 30 秒合并任务；连续变化不会取消正在执行的同步，原有 12 小时周期任务继续兜底。主进程每次恢复已登录会话时还会补一次同步，以承接仅由独立截图进程写入、主进程当时未存活的变化。首次账号在用户确认已保存恢复码后立即建立云版本；旧账号在新空设备验证恢复码后自动下载、解密、校验并恢复。目标非空或双端变化仍停在预览、合并或替换确认，禁止静默覆盖。
- Android 10 兼容门禁发现并修复两处 API 33 才可用的 `InputStream.readNBytes`：现统一使用有上限、清理中间缓冲区的读取器，并增加 4 项边界测试。自动同步另增加调度、存储信号、空设备自动恢复和非空停写合同；最终 JVM 1154 项，0 失败、0 错误、1 条件跳过，Release Lint、`assembleRelease` 与 UI 基线 19/19 通过。最终正式 APK 为 `95,117,622` 字节，SHA-256 `0279185e6cfcccce57b532556f19b87817cd6a7df8266b82ef88efd0ecf18f93`。
- 最终 Release 已经签名一致门禁后覆盖安装到 OPPO；安装前后 `ceDataInode=1663076`，没有清数据、卸载、退出账号或改写真实账目。设备回读 APK SHA-256 与本地最终 Release 完全一致；启动后 30 秒自动任务实际将页面状态更新为“本机与云端数据一致”，Google 会话、云端版本 1 和原同步时间保持，未产生重复云版本。这里证明自动任务和真实账号/服务链可运行，但没有为制造事件而修改真实账目；第二台设备恢复、真实账目变更触发、双端并发冲突、12 小时周期到达和 Google OAuth 正式发布仍须分别验收。OAuth 仍处于 Testing，仅允许已登记测试用户。
- 本轮本地 checkpoint 为 `04b0ad1628dec1dd80751b21f4ea224550c51899`；私有 GitHub 仓库 `nanzhufeng/Nanfengji-Android` 的功能源码提交为 `8cce989817ac3131d34a79137f73396d5eb57273`，最终源码以远端 `main` ref 为准。远端源码树已排除本机配置、签名、数据库、真实账本/账号材料和构建目录；README 的首页、流水、图表、设置四张预览来自当前 Release 与隔离模拟器中的确定性合成账本。`v1.0.0` 只保留 `20260810_Nanfengji-Android_v1.0.0_Release.apk` 和 `SHA256SUMS.txt`；APK 为 `95,117,622` 字节，SHA-256 `0279185e6cfcccce57b532556f19b87817cd6a7df8266b82ef88efd0ecf18f93`，已从 GitHub 重新下载核验，标签最终与远端 `main` 对齐。

## 2026-08-09 截图准入、图标与本地 checkpoint 冻结（当前事实）

- 当前截图快速预判是完整 OCR、私有证据复制和模型调用的唯一准入闸门：`SILENT_IRRELEVANT` 只标记已见后结束，不显示提示、不进入完整识别、不调用模型也不产生额度记录；`SILENT_TIMEOUT` 不冒充普通图片，保留后续媒体信号的重试机会。已识别交易即使系统浮层无法挂载，也以 `PRESENTATION_FAILED` 继续完整裁决，避免把显示权限故障误变成漏单。
- 处理中浮层仍由同一截图的终态原位接管，但异常安全回收从 45 秒收紧为 8 秒；它不能长期占屏。自动合同锁定“预判先完成、准入先判断、完整 OCR 后执行”的顺序，以及普通截图不得消耗模型额度。
- 新图标使用南枫八字已验证的双层自适应方案：连续暖灰材质背景与原比例透明前景分离，ColorOS 不再额外形成白色托盘；原始图案未裁剪、拉伸或放大。原图、前景/背景层、Manifest 双入口和 legacy/API 26+ 资源均有 `LauncherIconContractTest` 约束。
- 本轮最终门禁强制执行 93 个 Gradle 任务：JVM 1116 项，0 失败、0 错误、1 项条件跳过；Android 测试源码、Release lint/build 与差异格式通过。皮肤相关合同 49 项、0 失败；历史“19/19”六皮肤核心基线包含在全量 JVM 中。本地冻结 APK 为 `app/build/outputs/apk/nanfeng/20260809_南枫记-Android_v1.0.0_正式版.apk`，`93,462,596` 字节，SHA-256 `2cd4d44189266064153e9b68806d172c36a55280bf6a51aad78d69df509339ea`，与 `app-release.apk` 一致。
- OPPO 保留此前已安装的 `6a31f3e7…` 同源码链包和数据基线；本轮未重复覆盖、未制造测试截图、未写入或删除真实账本。GitHub 的源码/截图/APK 已在本轮前完成远端交付与反向下载核验；本 checkpoint 不再推送，避免把本地冻结产物误报为新的远端或真机验收。

## 2026-08-08 智能截图入账与模型账本（当前事实）

- 本轮漏洞复盘确认并统一修复六个结构分叉：分类提示词、自动裁决和待核对页不再各自使用静态目录；模型结果不再以“截图调用过一次”作为永久缓存身份；模型备注不会在较早进入商家/金额待核对时丢失；普通消费没有具体分类时禁止自动落入“其他消费”；支付成功页的金额同行关系按真实 OCR 行高计算；已停用、改名或自建分类会同步影响模型提示、自动裁决和复核编辑。
- 截图快速预判现同时是完整处理的唯一准入闸门：判为普通截图即静默标记已见并直接结束，不进入私有证据复制、完整 OCR、模型调用、额度记录或浮层；只有已确认交易结构，或已确认交易但系统浮层权限失败时，才继续完整入账链。旧版完整 OCR 回调可绕过预判、让任意截图显示“正在录入”的路径已删除。处理中浮层由 45 秒异常兜底收紧为 8 秒，卡住时自动回收，不再长期占屏。
- `CategoryRuntimeCatalog` 是当前管理分类的运行时唯一快照，包含稳定指纹、当前名称、历史改名别名、启用状态和自建分类。AI 分析身份由提示版本、分类目录指纹、供应商、模型、地址和输入方式共同组成；只复用完全相同身份的可用结果，失败或无有效字段的返回不进入成功缓存，同一身份最多重试两次。旧的“该截图曾调用模型”全局锁接口已删除。
- 字段继续独立融合，不设置任一 OCR、模型或平台为“说了算”的强证据。模型只要能提供一个经过运行时目录和角色规则验证的有效字段就可参与；完整商户与实付草稿不会被广告/按钮 OCR 重新否决，真实并列冲突仍进入完整预填复核。普通消费分类无法收敛时必须复核，不能为追求自动率写入“其他消费”。
- 三张用户失败样本已在隔离 `emulator-5580` 以生产 OCR 做零写入回放：支付宝深度求索支付页收敛为唯一商户、实付 `19.99`、支付宝来源及“会员订阅 / AI”；阿里云账单详情收敛为唯一商户、实付 `20.00`、支付宝来源及“数字服务 / 网络服务”；没有真实商户字段的聚合收款页保留金额并进入待核对，不虚构商户。OPPO 另以阿里云失败样本验证真实千问链路：浮层约 201ms 实际挂载、模型约 3.821s 返回，商户/金额/分类/备注全部进入唯一裁决，4 秒修改窗口后由既有确认用例写入一笔真实 `¥20` 流水；这次写入属于用户此前失败的真实订单，不是合成测试账，后续未重复调用模型。
- 最终强制门禁执行 93 个 Gradle 任务；JVM 1116 项，0 失败、0 错误、1 条件跳过，Android 测试源码、Release lint/build、六皮肤核心合同 19/19 通过。当前冻结 Release 大小 `93,148,304` 字节，SHA-256 `bf1dc2c90fc1e6279c561dacc7d3c4b1c2d4aaf7cd9b5d4192e1d4279327304e`；已同签名保留数据覆盖 OPPO，`ceDataInode=1663076`、`stopped=false`、设备 APK 哈希一致，截图前台服务记录正常。
- 模型分类不再绕过 `AutomaticCategoryDecisionCore` 直接写账。根因是完整模型草稿曾把 `categoryHint` 当最终分类，且模型 `remark` 中的商品/服务语义没有进入分类证据；模型返回“其他消费”时因此会覆盖更具体的语义。当前模型备注与 OCR 商品语义共同进入唯一分类核心，“其他消费”只表示未形成具体结论，不能成为模型自动入账的正式分类；无具体分类时保留修改入口，不静默写入兜底分类。模型提示同步限定为当前分类目录。此前另一份已存在流水的失败截图在 OPPO 以临时副本重放，安全诊断输出具体 `MEMBERSHIP/AI` 分类、`NEW_ORDER/READY`；自动确认返回 `Duplicate`，未新增重复流水。临时重放图片在验收后精确删除，原图与账本未改动。
- 本地 OCR 无法收敛时，用户可在“设置 → 南枫 AI”独立配置千问、DeepSeek 或 OpenRouter；密钥只经 Android Keystore 加密保存在当前设备，不写入 Room、日志或备份。南枫 AI 是页面能力名称，不是一个可配置或可选择的模型服务。主页面只展示三项服务状态与调用记录；点“配置”才打开独立弹窗，模型在单一选择框中按需弹出，密钥其次，余额接口收进可选高级项，保存区固定在弹窗底部。常用预设会自动带入模型、兼容地址和保守输入模式；手填模型与地址只在这些外部服务的“自定义模型”高级兜底中出现。默认关闭，且 OCR 文本优先，只有用户明确选择“文本+图片”的支持模型才会上传该张私有截图。
- AI 只生成结构化候选并回到 `ScreenshotOrderDecisionCore`；它不能直写账本、绕过去重或替代真正冲突，但也不能再被本地 OCR 的“看似完整”结论拦截。已启用且有密钥的模型对交易页必定调用，商户、实付、时间、平台、分类和备注以结构化字段与本地页面证据共同融合，绝不伪装成 OCR 文本回灌旧正则。完整草稿显示“即将自动入账”详情，4 秒内可点修改或暂不入账；无操作才由 `CaptureReviewCoordinator.confirm` 调用既有 `LedgerMutationService` 写入，首页也不把这类倒计时草稿计为“待核对”。
- `ai_usage_records` 与 `ai_analysis_records` 记录南枫记的调用软件、任务、供应商、模型、输入/输出 token、金额、币种、余额快照、状态和时间；余额仅调用用户配置的真实余额接口，未配置或供应商未返回时明确显示不可读取，绝不伪造数值。原始模型回答仅作为本地审计证据，不进入备份或 GitHub。
- 调用记录页面现在读取完整本地历史，不再截断为最近 5 条或 100 条。页面按时间倒序逐条滚动，每条固定展示调用软件、任务、供应商/模型、精确时间、输入/输出 token、费用、余额和状态；费用或余额仅在服务真实返回时出现。交替浅底只用于区分相邻记录，失败原因仅出现在失败项。OPPO 当前真实账本显示 21 条，滚动到较早记录和未配置失败项均可见；当前冻结正式包 SHA-256 为 `10afec96c655a48ac53a2d11aebb9d55573fb3aa455d3e744b50c03d3302b045`，安装前后 `ceDataInode=1663076`。
- 支付成功、聚合收款和账单详情新增共享回归：支付成功页支持商户/原金额被分行 OCR 的结构，按顶部实扣和优惠关系取金额并排除广告；聚合收款缺商户仍必须即时提示并留待修改；账单详情优先交易主体，商品说明、奖励和收款方标签不能抢商户。
- 支付详情的“商品说明／缴费说明”现由同一结构化语义同时驱动自动分类与账本备注：云服务、云计算、云存储等通用服务语义归入“通信网络／网络服务”；备注保留用户可读服务名并移除“充值：”、交易号等内部字段。该规则不按阿里云或任一商户建立白名单，已保存的历史流水不静默重写。
- 千问、DeepSeek、OpenRouter 不再只是局部语义“兜底”：只要本地 OCR 识别到交易页，已启用且有密钥的服务就会参与整页结构化解析。模型提示明确排除广告、优惠、积分、按钮、订单号、支付方式和 UI 操作文案；实付必须区别于原订单金额、立减和外币面额，模型输出唯一草稿而非多个候选。模型调用、完成、失败、配置桥不可用和未启用均有非敏感诊断日志。
- 2026-08-08 真机支付宝待核对暴露出进程边界缺陷：截图采集位于 `:screenshot_capture` 独立进程，但旧 `SecureScreenshotAiSettings` 只读取该进程启动时的 `StateFlow` 配置缓存，设置页后来启用的千问可能被错误看作未启用，且旧协调器会静默跳过模型。现由默认进程的应用私有 `ScreenshotAiSettingsProvider` 作为 AI 配置与 Keystore 密钥唯一读取所有者；截图进程每次需要兜底时通过同 UID Binder 获取临时快照。桥不可用会以 `CONFIG_BRIDGE_UNAVAILABLE` 记录诊断，模型未启用则以 `NO_ENABLED_PROVIDER` 记录，均不再悄悄沿用旧本地路径。密钥仍不进入日志、Room、备份或 GitHub。

## 2026-08-09 App 新图标替换（当前事实）

- 用户提供的 `1254×1254` JPEG 继续是唯一视觉原始来源：白色圆角底板、海军蓝人民币圆心、金色轨道、深蓝与青绿色节点以及橙色枫叶均按原图保留。原件已原样保存为 `docs/design-references/2026-08-09-app-icon/nanfengji-launcher-original.jpg`，SHA-256 为 `d898e88a593318e1d948b43d07fe31e30ab29c63128e100b329407d1e5ba6459`。
- 旧包装错误把完整 JPEG 的约 `180px` 外部空白画布直接送入自适应背景，ColorOS 遮罩后形成额外白边，违反“主体保真但不得让无效画布或系统包装成为新外框”的图标规则。此前把画布裁小再放大同样错误：它改变了原始比例，已撤销且不作为任何验收依据。
- 当前图标直接复用南枫八字已验收的双层自适应结构：`ic_launcher_material_background.png` 是完整 `1254×1254` 的连续暖灰材质底，`ic_launcher_art_foreground.png` 是透明底的原比例图案前景。前景仍在原坐标：圆环、人民币标志、节点、枫叶及必要软阴影均未裁剪、重绘、拉伸或放大；外层不再添加白色卡片边界。
- `android:icon` 与 `android:roundIcon` 分别指向 `@mipmap/ic_launcher` / `@mipmap/ic_launcher_round`；两份 API 26+ 自适应 XML 均只组合上述背景与前景，五档 legacy 资源扁平化同一合成。`LauncherIconContractTest` 锁定原件、双层哈希与尺寸、透明前景、两个 Manifest 入口和两套自适应 XML。2026-08-09 Release/Lint 与图标契约已通过；OPPO 启动器实机确认连续暖灰材质、无额外白托盘，且前景未放大。此前带白边、裁后放大、黑角或旧式缩小白托盘的 OPPO 结果均已作废，不得引用。
- 2026-08-09 后续视觉校正只把连续材质底从偏米黄提亮为接近白色的暖白，不改变前景图案、坐标、比例或系统资源结构。`LauncherIconContractTest`、图标静态审计、Release Lint/构建均通过；同签名覆盖 OPPO 后，启动器实看仍无额外白托盘，`ceDataInode=1663076` 未变，设备与本地正式包 SHA-256 一致：`ffb92d72a28fc0009371e86462680e6bf8d088efd3766738a55e792605781d10`。

## 2026-08-03 待核对卡片动作组收敛（当前事实）

- 待核对页旧版把“修改后录入 / 取消修改”塞进同一个双态按钮，又将“稍后处理”独立放在全部卡片之外，动作归属与结果层级不清楚。当前每张待核对卡片底部只保留三个单一动作：确认录入、稍后处理、不录入；“取消修改”和卡片外的稍后处理入口均已删除。
- 三个动作由同一个 `ReviewActionButton` 管理几何和材质，并分别消费六皮肤共享语义色 `success / warning / error`：确认录入为绿色、稍后处理为橙色、不录入为红色。这里只调整页面表现与动作编排，继续复用既有 `onConfirm / onBack / onReject` 业务回调，不改变待核对状态、候选字段或账本写入规则。
- 专用 `emulator-5580` 使用一条虚构待核对夹具完成 Find N5 外屏实看：三个按钮全部位于同一卡片内，顺序和颜色清晰，旧文案不存在；验收后已精确删除该夹具，没有操作任何动作。最终强制门禁执行 93 个 Gradle 任务；JVM 1073 项，0 失败、0 错误、1 条件跳过，Android 测试源码、Release lint/build 与 `git diff --check` 通过。
- 最终正式包 `app/build/outputs/apk/nanfeng/20260803_南枫记-Android_v1.0.0_正式版.apk` 大小 `92,832,572` 字节，SHA-256 为 `9b07692749fa153333a8dd5863a7eaf4ea5d4002604d3ca74900de0168077727`。已通过相同证书门禁保留数据覆盖 OPPO，安装前后 `ceDataInode=1663076`、`stopped=false`，设备 APK 哈希一致，截图前台服务正常；本轮未在 OPPO 点击确认、延后或拒绝，也未修改真实账本。

## 2026-08-03 淘宝闪购当前订单主体区与支付工具隔离（当前事实）

- 两张连续淘宝闪购真实订单截图此前均进入待核对：第一张缺商家，第二张报多商家，平台还被“支付宝免密支付”错误改成支付宝。生产 OCR 实际已输出 6 路候选且唯一实付成立，失败发生在字段角色裁决，不是整图未识别。
- 新增共享 `ScreenshotActiveOrderRegionResolver`：以当前结算区和订单结构为锚，向上寻找同一视觉栏中最近的合格订单主体；店名右侧箭头被 OCR 漏掉或标题以省略号截断时，仍可按所在角色参与商家共识。该补偿只作用于具有真实行框且没有另一“进店”结构的页面，不接管无坐标 OCR、折叠屏双栏、显式商家或既有商城结构。
- 推荐区、订单主体、履约状态、商品/服务和支付方式继续保持独立角色。已有当前订单主体时，只排除主体上方的推荐区；没有订单主体、只有底部广告时，继续排除广告及其后的单候选尾部。骑士/骑手赶往、取货、配送和送达等文本统一属于履约状态，不能竞争商家。
- 支付方式不再反推消费平台。支付宝、微信支付、京东白条和银行卡等跨平台支付工具即使与订单结构同页，也不能把淘宝、美团或其他订单改判为支付工具平台；平台继续由订单主体、订单详情和可替换的多角色组合共同裁决，不存在单条强证据一票决定。
- 两张真实原图已在隔离 `emulator-5580` 使用最终生产 OCR 零写入回放：均由 `REQUIRES_REVIEW` 转为 `IMPORTED`，商家和实付各自唯一、平台均为淘宝、每张保持 6 路 OCR 与单事件，诊断未写账。真实商家、金额、地址、联系方式和订单号未写入仓库或文档。
- 最终门禁强制执行 93 个 Gradle 任务；JVM 1072 项，0 失败、0 错误、1 条件跳过，Android 测试源码、Release lint/build 与源码差异格式通过。正式包 `app/build/outputs/apk/nanfeng/20260803_南枫记-Android_v1.0.0_正式版.apk` SHA-256 为 `2f0f3e327e9d116e519d4d8d442dff5d73518a4a24f9ac32828ad54b991e2933`；已同签名保留数据覆盖 OPPO，`ceDataInode=1663076`、`stopped=false`、独立截图服务正常，安装前后当前淘宝前台画面未改变。安装成功不冒充用户下一次截图的真机提示验收。

## 2026-08-02 ColorOS 截图提示独立进程重构（当前事实）

- OPPO 真实阶段轨迹已经把“京东提示不及时”定位到系统信号层：旧架构在 App 后台时，截图文件已由 ColorOS 写入，但主 UI 进程中的 ContentObserver、FileObserver、Content URI Job 和前台服务线程一起延后 131–171 秒；一旦代码获得执行，输入准备、快速 OCR 与浮层挂载合计不足 1 秒。继续缩 OCR、提高 Job 优先级或增加轮询不能解决进程没有执行机会的问题。
- 截图前台服务、内容 Job 与健康 Job统一迁入独立 `:screenshot_capture` 进程。该进程只初始化截图识别、裁决、提示和写入所需依赖，随后停止订阅、备份和通用维护初始化；Room 开启多进程失效同步，UI 与账本主进程保持原职责。ML Kit 在截图进程显式初始化，避免收到截图后才因缺少 `MlKitContext` 失败。
- 两个被真机否定的方案已删除：屏幕亮起期间持有 partial WakeLock 仍不能阻止 ColorOS 冻结，增加耗电却无收益；ColorOS `SCN_HEADSUP` 不是第三方可接收的状态栏通知，恢复通知监听权限也收不到截图事件，因此通知监听组件继续不注册，支付通知正文不参与截图证据。
- OPPO 京东订单页完成两轮真实后台验收。第一轮提示在截图后 348ms 实际挂载；第二轮保持京东前台、南枫记不打开 145 秒后再截图，MediaStore 写入后 7ms 到达独立进程，309ms 预判命中、315ms 浮层实际挂载，最终稳定显示重复终态且没有新增重复流水。桌面普通截图在 306ms 内静默，说明提速没有放宽交易提示门槛。
- 最终强制门禁：93 个 Gradle 任务全部执行；JVM 1070 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build 与 `git diff --check` 通过。最终重建 APK SHA-256 为 `efbd6f9eea0b1eca8ed74edf7dcadeb7b9a7ff27ee7af1ba451c3a258cec41fc`；已同签名保留数据覆盖 OPPO，设备 APK 哈希一致，`ceDataInode=1663076`、`stopped=false`，独立截图进程和 specialUse 前台服务正常。

## 2026-08-02 京东订单通用角色与独立字段裁决（当前事实）

- 真实京东“订单处理中”页面此前无及时提示，商家、金额和分类同时失败。根因不是缺少一组京东关键词，而是旧商城适配器仍以整页固定模板作为总闸门，提示预判又调用完整订单分析；任一标签缺失会抹掉整组字段，多个 OCR 来源再按优先级选值，导致提示慢、字段联动丢失和跨候选错配。
- 新增唯一 `ScreenshotTransactionRoleClassifier`，统一识别生命周期、订单身份、商家、结算、付款方式、商品、履约、页面操作和平台九种页面角色。`ScreenshotPromptEvidencePolicy` 只使用轻量多角色交叉印证决定是否立即反馈，不运行完整 OCR 裁决；平台词、按钮、金额标签和订单号中的任何一个都不能单独触发或决定入账。
- 商家、结算额与平台改为三个独立裁决。商城适配器只补平台和商品语境，不再输出商家/金额；最终商家与金额优先使用订单页共识，回退来源必须各自收敛为唯一值，禁止按来源优先级强选。多金额行必须在自身语义中证明“优惠与合计”的关系，不能从另一路 OCR 借标签后默认拿第一个数。
- 页面操作“进店”和订单元数据“共 N 件”已从商家竞争中排除；无标签店铺标题只有在订单身份、结算上下文和独立进店动作共同成立时才可成为实体。常见行业短语 OCR 错字只在同页商品语义交叉证明时修正，不维护平台或店名白名单。湿厕纸、厕纸、卷纸和纸品等跨平台商品统一进入“购物消费 / 日用百货”。
- 同一真实原图已在隔离 AVD 经生产 OCR 零写入回放：6 路 OCR 最终得到唯一商家、唯一实扣、京东来源及“购物消费 / 日用百货”，裁决为 `IMPORTED`；优惠、进店动作和商品件数均未进入错误字段。原图、真实商家、金额和订单号没有写入仓库或文档。
- 最终强制门禁：93 个 Gradle 任务全部执行；JVM 1068 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、皮肤相关合同与 `git diff --check` 通过。正式包 `app/build/outputs/apk/nanfeng/20260802_南枫记-Android_v1.0.0_正式版.apk` 大小 `92,816,156` 字节，SHA-256 `c5f68292a9c335faab8456225a0944d4e68353a99da627ab61952966e078f7ea`；已同签名保留数据覆盖 OPPO，`ceDataInode=1663076`、`stopped=false`、设备哈希一致，截图前台服务、双媒体卷 Job 与健康 Job 正常。安装成功不冒充下一张真实截图的提示时序验收。

## 2026-08-01 当前增量 checkpoint 冻结（当前事实）

- 本次只冻结上次 checkpoint `9fb1b6d` 之后的增量：当下截图首提示与唯一商家共识、复合 OCR 商家恢复、支付宝支付成功页字段解耦、组织会费分类、设置首页及授权/导入子页统一、默认分类改名/删除跨设备恢复保真，以及 GitHub 源码/合成截图/APK 三件套交付。消费日历、六皮肤、底栏和其他已完成模块不重复改写。
- 最终门禁使用当前工作树强制重跑：93 个 Gradle 任务全部执行；JVM 1060 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤核心合同 19/19 与 `git diff --check` 通过。既有 `ExperimentalCoroutinesApi` opt-in 编译警告仍为非阻断清理项。
- 本次重建冻结包为 `app/build/outputs/apk/nanfeng/20260801_南枫记-Android_v1.0.0_正式版.apk`，大小 `92,799,772` 字节，SHA-256 `ddf28e9446a40b2365e4f01b00c3c08e6f81c91209d211c1ce1e86baea5db259`。Android 打包元数据导致同源码重建字节变化；本轮未重新安装 OPPO、未重新上传 GitHub，不能把此前已验收和发布的 `9a15aedb…21bb` 包冒充为当前冻结文件。
- 此 checkpoint 不改变真实账本、OPPO 数据、GitHub 远端或 Obsidian 以外的用户文件。项目文档只更新当前基准与新增所有权事实，历史阶段哈希继续作为当时构建证据保留。

## 2026-08-02 GitHub 源码、当前截图与正式 APK 同步（当前事实）

> 2026-08-09 更新：上述 8 月 2 日条目保留为历史发布事实；当前 GitHub `main` 与 `v1.0.0` 已替换为 8 月 9 日脱敏源码、合成演示截图和 `20260809_Nanfengji-Android_v1.0.0_Release.apk`。该 APK 为 `93,462,596` 字节，SHA-256 `6a31f3e7beaf5cf836e4006a1877bfed0718f7e7ac23372507ce28caac44a8ec`，已从 GitHub 反向下载逐字节核验；Release 只保留这一 APK 与 `SHA256SUMS.txt`。

- 私有仓库 `nanzhufeng/Nanfengji-Android` 的 `main` 已替换为当前脱敏项目快照；源码、测试、README 与正式文档同步更新，`verification/`、`artifacts/`、数据库、真实账单截图、签名、本机配置和构建目录均未进入远端源码树。
- README 的首页、流水、图表、设置四张截图均来自同一份当前正式 Release、同一独立 Find N5 外屏规格模拟器、同一确定性合成演示账本和同一皮肤。数据密度接近长期使用，但商家、金额、备注及时间组合全部为虚构；不得用空账本、旧 APK 或 OPPO 真实数据代替。
- `v1.0.0` Release 只保留 `20260802_Nanfengji-Android_v1.0.0_Release.apk` 与 `SHA256SUMS.txt`。APK 大小 `92,816,188` 字节，已从 GitHub 反向下载；SHA-256 为 `efbd6f9eea0b1eca8ed74edf7dcadeb7b9a7ff27ee7af1ba451c3a258cec41fc`，与本地冻结正式包逐字节一致，旧 `20260801` APK 已删除。
- GitHub App 发布继续执行不可拆分的三件套门禁：当前脱敏源码、当前合成演示截图、当前正式 APK。发布脚本增加有限网络重试、独立 SHA256 资产和 `v1.0.0` 标签对齐检查；任何一项缺失都不得报告发布完成。

## 2026-08-01 默认分类改名与删除状态跨设备恢复保真（当前事实）

- 完整备份一直将管理分类作为独立 `managed_categories` 表保存，包含稳定 `key`、名称、排序、启用/删除状态、默认/自建标记和时间戳；完整替换会在同一事务中清空目标分类表并按备份原值恢复。缺陷发生在恢复后的分类初始化：旧 `ensureSeeded()` 按“层级 + 父级 + 名称”判断默认分类是否缺失，用户改名后会被误判为缺失，并由同一稳定 key 的默认行覆盖，导致默认名称回退；改名后再删除还可能被重新启用。
- `CategoryRepositoryImpl.ensureSeeded()` 现在只以默认分类稳定 `key` 判断身份。已存在的 key 无论名称、`enabled`、排序或更新时间如何都属于用户数据，初始化不得改写；只有真正缺失的稳定 key 才补入当前版本新增的默认分类。旧会员分类扩容仍依靠稳定存储索引补齐新 key，不依赖显示名称。
- 新增两层自动合同：恢复后的默认二级分类已经改名且停用时，再次初始化必须逐字段保持原值且不得重复；完整备份 ZIP 往返必须精确保留改名、`enabled=false`、`builtIn=true` 和稳定 key。自建分类、未改名默认分类的删除状态继续沿用同一协议。
- 最终强制门禁：JVM 1060 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤核心合同 19/19 与 `git diff --check` 通过。正式包 `app/build/outputs/apk/nanfeng/20260801_南枫记-Android_v1.0.0_正式版.apk` 大小 `92,799,772` 字节，SHA-256 `9a15aedb8059956bbb1fa6192971dee9af7e629c0ed9bf2a12dc8e70de4021bb`；已同签名保留数据覆盖 OPPO，`ceDataInode=1663076`、`stopped=false`、设备哈希一致，截图前台服务正常。本轮没有在 OPPO 执行真实恢复或修改分类，真机只验证安装与数据保留。

## 2026-08-01 授权与导入子页统一与底部内容安全距（当前事实）

- 设置首页此前已改为紧凑单列动作组，但“授权与导入”仍保留旧 `LazyVerticalGrid`、大型截图卡、常驻诊断和分散按钮，形成第二套设置语言；子页内容底部又只留 `7dp`，末尾信息会落入悬浮主导航后方。
- 新增独立 `SettingsSourceScreen` 作为授权与导入页面唯一表现所有者，按“自动收录 / 导入方式 / 最近结果”三组复用 `SettingsActionGroup`。截图开关、自动删图、ColorOS 后台设置、自动备注整理、图片/表格导入和手动记账均保留原回调，不改变权限、导入或账本语义；说明压缩为最多一行必要状态。
- 最近截图只在点击后显示分析摘要；最近导入报告从入口页移到独立详情页，OCR 原文、逐图诊断和拒绝明细默认折叠到“查看技术详情”，没有未匹配退款时不再常驻展示无用提示。真实待复核入口仍从报告页进入原 `ImageImportReviewScreen`，没有复制复核状态。
- 设置根页、授权与导入页、最近导入报告页统一消费 `SettingsBottomContentInset = MainBottomNavigationContentInset + 38dp`。Find N5 外屏、`2248×2480 / 442dpi` 内屏以及 OPPO 真实“最近结果”均确认末尾内容可滚到主导航上方；没有移动主导航，也没有新增白板或灰板。
- 最终强制门禁：JVM 1058 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤 19/19 与 `git diff --check` 通过。正式包 `app/build/outputs/apk/nanfeng/20260801_南枫记-Android_v1.0.0_正式版.apk` 大小 `92,799,772` 字节，SHA-256 `93971f3cfa28fb1bc2903d07898af2ebad9dfbc85c3ecf264be93ca642f22262`；已同签名保留数据覆盖 OPPO，`ceDataInode=1663076`、`stopped=false`、设备哈希一致，截图前台服务正常。本轮只读浏览设置与报告，没有执行导入、清理或账本写入。

## 2026-08-01 设置首页统一与组织会费分类（当前事实）

- 设置首页顶部皮肤入口保持原样，其余六个分组收敛为“记录 / 数据 / 高级”三组。新增设置专用 `SettingsActionGroup`：动作始终使用 62dp 单列设置行、一个图标、一个标题、可空的一行必要状态和统一箭头；不得再复用首页 124dp 双列统计宫格，也不得为了填满卡片制造说明、指标和按钮。
- “授权与导入”删除三枚常驻指标，只保留“截图、图片与表格”；定期扣款只显示计划数和最近日期；临时文件只显示容量，安全说明与清理动作下沉到弹窗；清除数据只在点击后展示范围；导出格式只在主动展开后出现。导出面板属于正常滚动内容并消费根页 112dp 导航安全距，删除按设置项数量计算的延时滚动索引。
- Find N5 外屏与 `2248×2480 / 442dpi` 内屏均保持同一单列阅读轨道；Release 真机不显示 Debug OCR 诊断，七个正式入口一屏完整可见。六皮肤只改变语义表面色，不改变几何或信息层级。
- 今日支付宝 `¥4.80` 流水只提取到组织主体时曾被旧个人偏好或通信干扰归为“手机话费”。`CategorySemanticCatalog` 现统一识别中国共产党、共青团、工会委员会等组织身份，以及党费、团费、工会/协会/商会会费；`AutomaticCategoryDecisionCore` 在没有明确人工分类时优先消费当前组织语义，历史个人偏好只能在没有当前语义证据时生效。通用旧分类器同步把组织会费放在通信缴费之前，金额和支付宝平台不参与分类。
- OPPO 上今天 `08-01 15:47 / ¥4.80 / 中国共产党宿迁市委员会组织部` 唯一流水已只读确认显示“组织会费”，未执行人工编辑或数据库写入。最终强制门禁：JVM 1056 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤核心合同 19/19 与 `git diff --check` 通过。正式包 `app/build/outputs/apk/nanfeng/20260801_南枫记-Android_v1.0.0_正式版.apk` 大小 `92,799,772` 字节，SHA-256 `3f8f327e5b6c37f7bc14e0c14c0d56b596e23fdd41bd3adbb26fcdce524adab4`；已同签名保留数据覆盖 OPPO，`ceDataInode=1663076`、`stopped=false`，设备哈希一致，截图前台服务正常。

## 2026-08-01 支付宝支付成功页字段解耦与广告隔离（当前事实）

- 今日 `¥4.80` 支付宝支付成功页此前被忽略：主实扣与商家均在顶部蓝色结果区，底部另有淘宝闪购广告。旧平台分类把广告当成淘宝证据，旧商家/金额解析又没有消费这种“成功状态 → 主实扣 → 商家与原金额同排 → 优惠/交易方式”的页面结构。
- 新增共享 `ScreenshotPaymentSuccessPageEvidenceExtractor`，但商家、金额和平台三个字段独立裁决：商家只来自商家与原金额同一视觉行；实扣来自成功状态之后、商家之前的主金额；优惠只用于校验“实扣 + 优惠 = 原金额”，无优惠时允许“实扣 = 原金额”。任何一个字段缺少证据都不会阻止其他字段保留。
- 初始方案曾要求成功状态、优惠、交易方式、商家原金额同排和金额关系全部同时成立；该方案已被否定。支付宝平台现在接受可替换组合：成功状态与交易方式再加任一支付宝结果页标记，或至少两个支付宝结果页标记。奖励、优惠和交易方式均不是单独决定平台的强证据，也不是每种版式都必须出现。
- 广告边界按空间区域和单个 OCR 候选分别计算。某一路候选从“广告/推荐”开始的尾部被排除，但不能污染另一 OCR 候选；无足够支付宝平台证据时仍可保留唯一商家和实扣，并以 `IMAGE` 来源进入裁决，绝不能因底部广告改判淘宝。
- 今天的真实失败原图在隔离 AVD 以最终代码零写入回放：由 `IGNORED` 转为 `IMPORTED`，唯一商家、`¥4.80`、`ALIPAY` 均无冲突，最终动作为 `NEW_ORDER`；诊断前后数据库主文件、WAL 与 SHM 哈希均不变。原图和其他隐私字段未写入仓库或文档。
- 最终强制门禁：JVM 1052 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤 19/19 与 `git diff --check` 通过。正式包 `app/build/outputs/apk/nanfeng/20260801_南枫记-Android_v1.0.0_正式版.apk` 大小 `92,799,772` 字节，SHA-256 `024c58ac2cdbebbac4044a34d01cab666b71263dcae112f8d632e8ccd7d538fa`。已同签名保留数据覆盖 OPPO，安装前后 `ceDataInode=1663076`、`stopped=false`，设备哈希一致，截图前台服务、双媒体卷 Job 与健康 Job 正常；本轮未在 OPPO 制造新交易截图，不能把安装成功冒充端到端录入验收。

## 2026-08-01 复合 OCR 商家恢复与外卖默认分类（当前事实）

- 用户反馈商家规则从“多个商家”倒退为“没有商家”。真实淘宝配送页中，OCR 把店铺标题与配送标签合并到同一视觉行；旧实现先对整行做角色判断，配送状态词因此连同真实店铺一起被否决。通用图片解析已经得到唯一商家和金额，但截图专用裁决又因兼容门槛过窄丢弃该事件，形成两套解析有字段、最终结果无字段的架构分叉。
- `ScreenshotMerchantEvidenceResolver` 现在先按店铺标题分隔符切出商家语义片段，再对片段做角色判断；订单区最近标题的空间判定也复用同一片段，不能再次拿含配送后缀的原始整行否决。商家名称不要求必须含“店/餐馆/公司”等后缀，仍需订单区域与结算上下文共同成立。
- 通用解析只作为合议输入：原始 OCR 必须真实存在商家标题或显式商家标签，页面必须已确认唯一实付，金额必须一致、平台不得冲突，才允许补回缺失商家；它不能覆盖真实双商家冲突，也不能从“订单完成/商品费用/合计”等无商家页面虚构主体。
- 美团、淘宝订单新增餐饮配送默认分类：只有配送结构与现制餐食语义同时成立时，二级分类默认“外卖聚餐”；饮料、零食、药品、日用品等明确商品语义继续保留自己的分类，普通淘宝购物不继承外卖分类。
- 尚未完成且因旧规则缺商家/缺金额的截图复核任务，在读取时只重放该任务自己保存的原始 OCR，补齐当前草稿但不扫描相册、不自动写账、不改不可变审计证据；真实分类冲突和双商家冲突保持人工核对。
- 同一真实淘宝失败原图在隔离 AVD 使用最终代码回放后由 `REQUIRES_REVIEW / 缺少可确认商户` 转为 `IMPORTED`，最终为单事件、唯一商家和唯一实付；流水、计入支出和截图证据均为 `0 → 0`。真实店铺、地址、联系方式和订单号没有写入仓库或文档。
- 最终强制门禁为 JVM 1043 项、0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build 与 `git diff --check` 通过。正式包 `app/build/outputs/apk/nanfeng/20260801_南枫记-Android_v1.0.0_正式版.apk` 大小 `92,783,388` 字节，SHA-256 `90959586869b65890f0793ace6475051c60ad69f334f745f1a86b5030338948c`；已同签名保留数据覆盖 OPPO，安装前后 `ceDataInode=1663076`、`stopped=false`，设备哈希一致，截图前台服务、双媒体卷 Job 与健康 Job 正常。本轮未在 OPPO 制造新订单截图，真实原图验收来自隔离 AVD 零写入诊断。

## 2026-08-01 当下截图首提示与唯一商家共识（当前事实）

- 本轮同时复盘“截图后长时间无提示”和“同一订单出现多个商家”。提示延迟并非单一 OCR 慢：旧直达路径在快速预判完成后才认领媒体 ID，1.5 秒补扫可能先抢走同一图片；前台服务重复启动会再次请求 reconcile；OCR 预热虽不持有业务互斥锁，仍可能与真实截图争用运行资源；浮层旧实现把发出 `show` 请求误当成已经可见，超时后的主线程任务还可能迟到挂载。
- 当前具体 MediaStore 图片 URI 在预判前原子认领，只查询并处理当下媒体行；成功直达不触发集合补扫，集合变化、目标行未发布或直达失败才进入增量 reconcile。重复 `startObserving()` 不再创建新的初始补扫，OCR 预热延后到 5 秒空闲并使用独立识别器，不能占用真实提示锁。
- “正在录入”取消固定 800ms 等待，主线程 `WindowManager.addView/updateViewLayout` 成功才提交可见状态；协调器只在剩余 deadline 内等待实际挂载。每次挂载请求都有取消 token，超时、取消或到达截止点后即使旧 runnable 才获得主线程也不得迟到显示；完整 OCR 必须等首提示实际挂载后才能推进，终态继续满足最短可见时间，避免无提示、只闪终态或旧状态倒灌。
- 商家裁决继续拒绝所谓单条强证据。候选先经页面角色过滤，再由订单区域、结算上下文、实体语义和跨 OCR 一致性组成共识；语义维度与多路票数只用于证明同一主体，来源优先级不能决定赢家。订单页只有同一视觉栏中、结算区之前最近的合格主体能获得订单位置证据；“点击收起”、履约状态、优惠营销、联系/地址、付款字段和结算区之后的操作不会进入竞争。
- 两个真实同级商家仍返回完整预填复核，不强行选择。精确订单号只有在历史证据仍绑定现存流水时才允许绕过损坏的商家 OCR，并且主单、券包等全部强制为重复、禁止修复和零写入；关联流水已删除时该例外失效，旧截图历史不能继续阻止重新录入。退款页使用“退款终态 + 明确商家字段 + 结算金额”复合成立，不把商家标签升级为一票决定。
- 同一真实美团失败原图已在隔离 AVD 通过生产 OCR 与不写账诊断回放：6 路候选最终为 `IMPORTED`，商家和金额均唯一，流水与截图证据均为 `0 → 0`；真实商家、地址、电话和订单号没有写入仓库或文档。最终强制门禁为 JVM 1038 项、0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤 19/19 与 `git diff --check` 通过。
- 正式包 `app/build/outputs/apk/nanfeng/20260801_南枫记-Android_v1.0.0_正式版.apk` 大小 `92,767,004` 字节，SHA-256 `db87bbb7aa5d19554b26739bb404ddd23167fc4d47d273adb970885c65ab810c`。已同签名保留数据覆盖 OPPO，安装前后 `ceDataInode=1663076`、`stopped=false`，设备与本地 APK 哈希一致，截图前台服务和双媒体卷 Job 正常。本轮未在 OPPO 制造新订单截图，因此不能把安装成功冒充为新包的真机首提示阶段耗时验收。

## 2026-07-30 截图事件直达与 MediaStore 增量发现（当前事实）

- 提示必须绑定当下截图：ContentObserver/系统 Job 提供具体图片 URI 时，只读取并处理该 MediaStore 行，不再进入历史列表；集合变化与 1.5 秒健康补扫只负责触发一次统一 reconcile。
- 旧实现长期使用“开启截图录入的时间”作为查询下界，游标从不推进。OPPO 日志因此出现每轮重新查询 112 条截图记录，再由已处理集合事后过滤；这会浪费查询、解码和候选竞争时间，也混淆“发现进度”与“入账幂等”两个职责。
- 当前 `ScreenshotCapturePreferences` 分离不变的启用边界与持续前进的 `discovery_cursor`。补扫只回看游标前 30 秒，承接 ColorOS 同秒或延迟发布；旧版本首次迁移最多回看最近 5 分钟，不再从历史启用日开始。已处理有序历史只防重复写账，不再承担扫描游标。
- OPPO 安装后连续两个诊断周期均为 `MediaStore 增量扫描：匹配路径=1`，0 条进入新截图处理；旧 `112` 条全历史遍历已消失。保留的 1 条属于游标重叠窗口，会被媒体 ID 幂等过滤，不会重跑 OCR。
- 真机阶段轨迹还确认另一条独立事实：一张新截图写入后，ColorOS Hans 曾冻结进程约 51 秒，直到解冻才交付系统信号；设备已是前台服务、active standby、标准电池白名单和允许后台运行，PARTIAL_WAKE_LOCK 仍会被 Hans 再次冻结。该耗电方案已撤销并加入禁止回归合同。App 只能在获得执行机会后立即处理，不能把 OEM 冻结伪装成 OCR 或补扫慢。
- 最终强制门禁：JVM 1027 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build 与 `git diff --check` 通过。正式包为 `app/build/outputs/apk/nanfeng/20260730_南枫记-Android_v1.0.0_正式版.apk`，大小 `92,750,620` 字节，SHA-256 `6c123a2dfcce6d5dbed11a2f8594a47a27b8c4f06b43c5e185bd53cd760158f3`；已同签名保留数据覆盖 OPPO，安装前后 `ceDataInode=1663076`、`stopped=false`，截图前台服务正常。
- 私有 GitHub `main` 已替换为当前脱敏源码快照，README 的首页、流水、图表、设置四图由同一正式 Release 和同一份 811 条确定性合成账本生成；数据结构接近真实长期使用，但商家、金额、备注和时间组合均为虚构。`v1.0.0` Release 只保留 `20260730_Nanfengji-Android_v1.0.0_Release.apk`，大小与 SHA-256 已从 GitHub 反向下载核验，和本地正式包完全一致。远端精确提交由 `main`/`v1.0.0` ref 锁定，避免在提交正文中形成自引用。

## 2026-07-29 截图首提示低延迟通道与阶段追踪（当前事实）

- “截图提示仍不及时”不是单个平台识别问题，也不能通过降低平台、商家或入账证据门槛解决。旧补扫链在发现新截图前同步执行全量历史自动账本重校验，并用同一把 `reconcileMutex` 包住媒体扫描、快速提示、私有复制、完整 OCR、写账和终态挂载；直接 FileObserver/ContentObserver 只要漏一次，1.5 秒补扫就可能被历史维护或上一张完整处理长期占用。
- 当前 `ScreenshotAutoCaptureManager` 将职责拆为三条通道：短扫描锁只负责读取、过滤并原子认领 MediaStore ID；每个新候选立即进入 `ScreenshotFeedbackCoordinator` 快速预判；完整 OCR 与写账在独立 `processingMutex` 中串行。后续补扫可在上一张完整 OCR 尚未结束时继续发现并预判下一张截图，不会再被长处理锁挡住。
- 历史自动账本重校验从截图发现链移除，改为后台延后 10 秒独立执行；它失败后可由后续周期重试，但不能再成为新截图发现的前置条件。每轮补扫只读取一次有序已处理历史，不再为每个媒体候选重复解码。
- 新增 `ScreenshotCaptureLatencyTrace`，按同一 `captureKey` 记录系统信号、媒体可读、快速 OCR 排队、识别器取得、预判完成、提示资格、浮层实际挂载、完整 OCR 和终态实际挂载。日志只包含阶段与毫秒数，不包含 OCR 文本、商家、金额或订单号，并自动指出最大耗时段；以后必须用该轨迹回答“卡在哪”，禁止只凭最终提示是否出现猜测。
- 最终强制门禁：JVM 1023 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤基线 19/19 与 `git diff --check` 通过。正式包为 `app/build/outputs/apk/nanfeng/20260729_南枫记-Android_v1.0.0_正式版.apk`，大小 `92,750,620` 字节，SHA-256 `b4f6dd9e1c56c8b78ba1fd5d7860cc059ab40f5b60a92610e7b33ecc1ca3c706`。已同签名保留数据覆盖 OPPO，安装前后 `ceDataInode=1663076`、`stopped=false`，设备与本地 APK 哈希一致，截图前台服务正常；尚未用新的真实订单截图完成阶段耗时验收，不能把安装成功冒充提示时序已验证。

## 2026-07-29 今日消费跨日刷新与应用日期时钟（当前事实）

- 用户在中午发现首页“今天消费”仍显示昨天日期和昨日汇总。根因不是数据库日期错误，而是旧 `currentDateFlow` 一次性等待“距离午夜的全部时长”；Android 协程延时使用单调运行时间，设备深度休眠期间不会按墙上时间等量前进，夜间休眠后剩余延时可能延续到第二天白天。
- 旧页面还有日期所有权分叉：首页金额查询订阅日期流，但“今天/本周/本月/本年”文案、本月每日支出卡与流水相对日期范围分别调用 `LocalDate.now()` 或只在筛选变化时计算。即使查询日期已经变化，金额恰好相等时 `StateFlow` 也可能不触发页面重组，形成日期文字和数据各自停留的情况。
- 当前 `AppCurrentDateClock` 是 Activity 内相对日期的唯一墙上时钟：App 恢复前台立即 `refresh()`，驻留期间由最多 60 秒一次的有界墙上时间检查兜底，正常接近午夜时按实际边界再次检查。首页与图表 ViewModel消费同一日期流；流水相对日期查询把当前日期加入重算条件。
- `HomeUiState.currentDate` 显式携带日期，因此即使昨天和今天金额完全相同，日期变化仍会形成新状态。首页统计文案和本月每日支出卡不再私自读取系统日期，只消费该字段。消费日历的 2 月至次年 1 月业务周期、账本时间真值和导入导出协议均未改变。
- 自动合同覆盖长休眠有界检查、前台即时刷新、同金额跨日状态更新、图表 TODAY 查询重建、首页/流水/图表共享时钟接线和页面私有时钟禁用。最终强制回归为 JVM 1021 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤 19/19 与 `git diff --check` 通过。
- 正式包为 `app/build/outputs/apk/nanfeng/20260729_南枫记-Android_v1.0.0_正式版.apk`，大小 `92,734,236` 字节，SHA-256 `8eaea2e936f6cf27e261fb69c63cc5802100f1dcdf9d1abb75e3dc0423794095`。已同签名保留数据覆盖 OPPO，安装前后 `ceDataInode=1663076`；设备 2026-07-29 12:58 真机首页显示“今天消费 / 2026年7月29日 / ¥0.00”，本周范围为 7月27日—8月2日，设备 APK 哈希一致，截图前台服务和双媒体 Job 正常。

## 2026-07-29 外屏主导航空白误触与统一输入盾牌（当前事实）

- 用户再次确认问题发生在 Find N5 外屏：主导航内除首页、流水、中央 `+`、图表、设置之外的非按钮区域，稳定误触进入“记一笔”。旧实现虽然宣称 `74dp` 导航占用带统一吸收输入，实际却把拦截拆在四段 `Spacer`、中央占位和系统区；导航上下沿、胶囊外沿、左右内边距与子层重叠处没有一个完整输入所有者，手指落点或轻微移动越出局部拦截后仍可能穿透页面。
- 当前 `MainBottomBar` 只保留一张覆盖完整 `74dp` 占用带的底层输入盾牌；四个导航标签和中央圆球位于更高输入层，分别处理自己的动作。空白输入不再依赖页面、Spacer 数量、折叠状态或系统 inset；中央动作继续用圆形方程判断真实圆面，外接方框四角无响应。
- 两个中间方案已被真机验收否定：在根节点直接 `detectTapGestures` 会连圆心一起抢走；根节点挂被动 `pointerInput` 仍会改变 Compose 子层命中优先级。最终结构使用低层完整盾牌与高层动作分离，不让父子手势处理器竞争同一次触摸。
- OPPO 外屏在最终正式包上完成 52 个非按钮坐标、6 条跨空白/跨圆球滑移轨迹和四个圆球方框角点验收，进入“记一笔”均为 0 次；四个导航按钮正常，只有圆心可进入“记一笔”。从屏幕最底边上滑仍一次进入 ColorOS Launcher，导航位置和系统手势所有权未改变。
- 最终门禁强制重跑：JVM 1014 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build 与 `git diff --check` 通过。正式包为 `app/build/outputs/apk/nanfeng/20260729_南枫记-Android_v1.0.0_正式版.apk`，大小 `92,734,236` 字节，SHA-256 `2addbfc366ac9fea186287260884ec3dfdcb2e2a3cf0679a4bf76bad541d6e24`。
- 正式包已通过同签名门禁保留数据覆盖 OPPO；安装前后 `ceDataInode=1663076`，最终 `stopped=false`，设备 `base.apk` 与本地正式包 SHA-256 完全一致，截图前台服务、双媒体卷 Job 和健康 Job 正常。本轮只打开并退出“记一笔”，没有保存或修改真实流水。

## 2026-07-27 商家文本角色统一与淘宝闪购冲突修复（当前事实）

- 真实失败样本为淘宝闪购配送中的订单页。页面同时包含履约状态、地址与联系方式、无空格服务承诺、红包营销、付款方式、店铺实体和订单结算；旧商家过滤要求“服务”后存在空格，真实 OCR 将整句连写后，服务承诺绕过过滤并与真实店铺形成“多个商家”冲突。
- 本轮没有增加店铺白名单，也没有让某条“强证据”一票决定商家。新增唯一 `ScreenshotMerchantTextRoleClassifier`，在任何位置、标题、商品费用区、结算语义和多路 OCR 支持参与评分前，先把文本统一归为页面操作、履约状态、服务承诺、优惠营销、地址联系方式、付款字段、纯平台标签、订单元数据或潜在商家。
- OCR 插入或删除空格、竖线、箭头只影响排版，不再改变文本角色。显式“商家/商户/收款方”字段继续按显式标签进入商家证据；其他候选入口全部消费同一角色分类器。真正两个同级商家仍保留冲突并进入人工核对，不会为了自动入账降低冲突门槛。
- 真机复核进一步确认：用户看到的“多个商家”来自规则升级前已经持久化的待核对任务，并非当前 APK 对新截图再次生成错误候选。旧实现把当时的候选 JSON 永久当作页面真相，因此即使生产分类器已修复，历史任务仍会持续回放旧误判。
- 当前 `ScreenshotPendingReviewReadPolicy` 明确分离“不可变审计事实”和“当前待核对视图”：数据库保留原始候选、原因与时间；读取尚未完成的截图任务时，所有商家候选重新经过当前唯一角色分类器并按规范商家去重。若只剩一个合格商家，则移除旧商家冲突、补齐当前分类和确认草稿，但仍等待用户确认，不自动写账；若仍有两个真实商家，则完整保留冲突。
- 同一真实淘宝闪购原图已在隔离 AVD 使用生产 OCR 与生产裁决完成零写入回放：修复前为 `REQUIRES_REVIEW / 识别到多个商户`，候选包含服务承诺和真实店铺；修复后为 `IMPORTED`，仅保留一个店铺候选、结算金额 `¥41.9`、平台 `TAOBAO`。诊断前后流水与截图证据均为 0，真实地址、电话、订单号、店名和原图未进入项目仓库。
- 最终门禁强制重跑：JVM 1014 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build 与 `git diff --check` 通过。正式包为 `app/build/outputs/apk/nanfeng/20260727_南枫记-Android_v1.0.0_正式版.apk`，大小 `92,734,236` 字节，SHA-256 `0c1273eb490aaa2fb364db450ffb0de72cc8b46158dc91932f68019b2c1ea955`。
- 正式包已通过相同证书门禁保留数据覆盖 OPPO；安装前后 `ceDataInode=1663076`，最终 `stopped=false`，截图前台服务、`external`/`external_primary` 双媒体卷 Job 和健康 Job 正常。设备拉回的 `base.apk` 与本地正式包 SHA-256 完全一致；本轮未在 OPPO 制造新订单截图、写入或删除真实流水。

## 2026-07-26 GitHub 当前正式发布（当前事实）

- 私有仓库 `nanzhufeng/Nanfengji-Android` 的 `main` 已替换为本轮脱敏快照，包含当前截图录入、平台与商家裁决、删除后重新录入、京东公开名称和内屏主导航命中修复；源码树不包含真实账单、数据库、真机截图、验收目录、签名、本机配置、构建缓存或 APK。
- README 的首页、流水、图表、设置四图已由当前正式 Release 重新生成，统一使用独立 Find N5 外屏规格模拟器和同一份 782 条确定性合成账本；商家、金额、备注和时间组合均为虚构，四页数据相互一致。
- `v1.0.0` Release 只保留 `20260726_Nanfengji-Android_v1.0.0_Release.apk`，大小 `92,717,852` 字节；从 GitHub 反向下载后 SHA-256 为 `f669bc7e6cfd00c836364b4d9b2b4026e8b38c65acfff28b3155db98f37ebdc8`，与本地正式包完全一致。
- 本轮发布复用已经完成的 1008 项 JVM、Android 测试源码、Release lint/build、六皮肤 19/19 和 OPPO 保留数据覆盖证据；发布过程没有重新修改代码、真实账本或真机状态。

## 2026-07-26 内屏主导航空白点击与中央圆形命中（当前事实）

- 内屏主导航留白更宽，旧结构只给四个文字项和中央圆球挂点击，导航其余透明区域没有输入所有者；页面内容又按 edge-to-edge 延伸到导航后方，空白点击可能穿透到页面自己的“记一笔”入口。中央圆球旧用法 `.clip(CircleShape).clickable(...)` 也只裁绘制，不会把矩形触控框裁成圆形。
- 当前 `MainBottomBar` 的 `74dp` 占用带先统一吸收空白点击，四个标签和中央操作作为更高层的独立动作；空白不再穿透页面。中央操作删除矩形 `clickable`，改用宽高和点击坐标计算半径，只在真实圆面内调用新增；圆形方框四角只作无响应区域。导航位置、宽度、视觉、四个标签和系统手势策略均未改变。
- Find N5 内屏 `2248×2480 / 442dpi` 已按真实节点动态取点：首页—流水、流水—圆球、圆球—图表、图表—设置四段空白及圆球方框两个上角均不进入“记一笔”，只有圆心进入；最底边上滑一次返回 ColorOS 桌面。测试后系统展开态 override 已取消，设备按当前真实开合状态运行。
- 最终门禁强制重跑：JVM 1008 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤 19/19 与 `git diff --check` 通过。正式包已通过相同证书门禁保留数据覆盖 OPPO，安装前后 `ceDataInode=1663076`；设备与本地正式包 SHA-256 均为 `f669bc7e6cfd00c836364b4d9b2b4026e8b38c65acfff28b3155db98f37ebdc8`。

## 2026-07-26 截图首提示时限、补扫统一入口与后台队列防崩（当前事实）

- 本轮真实失败页为美团配送中的订单：页面具有“商家已出餐、订单助手、预计送达、改订单信息、联系商家、联系骑士、催单、取消订单”等不同订单角色，但尚未展示实付金额。旧首提示复用最终入账的严格字段门槛，快速 OCR 即使读到多个订单角色，也可能因没有金额而静默；完整 OCR 之后才补建提示，造成提示迟到或无反应。
- 另一个架构分叉是：FileObserver 与 ContentObserver 会进入 `ScreenshotFeedbackCoordinator` 的快速预判，但前台服务周期补扫发现截图时直接进入完整 OCR。旧补扫周期又恰好为 5 秒，与首提示硬截止相同，因此一旦 OEM 丢失即时事件，兜底路径结构上就无法稳定在 5 秒内提示。
- 当前 `ScreenshotPromptEvidencePolicy` 只拥有首提示资格：配送生命周期必须与操作、履约、结算或平台中的至少两个独立角色交叉成立，任意单词不能单独启动提示。商家、金额、平台、时间和是否入账仍由完整 OCR 与唯一订单裁决决定；首提示及时不等于降低写账门槛。
- 前台补扫间隔缩短为 1.5 秒，并与直接事件共用同一个快速提示状态机；快速 OCR 预算上限 2.5 秒，补扫与 OCR 的组合预算严格小于 5 秒。补扫不再绕过预判后直接跑完整 OCR，同一文件与双 MediaStore 信号仍按 `captureKey` 合并。
- 真机还暴露出一张普通财经长截图会让平台分类器在“多次品牌提及、没有独立订单结构”时对空集合调用 `first`，完整 OCR 每轮抛 `NoSuchElementException` 并长期占住后台队列。当前品牌平台必须保存“品牌行 + 非同品牌的独立订单上下文”成对证据；只有重复品牌文字时安全返回 `OTHER`，不得崩溃。该真实长图已在隔离 AVD 零写入回放为 `IGNORED`，平台为空。
- 同一 13:37 真实配送订单图在隔离 AVD 使用生产快速 OCR：预热后 1504ms 完成，首提示资格成立；作为新的系统截图事件进入完整主链后，“正在录入”在截图后 1360ms 实际挂载，约 4.3 秒进入 `REQUIRES_REVIEW` 终态，终态实际挂载。普通长截图保持静默，不写账。
- 最终门禁强制重跑：JVM 1007 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤扩展回归 49/49 与 `git diff --check` 通过。正式包为 `app/build/outputs/apk/nanfeng/20260726_南枫记-Android_v1.0.0_正式版.apk`，大小 `92,717,852` 字节，SHA-256 `40b72b890d8d76853934223023f341b6f25a828ae381b1f9e15a3ad0af61c694`。
- 最终正式包已通过相同证书门禁保留数据覆盖 OPPO；设备 `base.apk` 与本地正式包 SHA-256 完全一致，覆盖前后 `ceDataInode=1663076`，最终 `stopped=false`、截图前台服务与双卷 Job 正常。安装后积压的普通长截图已被正确静默跳过并释放队列。本节尚未把用户下一张新订单截图冒充为已完成的 OPPO 首提示计时。

## 2026-07-25 删除后重新录入、有效去重身份与平台归属纠正（当前事实）

- 用户真实路径暴露出错误产品规则：截图订单成功入账并删除对应流水后，再次截图仍提示重复。根因不是账本里存在隐藏流水，而是删除流程保留原始截图证据时将其标为“关联流水已删除”，去重查询又特意把这种孤立证据继续当作历史订单；随后生成的重复证据还可能保存 `linkedExpenseId=0`，继续形成永久阻塞。
- 当前截图去重历史直接与 `expenses` 表联表，只允许仍关联一条现存流水的 `IMPORTED/DUPLICATE` 证据参与比较。删除流水后原始截图、分析摘要和审计原因继续保留，但立即失去去重资格；`linkedExpenseId=null/0` 或引用已删除 ID 的孤立证据同样不参与。协调器还增加防御边界：即使兼容实现返回“重复但没有现存流水 ID”，也必须重新进入唯一自动写入用例，不得静默拒绝。
- 平台错误来自旧分类器把花呗、白条、零钱、信用卡和银行卡等付款工具当成消费平台，并在淘宝多角色证据之前抢先返回。当前付款工具完全退出平台身份规则；“付款方式：花呗”只保留付款语义，不能把淘宝订单改成支付宝，京东白条、零钱或银行卡也不能独自决定消费平台。
- 平台分类已删除 `STRONG` 单证据等级。显式平台品牌也必须与另一条独立订单结构证据共同成立；淘宝闪购继续由闪购业务、改订单信息、蜂鸟准时达、集点返红包等不同页面角色交叉确认。商家区明确平台品牌可在订单结构存在时优先于支付容器，但任意单条品牌、状态、订单号、付款方式或通用订单词都不能独自决定平台。
- 同一真实淘宝原图已在隔离 AVD 使用当前生产 OCR 与生产裁决再次零写入回放：最终 `writeEvent` 为 `TAOBAO / ¥38.90 / NEW_ORDER`，商家与金额均为唯一候选；兼容解析器给出的 `IMAGE` 不会覆盖最终平台。Room 内存数据库真实执行联表查询，确认有效关联证据参与去重，删除后的证据和 `linkedExpenseId=0` 孤立证据均被排除。
- 最终门禁强制重跑：JVM 1003 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤扩展回归 49/49 与 `git diff --check` 通过。正式包为 `app/build/outputs/apk/nanfeng/20260725_南枫记-Android_v1.0.0_正式版.apk`，大小 `92,717,852` 字节，SHA-256 `162edea254d0a9d0f178f46709904775ec9694e8dc0ff9b178bd56f87c503433`。
- 最终正式包已通过相同证书门禁保留数据覆盖 OPPO；设备 `base.apk` 与本地正式包 SHA-256 完全一致，覆盖前后 `ceDataInode=1663076`，最终 `stopped=false`、截图前台服务 `isForeground=true`，双媒体监听 Job 与健康 Job 正常。本轮未清理证据、未清数据、未卸载 App，也未替用户制造新的真实流水；删除后再次截图的最终用户路径留给用户真实操作确认。

## 2026-07-25 淘宝订单提示时序、商家角色与平台组合证据（当前事实）

- 真实失败样本为淘宝闪购订单详情页。页面本身具有订单状态、闪购业务标识、配送承诺、价格明细、实付金额、店铺实体和订单号，但旧链路出现两类独立缺陷：文件监听先得到静默结果后，后续 MediaStore 事件直接复用该结果而不再预判，导致完整 OCR 完成前没有及时显示“正在录入”；同时“修改”和服务承诺文字进入商家候选，与真正店铺发生冲突。
- `ScreenshotFeedbackCoordinator` 现在记录提示来源与结果。只有较早的 `FILE_COMPLETED` 得到 `SILENT_IRRELEVANT`、`SILENT_TIMEOUT` 或 `PRESENTATION_FAILED` 时，后到的 `MEDIA_INSERTED` 才允许对同一 `captureKey` 重试一次；已经成功挂载的提示仍只预判一次，不制造重复 OCR、重复提示或重复入账。
- `ScreenshotMerchantEvidenceResolver` 在商家候选生成前统一排除页面操作和服务承诺角色，包括修改、设置、复制、催单、取消订单、开发票、改订单信息，以及以服务/保障开头并同时包含免单、送达赔、配送赔、红包或赔付语义的承诺文字。真正店铺仍由订单主体区、商品费用区、结算语义、空间位置与多路 OCR 共同裁决，不建立淘宝商家白名单。
- 平台分类删除“订单号 + 联系商家即可认定拼多多”等通用词组合。淘宝来源只接受两个以上淘宝专属页面角色相互印证，例如“闪购 + 改订单信息”“闪购 + 蜂鸟准时达”“闪购 + 集点返红包”或“改订单信息 + 蜂鸟准时达”；品牌词、订单号、联系商家、合计、售后等任意单项都不能决定平台、商家、金额或是否入账。
- 同一真实截图已在隔离 AVD 通过生产 OCR 与生产裁决完成零写入回放：修复前为 `REQUIRES_REVIEW / 商家冲突`，修复后为 `IMPORTED`，淘宝来源置信度为 8，商家与 `¥38.90` 均为唯一候选。真实店名、地址、订单号和原图未写入项目仓库；为避免制造真实账目，本轮没有在 OPPO 上重新截取该订单。
- 最终门禁强制重跑：JVM 1001 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤核心基线 19/19 与 `git diff --check` 通过。正式包为 `app/build/outputs/apk/nanfeng/20260725_南枫记-Android_v1.0.0_正式版.apk`，大小 `92,717,852` 字节，SHA-256 `b1f7dda3c639205f0b5315b7f478020f0009901c1ec565bf7ef3927de6363b8d`。
- 最终正式包已通过相同证书门禁保留数据覆盖 OPPO；设备 `base.apk` 与本地 APK SHA-256 完全一致，覆盖前后 `ceDataInode=1663076`，最终 `stopped=false`、截图前台服务 `isForeground=true`，双媒体监听仍注册。本轮未清数据、未卸载 App、未写入或删除真实流水。

## 2026-07-24 京东来源公开名称统一（当前事实）

- App 面向用户的来源名称已统一为“京东”，来源圆标统一为“京”。流水卡片、来源筛选、编辑页、图表来源维度、录入来源状态和设置通知来源均消费同一个 `SourceType.displayLabel/displayMark` 展示策略，不再由 ViewModel、设置枚举和 UI 样式分别维护名称。
- 内部 `SourceType.JD_BAITIAO`、备份/数据库协议值，以及“京东白条 / 白条支付 / 白条”等 OCR 与历史通知输入别名继续保留，用于兼容旧账、旧备份和既有识别文本；兼容输入不得再作为用户可见平台名。
- 自动合同覆盖公开标签、圆标、设置来源名称和引导文案，展示层“京东白条 / 京东金融 / 白条”旧名称命中为 0；历史输入解析与截图平台分类回归仍通过。
- 最终门禁强制重跑：JVM 995 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build 与 `git diff --check` 通过。本轮未操作 OPPO、未改写历史流水，也未建立 checkpoint。

## 2026-07-24 截图提示主链与美团商家角色修复（当前事实）

- “点击收起”误入商家候选不是美团店名问题，而是页面操作角色过滤只接受少数尾部箭头；真实 OCR 把折叠箭头识别为 `へ` 后，控件再次绕回商家候选。当前共享角色层以“展开/收起操作词干 + OCR 可变箭头符号”识别页面控件，查看详情、联系商家、申请退款等同类操作也在候选生成前排除，不建立平台或店名白名单。
- 商品费用区店铺不再与页面顶部任意带箭头标题同级。订单商家由商品费用区域、店铺实体、同页实付/合计和空间位置共同确认；详情页顶部标题只保留为次级候选，没有商品费用区时仍可参与，但任意单条文字不能独自决定订单。
- 真实 OPPO 美团截图 `1140×2616` 已在空数据隔离 AVD 走生产 OCR 与生产裁决完成不写账回放：修复前为 `REQUIRES_REVIEW / 识别到多个商户`，修复后为 `IMPORTED / 已取得金额和商户`，真实店铺、结算金额与订单时间均形成唯一字段。原图及真实店名、地址和联系方式未进入项目仓库；公开测试夹具使用结构等价的虚构值。
- 截图提示不再依赖快速预判命中。完整 OCR 只要形成非 `IGNORED` 终态，就会建立同一 `captureKey` 的“正在录入 → 最终结果”会话；处理中与终态都必须由 `WindowManager` 回报实际挂载。终态未挂载时不得把媒体 ID 写入已处理历史，也不得删除外部截图；挂载等待有 7 秒上限，避免主线程或浮层权限异常把后台队列永久卡死。
- OPPO 已同证书、保留数据覆盖当前正式包。使用同一真实美团订单图创建一次新的系统截图媒体事件后，处理中浮层在截图时间后约 11.2 秒实际挂载，并稳定显示约 2.46 秒后切换为 `DUPLICATE` 终态；终态实际挂载、没有重复写账，测试副本只在终态挂载后删除。同一物理截图收到文件与多路 MediaStore 信号，但只执行一次最终裁决。
- checkpoint 前最终门禁再次强制重跑：JVM 994 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤基线 19/19 与 `git diff --check` 均通过。最终冻结包为 `app/build/outputs/apk/nanfeng/20260724_南枫记-Android_v1.0.0_正式版.apk`，大小 `92,717,852` 字节，SHA-256 `411f1ab23021fe05b5814798a1d7e97fd3d28e0980e87467d0034eeac5d3c3df`。
- 最终冻结包已通过相同证书门禁保留数据覆盖 OPPO；设备 `base.apk` 与本地正式包 SHA-256 完全一致，覆盖前后 `ceDataInode=1663076`，最终 `stopped=false`、截图前台服务 `isForeground=true`，双媒体监听 Job 与健康 Job 正常。本次重建后未再次制造测试流水；上方真实美团提示回放属于同一源码链的前一字节构建，不能冒充精确冻结包重新回放。

## 2026-07-24 高德聚合行程通用识别（当前事实）

- 真实失败样本为高德打车支付成功页，页面没有出现“高德”或“高德打车”品牌文字，只包含完成状态、实时单、行程操作、承运服务、结算金额和上下车时间。旧平台分类器一方面允许“高德打车”单词直接定平台，另一方面又把“全程”单词直接当成滴滴；快速预判还明确要求这类紧凑行程页静默。多个所有者互相覆盖，导致真实原图被误读为 `¥91.00 / ¥200.00` 后 `IGNORED`。
- 当前 `ScreenshotRideOrderEvidenceExtractor` 只建立多角色一致的行程候选：品牌或高德页面结构、完成状态、路线/司机/车辆/行程动作、唯一结算金额必须由不同证据相互印证。不存在任何 `GAODE + STRONG` 路径；“高德打车”、支付成功、实时单、全程、司机、金额中的任意单项都不能决定平台或订单，平台冲突、金额冲突和角色不足时不形成可写账结果。
- 同一共享模型覆盖无品牌实时单紧凑页、动态调价布局、有品牌完成页、显式实付/车费合计、预约单、不同承运商与车型，以及没有承运商时回退到“高德打车”。优惠、动态调价附加值、促销与广告金额不能替代结算总额；滴滴完整行程、高德促销页和孤立状态/金额/司机片段均不会进入高德订单链。
- 行程去重不要求订单号：有订单号时继续使用最强身份；没有订单号时，上下车时间组合形成行程身份，同页重截判为重复，不同行程时间仍为新记录。平台候选、快速预判、字段贡献和历史比较消费同一行程证据模型，没有承运商或金额白名单。
- 两张 OPPO 原始 `1140×2616` 高德截图已在独立 AVD 重新通过“不写账 OCR 诊断”：两张均为 `IMPORTED / 已取得金额和商户`，最终字段稳定为“风韵-经济型 / ¥9.44”。诊断前后流水 `13865→13865`、计入支出分值 `120328922→120328922`、截图证据 `220→220`，原图未进入项目仓库。
- 本节的高德识别结果已随上方最新正式包重新通过全量门禁；当前 APK、测试数量与 OPPO 安装事实以上方最新章节为准，旧单样本包不再作为完成证据。

## 2026-07-23 当前 checkpoint 重新发布 GitHub（当前事实）

- 私有仓库 `nanzhufeng/Nanfengji-Android` 的 `main` 已替换为当前 `ExpenseCaptureSystem/` 脱敏快照，仓库根目录不包含父级 `software-dev` 或其他工具项目。README 的首页、流水、图表、设置四图现统一来自同一份确定性合成演示账本：782 条、10 个一级分类，商家、金额、备注和时间组合均为虚构，不包含或映射真实消费记录。
- `v1.0.0` Release 已覆盖为 `20260723_Nanfengji-Android_v1.0.0_Release.apk`，大小 `92,685,084` 字节；从 GitHub 反向下载后 SHA-256 为 `c9b25e1302c7e5403ce08ca9d8ceb89e5ea67d2c71080230997441f6cf866ac2`，与本地冻结正式包完全一致。
- 远端源码继续排除 `verification/`、`artifacts/`、真实账单与数据库、APK/AAB、签名、凭据、`local.properties` 和构建缓存；Release APK 只作为发布资产存在，不混入源码树。本轮发布未操作 OPPO，也未重跑已完成的功能门禁。
- 本节只同步当前 GitHub 交付事实；消费日历、筛选承托、截图/OCR、六皮肤和其他已完成模块不重复沉淀。远端精确 `main` 与 `v1.0.0` ref 由最终发布核验和报告锁定，文档不自引用提交哈希。
- 合成账本由 `scripts/generate-github-demo-ledger.py` 生成，脚本固定随机种子并只允许写入 `/tmp/nanfengji-github-fixture.*` 下的空数据库；演示数据不会编入 APK，也不能写入真实设备或真实账本。

## 2026-07-23 第六次增量正式沉淀与本地 checkpoint（当前事实）

- 本轮只冻结上次 checkpoint `d9dda017ce27f44c21866782491ceb745a07ad54` 之后新增且已经有证据的内容：消费日历统一业务周期与金额字号、主导航左侧杂色高光移除，以及筛选承托板不得用透明渐隐掩盖中央圆球缺陷的根因边界。此前已经稳定的截图/OCR、导入导出、分类、六皮肤基础、系统手势和液态玻璃主体架构不重复改写。
- 最终门禁实际强制重跑：JVM 979 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤基线 19/19 与 `git diff --check` 均通过。既有测试源码仍有 `ExperimentalCoroutinesApi` opt-in 编译警告，属于非阻断清理项。
- 当前冻结产物为 `app/build/outputs/apk/nanfeng/20260723_南枫记-Android_v1.0.0_正式版.apk`，SHA-256 `c9b25e1302c7e5403ce08ca9d8ceb89e5ea67d2c71080230997441f6cf866ac2`，与 `app/build/outputs/apk/release/app-release.apk` 完全一致。
- OPPO 已按同证书、保留数据路径覆盖最终冻结包；设备 `base.apk` 与本地正式包 SHA-256 完全一致。覆盖前后 `ceDataInode=1663076`，最终 `stopped=false`、截图前台服务 `isForeground=true`。本轮未写入、删除、恢复或修改账本，也未把安装成功冒充消费日历的真机视觉复验。
- 共享产品反馈 SOP 与长期记忆只补充一条可跨项目规则：禁止用模糊、透明渐隐、灰板或遮罩隐藏相邻组件缺陷；必须回到形状所有者、裁切顺序、抗锯齿覆盖和图层合成修复。没有新建竞争 Skill，也没有重复沉淀已完成模块。精确 checkpoint 提交号由本轮最终报告提供，文档不自引用提交哈希。

## 2026-07-23 筛选承托板透明渐隐撤销与圆球根因边界（当前事实）

- 流水四项与图表三项的共享筛选承托板此前把底部 `7dp` 从灰色逐步降到完全透明，目的是弱化它与中央 `+` 圆球交叠时可能出现的白边。该方案没有修复圆球或缺口，反而让两个页面的灰底下沿长期含糊，属于用另一处视觉退化掩盖真实几何问题。
- 当前唯一共享 `FilterBar` 已恢复完整、不透明的圆角灰色底板；细微纵向明度变化只负责材质层次，底部不再使用透明、模糊或遮罩。流水和图表继续共用同一 `41dp` 高度、同一 `7dp` 底部叠合区及同一页面位置。
- 中央圆球的稳定底绘本身保持完全不透明，缺口与圆球继续由 `MainBottomBar` 的共享中心、半径和圆形裁切负责；筛选底板不再参与隐藏圆球缺陷。独立 Find N5 规格 AVD 的真实账本页面已实看流水四项和图表三项：底板边界清楚，中央圆球没有重新出现白边或底层横线。
- 定向 `BottomNavigationGlassContractTest` 新增反掩盖合同：筛选承托板禁止透明终点、模糊和 `graphicsLayer`，圆球底绘禁止半透明。JVM 979 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤基线 19/19 与 `git diff --check` 均通过。最终正式包已同签名覆盖 OPPO，设备包哈希一致、数据 inode 未变；本轮未操作真实账本。

## 2026-07-23 消费日历统一业务周期（当前事实）

- 消费日历此前把月份写死为 `1..12`，把年视图写成锚点前 5 年到后 4 年，标题和翻页又在 `SpendingCalendarCard` 单独计算；显示、查询和导航存在再次分叉风险。
- 当前新增唯一 `SpendingCalendarCyclePolicy`：年视图固定为尾数 7 开始、尾数 6 结束的十年段，例如 2026 年显示 2017–2026，2027 年切换为 2027–2036；月视图固定为 2 月至次年 1 月，1 月归入上一周期。
- `SpendingCalendarAggregator` 的查询范围与格子生成、页面标题及左右翻页全部消费同一策略。首页“本年消费”、流水、图表、账本日期和导入导出未改变。
- 周、月、年格子的金额字号现在按布局角色固定，不再因五位数、六位数而继续缩小；日视图因格子密度和金额长度差异较大，仍保留分档字号。定向合同覆盖 2026/2027 十年边界、1 月归属、2 月起始、次年 1 月结束、范围外金额排除、前后翻页与金额字号策略；独立 Find N5 规格 AVD 已用 13,865 条测试账本实看，最终正式包已安装 OPPO，但本轮未再次展开消费日历做真机视觉复验。

## 2026-07-23 GitHub 安全快照替换与项目文档上墙（当前事实）

- GitHub 交付现统一为“源码 `main` + README 当前截图 + Release 正式 APK”三件套。根 README 固定展示同一当前构建的首页、流水、图表、设置四张脱敏截图；`scripts/publish-github-release.sh` 在截图缺失、README 未引用截图或正式 APK 缺失时拒绝发布，上传后还会重新下载 APK 核对大小与 SHA-256，并清理同一 Release 中被替代的旧 APK。以后不得再把只推源码称为完整 GitHub 发布。
- 目标远端为私有仓库 `nanzhufeng/Nanfengji-Android` 的 `main`。发布仓库根目录只对应 `ExpenseCaptureSystem/`，不得把父级 `software-dev` 单仓库、其他工具项目或本机工作区一起推送。
- 新快照在原有可构建源码、正式资源和测试代码基础上，正式纳入项目 `AGENTS.md`、根 `README.md`、`design-qa.md` 与 `docs/`；其中 `docs/project-problem-retrospective/` 的 1 份总览和 5 份专题会随源码长期保留，不再出现“本机有沉淀、GitHub 没文档”的分叉。
- 发布排除规则明确禁止 `verification/`、`artifacts/`、真实图片、验收数据库、APK/AAB、签名与凭据、`local.properties`、IDE/Gradle/构建缓存进入远端。设备证据仍只留在本机受控环境，GitHub 只保存脱敏文字、合成夹具、源码测试和可维护文档。
- 本次替换包含此前已完成并实测的“系统导航手势区拒绝 App 普通点击”增量；正式门禁、发布快照审计和远端读取结果以本轮最终报告为准，不能用创建仓库或本地提交代替实际推送成功。

## 2026-07-23 底部系统手势区与 App 点击层彻底分离（当前事实）

- 用户指出的异常区域不是主导航胶囊或中央圆球，而是其下方带系统手势柄的整条系统导航区。页面和玻璃材质为了 edge-to-edge 可以绘制到该区域，但旧实现没有显式截断 App 触摸层，部分设备会把该区普通点击继续交给底部主操作，表现为点击空白系统区也进入“记一笔”。
- 当前不移动 `74dp` 主导航、不增加白/灰托底，也不改变四个页面与筛选栏几何；`MainBottomBar` 只在 Android 实际报告的 `WindowInsets.navigationBars` 高度上增加透明触摸隔离层。该层拒绝普通 App 点击，底边 Home/最近任务手势仍由系统优先处理；中央 `58dp` 圆球自身的可见点击面和无障碍动作保持原入口。
- 独立 Find N5 规格 AVD 安装当前 Debug 后完成真实输入：系统区 `y=2580 / 2600px` 各取左、中、右共 10 个点，均未进入记一笔；圆球中心 `570,2470` 仍正常打开编辑器；从物理底边上滑直接进入 Launcher。
- JVM 972 项强制重跑、Android 测试源码、Debug 构建、Release lint/build 与 `git diff --check` 通过。OPPO 已在证书 SHA-256 完全一致后通过临时目录执行 `pm install -r --user 0` 保留数据覆盖；安装前后 `ceDataInode=1663076`，最终 `stopped=false`、截图前台服务运行，设备与本地正式 APK SHA-256 同为 `d967898d17f3033563de25b750cda848d4d745966035bb7c5fb1f326081e5870`。本轮没有写入、删除或修改账本。

## 2026-07-23 第五次增量正式沉淀与本地 checkpoint（当前事实）

- 本轮只冻结上次 checkpoint `8569c47` 之后新增且已经有证据的内容：截图反馈与平台/金额/分类裁决、人工保存结果、模态背景分层、六皮肤中央主操作与青玉共享头图、首页本月入口、筛选承托与圆球几何、主导航轻量选中态，以及按主题整理的项目问题时间线。此前已经稳定的 OCR 总体架构、导出协议、分类目录、折叠屏、触觉、系统手势和液态玻璃折射基础不重复改写。
- 最终门禁实际强制重跑：JVM 972 项，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤基线 19/19、经验沉淀校验与 `git diff --check` 均通过。既有测试源码仍有 `ExperimentalCoroutinesApi` opt-in 编译警告，属于非阻断清理项。
- 当前冻结产物为 `app/build/outputs/apk/nanfeng/20260723_南枫记-Android_v1.0.0_正式版.apk`，SHA-256 `613b476dd3d9fb8d43de0050eeb4adaed180185491f0317b4edeb75e96e44e9c`，与本轮 `app-release.apk` 完全一致。本次沉淀没有重复安装 OPPO；最近同源码链真机证据继续以 `f2218f96…36e8e7` 为准，不把新构建冒充已安装包。
- `docs/project-problem-retrospective/` 只是通俗解释索引：高频截图录入与皮肤/UI 分别成篇，其余按数据、导出和工程验收拆分；所有技术结论仍回链到交接、决策和经验审计，不建立第二真相源。精确 checkpoint 提交号由本轮最终报告提供，文档不自引用提交哈希。

## 2026-07-23 项目问题时间线专题整理（当前事实）

- 新增 `docs/project-problem-retrospective/`，只把既有决策、交接和经验审计翻译为通俗问题时间线，不改变生产代码、业务规则或当前正式基准。总索引覆盖 2026-07-08 至 2026-07-23，并按“现象 → 原因 → 解决办法 → 最终经验”统一表达。
- 高频问题单独形成《截图录入、OCR 与提示稳定性》和《六皮肤与 UI 设计》两份专题；其余内容拆为数据准确性、导出/备份/交付、工程/设备/验收三份。历史阶段、被否定方案和当前风险均明确区分，文档通过相对链接回到 `decision-log.md`、`CURRENT_HANDOFF.md`、`app-development-experience-audit.md` 和 `design-qa.md`，不建立第二套技术真相源。
- 文档校验通过：6 个 Markdown、710 行，12 个专题相对链接与经验审计现有 27 个本地链接有效；无占位符、空壳或疑似秘密，`git diff --check` 通过。本轮未运行 App 测试、构建、模拟器或 OPPO，不用文档整理冒充功能复验，也未建立 checkpoint。

## 2026-07-23 主导航选中按钮轻量玻璃统一（当前事实）

- 用户否定的是主导航选中按钮自身的厚重塑料感，而不是主导航综合色或中央 `+` 球体：旧选中态使用 86% 不透明基础面、2.5dp 投影、完整内倒角、顶部 44% 拉丝白线和底部 3.2% 暗带，视觉上比导航条更实、更厚。当前唯一共享所有者仍为 `MainBottomBar.BottomItem`，首页、流水、图表、设置没有页面专属透明度或布局分支。
- 选中基础面透明度降为 62%，稳定皮肤综合色和文字不透明度保留；完整边框、内倒角和顶部拉丝白线全部删除，只保留宽而低强度的径向柔光。底部最深暗部降到 1.0%，投影降为 1.2dp，形成介于主导航玻璃与旧实心按钮之间的轻量选中态。中央 `+` 的 86% 球体材质、缺口几何、位置、阴影和页面筛选布局均未改变。
- 独立 Find N5 规格 AVD 已同视口实看首页、流水、图表与设置；OPPO Find N5 正式 Release 已实看真实流水和图表：顶部白线消失、底部重暗带消失，选中态仍可辨识且文字清晰。本轮未触发截图录入、导出、备份或账本写入。
- 最终门禁：JVM 972 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤基线 19/19 与 `git diff --check` 均通过。OPPO 经同证书门禁后保留数据覆盖，安装前后 `ceDataInode=1663076`、`stopped=false`，截图前台服务正常；设备、本地 Release 与正式命名 APK SHA-256 均为 `f2218f96d1397086d2116fde04d7c259b121ef8240401012d140493a0e4368e7`。本轮未建立 checkpoint。

## 2026-07-22 流水与图表筛选栏统一高度及圆球叠合（当前事实）

- 流水四项与图表三项虽然已共用 `FilterBar`，但实际仍存在三处分叉：流水外层使用 `MainBottomNavigationContentInset + 1dp`、图表使用 `+11dp` 并追加 `7dp` 顶距，流水包装函数内部又私自增加 `8dp` 底部 padding。因此源码看似共享，真机实际纵向边界仍相差约 `22px / 8dp`。
- 当前筛选栏显式固定为 `41dp` 总高度；按钮内容保持原约 `30dp`，承托板底部单独保留 `7dp` 灰色叠合区。主导航唯一提供 `MainBottomFilterBarBottomInset = 71dp`，流水和图表只消费该值；页面包装层禁止再次修改筛选栏位置。
- Find N5 规格独立 AVD 与 OPPO 真机的最终坐标完全一致：两页筛选文字均为 `y=2339–2380px`，实际触控边界均为 `y=2293–2426px`，中央 `+` 圆球从 `y=2393px` 开始覆盖承托板中央下沿；文字结束到圆球顶部仍有 `13px` 安全距离。灰板被圆球自然遮住，三项/四项按钮均未被遮挡或裁切。
- 圆球交界异常不是按钮颜色问题：旧代码里圆球中心与主导航缺口中心垂直错开 `4dp`，圆球半径又只比缺口大 `1.75dp`，四页都会露出浅色背景，只是底图不同导致显隐不同。当前由容器 `74dp`、主条 `58dp`、垂直内距 `2dp`、圆球直径 `58dp` 与偏移 `-9dp` 共同推导缺口中心为 `8dp`，圆球、缺口及按压裁切使用同一中心。随后真机放大又证明二值光学排除会让主导航高光在圆球两侧形成硬切：旧矩形/圆形裁切、完整顶部镜面线及沿缺口内倒角均已从生产路径删除，只保留两侧渐隐焦散和下缘柔和暗部。该阶段使用的“筛选承托板底部 `7dp` 透明渐隐”已被顶部 2026-07-23 根因修复明确撤销：承托板恢复完整不透明边界，圆球问题只能由圆球自身几何与合成负责。
- 最终门禁：JVM 972 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤基线 19/19 与 `git diff --check` 均通过。OPPO 经同证书门禁后保留数据覆盖，安装前后 `ceDataInode=1663076`、`stopped=false`；当前本地 Release SHA-256 为 `40d811a6de646ff62f284cfa206716a554abc95a4fb2434fbbcf552af007c0b9`。本轮未建立 checkpoint。

## 2026-07-22 支付宝 Apple Gift Card 平台、币种与分类裁决闭环（当前事实）

- 目标流水当前显示为“储值转移 / 支付宝 / CNY / Pockyt Shop · Apple Gift Card（206.04美元）/ 1397.94”，但这是用户在旧版自动识别错误后手动修正的结果，不能反推旧自动链路正确。真实缺陷同时存在于平台、币种和分类：支付宝“账单详情”标题出现单字 OCR 误差后平台可能退化为图片或错误平台；页面出现“206.04美元 / Gift Card US”时旧逻辑错误地把礼品卡面值币种当成实际扣款币种；Apple Gift Card 也没有进入共享分类语义目录。
- 当前平台裁决新增支付宝账单结构证据：“全部账单 + 付款方式 + 支付时间”同时出现即构成强证据，不依赖“账单详情”四字必须完全识别，也不把任意弱关键词组合升级成支付宝。结算币种改为以实际扣款字段为准：`1397.94元（206.04美元）`记录 `CNY 1397.94`，括号内美元只保留为礼品卡面值备注；只有页面没有人民币结算证据时才允许美元成为交易币种。
- Apple Gift Card / GiftCard 语义已进入唯一分类目录，默认选择“会员订阅 · Apple”，匹配不再受英文大小写影响。事件仍为储值转移 `TRANSFER`，不计入生活支出；没有把礼品卡购买误改为普通消费。
- 真实 `1140×2616` 支付宝原图在独立 AVD 通过“不写账 OCR 诊断”：6 路 OCR、约 2.335 秒完成，截图裁决为 `IMPORTED`，原因是“已记录储值或充值，不计入生活支出”，诊断前后流水、支出与截图证据计数均为 0。平台、币种和分类的精确字段由同一真实 OCR 文本进入生产裁决器的回归合同验证；没有用理想化文本替代真实 OCR，也没有在 OPPO 重放这张已存在的账单制造重复记录。
- 最终门禁：JVM 972 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build 与 `git diff --check` 均通过。OPPO 经证书一致门禁后使用正式 Release 保留数据覆盖，安装前后 `ceDataInode=1663076`、`stopped=false`，截图前台服务恢复；流水总数保持 13871 条，用户手动修正的目标记录未改写、未重复新增。设备、本地 Release 与正式命名 APK SHA-256 均为 `99756d03cedac7c2c9c5dfb1b974ad05ee5697aa16645cc48fe70cfe9f6c16a9`。本轮未建立 checkpoint。

## 2026-07-22 美团真实订单、人工保存与截图提示稳定性闭环（当前事实）

- 本轮真实失败样本是美团订单详情，不是支付宝：页面店铺为“满佳壹超市（相城中心店）”，商品共 15 件，订单级实付款为 `¥26.05`。旧规则把商品行 `实付 0.51 / 5.81 / 0.58` 与订单结算额并列竞争，又把“感谢您对美团的信任，期待再次光临”升级成商家主体，导致金额/商家冲突和待核对。当前结算裁决只允许订单级“实付款”压过商品行，完成页感谢/信任/再次光临文案统一归为非商家角色；同一真实截图零写入回放由 `REQUIRES_REVIEW` 转为 `IMPORTED`，商家冲突消失，金额保持 `26.05`。
- 截图提示不再使用固定 8 秒自动消失。快速预判实际挂载后，处理中浮层由同一截图的成功、重复、待核对或失败终态原位接管；45 秒只作为异常卡死的安全回收。旧截图终态不能取消或覆盖更新截图会话，处理中最短可见 1.2 秒、终态固定 4.5 秒。OPPO 最终实测截图后 `813ms` 挂载处理中提示，6 秒画面仍持续，`7.662s` 原位切换为“已识别，重复记录未入账”，无闪没或空档。
- 同一订单在截图区域没有订单号/订单时间时，普通一小时窗口不足以防止稍后重截。当前新增强内容指纹：仅当平台/实付兼容、商品件数相同且至少两条商品内容一致时，才允许在 24 小时内跨窗口判为同一订单；同商家、同金额、同件数但商品不同仍是新订单。最终 OPPO 再截图裁决为 `DUPLICATE`，没有再新增第四条。修复前验证产生的 `07-22 21:15 / ¥26.05` 测试流水已通过 App 正式左滑删除动作精确清理，今日支出由 `¥106.41` 恢复为 `¥80.36`；对应的旧版商家冲突待核对任务已通过 App 正式“不录入”动作结束。`07-22 19:24` 原始流水及其他账本记录未动，没有直接修改数据库。
- 人工录入保存现在返回结构化 `LedgerMutationResult`：只有 `Created / Updated` 才退出表单；拒绝或异常保留全部输入并显示中文原因，保存期间防重复点击。独立 AVD 已实际保存并用正式删除动作清理测试行，未把测试账目留在账本。
- 最终门禁：JVM 970 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤基线 19/19 与 `git diff --check` 均通过。OPPO 使用同签名正式 Release 保留数据覆盖，`ceDataInode=1663076`、`stopped=false`、截图前台服务和双卷 Job 正常；设备、本地 Release 与正式命名 APK SHA-256 均为 `18f6753b67960aba632a2000357ef77c713a5f6de8835ce54dbe0fcffb8b223f`。本轮未建立 checkpoint。

## 2026-07-22 模态遮罩白边根因级修复（当前事实）

- 用户截图中的圆球白边不是单一颜色或缺口半径错误，而是 `ModalBackdropHost` 对整棵 Activity 根节点执行无边界模糊：页面、玻璃导航、中央圆球和高光先合成，再一起扩散；遮罩变暗后，圆球裁切边缘的亮像素被放大成白圈。
- 当前背景合成改为三层唯一协议：页面内容通过 `modalBackdropContentLayer` 单独柔化；主导航、中央圆球和导航文字不参与背景模糊，只接受 Host 的中性全屏压暗；Dialog 前景保持清晰。独立 Dialog 不再添加系统 `FLAG_DIM_BEHIND / FLAG_BLUR_BEHIND`，避免平台再次对整张 Activity 做不可控合成。
- 分类管理、设置数据确认、自动备注确认和订阅归档原先直接调用 Material `AlertDialog`，现统一收回 `AppAlertDialog`；日期、皮肤与导出弹窗继续消费相同模态进度。禁止页面私自恢复默认 dim/blur，后续新增确认窗也必须走共享入口。
- 独立 Find N5 规格 AVD 已实看普通圆球、皮肤选择 Dialog、旧式数据清除确认窗与真实按压状态：遮罩后主导航和圆球均匀变暗、圆周无白线/白底/亮像素外溢，页面内容柔化，前景弹窗清晰。本轮未操作 OPPO、未保存或清除模拟器账目。
- 最终门禁：JVM 960 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤基线 19/19 与 `git diff --check` 均通过。当前正式 APK SHA-256 为 `198840faf90be78580d33eda170b7314ceb9604dc52465edbd18877bc33a8ff8`；本轮未覆盖 OPPO。

## 2026-07-22 首页本月消费默认打开详细支出（当前事实）

- 首页“今天消费 / 本周消费”原本使用专用 `HOME_SPENDING` 入口，流水页以 `FLAT_DAILY_SPENDING` 直接展示每日详细支出；“本月消费”却误走普通 `GENERIC` 分组入口，因此仍需手动展开。当前本月卡片已复用同一专用入口，导航允许范围扩展为今天、本周、本月，年度摘要继续使用普通分组流水。
- 影响范围只包含首页本月消费入口与导航允许范围；底部主导航进入流水、流水页筛选/分组状态、首页年度消费及账本查询真值均未改变。定向回归覆盖首页入口合同、导航状态和流水展示模式。

## 2026-07-22 截图处理中与最终结果提示时序闭环（当前事实）

- 真机偶发“没有成功提示 / 只出现一条 / 提示闪没”的剩余根因是反馈协调器只等待快速 OCR 预判完成，却没有等待主线程浮层真正挂载。完整 OCR 可以在预定的 0.8 秒展示点之前完成，最终结果随后取消尚未显示的处理中任务；此前“至少可见 1.2 秒”只约束已经挂载的浮层，不能保护仍在主线程队列中的展示请求。
- 当前唯一链路改为“预判命中 → 等待 `WindowManager` 确认处理中浮层实际挂载 → 完整 OCR / 裁决 → 保证最小可见时间 → 原位切换最终结果”。浮层权限缺失、截止点错过和 `addView` 失败均返回明确的 `PRESENTATION_FAILED`，不再把调用过 `show` 冒充用户已经看到；成功、重复和失败终态新增 `terminal_attached / terminal_failed` 诊断，后续可以直接区分 OCR、主线程与 ColorOS 窗口层。
- OPPO 已核对同一证书后通过 `pm install -r --user 0` 保留数据覆盖正式 Release；数据 inode 仍为 `1663076`，包为 `stopped=false`，specialUse 前台服务、external / external_primary 双媒体 Job 与健康 Job 均在。美团订单详情保持前台、南枫记 Activity 未打开时连续两轮系统截图：分别在截图后 `810ms / 807ms` 实际挂载处理中浮层，最终都记录 `terminal_attached kind=DUPLICATE`，没有重复写账；外部测试截图按既有策略自动删除。
- 最终门禁：JVM 957 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤基线 19/19 与 `git diff --check` 均通过。设备与本地正式 APK SHA-256 同为 `1114dd0f599e135c8001df4c7073904fbb3bfb8793bfabb61e6bbfc91eabef11`。本轮保留此前尚未提交的皮肤视觉成果，未建立新 checkpoint。

## 2026-07-22 六皮肤中央主操作配色与青玉头图冷白提亮（当前事实）

- 中央 `+` 不再复用 `navSelected / secondaryAccent`，新增六皮肤唯一 `centerAction` 令牌。玄岩雾金与绛绡柔金保留为已确认基准；其余四套统一收敛到更明亮、更饱和的高级暖色家族：青林枫橙、枫绯珊瑚绯、铜棕赤陶橙红、青玉琥珀杏橙。六套通过红/橙/橙红/黄色的色相与明度差异建立身份，不再出现灰蓝、灰绿或紫色塑料感，同时不改变球体光照、导航选中态和页面几何。
- 青玉流岚正式头图资产、叶片大小/位置、流线与裁切均未重绘。`AppSkinVisualRecipe` 新增默认关闭的头图整体洗色配方，只有青玉以 14% 冷中性近白覆盖校正原图暖黄/暖红偏色；左侧文字保护层同步改为冷白并降低到 44%。首页、设置当前皮肤长条和皮肤滚筒现在全部消费共享 `AppSkinHeaderArtwork`；长条/滚筒只传入配方拥有的裁切对齐，因此冷白提亮完整同步，其他五套保持原图。
- 独立 Find N5 规格 AVD `emulator-5580` 已按同一设置页状态逐套实看六色球体；明暗跨度均接近绛绡，不出现深色硬边或厚重 3D。青玉首页、设置长条和皮肤滚筒均为冷中性高明度，仍比普通白卡略低一阶；验收后已恢复青玉偏好，未保存、导入或修改账目。本轮未操作 OPPO。
- 最终门禁：JVM 955 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤基线 19/19 与 `git diff --check` 均通过。Debug APK SHA-256 为 `b4de4ea63d80c168fc23f30f41746fce8e40a4594e96dd5e52ef4764b0ef3a8d`，独立 AVD 安装包哈希与其一致；Release 原始产物及 `20260722_南枫记-Android_v1.0.0_正式版.apk` SHA-256 均为 `4b6f7b3184fcf2ae9f05da77bb6e569cdd09f2ee90dfc699e67af10bef11fa70`。本轮尚未建立新 checkpoint。

## 2026-07-22 第四次增量正式沉淀与本地 checkpoint（当前事实）

- 本轮只固化上次 checkpoint `6f0b436` 之后新增的 Android 底部系统手势所有权修复；此前完成的玻璃导航材质、截图录入、支付宝裁决、导入导出、皮肤、中心球、筛选承托与触觉规则不重复改写。
- 新增经验链为：根窗口隐藏导航栏并使用 transient-bar 行为导致首次底边上滑只召回黑条；把系统安全距直接加入 App 布局又错误抬高主导航。最终由 `SystemGestureNavigationPolicy` 恢复透明可用系统栏与默认系统行为，App 保持原导航/筛选/内容几何，不自造退出手势或手势排除区。
- 项目 [context](../context.md)、[经验审计](../app-development-experience-audit.md)、[架构所有权](../architecture-governance.md)、[决策记录](../decision-log.md)、[Design QA](../../design-qa.md) 与 [持久验证证据](../../verification/system-gesture-20260722) 已增量更新。共享南枫记 UI 平台适配/QA 与产品反馈 SOP 只新增系统手势规则，没有创建竞争 Skill；长期记忆只新增一条跨项目偏好。
- 最终自动门禁、冻结正式 APK 哈希与 checkpoint 精确提交号以本节完成后的最终报告为准；文档不自引用提交哈希。本轮不推送远端，不清理或覆盖项目外文件。OPPO 在最终冻结构建前断开连接，因此设备证据与冻结产物证据分层记录，不冒充精确同包复验。

## 2026-07-22 底部系统上滑手势所有权修复（当前事实）

- 根因不是玻璃导航的透明材质，而是根 Activity 主动隐藏系统导航栏并使用 `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`：第一次底边上滑会被消费为“临时显示系统栏”，形成黑条；导航栏隐藏后 App 又无法稳定获得底部系统手势安全距，滚动页面可能先响应。
- `SystemGestureNavigationPolicy` 现在保留 edge-to-edge，但始终显示透明导航栏、关闭系统对比度托底并恢复默认系统栏行为；没有实现 App 私有“上滑退出”。系统手势修复不得改变既有 App 几何：`MainBottomBar` 仍固定为原 `74dp` 底部位置，首页、流水、图表、设置的内容和筛选安全距也维持原值；页面背景继续延伸到系统底边，不恢复白色或灰色托板。
- 独立 Find N5 规格 AVD 使用手势导航完成真实输入复验：从屏幕最底边上滑 5/5 次一次返回 Launcher，0 次弹黑条或滚动页面；从内容区起滑仍正常滚动并保持 App 前台。OPPO 最终正式包复验中，主导航四项像素边界与安装前完全一致（`y=2464–2597`），最底边上滑一次直接进入 ColorOS Launcher。
- 最终门禁：JVM 953 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤基线 19/19 与 `git diff --check` 均通过。checkpoint 冻结正式 APK SHA-256 为 `3f6904ea5e109d11ac895e49b866e878e6dd34e398c9b0324e22e191e32a6d49`；连续 Release 重建因 Android 签名/ZIP 元数据导致字节哈希变化，故该值只标识本次冻结产物，不冒充可复现源码哈希。OPPO 已验收同源码链正式包 `579967d0…7b43b`：安装前后数据 inode 均为 `1663076`、流水均为 13,868 条，截图前台服务保持运行；设备在冻结产物生成前断开，本轮未把 `3f6904…` 精确覆盖到真机。

## 2026-07-22 第三次增量正式沉淀与本地 checkpoint（当前事实）

- 本轮只固化上次 checkpoint `025352c` 之后新增且已验收的内容：全页面皮肤渐变/姓名水印、截图有序历史与单会话提示、支付宝详情页结构化商户/实扣裁决、卡片同色环图中心球、四页中央圆球稳定底材、流水全高内容边界及流水/图表共享紧凑筛选承托板。此前已完成的 OCR 总体架构、批量导入、导出、分类、响应式、触觉、皮肤滚筒和液态玻璃折射不重复沉淀。
- 项目 [context](../context.md)、[经验审计](../app-development-experience-audit.md)、[架构所有权](../architecture-governance.md)、[决策记录](../decision-log.md) 与 [Design QA](../../design-qa.md) 已只更新受影响事实。共享 `design-apps-with-nanfengji-ui` 增补页面背景/水印、同色中心材质和紧凑筛选承托规则；`develop-apps-with-nanfeng-product-standards` 的诊断规则增补操作身份、终态防倒灌和有序历史。没有创建第二个竞争 Skill，也没有重复复制旧章节。
- JVM 953 项已使用 `--rerun-tasks` 强制重跑，结果为 0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤基线 19/19、经验沉淀校验、两个共享 Skill 校验与 `git diff --check` 均通过。测试源码仍有既有 `ExperimentalCoroutinesApi` opt-in 编译警告，不影响本轮门禁，未借 checkpoint 顺手扩大清理。
- 当前正式产物为 `app/build/outputs/apk/nanfeng/20260722_南枫记-Android_v1.0.0_正式版.apk`，SHA-256 为 `7c3cf07af7a70f0469a38b908766e13f28de21f8133b8c6eaceb0919f13510e4`，与 Release 原始产物一致。OPPO 当前安装的是生产代码一致的上一轮视觉验收包 `58f8994d…0111baf`，`stopped=false`、截图前台服务运行，13,868 条流水只读验收未改数据；沉淀阶段没有为纯文档/Skill 固化重复安装，也没有再次触发截图、导出或写账。
- checkpoint 只包含 `ExpenseCaptureSystem` 当前成果；Git 根目录外层未跟踪 `.DS_Store` 明确排除，不删除、不提交。文档不嵌入自引用提交号，精确 commit 由本轮最终报告给出。

## 2026-07-22 流水与图表共享紧凑筛选承托板（当前事实）

- 流水四项与图表三项底部筛选继续共用唯一 `FilterBar`；当前只在筛选按钮行自身增加 `18dp` 圆角的紧凑灰色承托板，不给页面底部恢复整块白板、灰板或阴影区域。流水列表和图表内容仍可自然延伸到筛选行及玻璃导航后方。
- 承托板由当前皮肤页面底色与正文色按 `3.5% → 5.0% → 6.8%` 连续混合生成轻微纵向灰阶，配合克制边界；不同皮肤可维持一致的中性灰层级，但不会回到旧版 `98%` 不透明白色胶囊。按钮原有橙/绿/蓝角色色、尺寸、位置与点击区域均未改变。
- 独立 Find N5 规格 AVD 已完成空状态流水/图表同视口复验；OPPO 真实 13,868 条流水已完成不写账实看，承托板只包住筛选行，列表卡片仍可见于其后方。本轮未保存、编辑、导入或删除流水。
- 最终门禁：JVM 953 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint、Release 构建、六皮肤基线 19/19 与 `git diff --check` 均通过。正式 APK SHA-256 为 `58f8994d06deca8e58598e45c0f53b9563e7bf87e64f76bbed6ab6b430111baf`，OPPO 安装包与本地产物哈希一致，`stopped=false`，截图前台服务保持运行。

## 2026-07-22 流水底部灰板移除与四页中央圆球统一（当前事实）

- 流水页多出的底部灰板不是共享筛选栏重新绘制了白底，而是页面把 `MainBottomNavigationContentInset + 58.dp` 加在整个固定 `Column` 外层，直接截短 `LazyColumn` 视口；真实流水到该边界便停止绘制，剩余区域只显示空背景，视觉上形成遮挡明细的整块灰板。当前页面主体保持全高，安全距离迁移到 `LazyColumn.contentPadding`；明细可以自然延伸到筛选栏和玻璃导航后方，最后一条仍能滚到导航上方完整阅读。
- 首页、流水、图表、设置的中央 `+` 继续共用同一组件，但半透明圆球不再直接混合页面白卡、筛选边界和导航背板。圆内新增与当前皮肤页面底/强调色匹配的稳定底材，再叠原有 86% 半透明球面；不同页面只能改变圆球外部的背景，不能在圆内形成横向硬边或改变设计风格。
- 圆球边缘暗部由旧版非单调的 `1.0% → 3.2% → 2.2% → 4.5%` 改为从半径 64% 开始的 `0.6% → 1.4% → 2.6% → 3.6% → 4.5%` 连续递增；首页既有亮心、颜色、透明度与几何不变，底部不再出现明显明暗交界。
- 独立 Find N5 规格 AVD 已用同视口对照四页，圆球内部均无横线且明暗一致。OPPO 真实 13,868 条账本的流水页已完成不写账实看：灰板消失，筛选按钮位置/角色色不变，列表卡片可见于悬浮导航后方；本轮未保存、编辑、导入或删除流水。
- 最终门禁：JVM 952 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint、Release 构建、六皮肤基线 19/19 与 `git diff --check` 均通过。正式 APK SHA-256 为 `b8cefd827a1889d4c83406d52491c7cc03eaad2bedef077a4f84d55328595c27`。

## 2026-07-22 图表中心球皮肤同色与连续体积增强（当前事实）

- 环形图中心球不再硬编码纯白/中性灰，而是以当前皮肤图表白卡实际使用的 `surface → surfaceRaised` 近白色相为基底；中心高光仍保持白球观感，边缘只混入极低比例的当前皮肤正文色。球体不会跟随选中分类或彩色环段变色，选中反馈仍只发生在对应环段。
- 径向明暗由原先“约 58% 半径保持纯白、最后一圈集中收暗”改为覆盖完整半径的九节点单调过渡：亮心从中心开始缓慢回落到同色基底，再连续进入柔和暗边。体积感增强，但不存在方向性斑块、白色硬圈、灰色色阶或突然断层。
- OPPO Find N5 当前铜棕弦影皮肤真机实看通过：中心球亮心像素约为 `(255,254,253)`，周围图表卡约为 `(255,254,252)`，综合色相只差 1 个通道值；边缘保持暖中性收暗，真实账本的外环、9 项图例、比例、文字和选中交互均未改变。本轮未保存、编辑、导入或删除账目。
- 最终门禁：JVM 952 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint、Release 构建、六皮肤基线 19/19 与 `git diff --check` 均通过。正式 APK SHA-256 为 `e18ab5854a00dceae04b4286e551a1f56731f2dd8dba80e77f1d16ddf2679519`。

## 2026-07-22 底部筛选托底移除与导航交互面透明度统一（当前事实）

- 流水底部多出的白色胶囊来自共享 `FilterBar` 自行绘制的 98% 不透明白底与整圈描边，流水页又在其外层叠加整块阴影。当前共享筛选栏只负责排列独立筛选按钮，不再绘制托底、外框或整块阴影；流水与图表同步消费这一结构，页面灰白背景可连续延伸到悬浮主导航。
- 主导航选中胶囊和中央 `+` 统一使用 86% 交互玻璃基础面，介于导航稳定综合色与旧实心按钮之间；文字和 `+` 符号仍保持完全不透明。选中态的下缘暗带、内倒角暗部和投影以及圆形按钮的边缘压暗均已减弱，体积主要由透明层次和局部亮部表达，不再出现明显深色底块。
- 独立 Find N5 规格 AVD 已实看首页、流水与图表：流水四个筛选按钮位置、角色色与点击区域不变，整块白色托底消失；图表三筛选同步无托底；四个主页面共享同一按钮透明度与暗部参数。本轮未保存模拟器账目。
- 最终门禁：JVM 952 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint、Release 构建、六皮肤基线 19/19 与 `git diff --check` 均通过。正式 APK SHA-256 为 `61cb8df38a23a16a9aee0fa923e68ec5425ec5823b1ddaa92c812306017fdf11`。

## 2026-07-22 截图提示稳定性与支付宝账单详情统一裁决（当前事实）

- 真机反复提示/不提示的直接根因不是 OCR 速度，而是已处理媒体 ID 使用无序 `SharedPreferences.StringSet` 后再截取末尾 200 项；集合重排会让两张旧图轮流被淘汰，前台服务每 5 秒完整扫描时便在 `1000154931 / 1000154932` 之间交替 OCR。当前唯一真相改为有序持久历史，进程内同步更新，容量提高到 2048；旧集合只保留迁移兼容，不再参与淘汰顺序。
- 截图提示改为按 `captureKey` 管理单一活动会话：无关截图不能关闭当前提示；新截图会取消旧截图尚未展示的终态；“正在录入”至少可见 1.2 秒后才允许切换完成/失败；人工复核窗口先接管再撤下处理中提示，避免闪现、空档和旧消息倒灌。
- 支付宝账单详情采用页面结构统一裁决：标题到“交易成功”之间、紧邻主负金额的主体是商户和实际扣款；订单金额、立减、付款方式、商品说明、支付奖励与收款方字段只描述组成或角色，不能竞争主商户/实扣金额。标题允许合并返回箭头和标签，例如真实 OCR 的“く账单详情 | 全部账单”，不再要求 OCR 完美等于固定标题。
- OPPO 真实支付宝原图已在独立 AVD 的不写账诊断模式完整 OCR：修复前为 `REQUIRES_REVIEW`（多个商户、无唯一结算额），修复后为 `IMPORTED`；诊断前后流水、计入支出和截图证据均为 0，真实 OCR 合同固定“串门迎友阁 / ¥49.99 / 2026-07-21 19:23:03”。
- 最终门禁：JVM 951 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint、Release 构建、六皮肤基线 19/19 与 `git diff --check` 均通过。正式 APK SHA-256 为 `254fb2ce719e4654bf90a3e48812031294a39dcbf6ab608f466e40bdac9cd9ce`。
- 正式 APK 已与 OPPO 现有包核对同一证书后通过 `pm install -r --user 0` 保留数据覆盖；设备包与本地包哈希一致，`stopped=false`，前台截图服务、双媒体卷内容 Job 和健康 Job 均在。覆盖后观察超过 8 个 5 秒巡检周期，旧媒体 ID 交替 OCR 日志为 0；本轮未创建、修改或删除真机流水。

## 2026-07-22 全页面皮肤渐变背景与姓名水印（当前事实）

- 首页、流水、图表、记一笔、设置及导入/恢复/复核等页面已统一由 `AppSurfaceBackground` 提供背景；页面根不再各自覆盖一层纯灰底。顶部综合色仍按当前皮肤把灰白底与深色面混合 24%，但纯深色区收至页面高度 6%，并在 46% 高度前通过六节点渐变基本回到原灰白底，避免主题色影响整页。
- 上部背景加入渐变大字水印“南烛枫”：`160sp`、`4sp` 紧字距、斜转 `-18°`，固定锚定在顶部页头安全区 `24dp`，不再按整页高度下移。字面所有渐变端点都由顶部深色背景向白色提亮，最低亮度端也不会混回暗底；可见度以透明度渐入渐出，而不是用暗字伪装水印。水印允许被标题、头图与白卡自然遮挡，位置、材质、颜色和透明度均由共享背景与六皮肤令牌唯一拥有。
- 独立 Find N5 规格 AVD `emulator-5580` 已实看图表与设置最终状态：顶部仍有明确皮肤深度，主题色影响范围明显缩短；超大字标位于卡片后方，字面亮度连续变化且没有统一白色块面；灰白下半区、高明度白卡、底部玻璃导航和所有点击区域均未受影响。本轮未操作 OPPO，也未保存测试账目。
- 最终门禁：JVM 947 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint、Release 构建、六皮肤基线 19/19 与 `git diff --check` 均通过。正式产物 `app/build/outputs/apk/nanfeng/20260722_南枫记-Android_v1.0.0_正式版.apk` 与 Release 原始产物一致，SHA-256 为 `83bde276133b4028f05dc927f7ac96385e9f8456a99680a0ee2f4530057af7e1`。

## 2026-07-22 最终回归、增量正式沉淀与本地 checkpoint（当前事实）

- 本轮只沉淀上次正式审计后新增且已有证据的内容：悬浮主导航的稳定综合色/局部折射/清晰前景三层关系、中央圆形主操作的单一几何所有者，以及多任务并行时的独立模拟器隔离。OCR、导入、导出、分类、响应式、触觉和交付规则没有变化，不重复改写。
- `docs/context.md`、`docs/app-development-experience-audit.md` 与 `docs/architecture-governance.md` 已同步当前所有者、正式产物、证据矩阵和风险。共享 `design-apps-with-nanfengji-ui` 已增补玻璃材质、圆形交互几何和跨页面/设备隔离 QA；`develop-apps-with-nanfeng-product-standards` 的反馈 SOP 已增补“白边/方形反馈必须回到形状所有者修复”的规则。没有创建第二个竞争 Skill，也没有复制既有完整经验。
- JVM 944 项已使用 `--rerun-tasks` 强制重跑，结果为 0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint、Release 构建、六皮肤基线 19/19 与 `git diff --check` 均通过。测试源码仍有既有 `ExperimentalCoroutinesApi` opt-in 编译警告，不影响本次门禁，但应在后续单独清理。
- 当前正式产物为 `app/build/outputs/apk/nanfeng/20260722_南枫记-Android_v1.0.0_正式版.apk`，SHA-256 为 `b6eb0a7d9ba9db31fd1f944724832ace2f8f3bfa4d1e0d4c94a4943a97f3cf6e`；与 `app/build/outputs/apk/release/app-release.apk` 完全一致。本轮没有安装或操作 OPPO，没有重跑真实截图后台、真实导出、真账本或 6×7 全矩阵；对应结论只继承已锁定的同代码链证据，不冒充重跑。
- `.DS_Store` 已加入项目忽略规则，没有删除用户文件。checkpoint 完成后的精确提交号在本轮最终报告中给出；文档使用“当前分支 tip”避免自引用提交哈希。

## 2026-07-21 底部主导航液态玻璃与系统手势安全区（当前事实）

- 主导航不再占用 `Scaffold.bottomBar` 的实体布局位，也不再在导航下方铺设白色托底。页面背景和可滚动内容保持全高，导航作为独立悬浮层覆盖其上；页面根提供 Haze 背景源，导航文字、选中态与 `+` 前景作为独立兄弟层绘制，背景光学处理不会软化可读内容。
- 流水和图表的固定筛选栏没有被重新布局：共享 `MainBottomNavigationContentInset = 74.dp` 只用于恢复旧版底部控件边界，首页列表底部、流水列和图表固定筛选栏分别在自身所有权内避让主导航。底部导航本体保持 `74dp` 高度；`+` 从 `-13dp` 下移到 `-9dp`，流水与图表筛选栏各下移 `4dp`。流水四个筛选恢复原角色色：时间橙、分类绿、平台蓝、范围橙，不再被单一皮肤强调色覆盖。
- 玻璃材质保留每套皮肤的克制色偏，并由两层独立背景采样共同建立厚玻璃：底层使用 `24dp` 位移与 `19.20dp` 磨砂柔化，细节层使用 `40dp` 位移、`1.40dp` 低模糊和 34% 合成强度保留弯曲后的边缘。AGSL 各向异性柱状透镜的光学功率会随胶囊位置连续变化，横纵直线穿过玻璃时会局部聚拢、放大和弯曲，不再只是整体缩放或均匀模糊。
- 本轮确认并修复了此前反复“看不出折射”的唯一根因：`RuntimeShader` 曾先处理 Haze 的整屏捕获、再由内层裁切，导致导航内外同时位移而失去局部对比。共享背板现在强制先按胶囊 `clip`、再执行折射，回归合同固定该修饰器顺序；前景文字和选中态继续位于光学层之外，始终保持清晰。Android 13 及以上使用 `RuntimeShader + RenderEffect`；较低系统保留 Haze 与边缘层级作为降级路径。
- `+` 与横向胶囊不再使用完全等半径镂空：`58dp` 圆形按钮覆盖 `27.25dp` 半径缺口，预留抗锯齿与像素取整安全量，亮色页面不会从圆周或按钮上缘漏出白底。按钮继续使用皮肤强调色，并以偏心亮心、连续暗边和同曲面模糊底光建立球体；不再绘制外圈白线、完整亮弧或额外圆形托底，也不采样页面背景。
- 四个主页面现由同一套“稳定色层 + 折射细节层 + 前景层”组成：页面实景只影响玻璃内的弯曲与纹理，不再改变导航的主色和不透明度；选中项也先铺同一套与页面无关的实体底，再叠加皮肤高光。铜棕弦影最终实测的导航底色 RGB 分别为首页 `(170,155,149)`、流水 `(168,153,146)`、图表 `(168,153,146)`、设置 `(170,155,148)`，选中项分别为 `(163,128,107)`、`(163,129,108)`、`(162,128,106)`、`(162,128,106)`，通道差仅 0–2，不再出现流水页单独更透或更灰。
- 流水页此前确有一处结构差异：固定筛选栏被放在内容 `Column` 内，而图表页使用页面背景上的独立固定控件层，导致 Haze 在底部采到的层级组合不同。现已统一为“全高页面背景 → 可滚动内容 → 固定筛选覆盖层 → 主导航光学层”；没有增加 `LEDGER` 专属透明度补丁。四个筛选按钮和流水导航的可访问性边界在重构前后逐像素一致，页面布局未被顺手移动。
- 主条和选中胶囊的高光不再通过降低峰值掩盖硬边：左右路径、边缘路径和选中项顶部路径分别在自身真实坐标内渐入、渐出，宽泛低透明晕光由 `BlurMaskFilter` 扩散，端点实际回到透明。`+` 取消易被误读为白色圆边的锐利亮弧，只保留裁在圆内的柔和局部底光与连续球体明暗；黑边、完整硬描边、孤立白点和突兀端点均由源码合同禁止。
- 根窗口隐藏 Android 导航栏，并允许从底部滑动临时召回；常态页面底部不再出现独立灰色手势条。该规则只改变系统栏呈现，不移动流水或图表筛选栏。
- 本轮按用户要求最终只使用独立 AVD `NanfengjiGlassNavIsolated`、固定高端口 `emulator-5580` 的 `1140×2616 / 442dpi / font scale 1.0` 验收；未占用其他任务的模拟器，也未安装或操作 OPPO。首页、流水、图表和设置四态均以同一皮肤、同一视口重新截图；另以真实长按截帧验证圆形反馈。标题、说明和图表直线只在导航边界内被放大、弯曲并增强模糊，导航外保持锐利；`+` 在亮色内容、遮挡和按压状态下均无白边、额外白底或方形反馈。未保存、导入、删除或编辑账目。最终证据见 `verification/glass-navigation-20260721/`。
- 自动门禁：JVM `944` 项、0 失败、0 错误、1 项条件跳过；Android 测试源码与 Debug 构建通过。新增合同固定 `+` 的 `74dp / -9dp / 58dp` 几何、按钮大于缺口的覆盖安全量、先裁圆再点击的交互顺序、无外层阴影圆、四页稳定色层、页面无关的选中底层、流水固定控件层所有权、背景采样裁切顺序、位置相关柱状透镜和双层“模糊 + 折射细节”关系。六皮肤基线 `19/19`、`git diff --check` 通过。最新 Debug APK SHA-256 为 `a67cdbfe600908dbdd461ec278032219d3afd40ddeed82f25382271b8b261ddb`；本地 APK 与 `emulator-5580` 安装包哈希一致，OPPO 仍保持原状态。
- 当前独立 AVD 在清空测试数据后的首次冷启动出现过一次 `failed to complete startup` 系统 ANR，主线程位于 `ExpenseCaptureApplication.onCreate`，点击“Wait”后约 2 秒恢复并持续可交互；它不在主导航调用链内，也不影响本轮四页既有视觉证据，但属于需要单独诊断的启动性能风险，不能写成已由玻璃导航重构解决。

## 2026-07-20 首页卡片内外屏统一宽度（当前事实）

- 首页此前存在两套并行宽度：Find N5 内屏展开时只有顶部皮肤头图封顶 `720dp`，四项消费卡、消费日历和本月统计仍使用约 `782dp` 的可用宽度；外屏又因各卡分别设置 `0dp / 2dp` 横向缩进而出现轻微错边。根因是响应式宽度由单张头图私有，而不是首页内容区统一拥有。
- `HomeScreen` 现以单一居中内容轨道承载所有一级卡片：普通手机使用窗口宽度减去左右各 `16dp` 页面边距，展开窗口统一封顶 `720dp`；顶部头图、消费摘要、待核对入口、消费日历和本月每日支出统计全部填满同一轨道。首页调用共享 `GroupedActionCard` 时显式取消其旧的 `2dp` 横向外缩进，设置页沿用该组件的既有默认几何，不受影响。
- 回归合同覆盖 `384dp / 413dp / 640dp / 814dp` 四个宽度，分别得到 `352dp / 381dp / 608dp / 720dp` 内容轨道，并禁止首页头图与本月统计重新引入私有 `2dp` 横向边距。
- OPPO Find N5 已直接完成两种真实屏幕状态验收：展开内屏 `2248×2480 / 442dpi` 的头图、四项消费卡、消费日历和本月统计左右边缘一致；临时以可逆设备状态切到外屏 `1140×2616 / 442dpi` 后同样一致，随后已 `reset` 回当前物理展开状态。验收未保存账目，也未修改青玉流岚头图素材。
- 最终门禁：JVM `934` 项、0 失败、0 错误、1 项条件跳过；Android 测试源码、Release Lint、Release 构建、六皮肤基线 `19/19` 与 `git diff --check` 通过。Release APK 与 OPPO 设备 `base.apk` SHA-256 均为 `dcd37a1934f06d4e7720138aa15fcaf93d7f765a38607e385db4056220904b11`，通过同签名 `pm install -r --user 0` 保留数据覆盖。

## 2026-07-20 青玉流岚头图重绘与文字锐化（当前事实）

- 青玉流岚右侧焦点已从“大面积暖橙发光圆章 + 低对比叶片”重绘为双层青玉薄片枫叶：主叶轮廓与叶脉清晰，后层轻微错位，使用窄边缘高光、克制折射和自然接触阴影建立空间感；暖橙仅保留少量边缘反射。左侧浅青流线与文字安全区、`1983×793` 正式资产尺寸、首页 `148dp` 统一几何均保持不变。
- 首页头图标题、说明、状态胶囊和 `NZF` 的代码文字阴影已全部移除；可读性继续由稳定字重、内容色和既有保护层负责，不再通过模糊阴影制造对比。源码契约禁止重新引入 `heroShadow / pillShadow / copy(shadow = ...)`。
- Find N5 外屏模拟器已实看首页、设置当前皮肤长条和皮肤选择器中心卡片三种缩放状态：叶片在最矮长条中仍可辨识轮廓与叶脉，文字边缘清晰，没有大橙色雾化圆章、关键叶片裁切或阴影拖尾。
- 完整门禁：JVM `929` 项、0 失败、0 错误、1 项条件跳过；Android 测试源码、Release Lint、Release 构建、六皮肤基线 `19/19` 与 `git diff --check` 通过。Release APK SHA-256 为 `4f1dee60cc90b2b3c4643aae5f8f6be0c4f0c23479e6a3f95c262110844a1a7b`，证书保持稳定；已同签名保留数据覆盖 OPPO，未修改真机皮肤偏好或保存账目。

## 2026-07-20 平台截图后台提示彻底修复（当前最高优先级事实）

- “截图后没有提示，打开南枫记才开始处理”已拆出三层真实根因并全部修复：多生命周期所有者同时重挂/取消两枚 Content URI Job；完整 OCR 绑定短命 `JobService` 并随 ColorOS 停 Job 一起取消；冷进程被系统拉起时错过截图文件的 `CLOSE_WRITE`，MediaStore 又延迟约 5 秒发布，导致快速提示超过硬窗口。
- 内容监听现在由 `ScreenshotCaptureTriggerScheduler` 唯一调度；`ScreenshotContentJobRunGate` 合并 external / external_primary 重叠唤醒；`ScreenshotCaptureJobService` 只负责唤醒并把 OCR 交给 App 级作用域后立即结束；Application、前台服务和健康 Job 不再在冷启动同一时点重复取消/重挂。前台观察器首次注册会补扫提示窗口内的最新截图，按截图身份合并 `.pending` 与最终文件，确认长度稳定后再做快速 OCR。
- OPPO Find N5 正式 Release 实测：后台服务存活时两轮提示分别在 `808ms / 808ms` 挂载；进程不存在、由系统 Content Job 自然拉起时连续三轮分别在 `1302ms / 1370ms / 1376ms` 挂载。五轮都保持系统相册平台页前台，南枫记 Activity 没有打开；冷启动修复前同样条件稳定为 `SILENT_TIMEOUT`，修复后 3/3 通过，没有本 App 的 `JobCancellationException` 或打开 App 后续跑。
- 测试使用明确标注的未完成订单夹具。测试时段的流水列表没有测试商户、测试金额或测试时间记录，首页没有活跃待核对入口；旧交接后的流水总数变化属于既有真实账本变化，未以旧总数为由删除用户记录。
- 完整门禁：JVM `928` 项、0 失败、0 错误、1 项条件跳过；Android 测试源码、Release Lint、Release 构建与 `git diff --check` 通过。最终 APK SHA-256 为 `8a9741430d79d2977b11ed2ef487c2e742b49e51952798baed139e13cab43a5d`，已同签名保留数据覆盖 OPPO，设备 `base.apk` 哈希一致。
- 验收规则已纠正：`cmd activity stop-app` 在 ColorOS 日志中是用户主动停止，不能等同普通系统回收，只作为严苛冷唤醒诊断；正式 Release 必须分别报告后台服务存活、冷进程系统 Job 唤醒和显式停止平台边界。详细证据见 `verification/screenshot-background-20260720/README.md`。

## 2026-07-20 共享触觉反馈与皮肤滑轨闭环（当前事实）

- 新增 `AppHapticFeedback` 作为 App 触觉反馈唯一所有者，页面只表达 `KEY_PRESS / SELECTION / SNAP / CONFIRM / SUCCESS / REJECT` 语义，具体波形交由 Android 与设备厂商映射。实现使用 `View.performHapticFeedback`，无需 `VIBRATE` 权限并尊重系统“触摸反馈”开关；普通页面滚动、底栏浏览、弹层开合和进度更新不震动。
- 高价值入口已统一接入：记一笔数字键盘仅在输入实际变化时短促反馈，时间滚轮与皮肤滑轨逐格卡位；首页本月每日支出统计在拖拽过程中每跨过一个新日期就震动一次，饼图在拖拽过程中每跨过一个新分类也震动一次，不等到松手或最终吸附。记录类型/分类/来源/日期选择提供选择或确认反馈，保存与人工复核提交提供确认反馈，导出/备份只在最终成功或失败时反馈。同一日期或同一分类槽位内的细微移动不重复震动。
- 皮肤选择器由两列静态卡改为超长横向皮肤条的纵向吸附滚筒；每条高 `84dp`（比上一版增加 40%）、使用可用宽度的 `98.5%`，滑轨高 `252dp`。上下相邻皮肤依据实时离中距离连续改变横纵比例、透明度和 X 轴透视旋转，形成类似苹果时间滚轮的筒面景深，不是离散的静态大小切换。选中与未选项始终使用同一张全幅皮肤图，不再把选中项缩成左侧缩略图；选中差异只由轻微提亮、3dp 可读描边和“当前预览”状态体现。设置页已确认的当前皮肤使用 `87dp` 高全幅长条，比前版增加 50%。跨过槽位时立即切换全 App 内存主题并保持弹窗可继续比较；滑动预览不写磁盘，点“完成”才提交一次，关闭或系统返回恢复打开前皮肤。
- 实时预览初版在模拟器触发 `SurfaceSyncGroup` 输入超时：根主题换色与独立 Dialog 的平台窗口模糊同时等待表面同步。皮肤弹窗现禁用 Android 跨窗口模糊，并把同一 Compose 窗口的模糊与中性灰压暗降到共享默认的 40%，让用户能看清背景皮肤变化；其他不切换根主题的弹窗继续使用共享默认。该边界防止皮肤滑动出现白帧或输入阻塞。
- 自动门禁：JVM `925` 项、0 失败、0 错误、1 项条件跳过；Android 测试源码、Release Lint、Debug/Release 构建和六皮肤基线 `19/19` 通过，UI 生产代码中没有绕过共享所有者的原始 `HapticFeedbackConstants`。
- Find N5 外屏模拟器 `1140×2616 / 442dpi` 已实看超长皮肤条、选中项全幅画面、连续滚筒透视、纵向中央吸附、上下相邻项提示、`4/6 → 6/6` 连续滑动与即时皮肤应用；录屏中无白帧、跳卡或弹层阻塞，ANR 记录未新增。模拟器不能证明物理马达强弱。最终 Release `20260720_南枫记-Android_v1.0.0_正式版.apk` SHA-256 为 `05f094f819f51cbe9b90c53c9566f659ab6404565d413b9b10741f63fe9f7c6b`，已同签名保留数据覆盖 OPPO，数据 inode `1663076` 未变，设备 APK 哈希一致。未替用户保存或删除任何账目；实际马达强弱仍需用户亲手体验后定稿。
- 2026-07-20 已按“只更新变化项”增量执行 App 经验正式沉淀：项目审计与 `context.md` 补入触觉、逐槽拖拽、实时预览和中性圆心体积证据；共享 `develop-apps-with-nanfeng-product-standards` 更新既有合同、SOP 与模板，没有新建竞争 Skill；长期记忆只记录跨项目交互偏好。未修改生产代码、未重装设备、未写账。

## 2026-07-20 Android 多机型响应式布局首批闭环（当前事实）

- 响应式规则不绑定三星、OPPO 或任何机型：统一读取窗口可用 dp 宽高、字体缩放、安全区和折叠/展开形态，分为 compact / standard / expanded 语义档。禁止用厂商、型号、物理分辨率或整页缩放写适配分支；真实手机只作为验收样本。
- 三星 S23 Ultra 当前系统视口为 `1080×2316 / 450dpi / font scale 1.0`，约 `384×824dp`。修复前共享底栏沿用标准手机内边距，四个标签中的“设置”被挤成两行；首页七列消费日历的 `2563.60` 被省略。根因均在共享窗口密度组件，不是三星专属页面问题。
- `ExpandedLayout` 新增 compact 窗口语义；`MainBottomBar` 在 `<360dp / <400dp / <440dp / standard` 四档调整共享留白并锁定标签单行；`SpendingCalendarCard` 在 compact 窗口仅压缩七列内部间距和金额字级，不缩放页面、触控区或改变金额真值。
- S23 Ultra 已同签名保留数据覆盖最终 Release，数据 inode `685855` 未变，设备 `base.apk` 与本地 APK SHA-256 均为 `23a6752c2194b35c3531b204db4afb745759bf9992388af680450c01f4197c02`。首页金额 `2563.60` 完整显示；首页、流水、图表、设置四个底栏标签均为单行；记一笔和支出分类面板只读实看可操作，退出未保存账目。
- Find N5 外屏模拟器 `1140×2616 / 442dpi`（约 413dp 宽）保持原标准档几何，底栏和首页未发生紧凑档回归。自动门禁覆盖 340/384/413dp、既有展开阈值、折叠屏状态与大字体；JVM 共 `921` 项、0 失败、0 错误、1 项条件跳过，Android 测试源码、Release Lint、正式 Release 构建和六皮肤基线 `19/19` 全部通过。
- 2026-07-20 已重新执行正式交付门禁并由构建流程生成 `app/build/outputs/apk/nanfeng/20260720_南枫记-Android_v1.0.0_正式版.apk`；包身份为 `com.nanzhufeng.expensecapture / versionCode 2 / versionName 1.0.0 / targetSdk 35 / debuggable=false`，APK SHA-256 为 `23a6752c2194b35c3531b204db4afb745759bf9992388af680450c01f4197c02`，证书 SHA-256 为 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`。该包已通过设备临时目录与 `pm install -r --user 0` 同签名覆盖 OPPO PKH120；设备 `base.apk` 哈希一致，包为前台且 `stopped=false`，首页仍读取既有本月 ¥4,752.57、本年 ¥94,066.83 的账本汇总。本次未卸载、未清数据、未保存或修改账目。
- GitHub 已建立独立私有仓库 `nanzhufeng/Nanfengji-Android`。当前源码以安全快照提交 `6965fd141abb728b0e11ec261ef6e8d09ec94825` 推送到 `main`；仓库只含可构建源码、正式资源、测试代码、README 和忽略规则，真实账单图片、设备截图、验收数据库、APK、签名与本机配置均未进入源码提交。远端完成门禁为 `refs/heads/main`、README 与递归代码树三者均可读取，不能再以 `gh repo create` 返回 URL 代替实际推送成功。

## 2026-07-19 流水全表搜索、日期分隔与物理模块复评（当前事实）

- 流水搜索的两个根因已统一修复：数据库此前只检索 `userRemark`，漏掉列表仍通过 `rawText` 展示的旧导入备注；界面又把关键词结果套入月份折叠，只自动展开一个月份。现在搜索与列表使用同一备注语义，关键词结果改为跨日期、时间倒序的有界分页窗口，关键词变化会回到顶部，并明确显示“全表命中数 / 当前已加载数”。
- 真实证据：历史账单 CSV 中“大东家”共 170 行；最终 Release 覆盖 OPPO 后，真机搜索显示“找到 170 笔 · 已加载 50 笔，继续下滑查看更多”，并连续列出多个日期的结果。输入通过电脑剪贴板同步到真机，没有逐字模拟中文键盘；本轮只读搜索，没有打开或保存流水。
- 流水中的日期白色圆角卡已统一移除。普通流水、关键词结果和按日明细共同使用透明日期分隔行，只保留日期、低对比分隔线和当日支出；白色支出条恢复为列表主体。该规则由 `LedgerDateSeparator` 唯一拥有，并有源码契约防止阴影、白底、描边或渐变重新进入日期层。
- 物理模块已按当前代码重新量化：227 个生产 Kotlin 文件、42,286 行，完整 Kotlin 重编译约 18.47 秒、无改动约 0.94 秒；domain -> data 仍有 2 个依赖点，20 个 UI 文件依赖 data，2 个 ViewModel 文件依赖 UI 合同。当前收益不足以覆盖迁移风险，暂不建立空壳模块；先清零模型反向依赖，再只评估提取 `:core-domain`。
- 最终门禁：JVM `920` 项、0 失败、0 错误、1 项条件跳过；Android 测试源码、Release Lint、正式 Release 构建与六皮肤基线 `19/19` 全部通过。最终 APK SHA-256 为 `ac1faab91dfbbbc33294b063c73163975f445cbc2d47436a9d9eccf356afb68f`，证书与 OPPO 现有包一致。
- OPPO 已通过临时目录与 `pm install -r --user 0` 保留数据覆盖；数据 inode 仍为 `1663076`，包状态 `stopped=false`，设备 `base.apk` 与本地正式包哈希一致。验收未导入、未保存、未删除账目。

## 2026-07-19 App 开发经验正式沉淀（当前事实）

- 已冻结正式基准为提交 `6cff33afeccb87670e5747f6936a089b676cba6b` 与 `20260719_南枫记_v1.0.0_正式版.apk`；当前代码和最新 OPPO/模拟器证据优先于历史统计、早期截图与旧说明。旧 `740/41`、`744/44`、系统日期弹窗、低分辨率 AVD、早期环图和设计对比拼图均明确排除为最终真相。
- 新增 [项目 context](../context.md)，整理项目身份、技术栈、目录结构、核心数据流、唯一所有者、构建入口、安装边界和当前风险；新增 [App 开发经验正式审计](../app-development-experience-audit.md)，用“反馈—原因—实现—自动测试—模拟器/集成—真机/真实服务—风险”矩阵覆盖后台截图、OCR 裁决、批量导入、人工复核、分类目录、折叠屏、导出、模态、图表、性能和交付。
- 跨项目经验没有新建竞争 Skill，而是更新现有 `develop-apps-with-nanfeng-product-standards`：增加正式沉淀 SOP、经验审计模板和自动校验脚本；`design-apps-with-nanfengji-ui` 仅吸收中性模态、同步退出、真实光影、固定语义槽位和展开态分布等通用规则。
- 项目安装规则已纠正：OPPO 只允许核对签名后通过设备临时目录执行 `pm install -r --user 0` 覆盖正式包，禁止把模拟器 `adb install -r` 路径推广到用户真机，也禁止安装测试辅助包。
- 本轮只修改文档、共享 Skill、模板、校验脚本和经授权的长期偏好，不修改生产代码、不安装设备、不写入账本。验证等级必须分别报告，历史真机证据不会被文档整理冒充为本轮重跑。

## 2026-07-19 会员分类统一与 Find N5 内外屏分类布局闭环（当前事实）

- “会员订阅”此前存在两套互相冲突的数据源：正式分类目录与管理页只有 `AI / 其他会员`，记一笔界面却临时拼出 8 个品牌按钮，因此会出现进入会员不默认选中、分类管理缺 6 项。现已删除会员专属界面分支，正式目录统一为 `AI、ChatGPT、Claude、Apple、酷狗、知识星球、京东、其他会员`；记一笔、分类管理、截图分类器与旧库补种共同读取该目录。
- 旧账本升级只补缺失的内置分类，不覆盖、重命名或重新启用用户已有同名分类；旧的 `其他会员` 存储键保持不变。补种幂等测试覆盖“旧库仅有 2 项 → 补齐 8 项 → 再次启动不重复”。ChatGPT、Claude、Apple、酷狗、知识星球和京东分别落到自己的正式二级分类，不再全部挤进泛化 `AI`。
- 支出分类二级区固定三列、固定左中右坑位；末行从左到右填充，禁止把少数卡片作为整体居中。外屏 `1140×2616 / 442dpi`、内屏 `2248×2480 / 442dpi` 和字体缩放 `1.5` 均保持三列、短标签单行。内屏三列中心实测约为 `549 / 1216 / 1883px`，不会聚集在中间；一级轨道可滚到底部且“其他”完整可见。
- 真实 16 图生产导入回放为：16 张来源、761 条可信流水写入、85 条重复跳过、0 条写入拒绝；预览只剩 2 笔候选订单，最终 10 个复核项包含 8 条只读对账提醒。旧测试中的 `740/41` 已按真实生产结果更新，不再把过期阶段数字当回归基线。
- 最终 JVM 回归 `917` 项、0 失败、0 错误、1 条件跳过；Android 测试源码、Release Lint、正式 Release 构建、六皮肤基线 `19/19` 与 `git diff --check` 全部通过。正式 APK SHA-256 为 `b75243ad139fbf36bc6ae50b7bdc0c129bfdf1d300c85ba480f945538ec56c66`。
- OPPO 已通过临时目录与 `pm install -r --user 0` 同签名覆盖正式 Release，数据 inode `1663076` 未变，包状态为 `version 1.0.0 / debuggable=false / stopped=false`，设备 `base.apk` 与本地正式包哈希一致。安装前账本为 13,863 条；真机首页仍显示原账本汇总，会员选择与分类管理均实测 8 项，验收未保存账目。

## 2026-07-19 正式 Release 与全盘优化收口（当前事实）

- 首个正式版本已建立为 `versionCode 2 / versionName 1.0.0`。Release 强制使用稳定签名且 `debuggable=false`；最终产物是 `app/build/outputs/apk/nanfeng/20260719_南枫记_v1.0.0_正式版.apk`，当前 SHA-256 见文档顶部最新闭环。Debug 只作验收版，构建直接命名为 `20260719_南枫记_v1.0.0_验收版.apk`，不再对用户交付 `app-debug.apk`。
- “授权与导入”已移除重复页面副标题；截图自动收录用“运行中/已关闭”显示状态，最近处理默认只显示中文结论，完整证据按需展开；`IRRELEVANT / READY_TO_WRITE` 等内部枚举不再进入用户页面。ColorOS 后台自启指引保留。
- 设置页“记录导出”展开后使用稳定 `LazyListState` 自动滚动到可见位置，并保留 `112dp` 底部安全区，三个格式按钮不再被悬浮导航遮挡。
- 支出分类固定三列、固定左中右坑位且短标签单行；字体放大和 Find N5 内屏展开均不改变坑位语义，具体规则见文档顶部最新闭环。币种页面显示“人民币/美元/港币”，底层 `CNY/USD/HKD` 不变。数字键盘除“完成”外收敛为中性表面。
- 分类环图保留已确认的彩色玻璃环体：底部接触阴影向环体内交叠 `5dp` 消除光学白缝，近处略加深后自然向外衰减。选中扇区弹性提亮/放大后回落到 `0.32` 轻强调，不再永久脱离圆环。
- 流水筛选条统一使用当前皮肤主强调色，顶部支出摘要取消三种强调色混合；不改时间组/支出两种稳定角色色。本轮纯展示规则已从巨型编辑页拆入 `ExpenseEntryPresentationPolicy.kt`。
- 最终全量门禁为 JVM `906` 项、0 失败、0 错误、1 条件跳过；Android 测试源码、Debug 验收包、正式 Release 均构建成功，`git diff --check` 通过。Find N5 模拟器实看授权与导入、导出展开、人民币显示、三列分类和环图均正常，未保存测试账目。
- OPPO 已按固定安全路径覆盖正式 Release。安装前后均为 `13,863` 条流水，全字段逻辑 SHA-256 均为 `4d41e17ee92bcdb75b8d650b8ccba6797f4d79ca98be8b0f91b522acd921dadb`；截图证据 `204`、复核记录 `6`、证据资产 `180`、分类 `61`、订阅 `2` 均不变。最终设备包为 `version 1.0.0`、`debuggable=false`、`stopped=false`，设备 `base.apk` 与本地正式包哈希完全一致。

## 2026-07-19 分类面板、环图选中反馈与流水减色闭环（当前事实）

- 支出分类面板重新建立明确主次：一级分类轨道收窄为 `58dp`，图标、文字和间距同步缩小；二级分类固定每行 3 个 `68dp` 卡片，短标签保持单行，禁止为了填充卡片强行拆成两行。顶部当前分类摘要压缩为 `38dp` 单行；面板底色与一级轨道均比二级白卡更暗，视觉重点稳定落在可选择的二级分类。
- 分类环图保留已确认的彩色环体体积方向，不再重画整体上下阴影。中心盘只使用中性灰白球体明暗，半径向外覆盖内圈约 `1.5dp`，消除白色硬边与缝隙；底部接触阴影从环体最低点向下重叠约 `2dp`，由近处较深、较清晰逐层向外变淡、变软，不再与圆环分离。
- 分类选中反馈只发生在对应色环：选中扇区会提亮、向外抬升、适度加厚，并通过 Compose 弹簧产生轻微 Q 弹回落；中心灰白球不随分类染色。图例默认从 6 项扩展为最多 9 项，仍保留点击图例与环体联动。
- 流水时间组卡在每套皮肤内统一使用主强调色，支出金额、支出图标与图标承载面统一使用次强调色；取消逐条分类固有色和蓝紫色混用。展开后的日期条只保留低透明度主题提示，白色支出明细继续作为阅读主体。
- 最终同视口证据保存在 `verification/ui-polish-20260719-final/`。全量 JVM 回归为 898 项、0 失败、0 错误、1 项条件跳过；Android 测试源码与 Debug APK 构建、`git diff --check` 均通过。最新 APK SHA-256 为 `ebb2d98e5b50e4d2c06669130fe62c69d6382c85a062e44cd76cd757a2553f89`。
- 最新包已按同签名保留数据方式覆盖 OPPO。设备 `base.apk` 与本地 APK 哈希一致；覆盖安装前后流水均为 13,862 条，本轮确定性账本逻辑 SHA-256 均为 `c8865e6262f8d6d7a6c9b8cbd8fa6419f9058a2c0b1146526cddcf6c57a69e2c`，未保存测试账目，包状态保持 `stopped=false`。

## 2026-07-19 截图录入后台即时唤醒修复（当前事实）

- “截图后无提示、打开南枫记才补处理”不是 OCR 单点问题，而是 Android 监听与 ColorOS 冷启动权限共同造成：旧 Content URI Job 只监听 `external`，没有覆盖 OPPO 实际写入的 `external_primary`；MediaStore 会先发布 `IS_PENDING` 行；更关键的是 OPPO 的系统日志明确记录 `OplusAppStartupManager: prevent start ... ScreenshotCaptureJobService`，ColorOS 自启动关闭时会在进程被回收后拦截系统 Job，打开 Activity 后积压截图才开始处理。
- 系统截图 Job 与常驻 ContentObserver 现在都同时监听 `content://media/external/images/media` 和 `content://media/external_primary/images/media`。调度器不再用“存在任意旧 Job”代表正确，而会比对实际触发 URI；发现旧单卷规格时取消并原地重建双卷 Job。
- MediaStore 具体图片 URI 必须先满足“非 `IS_PENDING` 且输入流可读”才能进入提示状态机；external/external_primary 对同一媒体 ID 的信号只预判一次。常驻路径仍以截图后 0.8 秒为目标，进程被系统回收后的 Content URI Job 冷启动允许在 5 秒硬截止内命中平台后立即提示，不依赖 Activity。
- 开机、用户解锁、应用更新和显式后台自愈入口都会重建 Job 并尝试恢复 specialUse 前台监听；系统截图 Job 与 15 分钟健康 Job 每次执行也会自愈主监听，即使 Android 暂时禁止后台 FGS，当次截图仍由 Job 直接完成预判与录入。OPPO/OnePlus/realme 设备的“授权与导入”页会明确说明 ColorOS 自启动是冷启动前置条件，并提供系统设置入口；Android 没有公开 API 可以替 App 静默读取或授予该厂商权限，因此不得把读图授权误报为后台已稳定。
- OPPO 已实际开启“设置 → 应用 → 自启动 → 南枫记”。最终发布包使用 `run-as ... kill -9` 模拟进程被系统回收后，specialUse 前台监听在新 PID 下自动恢复；淘宝闪购订单详情保持前台、南枫记 Activity 未打开时，新截图于 1.171 秒完成预判、1.183 秒挂载“南枫记正在录入消费记录…”，随后按 `闪购喜茶（苏州北高铁站吾悦店） / ¥4.00` 判为重复并关联既有流水 `14689`，未重复写账。`am force-stop` 不再用于后台或发布验收：它会把包置为 `stopped=true` 并依法禁用 Receiver、Job 与 Service，直到用户主动打开 App；覆盖安装后必须显式启动并核对 `stopped=false`。
- 淘宝闪购商家裁决已按页面角色统一修复：结算区之前的订单主体可作为店铺，结算区之后的发票、配送骑士、收货人、客服和操作按钮不得因多路 OCR 重复而升级为商家；显式“实付”继续高于同一行优惠金额。真实六路 OPPO OCR 证据回放只剩一个店铺候选与 `¥4.00`，末尾重复“店店”按通用 OCR 后缀归一为“店”，未增加商家白名单。
- 本轮测试早期生成的 3 个商家冲突任务已通过 App 的“不录入”正式结束，活跃待核对为 0；最终后台订单截图生成的证据 `318` 为 `DUPLICATE`，金额、商家和关联流水完整。最终 JVM 回归为 898 项、0 失败、0 错误、1 项条件跳过；Android 测试源码、Debug APK、六皮肤基线 `19/19` 与 `git diff --check` 均通过。OPPO 与本地 APK SHA-256 同为 `36f6d7e079836c7ef048fd09df8e782cddd72885423bbc6f02a7d60c7e555187`；最终覆盖前后流水均为 13,862 条，本轮统一口径账本逻辑 SHA-256 均为 `58874b7ab80e96ad4e96091dc9a0aad7abc34181739c9013087d94114744aee5`。

## 2026-07-19 导出反馈、统一命名、环图与弹层视觉闭环（当前事实）

- CSV 与 XLSX 现在共用同一个面向用户的 10 列中文结构：`记录编号、日期时间、类型、金额、币种、一级分类、二级分类、备注、账户、来源`。重复的“金额明细/实际金额”已合并为“金额”，重复的“商家或订单/备注”只保留按账本策略解析后的“备注”。XLSX 不再导出 OCR、去重、证据、置信度等内部字段；首行冻结、筛选、中文字体、水平/垂直居中、自动列宽和自动换行均由 `XlsxExporter` 固化。CSV 是纯文本格式，本身不保存居中与列宽样式；其中文字段和值与 XLSX 保持一致。
- CSV、XLSX、单张图片、图片账单包与完整备份不再以瞬时 Toast 作为唯一反馈。选择保存位置之前保持静默，不再显示“正在准备导出”；取消文件选择也不弹无意义结果。拿到保存位置后才进入不可关闭的“正在导出”，可计数任务显示 `当前/总数` 与确定进度条，结束后只显示“导出完成”或“导出失败”。设置页不再在前景弹窗后重复渲染第二条导出进度。
- 所有新导出和完整备份统一使用 `日期_南枫记_范围_类型[_时间].扩展名`。真机实际生成并校验 `20260719_南枫记_全部_流水.xlsx` 与 `20260719_南枫记_全部_完整备份_1208.zip`；文件选择器、实际媒体项和共享命名函数一致。历史连字符文件只作为旧版本产物保留，不代表当前命名。
- OPPO 真实账本的 CSV、XLSX 与图片账单均完成全链路导出。图片导出从 `3/386`、`98/386`、`190/386`、`286/386` 持续推进到“导出完成”；实际文件 `20260719_南枫记_全部_流水图片_1.zip` 为 253,959,801 字节，ZIP 完整性通过且含 386 张 PNG，第一页明确显示 13,862 条。完整备份保存框建议名为 `20260719_南枫记_全部_完整备份_1622.zip`；文件选择器因同名文件追加的 `_1` 不属于 App 命名规则变化。
- 分类环图不再用上下整体压暗伪造体积，也没有片段白分隔线或双层侧壁。所有投影先绘制在环体后方并向外连续衰减；彩色环体使用径向通透层次，完整外圆周由“分类色混合的宽羽化 + 低透明度细长高光芯”塑造玻璃体积。中心信息盘覆盖内圈缝隙，按左上受光、右下渐深的球体模型绘制。旧版可回退基线已保存到 `/Users/nanzhufeng/Documents/工具开发/南枫记饼图回退基线-20260719-1647/`，后续回退不得连带破坏色板、比例、旋转吸附和图例布局。
- 所有正式弹层遮罩统一读取 `colors.scrim` 中性灰令牌，不再从皮肤重色派生；导出 Dialog 的卡片、压暗与模糊共用一个动画进度，退出统一 140ms 后才卸载。最终模糊强度收敛为 Activity 内容 1dp、系统窗口 2px，保留轻微玻璃柔化但不再大面积糊掉背景；记一笔和图表底表也以同一 140ms 节奏同步退出。
- 最终 JVM 回归 898 项、0 失败、0 错误、1 项条件跳过；Android 测试源码与 Debug APK 构建、六皮肤基线 `19/19`、`git diff --check` 均通过。APK SHA-256 为 `36f6d7e079836c7ef048fd09df8e782cddd72885423bbc6f02a7d60c7e555187`，OPPO 设备 `base.apk` 哈希一致；同签名覆盖前后流水均为 13,862 条，账本逻辑 SHA-256 均为 `58874b7ab80e96ad4e96091dc9a0aad7abc34181739c9013087d94114744aee5`，未保存验收账目。

## 2026-07-19 首次切页 ANR 与六皮肤 6×7 验收闭环（当前事实）

- 模拟器 ANR 已从“环境问题”升级为有系统证据的 App 启动时序问题：`/data/anr/anr_2026-07-19-02-47-33-933` 的主题是 `No response to onStartJob`，App 主线程当时正在 Compose/Android `LineBreaker.computeLineBreaks` 与 `StaticLayout` 文本布局；同一时间线显示 `HistoricalEvidenceBackfillWorker` 在冷启动时立即被调度，`WM-SystemJobService.onStartJob` 约 21 秒后才真正执行。
- 历史原图补全仍保留为唯一工作，但首次执行延后 30 秒，避免与冷启动首帧、字体布局和 JIT 抢占主线程。`HistoricalEvidenceBackfillWorkerTest` 固化该延迟合同；最差冷编译与普通冷启动复验中，任务均在延迟后成功完成，未再出现 `No response to onStartJob`、App ANR 或新增 `/data/anr` 文件。首帧前不得反复启动 `uiautomator`，该工具会在资源紧张的 AVD 上制造额外 Java 进程和系统锁竞争；性能计时以系统 `Displayed` 事件为准，界面树只在首帧完成后读取。
- 六套皮肤已在 Find N5 外屏模拟器 `1140×2616 / 442dpi / font scale 1.0` 完成 `首页、流水、图表、设置、皮肤选择器、记一笔、完整日期面板` 共 42 个同视口状态。每张图先通过页面语义门禁再保存；按页面横向和按皮肤纵向两轮审查均通过，头图完整、组件几何一致、暖色底未染重、白卡层级清楚、日期卡居中且无右侧硬切。本轮未发现需要新增代码修复的共享视觉缺陷。
- 42 张全分辨率证据保存在 `verification/six-skin-matrix-20260719/`，13 张横向/纵向对照板保存在其 `contact-sheets/`；修复前 ANR trace 与修复后 OPPO 首页证据保存在 `verification/performance-20260719/`。
- 最终全量回归为 863 项、0 失败、0 错误、1 项条件跳过；六皮肤基线审计 `19/19`，`git diff --check` 通过。Debug APK SHA-256 为 `aadd92d81da765688fe3c91873547b06a2b07d21155810088fa7f40b855d0b77`，证书 SHA-256 为 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`。
- 当前 APK 已按“推送到临时目录 → `pm install -r --user 0`”同签名覆盖 OPPO。真机首帧系统记录为 1.34 秒，设备 `base.apk` 与本机构建哈希一致；覆盖安装前后流水均为 13,861 条，全表逻辑 SHA-256 均为 `7838a44c626e638f772261321eab9292fb0513587e63859c3492b22aa36e4230`。ID `14609 / 14691` 的金额、时间、商户和备注保持不变，未保存验收账目。

## 2026-07-19 图片导入、真实账本与省操作交互闭环（当前最高优先级事实）

- `账单20260712.zip` 的 16 份真实 OCR 证据按最新生产规则回放后，得到 761 条自动可信流水、2 个有完整预填字段的人工确认组；采用后共 763 条源账单流水。224 个可信日期逐日金额全部精确闭合，空候选、缺字段、缺原图来源和多商户组均为 0。
- 无空格时间 `MM/DDHH:mm` 的旧正则允许日期组吞入 3 位数字，非法日期随后会回退到重新分析当天，并把小时首位吞进日期。真实样本因此生成 5 条日期/小时错位的影子重复。月、日令牌现只接受合法范围；真实回放从 768 条收敛为 763 条，恰好移除这 5 条，且可信日对账保持全绿。
- OPPO 已通过 App 流水卡片的正式删除动作移除 5 条影子重复；正确日期的对应记录全部保留。最终只读数据库核验：错误 ID `14684–14688` 为 0 条，正确对应 ID `14671/14561/14562/14279/14274` 为 5 条。
- `潮汕爆汁牛肉丸组合装` 已通过 App 编辑为 `FOOD / 外卖聚餐`，金额 ¥155.39、时间 2025-11-11 21:55，`userCorrected=1`。11 月 1 日仍为 1 条 ¥5.00；11 月 11 日仍为 5 条 ¥335.71。
- 763 条源账单真值已全部在 OPPO 现有 13,861 条流水中找到：740 条按时间、金额和规范商户精确匹配，23 条按同一分钟与金额匹配，未匹配为 0。后三类差异来自真实原图补齐秒数或人工修正商户，不是漏单。
- 本轮额外核实并保留三条真实截图流水：喜茶 ¥4（2026-07-18 19:19:17）、停车 ¥2.80（2026-06-21 16:16:41）和香港 starry 话费充值 ¥158（2026-07-12 01:55:53）。二维码付款 ¥10 已修正为微信转账、不计支出，备注保留“扫码付款-给🍩”；普通流水编辑页不恢复商户输入，商户冲突只在图片导入复核页预填候选。
- 当前 `capture_review_cases` 只有 `IMPORTED_EDITED` 与 `USER_REJECTED` 两条已完成记录，没有活跃待确认任务。`screenshot_evidence` 的 91 条 `REQUIRES_REVIEW` 是旧证据归档状态，不是当前漏单或待办，不得通过直接改库伪造清零。
- “记一笔”日期面板的 `HH:mm:ss` 人工输入已替换为时、分、秒三列循环滚轮；打开时定位原时间，滚动后即时更新并保留秒数，不弹键盘。滚轮已进一步从系统 `NumberPicker` 重构为苹果式 Compose 实现：三列共享柔和选中带，中心值放大加粗，单位贴近数值，上下相邻值缩小渐隐，保留惯性吸附和轻触觉反馈。只有正在滚动的列可以回写数值，已消除滑动秒列时小时/分钟被兄弟列重写的问题；模拟器实测连续滑秒时小时与分钟保持不变。
- 系统 `DatePickerDialog` 已退出正式路径，所有日期入口统一使用 App 自有居中日期卡：Find N5 外屏左右边距一致、28dp 圆角、自然外溢阴影、按实际周数自适应高度，并消费当前皮肤的白卡、描边与强调色。旧 OPPO 系统日期窗右侧露白/硬切不再存在。图片订单复核的修改态也复用同一日期卡和时间滚轮，不再要求输入 `HH:mm`；候选日期、时间仍先预填。
- 流水页将“折算支出”设为顶部主指标，收入与结余降为摘要辅助；月度分组卡主显示支出、收入降为辅助，并移除每卡结余。月份卡旧的左暗右亮渐变已改为整卡统一高明度白卡，保持统一阴影和与灰白页面底的分层。
- 全 App 用户可见金额现默认使用千分位和两位小数；只有消费日历窄日期格显式保留无分隔符格式，避免额外字符压缩字号。金额编辑值继续使用无千分位纯数字，显示优化不会进入账本、去重键或导出协议。OPPO 首页实看为 `¥94,018.43 / ¥1,203,165.24`，流水总览、月份卡和图表共用同一显示口径。
- 流水页新增常驻搜索框，直接搜索商户、规范商户、备注、二级分类和账户名；输入即筛选，清除即恢复，无结果时只提示换关键词，不再误导新建流水。搜索会先清理旧展开状态，再自动展开新的首个结果分组。OPPO 真实 13,861 条账本用 `starry` 回放得到 1 条且直接展示“香港starry旅游专营店 · 话费充值”，不是只显示收起月份。
- “记一笔”按支出、收入、余额和退款动态显示当前账本影响；金额为空、为零或为负时保存按钮保持禁用，但不再重复显示“输入大于 0 的金额后即可保存”。分类、平台、币种和日期继续智能预填，未增加必填步骤。设置根页末端增加 24dp 内容留白，危险操作可自然滚出悬浮导航。
- 最新完整 JVM 回归为 863 项、0 失败、0 错误、1 项条件跳过；真实 16 图回放另行执行并通过，仍为 761 条自动可信 + 2 个完整预填确认组 = 763 条。Debug 构建通过，产物 `app/build/outputs/apk/debug/app-debug.apk` SHA-256 为 `aadd92d81da765688fe3c91873547b06a2b07d21155810088fa7f40b855d0b77`，证书 SHA-256 为 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`。该包已按“推送到临时目录 → `pm install -r --user 0`”同签名覆盖 OPPO；设备内 `base.apk` 哈希一致，安装前后流水总数均为 13,861，关键流水 ID `14609 / 14691` 的金额、时间、商户和备注不变，未保存验收账目。

## 设备视觉基线（长期有效）

- 南烛枫指定所有 Android App 的默认模拟器和 UI 验收使用 OPPO Find N5 外屏 `1140 × 2616`；Find N5 内屏 `2248 × 2480` 只用于展开态、双栏和内外屏连续性专项。
- `320 × 640` 等低分辨率 AVD 只允许做隔离数据/功能测试，不得作为视觉完成证据。Find N5 真机当前只读结果为物理像素 `1140 × 2616`、物理面板密度 `520dpi`、系统实际覆盖密度 `442dpi`、字体缩放 `1.0`；默认视觉 AVD 应使用实际生效的 `442dpi`。
- `ExpenseCapture_API35` 已重启并确认真实运行在 `1140 × 2616 / 442dpi / font scale 1.0`。通用 `NanzhufengFindN5Api35` 也已从旧底层 `720 × 1280 / 320dpi` 和 `480dpi` 运行时覆盖改为同一原生参数，并通过再次重启确认覆盖不再恢复。南枫记冷启动成功（约 2.4 秒），首页、空流水页、设置页和记录来源/图片导入入口均完成同视口实看，无低分辨率 AVD 的模糊、异常放大或裁切；未导入、未保存账目，OPPO 仅做显示参数只读查询。

## 2026-07-18 图片订单确认简化（当前事实）

- 图片导入复核页已从“逐日诊断 + 空白人工补录表”改为“待确认订单 + 核对提醒”两类卡片。有 OCR 候选的项目会默认选中排序第一的推荐候选，并预填金额、商户、时间和一/二级分类；用户可直接确认、切换其他候选或展开修改。
- 多个商户、金额或分类候选不会被隐藏：候选按导入引擎原顺序展示，切换候选会同步刷新全部可编辑字段；确认动作本身即代表已对照，不再要求额外勾选“我已逐项核对原图”。“打开对应原图”继续保留。
- 没有可靠候选的对账差异、识别失败或写入提醒只显示为紧凑核对提醒，可打开原图并标记“已核对，忽略提醒”；不会再生成空白订单表，也不会按差额虚构商户、金额或分类。
- 旧草稿中已经暂存的人工补录行仍以只读摘要保留并允许移除，避免升级后静默丢失；新主流程不再提供从零手填的补录入口。
- 定向表现契约、全部 `ImageImportReview*` 单元测试和 Debug 构建通过。`NanzhufengFindN5Api35` 已以 `1140 × 2616 / 442dpi / font scale 1.0` 覆盖安装实看：真实遗留的 3 候选组默认呈现“惠象大号搬家纸箱 / ¥21.91 / 12:00 / 其他消费”，金额、商户和时间展开后均已预填，未保存测试订单。

## 2026-07-17 截图商家复合裁决、候选预填与统一白卡

### 截图识别与人工核对

- `ScreenshotMerchantEvidenceResolver` 已改为“语义角色 → OCR 来源等级 → 原图逻辑位置”的复合裁决。订单店铺优先于显式商家，显式商家优先于支付收款主体，普通页面标题只作旁证；原图 OCR 优先于增强图和局部裁剪；同一坐标区域的文字差异按 OCR 变体合并。
- `商家小程序`、`联系商家` 等复合页面词不会再被误拆为商家字段。只有同角色、同来源等级、不同逻辑位置的可信名称才进入真实冲突；没有加入商家白名单、固定取首项或全局模糊合并。
- `CaptureReviewPrefillPolicy` 保留草稿中已确认的时间、商家、金额和分类；单一候选自动补齐缺失字段；多个候选不替用户猜测，而是在人工核对页把全部商家、金额和分类做成可点选项。点选后对应表单字段即时填入，不能再出现“冲突存在但确认页空白”的状态。
- `emulator-5554` 使用临时样本实测：两组商家、两组金额和两组分类候选均可见；选择“山野小馆(中心店) / ¥32.93 / 饮食消费·外卖聚餐”后四个字段全部自动填入。未点击录入，临时样本与测试包已清除，最终模拟器只保留当前 Debug App。

### 统一 UI 调整

- 设置首页分组统一为“皮肤 / 权限与采集 / 账本与分类 / 导出与备份 / 存储与诊断”；原“记录来源”入口与返回标题统一为“授权与导入”。
- 消费日历的日/周/月/年继续使用主强调色；金额/百分比改用次强调色，同一皮肤内保持清晰区分。
- 首页四个消费摘要卡和“本月每日支出统计”改用消费日历同级 `calendarSurface` 亮白承载面；主要白卡统一调用 `whiteCardShadow`，使用 9dp、低透明冷灰的自然扩散阴影，不再只有消费日历单独有阴影。
- 首页“本周消费”进入的专用流水页只显示真实存在支出的日期，日期按新到旧排列，标题统一为“17日 周五”格式。模拟器临时写入 17、15、13 日三笔支出并保留 16、14 日空白，实测页面只显示 17 → 15 → 13。
- 待核对页新增 Android 状态栏安全区，已修复标题与系统时间重叠。
- 共享原生日期选择器已修复 OPPO 的主题头部右侧白色硬切：`datePicker`、内部内容根与 `date_picker_header` 统一匹配弹层内容宽度，头部使用当前皮肤强调色。Find N5 外屏模拟器实际边界为头部/按钮区同宽 `28–1111`，不再停在旧的 `28–992`；日历主体仍保留系统原生的居中阅读宽度。

### 验证等级

- JVM 全量回归：`804/804`，0 失败、0 错误、0 跳过。
- `:app:compileDebugAndroidTestKotlin` 与 `:app:assembleDebug` 通过；Debug APK 约 99 MB。
- Find N5 外屏基线 `1140 × 2616 / 442dpi / font scale 1.0` 已实看首页、消费日历、月统计、设置、本周流水与待核对候选页。OPPO 未安装、未写入、未清数据。
- 仍待真实失败截图或完整 `analysisSummary.ocrCandidates` 做原样只读回放；当前合成证据与模拟器候选页证明框架行为正确，不能替代那张失败原图的最终识别结论。

## 2026-07-17 `账单20260712.zip` 真实链路修复与验收（当前事实）

### 修复结论

- 16 张超长月账单图片全部在专用空白 API 35 模拟器中走过生产 OCR、分级、去重和账本写入；没有触碰 OPPO、既有 `emulator-5554` 或真实账本。
- 根因是手动月账单错误复用了单笔订单截图的整图门槛：3 张图片已经解析出 43、42、54 条明细，却被 `NOT_TRANSACTION` 整图否定，合计 139 条无法录入。
- 新增 `ImageImportDecisionCore`：空间行、逐日合计或月汇总证明是账单列表时，消费逐条候选裁决；只有非月账单图片才进入 `ScreenshotOrderDecisionCore`。未决候选继续单独复核，不因放行可信明细而降低证据标准。

### 真实样本结果

- ZIP SHA-256：`ef14d51c4e8743f3677c08a41eec98d04f7f5d396cd3f71f62cd031f2f5471ec`；16 张 JPEG、无文件级重复；15 张与仓库既有不可变样本哈希一致，新增 7 月 12 日图片仅注入测试缓存、未提交原图。
- 本轮最终生产 OCR 回放：16/16 张图片均为 `READY_TO_IMPORT`，共解析 826 条候选明细；可信流水 744 条、待复核 44 组、OCR/整图失败 0。该回放直接使用真实图片在 Find N5 外屏 API 35 模拟器中执行生产 OCR 与分析，耗时约 32 分钟；没有写入用户账本。
- 复核细节：44 组共预填 98 条候选，按组的候选数为 0–6 条；8 组是对账/识别说明类问题且没有虚构候选，其他组均保留可选择的商家、金额、分类及原图来源。没有发现缺失候选字段、缺失来源元数据或阻止可信流水提交的对账门禁。
- 新增 7 月 12 日图片顶部写 27 条，但原图实际仅显示 26 行；系统录入 26 条，不按汇总数字伪造不可见流水。
- 实际复核页已在 `1140×2616 / 442dpi / font scale 1.0` 模拟器中验证：同商户同一分钟的 3 个金额候选会完整预填，显示原图索引与“打开对应原图”入口；当前简化页由明确的“确认这笔订单”动作承担核对确认，不会回滚已导入的 744 条可信流水。原图通过私有 FileProvider 已实际打开。

### 自动化与构建

- `BillZipCompositeImportInstrumentedTest` 已在固定 Find N5 外屏 API 35 模拟器跑完真实生产 OCR；16 张图片全数通过，未写入账本。
- 强制重跑的领域回归通过：`BillZipReviewReplayTest`、`ScreenshotAnalysisSummaryTest`、`ImageCandidateArbitratorTest`、`ImportReportTest` 共 28 项，零失败、零错误；审计文件记录为 `744` 可信流水、`44` 个复核组、`98` 条候选。
- `:app:compileDebugAndroidTestKotlin` 与 `:app:assembleDebug` 通过；Debug APK 约 99 MB。

### 剩余边界

- 44 组候选仍是实际人工核对工作，不应自动猜测或按月汇总补齐；本轮保证可信项可独立提交，剩余候选保留所有已识别信息，未替用户做选择。
- 当前 Debug 包已按既有稳定签名覆盖到 OPPO，未卸载、未清数据；OPPO 使用原有四字重 Noto 字体。该段曾记录的 WorkManager 启动 ANR 已在 2026-07-19 通过系统 trace 定位并以 30 秒延迟调度修复，不再作为未解释的模拟器环境问题。

## 2026-07-17 多图账单分级复合导入（当前事实）

### 当前任务

- 已移除“少数失败导致整批图片无法导入”的全局门禁。多图选择后，统一截图裁决确认的可信事件立即逐条进入标准账本写入；重复跳过；候选冲突、账本拒绝、月度/逐日差异和 OCR 失败只保留为剩余复核项；非账单图片归入已忽略。
- 普通图片导入不再调用月份替换，也不显示“确认替换”。历史月份替换只保留为独立危险能力边界，本轮没有新增入口。
- 复核队列可继续追加新批次，不再要求先清空旧批次；图片索引持续递增，草稿保存私有证据 ID，进程重建后可恢复剩余原图关联。已入账项从复核源中移除，不会再次提交。

### 验证等级

- **已实现：** `ImageImportOutcome` 提供 `READY_TO_IMPORT / IMPORTED / DUPLICATE / REQUIRES_REVIEW / RETRYABLE_FAILURE / IGNORED` 分级；`ImageImportAnalyzer` 只把统一截图裁决允许的事件交给写入层；`ManualImageBatchCommitter` 逐条隔离写入异常；`MainActivityDataTransfer` 汇总结构化结果并保留问题证据。
- **界面已实现：** 最近导入报告显示“已入账 / 重复 / 待复核 / 识别失败 / 已忽略”；不再出现“本批次未写入”“候选未决或对账未通过”或整批确认按钮。复核页明确已成功流水不受影响，对账差异只作核对参考。
- **定向与全量契约：** 分级、月度差异非门禁、单条拒绝隔离、复核完成无新增、草稿证据 ID 恢复、跨批次合并和 UI/入口边界测试通过；本轮新增真实 ZIP 回放与 28 项候选/报告领域回归均为零失败。
- **构建：** `:app:compileDebugAndroidTestKotlin` 与 `:app:assembleDebug` 通过；Debug APK 约 99 MB。
- **实际设备验证：** 真实 ZIP 已在隔离 Find N5 模拟器执行生产 OCR；预填候选页、原图打开和“采用一个候选但不影响可信流水”的流程均已用隔离数据验证。OPPO 仅覆盖安装当前签名包，没有导入或修改真实账本。

### 下一步

1. 后续只需用新的真实失败原图补充回放样本；不得为压低 44 组复核而按差额猜金额、自动选商户或重写可信流水。
2. 视觉验收继续只比较记录来源页、分级结果卡和剩余复核页；不把 APK 构建通过写成真实导入完成。

设计与入口合同：`docs/superpowers/specs/2026-07-17-tiered-composite-image-import.md`。

## 2026-07-17 共享可读性与空状态优化（当前事实）

### 当前任务

- 已完成浅色页面系统栏、关键文字对比度、流水/图表空状态、记一笔日期底表高度与皮肤选择器当前项定位五项共享优化。
- 六张正式头图、首页 `148.dp` 统一几何、六套语义色令牌、消费日历层级、导航结构、字段顺序、账本数据和业务规则均未改变。

### 验证等级

- **已实现：** 浅色主题显式使用深色状态栏图标；按钮、底栏、中央主操作与皮肤当前态通过共享对比度选择器获得可读前景色；空流水和空图表均可进入未保存的“记一笔”；日期底表只在日期场景按内容收起；皮肤弹窗使用稳定列表状态把当前皮肤定位到可见区域。
- **定向契约通过：** 新增对比度与源码契约，连同皮肤选择器、记账页、图表页既有覆盖契约共 21 项通过；六皮肤基线审计保持 `19/19`。
- **构建通过：** `:app:assembleDebug` 通过，Debug APK 约 98 MB。
- **模拟器验证：** 新包已仅覆盖到 `emulator-5554` 且保留数据；已实看青林木语首页、空流水、空图表、未保存记一笔、紧凑日期底表与皮肤选择器当前态。状态栏图标、底栏当前项、“+”、日期按钮和空状态按钮均可读；没有保存测试账目。
- **全量回归：** 架构所有权表已按正式阶段标签补为“B4 已统一”；`LedgerQueryBoundaryContractTest` 定向通过，785 项 JVM 测试全量通过。
- **已闭环风险：** `emulator-5554` 冷启动 ANR 已定位为历史原图补全与首帧/JIT 竞争，修复与复验见文档顶部；当前同构建已覆盖 OPPO 并完成数据不变核验。

### 原待办完成状态

1. [x] 已用系统 ANR trace、WorkManager 时间线和修复后冷启动复验完成首次切页 ANR 诊断。
2. [x] 已完成六套皮肤 6 × 7 页面/弹层视觉矩阵，保持不保存账目、不导入、不清数据。

## 2026-07-17 稳定 Android 签名（当前事实）

- 项目已不再依赖开发电脑自动生成的 `debug.keystore`。根目录被忽略的 `signing.properties` 是唯一构建配置入口，私钥位于 `~/.android/nanfengji.keystore`，Debug 与 Release 强制使用同一稳定身份。
- 当前证书与 OPPO 已安装包一致，可继续使用“推送 APK → `pm install -r`”覆盖安装并保留账本数据。`signing.properties`、`.keystore`、`.jks` 均被 Git 忽略，任何新电脑须从受控加密存储导入同一把密钥和本地配置；缺失时 Gradle 将直接报错，不会偷偷改用机器默认签名。
- 当前密钥是为兼容既有 OPPO 数据而保留的历史身份，不等同于面向公开发布的安全发布密钥。后续如需轮换，必须单独验证签名轮换和数据保留，不能直接换钥重签。

## 2026-07-16 六套皮肤真实资产实现（历史阶段，已由顶部 42/42 验收结论取代）

### 当前结论

- 六套真实视觉皮肤已在 Mac 真实 checkout 完成生产接线：`AppSkinVisualRecipe` 持有六张 `skin_header_*.png`、四字显示名与文字可读性配方；`ExpenseCaptureTheme` 同时提供令牌和视觉配方。
- 首页顶部维持统一 `148.dp`、`RoundedCornerShape(24.dp)` 与 `17.dp` 文字安全边距；正式头图改为全幅呈现，已移除导致黑边的深色内缩底衬，六套均不再裁掉关键图案。
- 设置页是紧凑“当前皮肤”入口，弹窗展示六张真实缩略头图、当前态和即时持久化选择；当前偏好重启后保持。
- 全 App 背景收敛为低饱和灰白，普通卡片、输入面、模态面与消费日历承载面为高明度白卡；日期格使用比整张日历卡低一阶的极浅主题底色，选中态仍由主题色明确标识。
- 不改变账本数据、字段顺序、金额精度、导航、导入导出/备份协议或系统界面范围。

### 当前验证证据

- 定向 JVM 契约：`AppSkinTest`、`HomeSkinLayoutContractTest` 已覆盖正式头图全幅、无深色底衬、白卡/日历承载面与日期格层级；日期格改动先红后绿。
- 全量皮肤回归：`AppSkin*`、首页、模态面、布局、交互、流水筛选、图表筛选、设置、导航、统一表单契约均已通过。
- Android：`:app:compileDebugAndroidTestKotlin :app:assembleDebug` 已通过；最新 Debug APK 已仅覆盖安装到可见 `emulator-5554`。
- 模拟器：六套首页已分别确认真实头图完整、无深色边框；森林、枫绯、绛绡、青玉、玄岩、铜棕均确认亮白消费日历与轻主题日期格。铜棕重启保持、流水、图表、未保存记一笔入口已确认；未保存表单未提交。

### 历史待办（已完成）

- [x] 六套皮肤已逐套走完完整 6 × 7 页面/弹层矩阵；证据与结论见文档顶部 2026-07-19 闭环段。
- [x] 同构建已在 OPPO 保留数据覆盖安装，安装前后账本全表逻辑哈希一致。

### 完成状态

1. [x] 完整视觉矩阵、最终回归、`git diff --check` 与真机数据不变验收均已完成。

> 下方“Mac Codex 迁移交接”和更早的 Task 9 记录均为历史背景；它们描述的是已经被本节取代的红灯/Canvas 方案，不能作为当前事实。

## 2026-07-16 Mac Codex 迁移交接（当前最高优先级）

### 结论

- 六套视觉皮肤开发已按南烛枫要求暂停在一个明确的 **WIP 红灯检查点**，准备转移到 Mac Codex 继续；不要在 Windows 端继续实现、构建或操作设备。
- 当前分支仍为 `codex/nanfengji-six-skins-design-red-contract-checkpoint-20260716`。视觉 WIP 代码检查点为 `2754771`（`checkpoint: preserve six-skin visual rework for Mac handoff`）。
- `2754771` 保存了六张正式无文字顶部材质资产、图 3–6 修订视觉稿、统一几何规格、全 App 实施计划，以及等待生产实现的红灯契约；它**不是功能完成提交**。
- 当前仓库没有配置 Git 远端、没有子模块、没有实际 Git LFS 追踪文件。迁移以外部 Git bundle 为主，不依赖 `git pull`，也不复制 Windows SDK、模拟器、App 数据、ASCII 测试镜像或 Codex 会话缓存。
- 本节取代下方“Task 9 已到构建通过，等待设备操作授权”的旧执行结论。旧结论只证明上一版颜色/Canvas 方案曾达到构建层级；南烛枫已经明确否定其视觉结果，不能继续做设备矩阵或写成六套皮肤已完成。

### 当前真实实现边界

- **已有旧实现：** `35b784b` 至 `6caf7a4` 已完成六个皮肤 ID、token、根主题、设置页常驻六卡选择器，以及全 App token 覆盖；但顶部仍由 `AppSkinHeaderArtwork` 的简化 Canvas 图案近似，设置页仍占用大块空间，视觉仅接近换色，未落实最终参考图。
- **已确认设计：** 方案 A“真实视觉资产 + 统一组件配方”；六套名称为 `玄岩浮影 / 青林木语 / 枫绯凝霜 / 绛绡叠韵 / 铜棕弦影 / 青玉流岚`。图 2 采用木材 + 深青织物 + 双层枫叶 v2；图 3 使用上下对称、圆润顺滑的 C 形弧线且底部不另加渐变；图 4 去除全部大理石纹；图 5 重做铜棕折面与细弧轨迹；图 6 提亮青玉色并显著弱化顶部/底部反光。
- **统一几何硬约束：** 六套共用原 App 页面几何，只允许材质、配色和局部装饰小幅差异。首页顶部卡片统一 `148.dp` 高、同一宽度/圆角/内边距，标题、说明、按钮与 `NZF` 锚点一致；生成视觉稿中的尺寸漂移不是实现指令。
- **已写但未实现的红灯：** 新测试要求 `AppSkinVisualRecipe`、六个四字名称、六张真实顶部资源、`AppSkinHeaderArtwork` 改用 `painterResource + ContentScale.Crop` 并移除 Canvas，以及设置页使用紧凑入口 + `AppSkinPickerDialog`。生产代码尚未接线这些要求。
- **全 App 范围不变：** 首页、流水、分析、设置、所有 Compose 页面、App 内对话框、底部表单、`记一笔` 和 `编辑流水` 都要统一换肤；系统截图悬浮窗、通知和 Android 系统权限界面不换肤。

### 最新验证等级

- **设计与资产已保存：** 六张顶部正式资源位于 `app/src/main/res/drawable-nodpi/skin_header_*.png`，像素尺寸统一为 `1983 × 793`，接近 2.5:1；图 3–6 修订稿保存在 `docs/design-references/2026-07-16-six-skins/`。
- **红灯证据：** Windows ASCII 镜像执行 4 组定向 JVM 契约，共 13 项；修正测试自身的 `ImageIO` 编译问题后，7 项因目标生产实现尚不存在而按预期失败：顶部真实资产接线 2 项、皮肤弹窗 3 项、四字名称 1 项、视觉配方 1 项。
- **镜像同步噪声：** 同轮另有 1 项资源尺寸测试因 Windows 复制命令错误未把通配资源同步进 ASCII 镜像而失败；主工作区的六张资源实际存在且尺寸一致。Mac 从 bundle 恢复后直接在真实 checkout 运行，不继承该镜像问题。
- **本次迁移未运行：** 没有运行新的 Android 编译、Debug 构建、覆盖安装、模拟器视觉矩阵或真实设备验证。
- **旧验证不可外推：** `6caf7a4` 之前的 45 项契约与 Debug 构建只对应已被否定的旧视觉实现，不能证明当前真实资产方案通过。

### Mac Codex 接管顺序

1. 从迁移包的 `.bundle` 克隆仓库根，并切到 `codex/nanfengji-six-skins-design-red-contract-checkpoint-20260716`；项目目录是仓库内的 `ExpenseCaptureSystem/`。
2. 优先把仓库放在短 ASCII 路径，例如 `~/CodexProjects/software-dev`，避免沿用 Windows 中文路径下已知的 KSP/路径兼容问题。
3. 只读 `AGENTS.md`、本节、`docs/next-codex-prompt.md`、最终规格和实施计划，再核对 `git status --short` 与 `git log -5 --oneline`；预期工作树干净。
4. 用 Android Studio 在 Mac 生成本机 `local.properties`；使用 JDK 17、Android SDK 35 和仓库自带 Gradle Wrapper 8.7。不要复制 Windows 的 SDK 路径或模拟器数据。
5. 从红灯继续测试先行：先实现 `AppSkinVisualRecipe` 和 `LocalAppSkinVisualRecipe`，再接线真实顶部资源、固定几何与设置弹窗，然后补齐共享表面及 `记一笔/编辑流水` 的视觉配方。
6. 只有定向 JVM 契约转绿后才运行 Android 编译/构建；设备阶段使用前台可见模拟器并覆盖安装，不卸载、不清数据，不把 Windows 设备验证冒充 Mac 结果。

### Mac 端禁止漂移

- 不要 reset、restore、checkout 覆盖、clean、stash 或删除迁移成果。
- 不要从旧 `a7f1007` Canvas 方案继续微调线条；正式实现必须消费 `skin_header_*.png` 或后续经确认的真实资产。
- 不要把六套皮肤做成六份页面，不要改变页面位置、卡片尺寸、触控区、字段顺序、金额精度、导航或业务规则。
- 不要遗漏 `记一笔`、`编辑流水`、选择底表、App 内对话框和辅助页面；系统悬浮窗、通知和系统权限仍排除。
- 不要运行真实账本写入、导入、联网、备份恢复或数据清理来做皮肤验收。

## 2026-07-16 六套皮肤 Task 9 已到构建通过，等待设备操作授权（历史状态，已被上节取代）

### 当前事实

- 南烛枫已要求持续落实全部未完成计划；Task 1–7 检查点为 `35b784b`、`8fa0bd3`、`e409a66`、`a7f1007`、`6f35b87`、`6be5a98`、`66290c0`，Task 8 检查点为 `6caf7a4`（`test: enforce full app skin coverage`），均未推送远端。
- 已实现 `LocalAppSkin`、`LocalAppSkinTokens` 与按当前 `AppSkin.tokens` 生成的 Material 3 根主题；Application 只创建一个独立 `AppSkinPreferenceStore`。
- MainActivity 在 Compose 根部读取一次本机皮肤，整个页面树由 `ExpenseCaptureTheme(skin = selectedSkin)` 包裹；设置页根回调按“先写偏好、后更新状态”的顺序支持即时切换和重启恢复。
- `SettingsScreen` 已新增“外观与皮肤”分组和六项选择器；宽屏两列，窄屏或字体缩放超过 1.3 时单列，点击只调用根状态回调。
- 调试版 OCR 诊断页继续使用根主题默认的 `CHARCOAL_RELIEF`，未接入生产设置状态；系统截图悬浮窗、通知、Android 权限界面继续排除。
- Task 3 已将共享卡面、筛选、分组标题、原生输入、背景、底部导航、App 内模态面与原生日期窗接入当前皮肤；日期语义和业务回调未改变。
- Task 4 已新增唯一 `AppSkinHeaderArtwork` Canvas 组件解释六种 `HeaderMaterial`，并将首页、月度图与低对比日历结构视觉迁移到 tokens；四个流水入口、日历正方比例和金额格式保持不变。
- Task 5 已将流水列表、录入页、编辑底表、非支出区与待核对页结构视觉接入 tokens；账本查询/写入边界、金额、备注、筛选、复制/退款/删除与复核回调未改。
- Task 6 已将分析页、详情页和图表结构视觉接入 tokens，移除固定图表色板并改用当前皮肤 `chartPalette`；统计口径、筛选装配、排序、百分比与选中算法未改。
- Task 7 已覆盖设置、订阅、分类、备份、图片复核和仍保留的导入导出页；危险操作守卫、Debug 诊断守卫及页面业务规则未改。
- Task 8 已建立 applicationShell、home、capture、analytics、settings、modals 六族源码矩阵，禁止业务 UI 解释皮肤身份、直读皮肤偏好、创建私有主题或恢复旧结构色/未登记颜色字面量。

### 本轮验证等级

- **已实现并提交：** Task 1 的六套皮肤身份、令牌与本机存储在 `35b784b`；Task 2 的根主题与状态链在 `8fa0bd3`。
- **Task 2 红灯证据：** ASCII 镜像 `C:\nfg-ecs-six-skins-task1-20260716` 首轮共 10 项，其中 Task 1 的 6 项继续通过，新根接线 4 项因尚未实现全部失败。
- **定向契约通过：** 同一 ASCII 镜像强制重跑 `AppSkinTest`、`AppSkinPreferenceStoreContractTest`、`AppSkinRootWiringContractTest`，11 项通过、0 failures、0 errors；同时完成 Debug 主源码与测试源码编译，但未打包 APK。
- **Task 3 定向契约通过：** 共享表面、模态面、布局、统一表单和导航边界共 23 项通过、0 failures、0 errors；红灯阶段同组新增 9 项全部按预期失败。
- **Task 4 定向契约通过：** 首页材质、首页交互与日历格式共 14 项通过、0 failures、0 errors；红灯阶段新增 4 项全部按预期失败。
- **Task 5 定向契约通过：** 页面族覆盖与原业务边界共 18 项通过、0 failures、0 errors；红灯阶段新增覆盖契约有 2 项按预期失败。
- **Task 6 定向契约通过：** 分析覆盖、筛选装配与只读边界共 7 项通过、0 failures、0 errors；红灯阶段新增 4 项中 3 项按预期失败。
- **Task 7 定向契约通过：** 选择器、设置族覆盖与原业务/布局边界共 22 项通过、0 failures、0 errors；红灯阶段 6 项按预期失败。
- **Task 8 全覆盖契约通过：** 皮肤、模态面、布局、首页、筛选、导航和统一表单共 45 项通过、0 failures、0 errors；红灯阶段首先命中 1 项旧结构色旁路。
- **Task 9 构建通过：** ASCII 镜像执行 `compileDebugAndroidTestKotlin` 与 `assembleDebug` 成功；Android 测试源码编译与 Debug APK 构建均通过。
- **中文原路径：** JVM runner 先后暴露未设置 Java/SDK 和已知 KSP `cleanFilenames` 内部错误，未执行到业务断言；不得记为测试通过或功能失败。
- **未运行：** 模拟器覆盖安装、App 启动、重启持久化、6×7 视觉矩阵和真实设备验证均未运行。
- **当前执行状态：** Task 9 已停在计划要求的授权边界；仅在南烛枫明确允许后，向可见 `ExpenseCapture_API35` / `emulator-5554` 使用 `adb install -r` 覆盖安装并打开 App，不卸载、不清数据。

### 下一候选任务（未自动开始）

1. Task 9 Step 1 已由 Task 8 最终同命令结果覆盖：45 项通过、0 failures、0 errors。
2. Android 测试源码编译与 Debug APK 构建已通过。
3. 下一步仅在南烛枫明确授权后执行覆盖安装、启动、重启保持和六皮肤七页视觉矩阵；不写真实账、不导入、不联网、不触发备份恢复。

## 2026-07-16 中断任务交接（本节优先于下方旧状态）

### 当前事实

- Git 根目录仍是 `C:\Users\Administrator\Documents\软件开发`；当前分支为 `codex/nanfengji-six-skins-design-red-contract-checkpoint-20260716`，工作区已干净。
- 基础代码检查点为 `72735ad`；皮肤设计与红灯契约检查点为 `a9898b5`；最新交接规格检查点为 `5aca0e6`（`docs: define all-app skin coverage`）。均未推送远端。
- `a9898b5` 新增皮肤设计、旧实施计划和 `AppSkinTest.kt` 红灯契约；`5aca0e6` 将规格明确为整个 App 覆盖，并排除系统悬浮窗和通知。

### 六套皮肤任务的真实完成度

- **已完成并提交：** 六套皮肤的视觉方向、唯一所有者/令牌/本地偏好持久化边界、第一组红灯单元测试契约，以及全 App（页面、App 内弹层、底部表单）的覆盖规格。
- **尚未实现：** `AppSkin`、`AppSkinTokens`、`LocalAppSkinTokens`、`AppSkinPreferenceStore`、主题接线、设置页选择器、首页材质以及其他页面的令牌消费都还没有代码实现。
- **仅红灯契约：** `AppSkinTest.kt` 引用了尚不存在的 `AppSkin`；没有运行该定向测试，也没有 JVM、Android 编译、Debug 构建或设备验证。不得将其描述为测试通过或皮肤已实现。
- **范围已确认但未实施：** 南烛枫已明确“六套视觉皮肤针对整个 App，不是只有首页”。`docs/superpowers/specs/2026-07-16-nanfengji-six-skins-design.md` 已列出六个页面族和验收范围；旧实施计划仍以首页/设置页为主，不能直接按它开工，必须先重写全 App 实施计划。

### 下一步与停止条件

1. 此轮只做交接：先只读 `AGENTS.md`、本文件、`docs/next-codex-prompt.md` 和 Git 状态；报告以上检查点与“没有自动任务”，然后等待南烛枫指定一件事。
2. 只有南烛枫在新对话中明确要求继续六套皮肤时，才先重写全 App 实施计划；随后从 `AppSkinTest` 的红灯开始执行，不得跳过测试先行。
3. 不得重建分支、重做 `a9898b5` 或 `5aca0e6`、清理历史任务，或把设计/红灯契约误写成已实现成果。

### 任务中断说明

- 原 Codex 任务在完成本地检查点后，出现“最新 turn 已中断但客户端仍标记为 streaming”的恢复状态冲突；该任务记录不再作为继续执行入口。以本文件和上述本地提交作为后续交接依据。

> 最后整理：2026-07-15（Asia/Shanghai）。本文是下一轮的**动态事实入口**；稳定规则只看 `docs/architecture-governance.md` 和 `docs/decision-log.md`，历史计划不默认全文读取。

## 先给接手者的结论

- 项目：`C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem`；Android / Kotlin / Jetpack Compose / Room；包名 `com.nanzhufeng.expensecapture`。
- Git 根目录：上一级 `C:\Users\Administrator\Documents\软件开发`；当前本地分支：`codex/nanfengji-daily-rate-live-refresh-checkpoint-20260715`。
- 当前**代码**检查点：`72735ad361eeac55cbafff817a4d060c53f12b8d`（`checkpoint: consolidate Nanfengji governance, UI, live ledger and daily rates`）。本交接文档可在其后的独立文档提交中更新；未配置远端、未推送。
- 当前没有自动继承的开发任务。先报告实时 Git 状态和验证等级，等待南烛枫指定**一件**事；不得因为候选风险自动做设备回归、截图复测、云同步或物理模块拆分。

## 当前代码已经到达的位置

### 已有的治理与交互基线

- P1–P6 的流水写入、导航、金额与备注展示、文件转换、文本保真和逻辑边界已在当前分支历史中落实。所有权表以 `docs/architecture-governance.md` 为准；新跨入口改动不得在页面、Activity、解析器或兼容路径另造规则。
- 首页同类入口与卡片使用共享组件；今天、本周、本年、全部仍是独立且可点击的流水入口。消费日历格子保持统一比例，饼图语义没有被调整。
- `LedgerQueryRepository` 是首页、流水、图表、详情和来源状态的唯一只读入口；常规页面不再持续持有完整账本，实体可见窗口上限为 300。

### 本检查点新增：消费日汇率锁定

- 唯一所有者：`ExchangeRateSnapshotService` + `ExpenseEntity` 汇率快照；人民币汇总只能由 `LedgerQueryAggregation` 消费快照。
- `CNY` 固定为 1:1；`USD/HKD` 按**消费发生当地日期**请求 Frankfurter/ECB 日参考价，周末或休市日接受不晚于交易日的最近有效日。
- 已锁定快照永不按今天汇率重算。无网络或失败时仍保存原币流水并标为 `PENDING`；后台联网补齐时只更新待汇率流水，人民币统计暂不包含它们并显示明确提示。
- CSV、XLSX、旧版便携账本和完整备份都携带合法快照；旧文件缺少外币快照时按原交易日补取，人民币旧记录恢复为 1:1。
- `daily_exchange_rates` 只是去重缓存，保留 400 天后清理；永久历史事实在每笔 `expenses` 记录上，不依赖缓存。
- 设置页固定“计价口径”及固定 USD/HKD 数字已移除；云端自动同步明确为**待定且本轮未实现**。

### 本检查点新增：新增/删除后的即时展示

- `LedgerViewModel` 与 `ReportDetailViewModel` 将一次性分页和持续可见窗口观察拆开：当前窗口随 Room 失效自动更新。
- 位于查询顶部时新流水自动出现，删除自动消失；浏览历史中段时按稳定锚点刷新，不跳回顶部。
- 不新增页面级刷新总线，不改变筛选、排序、50 条分页或 300 条窗口上限。

## 实际验证等级（不可互相外推）

- **已实现与已提交：** 上述代码、测试、架构规则、决策和实施计划均在 `72735ad`。
- **完整 JVM 回归：** 在 ASCII 镜像 `C:\nfg-ecs-live-refresh-20260715-215123` 执行 `testDebugUnitTest`，732 项通过、零失败。
- **Android 测试源码与构建：** 同一镜像执行 `compileDebugAndroidTestKotlin assembleDebug` 通过；Debug APK 成功产出。中文原路径仍不作为 JVM 测试执行环境，原因是其路径编码兼容问题。
- **覆盖安装：** 使用 `adb install -r` 成功安装至 `emulator-5554` 与 OPPO `3B157F009E800000`，未卸载、未清数据、未启动 App。
- **未验证：** 当前提交没有在设备上实际执行新增、删除、后台联网补汇率、数据库迁移或导入/恢复；不得把安装成功、镜像构建或旧 Find N5/UI 结果表述为这些真实路径已通过。

## 仍然存在的边界与风险

1. 当前汇率接口、后台 WorkManager、迁移和待汇率提示只有 JVM/源码编译/构建证据；需要设备验收时，先取得南烛枫对目标设备、账本与网络操作的明确授权。
2. 旧账本的外币行会在首次迁移后处于待汇率状态，直到网络工作补齐；不能用当前汇率直接填充，更不能改数据库制造测试条件。
3. 云同步没有设计、账号体系、服务端、冲突策略或实现；不能把本地缓存误称为同步。
4. 截图专项的旧“艾炒酸奶同单未完成”记录与南烛枫后续“两个订单实际正常”反馈冲突。若再次处理，只读检查**当次新** MediaStore、`screenshot_evidence`、`analysisSummary`、`decisionReason` 与关联账本；不得重放旧图、删账、重录或自动切换平台。
5. 物理 Gradle 模块拆分仍延期，只有 `docs/physical-module-evaluation.md` 的复评门槛全部满足后才可另开独立任务。

## 接手时的最小读取路由

| 任务 | 先读什么 |
|---|---|
| 本项目任何新任务 | `AGENTS.md`、本文、`docs/next-codex-prompt.md`，再看根 Git 状态 |
| 跨入口、流水写入、状态、展示、导入导出或重复顽症 | `docs/architecture-governance.md`、`docs/architecture-governance-sop.md`，并使用 `nanfengji-architecture-governance` |
| 汇率、统计、待补提示或缓存 | `data/exchangerate/`、`data/repository/LedgerQueryAggregation.kt`、本节“消费日汇率锁定” |
| 新增/删除不刷新、详情不同步 | `data/repository/LedgerQueryRepository.kt`、`RoomLedgerQueryRepository.kt`、`viewmodel/LedgerViewModel.kt`、`ReportDetailViewModel.kt` |
| 截图时序、订单、去重或提示 | `data/screenshot/`、`data/evidence/`、本项目 `AGENTS.md` 的截图约束 |
| 备份、恢复、表格或便携账本 | `data/backup/`、`data/importexport/`、汇率快照所有权表 |

## 保护边界与停止条件

- 所有未提交或未跟踪成果都受保护：禁止 `reset`、`restore`、`checkout`、`clean`、`stash`、删除未知文件或覆盖无关改动。
- 不卸载 App、不执行 `pm clear`、不清数据、不使用 `-wipe-data`；安装仅可在明确授权后使用 `adb install -r`。
- 外部消费 App 由南烛枫手工操作。设备、账本、证据、截图、网络真实服务和任何恢复/清理动作必须先取得对应授权。
- 本轮交接达到停止条件；下一轮只推进南烛枫明确指定的最小任务。

## 历史计划的状态

- `docs/superpowers/plans/2026-07-15-daily-rate-snapshot-current-architecture.md` 与 `...ledger-live-window-refresh.md` 是 `72735ad` 的实施轨迹，已经完成，不是待办清单。
- `...nanfengji-shared-interaction-home-pilot.md` 对应已落地的首页共享交互试点；后续全 App 迁移必须单独立项，不可由该计划自动扩展。
# 2026-08-27：南枫 AI 模型设置、调用记录改为二级页面（JVM / Release 已验证）

- **路由：** “AI 模型服务”保留一张分割线入口卡；“模型设置”与“调用记录”现在进入应用内二级页面，不再使用 Dialog。二级页顶部和系统返回均先回到“AI 模型服务”，不会直接退出设置。
- **模型设置：** 参照南枫 AI 当前同功能的全页结构，使用返回标题、白色模型选择面、白色服务密钥与学习设置卡、明确的 `API Key` 字段标题以及底部“保存”。既有三服务商密钥、本机保存、全局模型选择、个人分类记忆、AI 归纳和路由规则未改变。
- **费用与用量：** 调用记录以“本机累计 + 分割线平铺明细”展示模型、费用、输入／输出、服务商、耗时与状态；修正学习继续作为独立的本地记录区，未外发项目不会伪装为真实调用。
- **自动验证：** `NanfengAiSettingsPresentationContractTest` 通过，`assembleRelease -x :app:verifyReleaseSigningIdentity` 通过。未运行仪器测试，未安装、卸载或清除任何设备数据；页面的真机像素观感仍需用户覆盖后确认。
