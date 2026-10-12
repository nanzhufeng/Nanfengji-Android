---
name: develop-nanfengji
description: "在南枫记增量开发功能、调整入口或重构时使用；按实际所有者与数据安全边界推进一个可验收增量。"
---

<!-- nanfengji-contract-role: process -->
> 维护流程：不另立业务规则；[合同索引](../../../docs/contracts/README.md)。

# 南枫记开发

## 执行流程

1. 读取项目AGENTS、PROJECT_STATUS和任务相关CURRENT_HANDOFF。先确认App目录与Git根，汇总已有修改，保持未知成果。
2. 读取[架构治理](../../../docs/architecture-governance.md)，确定字段/状态/写入/查询所有者和本次允许范围。分类读取[分类系统](../../../docs/category-system.md)，采集读取[一键采集](../../../docs/one-shot-capture-implementation.md)。
3. 选一个端到端增量，列真实提交点、失败/取消/重复/恢复行为。输入适配器只提供证据，唯一裁决与LedgerMutationService拥有业务结果；页面通过统一查询读取。
4. 修改前确定可证伪验收；对迁移、核心语义或数据完整性先复现回归，修改后重跑同一信号。纯文案/间距不写镜像实现测试。
5. 保护人工修正、稳定分类键、事实金额/币种/日期、可空协议值与来源。不要按展示顺序迁移、不猜缺失历史分类、不复活已退役入口。
6. 按[测试Skill](../test-nanfengji/SKILL.md)执行相关验证，按[文档同步Skill](../sync-nanfengji-docs/SKILL.md)固化合同与状态。通过当前范围即停止；发布和设备操作另核对当前授权。

## 输出

报告改动、行为、实际验证、限制与产物。历史过程从[完整档案](../../../docs/南枫记完整开发档案.md)读取，不从旧聊天补造规则。
