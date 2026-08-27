# 通用 App 开发治理

- 所有持续型 App 在功能开发、重构、跨入口一致性修复或反复出现规则、状态、数据、UI 不一致时，默认先使用 `developing-apps-with-governance`。
- 通用架构唯一正文：`~/.codex/nanzhufeng-app-governance/docs/app-development/architecture-baseline.md`。
- 通用文档规则唯一正文：`~/.codex/nanzhufeng-app-governance/docs/app-development/documentation-standard.md`。
- 跨入口治理按 `incremental-governance-p1-p6.md` 分阶段执行；每轮操作步骤按 `architecture-governance-sop.md`，两者均位于同一已安装目录。
- 保持一个业务概念一个所有者；项目文档只保存差异；数据真值、展示回退和可回导协议分离；验证等级必须明确区分。
- 默认保护脏工作区和真实用户数据，采用单主代理、一次一事、增量读取、最小验证。
