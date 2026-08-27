---
name: developing-apps-with-governance
description: Use when starting, extending, refactoring, or diagnosing a durable app; when one concept spans screens, input sources, imports, exports, devices, or lifecycle paths; or when repeated fixes reveal inconsistent rules, state, data, UI, or verification.
---

# 通用 App 开发治理

让一个业务概念只保留一个所有者、一条公开路径和一套验证口径。通用规则在已安装治理资料中唯一维护，项目只补产品事实和明确例外。

## 必读入口

1. 读取 `~/.codex/nanzhufeng-app-governance/AGENTS.md`。
2. 完整读取 `~/.codex/nanzhufeng-app-governance/docs/app-development/architecture-baseline.md`。
3. 确认当前项目、仓库根目录、项目 `AGENTS.md`、动态交接和工作区状态；不得把其他项目事实带入当前项目。
4. 需要创建或更新项目文档时，再读取同目录的 `documentation-standard.md` 与 `project-doc-template.md`。
5. 涉及跨入口、规则/状态/数据/UI 不一致或持续治理时，再读取同目录的 `incremental-governance-p1-p6.md` 与 `architecture-governance-sop.md`。

## 执行配方

1. 写任务契约：唯一目标、允许范围、禁止项、最小验证和停止条件。
2. 命名本次业务概念，定位唯一所有者和公开入口；没有所有者时先设计所有权。
3. 枚举实际入口与消费者，标记受影响、不受影响、精确保真或不存在。
4. 追踪 `输入 -> 领域/用例 -> 持久化 -> 读取模型 -> UI/反馈`，在第一个分叉处修复。
5. 让页面使用共享展示、Token 和组件；数据真值、展示回退与可回导协议分别处理。
6. 分开报告领域契约、入口契约、构建、模拟器与真实用户路径的实际结果。
7. 只更新受影响的项目所有权表、决策或动态交接；达到当前验收即停止。

## 路由

| 任务信号 | 继续使用 |
|---|---|
| 视觉来源、体验审查、设计系统或视觉 QA | `product-design:index` |
| Windows 媒体、VFX、批处理或自动化工具 | `nanzhufeng-tool-standard` |
| 顽固错误或两次最小修复无效 | `deep-debugging-workflow` 或 `superpowers:systematic-debugging` |
| 项目已有专用治理 Skill | 该项目 Skill；本 Skill 仍负责通用入口与验证等级 |

## 输出形状

先给结论，再列出：概念与唯一所有者、受影响入口、最小验证、已达到验证等级和未验证风险。保护脏工作区和真实用户数据；不把其他项目的业务规则带入当前项目。

## 常见误区

- 只修当前页面：先补入口矩阵。
- 用列表文本当真实数据：回到数据模型与协议合同。
- 局部测试通过就宣称真机通过：按验证等级分别陈述。
- 为了整理而新建空壳模块或全面重写：只做当前任务可验收的增量边界。
