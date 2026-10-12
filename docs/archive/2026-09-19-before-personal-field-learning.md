<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：自动录入、类型学习及参考图灵动岛修复完成

## 本轮结果（2026-09-19，22:28 已保数据覆盖 OPPO）

- 正常录入是首要验收：最终分类/收支类型通过明确人工修正学习补齐后，按唯一裁决核心正常写账；历史模型缺字段原因不再无条件阻断。真实缺失的商户、金额、有效最终备注仍不能靠本地规则猜写。原始 Provider 分类返回未从手机恢复，不声称已证实那条截图的具体原响应。
- 分类解析统一处理分隔符、空白和别名；同名二级分类歧义不任意选取。模型退款方向、平台和最终备注在草稿中保留；未知类型不会默认为支出。复核页面按当前字段决定状态，历史错误在识别详情保留。
- 提速：模型仅缺分类/类型且学习可通过最终裁决时立即结束后续服务回退；保留较完整的整笔候选，不跨模型拼接交易。缓存命中跳过原图读取和编码；不增加模型调用。人民币写入无汇率网络等待，外币复用缓存及后台补全。
- 私有截图重试按证据来源处理，不再强制 mediaStoreId；复用原 evidence.id，不创建重复证据。
- 收支界面共用“支出、收入、余额、退款”四项；二级分类区域常显，未选一级时提示选择，选择后显示实际选项并保留选中值。`TRANSFER` 展示统一为“储蓄转移”，底层枚举和历史数据保持兼容。
- 收支类型修正学习已贯通：仅改类型也记录学习；事件、编辑恢复快照、AI 归纳规则、显示、最终写入、备份和云同步保留原/修正类型。要求商户、原类型及交易语义匹配，退款修正不按商户无条件套到购买。数据库 28→29 增加可空字段，旧记录不虚构历史类型修正。
- 灵动岛采用参考图短黑胶囊，采集状态约 100×30dp，左正式应用图标、右白色动态短条或终态标识；普通数量消息仍保留实际文本。内屏居中，外屏保留开孔避让；无障碍描述与既有点击入口保留。

## 验证与证据

- 最终 Android Studio JBR 定向 JVM/Robolectric 回归：36 suites / 351 tests，0 failures/errors/skipped；`:app:assembleDebug :app:lintRelease` 通过，`git diff --check` 通过。未运行任何 connected AndroidTest。
- 实际 Room 集成：有效学习补齐分类后真实持久化、待核对 0 条、重复提交仅 1 笔；仅修正收支类型后，下一笔同场景模型缺类型交易直接以退款写入且不计支出。普通购买不应用退款学习。数据库升级保留原流水，新备份/恢复保留类型学习。
- 测试调度器：首模型 1 秒、后续模型 20 秒，已有充分学习时只调用首模型并在 1 秒返回；这是确定性回归，不是真实服务速度承诺。退回旧逻辑的自动录入/提速和类型学习回归已证明失败。
- 独立 emulator-5598 在 2248×2480 内屏与 1140×2616 外屏验证最终胶囊形状、位置；二级分类空态、会员订阅/Apple 选择和当前有效状态已核对，未确认录入。测试待办已删除，账本前后均 0 条，无障碍恢复 null/0、视口恢复默认并关闭本任务模拟器；未碰其他任务模拟器。
- 所有证据：`/Users/nanzhufeng/.codex/artifacts/nanfengji-review-fix-20260919/`。最终汇总 `complete-final-test-summary.json`、日志 `nanfengji-complete-final-check.log`；有效灵动岛图 `island-reference-contact.jpg`、`island-inner.png`、`island-outer.png`；二级分类 `review-l2-*-final.xml`；清理 `emulator-cleanup.json`。
- 早期 `final-contact-sheet.jpg`、`review-final-*.png` 不包含最新二级分类空态，不作最终 UI 证据。用户强烈反对重复展示无效中间图；只交付核对后的最终效果。
- 已确认检查工具问题：uiautomator 的 UiAutomation 会抑制无障碍服务并移除浮层；验收灵动岛应使用普通 screencap/dumpsys，不能据此类缺岛截图判断实现。预览 launch 需 clear-top，避免复用其他已有任务。

## 边界与后续

- 用户本轮明确要求“覆盖安装”；已构建非调试 Release 兼容更新包，核验与 OPPO 现装签名一致后执行 `pm install -r --user 0`，返回 Success。版本仍为 1.0.15/code17，更新时间 2026-09-19 22:28:24。安装后手机 APK SHA-256 与冻结产物一致：`4301d9df51b826abc37000908d5d8f23c52dcd0f54c8dcb739ceb85f2cb9f27c`。
- 安装前后首装时间 2026-07-09 00:49:35、CE/DE inode 1663076/1153036、数据路径均一致；未卸载、未清数据、未自动打开应用、未触发模型。主设备未运行调试/仪器测试。沿用现装 Android Debug 证书，但 APK 为非调试兼容 Release，不冒充新正式签名身份。
- 当前改动通过代码、自动测试及隔离 UI 验收；未做 OPPO 物理折叠、真实模型时延或旧截图重新采集闭环。OpenRouter 原权限拒绝未修改凭据或权限，不声称已修复服务端授权。
- 冻结产物 `/Users/nanzhufeng/GitHub/20260919_南枫记-Android_v1.0.15_自动录入与灵动岛修复_兼容更新版.apk`（119533411 bytes）；安装证据 `/Users/nanzhufeng/.codex/artifacts/nanfengji-overlay-20260919-final/` 的 artifact.json、install-verification.json 和 build-release.log。手机临时 APK 已清理。未上传 GitHub、未新增 commit/push；现 GitHub Release 仍是旧包，后续发布需明确新版本。当前工作区原有 WIP 全部保留。
- 前序关于页、手势设置导航、发布和安装证据见 [本轮前交接](2026-09-19-before-review-field-state-fix.md)。本轮完成后停止，不自动扩展新任务。
