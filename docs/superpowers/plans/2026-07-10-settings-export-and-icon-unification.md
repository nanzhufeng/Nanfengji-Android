<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 设置、导出与图标统一 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement task-by-task. Steps use checkbox syntax for tracking.

**Goal:** 交付可筛选的多格式导出、可选择范围的数据清除和全局统一图标。

**Architecture:** 导出范围在 UI 层选择后传给 `MainActivity` 过滤流水；图片导出器根据页数生成单 PNG 或 PNG ZIP。数据清除由 DAO 计数和定向删除组成，图标直接复用记一笔的平面图标映射。

**Tech Stack:** Kotlin、Jetpack Compose、Room、Android Canvas、ZIP。

## Global Constraints

- 显示名为南枫记，包名不变。
- 保留 Android 通知读取授权；不执行卸载、清数据或 `connectedDebugAndroidTest`。
- 工作区很脏，不暂存或提交既有改动。

### Task 1: 导出范围与分页图片
- [ ] 写范围过滤和分页图片的失败测试。
- [ ] 实现 `ExportDateRange`、范围过滤和分页 PNG/ZIP。
- [ ] 将设置页范围选择接入 CSV、XLSX、图片导出并验证。

### Task 2: 选择式数据清除
- [ ] 写 DAO 定向删除的失败测试。
- [ ] 为账本、学习和自定义分类增加计数/清除接口。
- [ ] 加入多选确认弹窗和界面报告清除回调并验证。

### Task 3: 图标与布局统一
- [ ] 让记一笔平面图标对其他屏幕可复用。
- [ ] 替换首页、流水、设置的文字图标，整理记录来源与自动捕获布局。
- [ ] 调整记一笔分类、顶部类型和导入导出布局。

### Task 4: 收尾
- [ ] 更新产品与本地验证文档。
- [ ] 构建、直接 instrumentation 回归、覆盖安装并重新打开 App。
