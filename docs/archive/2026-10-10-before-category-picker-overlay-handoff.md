<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：支出分类顺序和底部留白已调整

## 当前结果（2026-10-10）

- 按用户截图调整共享 `ExpenseCategoryPicker`：“其他”固定放在末尾，其余一级分类保持相对顺序；内容区底部从 12dp 增加至 36dp，左侧分类栏和右侧选项均留出空间。编辑流水及图表批量分类入口共用此改动。
- 修改 `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt` 和 `docs/category-system.md`；不改数据库排序或流水数据。
- 定向 4 个测试类共19项全部通过；`assembleDebug`、`lintRelease` 成功（82秒）。命令：`JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew --no-daemon -Pksp.incremental=false :app:testDebugUnitTest --tests '*CategoryGridAdaptationTest' --tests '*ExpenseEditInteractionPolicyTest' --tests '*CategoryRepositoryImplTest' --tests '*CategoryRuntimeCatalogFactoryTest' :app:assembleDebug :app:lintRelease`。
- 日志：`/tmp/nanfengji-category-picker-20261010.log`；UI 基线审计19/19通过，工作流审计无硬错误，保留既有全局 AGENTS 长度软警告。

## 验证边界和停止点

- 本轮未安装或操作设备，未进行模拟器、真机视觉验收；实际滚动末项及手势区间距待当前包设备验收。代码和编译通过不能视为手机上已生效。
- OPPO 上仍为前轮全盘修复包（SHA-256 `db6a4a43c5d170e1c4638fea2ee6a3b17de48f59cb9563255a490b085088b21a`），不含本次界面调整；本轮未覆盖已有冻结 APK。
- 已完成当前修改范围并停止。覆盖安装需要用户当前明确授权，之后重新构建、验签并走保数据覆盖门禁。
- 前轮安装交接保留在 [归档](2026-10-10-before-category-picker-spacing-handoff.md)，完整安装记录见 [全盘修复覆盖安装](../overlay-install-2026-10-10-full-audit.md)。
