---
name: sync-nanfengji-docs
description: "在南枫记更新合同、状态、交接、开发档案或正式沉淀时使用；将代码和验证事实增量同步并保留冲突来源。"
---

<!-- nanfengji-contract-role: process -->
> 维护流程：不另立业务规则；[合同索引](../../../docs/contracts/README.md)。

# 南枫记文档同步

## 执行流程

1. 读AGENTS、PROJECT_STATUS、任务交接与相关合同。先汇总变更和Git范围；以当前源码和适用验证优先，历史聊天仅作线索。
2. 区分职责：AGENTS只放长期必遵规则；PROJECT_STATUS放当前能力/基线/测试/缺口/同步快照；CURRENT_HANDOFF只放任务接续；档案和decision-log保存历史与原因。
3. 当前规则写回既有权威正文，其他入口只路由；母版仍为[development-reference](../../../docs/development-reference/README.md)。本次复盘入口为[完整档案](../../../docs/南枫记完整开发档案.md)和[可迁移经验](../../../docs/可迁移开发经验.md)。
4. 每项结论关联源码、测试、报告或Git记录。写清版本、时间、平台和范围；只复核旧报告不刷新其测试运行时间。文档与代码冲突时记录旧表述/新事实/依据/适用边界，不编造原因。
5. 不重复大段历史到活跃交接。归档既有内容用链接保留；不改原始事故证据、公开历史标签或冻结APK。
6. 项目Skill分别维护开发/排错/测试/审查/文档同步，不硬编码版本、模拟器号、测试数量、安装授权或私密配置；按skill-creator验证frontmatter及agents/openai.yaml。
7. 校验新增/修改文件的本地链接、版本引用和占位符，做git diff --check；文档任务校验业务输入哈希未变，不为补档运行真实服务、修改业务或安装。
8. 记录工作区和远端的实际范围；未提交文档写LOCAL ONLY，已发布只对已验证基线成立。提交/推送沿用当前明确任务授权，不因更新状态自动发布。

## 输出

列新增/修改文件、已完成验证、文档冲突和仍未确认问题；泛化经验区分通用原则、项目专属和不可直接照搬。

## 只读检查工具

使用本Skill的[scripts/validate_docs.py](scripts/validate_docs.py)，传入项目根、当前适用源码输入摘要和本轮Markdown路径：

```text
python3 <本Skill目录>/scripts/validate_docs.py --project-root <项目根> --baseline <当前输入摘要相对路径> <本轮文档相对路径...>
```

工具只核验本地内联Markdown目标文件是否存在、显式摘要中的文件哈希是否一致；不验证锚点、参考式链接、外部链接、Markdown语义或业务正确性。非零退出表示缺文件或输入变化；未传baseline不声称源码未变化。Skill格式仍另用quick_validate.py。

## 合同注册门禁

先读取[当前合同索引](../../../docs/contracts/README.md)，新增文档在registry.json登记角色和权威路径；修改规则只更新所属正文。运行[scripts/check_contract_registry.py](scripts/check_contract_registry.py)的`--project-root <项目根>`检查全量Markdown覆盖、唯一角色标识、权威/路由和已知过时短语。此检查只验证结构及已登记反例，不能证明所有自然语言冲突已消失。继续运行上面的链接/输入摘要检查，不能因门禁通过就改业务或执行旧文档命令。
