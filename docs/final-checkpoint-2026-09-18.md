<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](contracts/README.md)。

# 最终 checkpoint · 2026-09-18

## 冻结与范围

代码 checkpoint：`a08fc9e3ad7f940c5c9822344e39cad6613c3e9e`，分支 `fix/screenshot-cold-start-audit`。累计 UI、批量分类、异步学习、旧入口退役、P0 快捷服务、暗色皮肤、灵动岛、许可证与测试均已入 Git；不含根目录其他项目修改、安装包、凭据或构建缓存。代码提交同时保存旧设备验收历史文档，供回归合同独立读取。

## 最终回归

Android Studio JBR 执行 `./gradlew --max-workers=2 :app:testDebugUnitTest :app:compileReleaseKotlin :app:lintRelease`：BUILD SUCCESSFUL（32s）。1371 项，1370 通过、0 失败、0 错误、1 跳过。跳过 `BillZipReviewReplayTest.allRealCandidateGroupsKeepPrefilledFactsAndResolveIndependently`：缺少显式提供的本机真实候选回放文件，不为跑绿而读取真实账本。Release Lint：0 错误、92 Warning、4 Information；不能称零警告。

初次全量发现 3 个过期源码合同：导出旧模态动画、旧截图后台设置、最近截图处理入口。按现行共享岛体及旧入口退役行为更新，保留导出输入门禁/进度/错误与历史权限边界。第二轮暴露剩余旧动画断言及旧诊断页兼容处理器仍保留，按实际入口范围收窄后全量通过。无删除失败测试。

手势提示回归先失败，再修复按钮 unavailable 时误报未配置；该测试包含在最终全量。`git diff --check` 通过。工作流审计 HARD_ERRORS none；全局 AGENTS 4267 字节超软阈值和 8 个既有 GSAP Skill UI 元数据警告保留，未扩张修改全局文件。

证据：`/Users/nanzhufeng/.codex/artifacts/nanfengji-checkpoint-20260918`，包含原始红灯、最终日志、测试统计、Lint XML、脱敏手势诊断及修改前项目合同快照。

## 复用已完成的安装

不重新打包、签名、覆盖或运行设备测试。上一轮安装产物：`~/.codex/artifacts/nanfengji-consolidated-install-20260918/20260918_Nanfengji-Android_v1.0.14_CompatibilityUpdate.apk`。版本 1.0.14 / 16，debuggable=false；SHA-256 `2c57382367f70c0e25d0a7988173536e4d7d742c2f096a3a9697fced52e995f2`。

历史 Android Debug 证书兼容更新，证书 SHA-256 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`，不称正式生产签名。上次安装及包回读一致证据见 [安装交接](archive/2026-09-18-before-final-checkpoint-handoff.md)。数据目录标识不变不等同完整业务数据库比对。现有签名凭据来源仍未迁移至环境变量/用户 Gradle 命名空间。

本次提示修复晚于安装产物：当前手机尚未包含它，不能声称已装代码与本 checkpoint 完全一致。

## 手势当前结论及未完成边界

只读 OPPO：服务已绑定、手势目标唯一为南枫记、导航为手势模式、无服务崩溃；按钮目标为空不代表未绑定手势。未修改系统设置、启动页面或模拟手势。实际双指后的回调计数等待用户报告，未证明系统分发或应用接收失败的位置。

新入口仍为 P0 / WAITING_FOR_DEVICE_VALIDATION，P1 取图/P2 模型接线/P4 真机全链路未完成；P3 旧入口退役已提前完成。当前手势只计数/轻震，不采集、调用模型或写账。保留既有模型，禁止本地规则替代交易字段生成。

真实保存时延、OPPO 最新皮肤/浮层层级与完整弹簧动效、折叠切换、真实模型/同步仍待独立验收；模拟器历史启动 ANR 未证实单一根因。普通应用窗低于系统状态栏，未连接授权无障碍服务时采用状态栏下方回退，不承诺所有提示永远处于系统顶层。

## 权威路由

- [项目合同](../AGENTS.md)：范围、数据保护和任务入口。
- [架构所有权](architecture-governance.md)、[一键采集阶段](one-shot-capture-implementation.md)、[旧入口退役](legacy-capture-retirement.md)。
- [灵动岛](dynamic-island-feedback.md)、[批量分类](batch-category-editing.md)、[暗色皮肤](dark-skin.md)。
- 历史交接保存在 archive；已完成的安装和各阶段视觉不重复执行。
