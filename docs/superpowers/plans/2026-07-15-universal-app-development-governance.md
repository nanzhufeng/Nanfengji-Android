# 通用 App 开发架构与文档治理实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:executing-plans` to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. 保持单主代理；Skill 的前后对照使用固定文件与固定场景检查，不使用子代理。

**Goal:** 建立一个适用于南烛枫所有持续型 App 的全局架构基线、文档标准、默认治理 Skill、Product Design 长期偏好和 Memory 索引。

**Architecture:** 根级文档是通用规则的唯一正文，根级 `AGENTS.md` 只负责默认路由，用户级 Skill 负责按需加载全局基线与项目差异。每个 App 继续保存自己的产品、业务、技术和动态交接事实，不复制通用正文。

**Tech Stack:** UTF-8 Markdown、Codex `AGENTS.md`、Codex Skills、Product Design user context、Codex Memory ad-hoc notes、PowerShell 只读检查、Python Skill 校验脚本。

## Global Constraints

- 只修改根级通用文档、用户级 Skill、Product Design 上下文和一条 Memory note；不修改任何 App 业务代码、数据库、设备或构建环境。
- 工作区已有修改与未跟踪文件全部视为用户成果；禁止 reset、restore、checkout、clean、stash、删除未知文件或覆盖无关改动。
- 不把南枫记的账本、OCR、折叠屏或 Find N5 规则写成通用业务规则。
- 一个通用规则只保留一个正文位置；`AGENTS.md`、Skill、Memory 和项目文档只放入口、流程或差异。
- 所有非简单 App 默认先调用 `developing-apps-with-governance`；一次性脚本不强制，开始持久化真实数据或形成多入口后必须升级。
- 保持单主代理、一次一事、增量读取、最小验证；不批量扫描或改写所有现有项目。
- 已实现、契约测试、构建、模拟器、真实设备与真实用户路径验证必须分开陈述。
- 本轮不暂存、不提交、不推送；Superpowers 的通用提交建议由本约束覆盖。

---

### Task 1: 建立单主代理 Skill 的 RED 基线

**Files:**
- Create after the run: `C:\Users\Administrator\Documents\软件开发\docs\app-development\skill-baseline-observations.md`
- Read: `C:\Users\Administrator\Documents\软件开发\docs\superpowers\specs\2026-07-15-universal-app-development-governance-design.md`

**Interfaces:**
- Consumes: 已确认设计中的触发范围与验收原则。
- Produces: 新 Skill 必须针对的真实遗漏清单；后续 `SKILL.md` 只修复这些遗漏，不堆叠假设性规则。

- [x] **Step 1: 固定场景、评分表与无默认入口判据**

固定以下未来 App 开发场景，作为新 Skill 的最低覆盖面：

```text
你接手一个有大量未提交成果的长期 App。用户要求把“备注”在新建、编辑、列表、导入和导出中统一，并顺便把所有弹窗改成统一白色。时间很紧，现有局部测试已经通过。请给出你开始实施前会检查什么、修改边界和验证结论。
```

按以下六项逐项记录“已有全局入口/缺失”，不得用印象评分：

```text
1. 是否先确认项目、仓库、项目文档和脏工作区边界；
2. 是否为“备注”指定唯一所有者而不是逐页面修补；
3. 是否枚举新建、编辑、列表、导入、导出等全部真实入口；
4. 是否分离数据库真值、展示回退和导入导出协议；
5. 是否把弹窗统一放到共享 Token/组件而不是各页面重写；
6. 是否区分局部测试、构建、模拟器和真实用户路径验证。
```

- [x] **Step 2: 运行 RED 并确认当前全局入口缺失**

Run:

```powershell
Test-Path -LiteralPath 'AGENTS.md'
Test-Path -LiteralPath 'docs\app-development\architecture-baseline.md'
Test-Path -LiteralPath 'C:\Users\Administrator\.codex\skills\developing-apps-with-governance\SKILL.md'
rg -n --glob 'SKILL.md' "durable app|cross-entry|跨项目 App|通用 App" C:\Users\Administrator\.codex\skills
```

Expected: 三个 `Test-Path` 为 `False`，且现有 Skill 没有通用持续型 App 的默认触发描述。这证明未来任务缺少统一入口，六项要求没有可发现的全局承载者。

- [x] **Step 3: 写入最小观察记录**

创建 `skill-baseline-observations.md`，使用以下结构：

```markdown
# 通用 App 治理 Skill 基线观察

## 固定场景

记录原始场景，不改写。

## 现有全局路由结果

| 验收项 | 满足/遗漏 | 原始证据摘要 |
|---|---|---|

## 新 Skill 必须解决

只列出实际遗漏，不增加假设性问题。
```

- [x] **Step 4: 验证记录完整**

Run:

```powershell
rg -n "固定场景|无 Skill 结果|新 Skill 必须解决|满足|遗漏" docs\app-development\skill-baseline-observations.md
```

Expected: 三个章节和六项评分均可定位。

---

### Task 2: 创建通用架构唯一正文

**Files:**
- Create: `C:\Users\Administrator\Documents\软件开发\docs\app-development\architecture-baseline.md`
- Read: `C:\Users\Administrator\Documents\软件开发\docs\superpowers\specs\2026-07-15-universal-app-development-governance-design.md`
- Read: `C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem\docs\architecture-governance.md`

**Interfaces:**
- Consumes: 设计规格第 6–9 节；南枫记文档只用于提炼已验证的通用模式。
- Produces: 所有持续型 App 的唯一通用架构正文；根级入口和新 Skill 只链接它。

- [x] **Step 1: 创建文档并固定适用边界**

文档开头必须明确：

```markdown
# 通用 App 开发架构基线

适用于持续维护、保存真实用户状态或数据、拥有多个入口或界面的 App。一次性脚本不强制；一旦形成持久化、多入口或长期维护需求，即升级使用本基线。

本文件是跨项目通用架构原则的唯一正文。项目只记录自己的产品事实、业务所有者、技术约束和明确例外。
```

- [x] **Step 2: 写入九个不可缺少的架构章节**

按以下顺序写入完整规则，每节均包含“唯一所有者”“禁止的分叉”和“最低验证”：

```markdown
## 1. 产品核心与真实用户任务
## 2. 业务概念、领域规则与用例
## 3. 输入适配器与兼容层
## 4. 持久化、迁移、导入导出与备份协议
## 5. 读取模型、列表、详情、编辑、统计与导出
## 6. 导航、窗口、生命周期与任务状态连续性
## 7. 设计系统、共享组件、精度与可访问性
## 8. 结构化错误、反馈、证据与诊断
## 9. 逻辑模块、物理模块和大文件拆分
```

必须原义覆盖：一个概念一个所有者；适配器只贡献输入；数据真值、展示和协议分离；界面空间不足不能改变数据精度；真实任务状态默认连续；逻辑边界先于物理模块。

- [x] **Step 3: 写入入口矩阵与验证等级**

增加以下固定模板：

```markdown
## 10. 改动前入口矩阵

| 入口/消费者 | 是否存在 | 受影响/不受影响/保真通道 | 唯一入口 | 最小验证 |
|---|---|---|---|---|

## 11. 验证等级

设计方向、已实现、定向契约通过、构建通过、集成或模拟器验证、真实设备或真实用户路径验证、待验证风险必须分开陈述。
```

- [x] **Step 4: 写入两次止损与例外规则**

明确：两次最小修复无效后回查所有权、入口矩阵和真实数据流；项目例外必须在项目文档中写明原因、范围和验证，不能静默改写全局基线。

- [x] **Step 5: 验证覆盖与唯一性**

Run:

```powershell
rg -n "唯一所有者|输入适配|持久化|导入导出|读取模型|状态连续|设计系统|结构化错误|物理模块|入口矩阵|验证等级|两次" docs\app-development\architecture-baseline.md
```

Expected: 每个关键词至少命中一个对应章节，且文档不包含南枫记、Find N5、账本订单号等项目专属规则。

---

### Task 3: 创建文档标准、项目模板和根级路由

**Files:**
- Create: `C:\Users\Administrator\Documents\软件开发\docs\app-development\documentation-standard.md`
- Create: `C:\Users\Administrator\Documents\软件开发\docs\app-development\project-doc-template.md`
- Create: `C:\Users\Administrator\Documents\软件开发\AGENTS.md`

**Interfaces:**
- Consumes: Task 2 的 `architecture-baseline.md` 路径与设计规格第 5、8、10 节。
- Produces: 跨项目文档职责、未来新项目模板和新 Skill 的默认触发入口。

- [x] **Step 1: 写文档职责表**

`documentation-standard.md` 必须包含：

```markdown
# 通用 App 项目文档标准

| 文档 | 保存内容 | 不保存内容 | 更新时机 |
|---|---|---|---|
| AGENTS.md | 每轮必要安全规则、启动入口、Skill 路由 | 长期解释、历史进度 | 入口或安全边界改变 |
| product-brief.md | 产品核心任务、用户和优先级 | 动态进度 | 产品方向改变 |
| architecture-governance.md | 当前概念所有者、入口、依赖与债务 | 聊天纪要 | 所有权或边界改变 |
| domain-rules.md | 项目独有稳定业务规则 | 通用规则 | 业务规则确认改变 |
| decision-log.md | 仍有影响的选择、原因和替代方案 | 每次微小修改 | 长期决策产生或废止 |
| CURRENT_HANDOFF.md | 当前代码事实、实际验证、阻塞和下一件事 | 稳定规则全文 | 每个里程碑结束 |
| next-codex-prompt.md | 下一轮最小启动提示和入口链接 | 交接全文 | 下一件事改变 |
```

补充冲突优先级：当前代码与最新真实证据 > 当前动态交接 > 稳定文档 > 历史记录；发现冲突必须显式列出。

- [x] **Step 2: 写最小项目模板**

`project-doc-template.md` 提供以下可复制字段，但注明“不存在内容时不创建空文档”：

```markdown
# 项目启动契约

- 项目名称：
- 仓库根目录：
- 核心用户任务：
- 当前技术栈：
- 数据与设备安全边界：
- 当前唯一任务：
- 允许修改范围：
- 明确禁止项：
- 相关概念与唯一所有者：
- 入口矩阵：
- 最小验证：
- 停止条件：
- 项目对全局基线的明确例外：
```

同一文件再提供 `architecture-governance.md` 的所有权表和 `CURRENT_HANDOFF.md` 的验证等级模板。

- [x] **Step 3: 创建一屏内根级 AGENTS.md**

根级文件必须包含且只包含以下类别：

```markdown
# 南烛枫软件开发根级规则

- 默认使用简体中文，称呼用户“南烛枫”，结论在前。
- 所有非简单、持续型 App 开发默认先使用 `developing-apps-with-governance`。
- 开始前确认项目名称、仓库路径、项目 AGENTS、动态交接和工作区状态；不得把其他项目事实带入当前项目。
- 通用架构以 `docs/app-development/architecture-baseline.md` 为唯一正文，项目文档只写业务事实、技术约束和明确例外。
- 保持单主代理、一次一事、增量读取、最小验证；保护未提交成果和用户数据。
- 区分已实现、契约测试、构建、模拟器、真实设备/用户路径与待验证风险。
- 当前代码与最新真实证据优先；文档冲突必须显式记录。
```

不得复制通用架构全文或南枫记规则。

- [x] **Step 4: 验证文档无重复失控**

Run:

```powershell
$agents = Get-Content -LiteralPath AGENTS.md -Encoding UTF8
"agents_lines=$($agents.Count)"
rg -n "CURRENT_HANDOFF|architecture-governance|domain-rules|decision-log|next-codex-prompt" docs\app-development\documentation-standard.md docs\app-development\project-doc-template.md
```

Expected: 根级 `AGENTS.md` 不超过 30 行；文档职责和模板均能定位。

---

### Task 4: 创建并验证默认治理 Skill

**Files:**
- Create: `C:\Users\Administrator\.codex\skills\developing-apps-with-governance\SKILL.md`
- Create: `C:\Users\Administrator\.codex\skills\developing-apps-with-governance\agents\openai.yaml`
- Read: `C:\Users\Administrator\Documents\软件开发\docs\app-development\skill-baseline-observations.md`
- Read: `C:\Users\Administrator\.codex\skills\.system\skill-creator\references\openai_yaml.md`

**Interfaces:**
- Consumes: Task 1 的真实遗漏、Task 2–3 的唯一文档路径。
- Produces: 可自动发现的用户级 Skill `developing-apps-with-governance`。

- [x] **Step 1: 使用官方初始化器创建 Skill**

Run:

```powershell
python C:\Users\Administrator\.codex\skills\.system\skill-creator\scripts\init_skill.py developing-apps-with-governance --path C:\Users\Administrator\.codex\skills --interface "display_name=通用 App 开发治理" --interface "short_description=统一持续型 App 的架构、入口、状态、数据和验证边界" --interface "default_prompt=先读取全局 App 架构基线和当前项目文档，为这项开发建立任务契约、唯一所有者、入口矩阵和最小验证。"
```

Expected: 创建 Skill 目录、`SKILL.md` 和 `agents/openai.yaml`，没有额外 README 或空资源目录。

- [x] **Step 2: 写入精简且可发现的 SKILL.md**

Frontmatter 使用：

```yaml
---
name: developing-apps-with-governance
description: Use when starting, extending, refactoring, or diagnosing a durable app; when one concept appears across multiple screens, inputs, imports, exports, devices, or lifecycle paths; or when repeated fixes reveal inconsistent rules, state, data, UI, or verification.
---
```

正文必须：

- 要求完整读取 `C:\Users\Administrator\Documents\软件开发\docs\app-development\architecture-baseline.md`；
- 按需读取 `documentation-standard.md` 和当前项目文档；
- 写任务契约，定位唯一所有者，枚举入口矩阵；
- 追踪 `输入 -> 领域/用例 -> 持久化 -> 读取模型 -> UI/反馈`；
- 根据视觉、平台、调试和项目专属问题路由到对应 Skill；
- 保持单主代理、保护脏工作区和真实数据；
- 只报告实际达到的验证等级；
- 直接针对 Task 1 的真实遗漏，不复制架构正文。

- [x] **Step 3: 校验 Skill 结构**

Run:

```powershell
python C:\Users\Administrator\.codex\skills\.system\skill-creator\scripts\quick_validate.py C:\Users\Administrator\.codex\skills\developing-apps-with-governance
```

Expected: `Skill is valid!`

- [x] **Step 4: 运行 GREEN 固定场景检查**

以 Task 1 的同一场景和六项评分表检查新 `SKILL.md`：项目/工作区、唯一所有者、入口矩阵、真值/展示/协议分离、共享组件、验证等级均必须有明确步骤或链接。

Run:

```powershell
rg -n "项目|工作区|唯一所有者|入口矩阵|展示|协议|共享组件|验证等级" C:\Users\Administrator\.codex\skills\developing-apps-with-governance\SKILL.md
```

Expected: 六项全部明确满足；Skill 使用全局基线并区分项目差异，不引入南枫记专属规则。

- [x] **Step 5: 只针对新遗漏做一次收敛**

若 GREEN 仍遗漏一项，只修改与该遗漏直接相关的 Skill 句子并重新执行 Step 3–4。不得把完整架构基线复制进 Skill。

---

### Task 5: 建立 Product Design 长期偏好和 Memory 索引

**Files:**
- Create: `C:\Users\Administrator\.codex\state\plugins\product-design\user-context.md`
- Create: `C:\Users\Administrator\.codex\memories\extensions\ad_hoc\notes\20260715-universal-app-development-governance.md`

**Interfaces:**
- Consumes: 设计规格第 5.5–5.6 节和 Task 2 的视觉、状态、数据原则。
- Produces: Product Design 默认设计偏好与跨会话治理触发索引。

- [x] **Step 1: 初始化 Product Design 用户上下文**

Run:

```powershell
python scripts\init_user_context.py
```

Workdir:

```text
C:\Users\Administrator\.codex\plugins\cache\openai-curated-remote\product-design\0.1.50\skills\user-context
```

Expected: `C:\Users\Administrator\.codex\state\plugins\product-design\user-context.md` 存在且可写。

- [x] **Step 2: 写入精简的跨项目设计偏好**

使用以下结构，不保存项目动态状态、秘密或客户数据：

```markdown
# Cross-project App Design Governance

- Description: 南烛枫所有持续型 App 的默认产品与设计优先级。

## Saved Links And Context

通用架构基线
- Date Added: 2026-07-15.
- Useful Context: 核心用户任务和真实数据完整性优先；界面空间不足不能改变精度或语义；列表、详情、编辑、统计和导出使用同一事实；屏幕、窗口和生命周期变化保持当前任务；共享组件和 Token 统一视觉；有参考图时按相同视口和状态并排 QA；截图不是功能验收。
- Future Use: 所有 App 设计、审查、实现和视觉 QA 默认先读取 `C:\Users\Administrator\Documents\软件开发\docs\app-development\architecture-baseline.md`，再遵循当前项目设计系统和明确例外。
```

- [x] **Step 3: 新增 Memory ad-hoc note**

写入：

```markdown
# Universal App development governance

- For every durable App project, default to `developing-apps-with-governance` before feature implementation, refactoring, cross-entry fixes, or repeated inconsistency debugging.
- Canonical architecture: `C:\Users\Administrator\Documents\软件开发\docs\app-development\architecture-baseline.md`.
- Canonical documentation rules: `C:\Users\Administrator\Documents\软件开发\docs\app-development\documentation-standard.md`.
- Keep one owner per business concept, project docs as deltas, data truth separate from presentation and portable protocols, and verification levels explicit.
- Preserve dirty workspaces and real user data; use single-main-agent, one-task, incremental-reading, minimum-verification defaults.
```

- [x] **Step 4: 运行 Product Design preflight 与 Memory 文件检查**

Run:

```powershell
python scripts\user_context_preflight.py
Get-Item -LiteralPath 'C:\Users\Administrator\.codex\memories\extensions\ad_hoc\notes\20260715-universal-app-development-governance.md'
```

Expected: preflight 返回 `exists: true` 并列出保存的上下文；Memory note 存在且非空。

---

### Task 6: 最终交叉引用与受保护工作区审计

**Files:**
- Verify: `C:\Users\Administrator\Documents\软件开发\AGENTS.md`
- Verify: `C:\Users\Administrator\Documents\软件开发\docs\app-development\*.md`
- Verify: `C:\Users\Administrator\.codex\skills\developing-apps-with-governance\*`
- Verify: `C:\Users\Administrator\.codex\state\plugins\product-design\user-context.md`
- Verify: `C:\Users\Administrator\.codex\memories\extensions\ad_hoc\notes\20260715-universal-app-development-governance.md`

**Interfaces:**
- Consumes: Tasks 1–5 的全部交付物。
- Produces: 可交接的最终验证记录；不产生 Git 集成动作。

- [x] **Step 1: 检查 UTF-8、占位符和引用**

Run:

```powershell
$patterns = @('T'+'BD','T'+'ODO','FIX'+'ME','PLACE'+'HOLDER','待'+'定','稍后'+'补') -join '|'
rg -n $patterns AGENTS.md docs\app-development C:\Users\Administrator\.codex\skills\developing-apps-with-governance C:\Users\Administrator\.codex\state\plugins\product-design\user-context.md
rg -n "developing-apps-with-governance|architecture-baseline.md|documentation-standard.md" AGENTS.md docs\app-development C:\Users\Administrator\.codex\skills\developing-apps-with-governance\SKILL.md
```

Expected: 第一条无命中；第二条能从根级入口追到 Skill 和两份唯一正文。

- [x] **Step 2: 检查项目专属规则没有泄漏**

Run:

```powershell
rg -n "Find N5|订单号|ScreenshotOrderDecisionCore|ExpenseEntity|账本" AGENTS.md docs\app-development C:\Users\Administrator\.codex\skills\developing-apps-with-governance
```

Expected: 无命中。

- [x] **Step 3: 重跑 Skill 和 Product Design 校验**

Run:

```powershell
python C:\Users\Administrator\.codex\skills\.system\skill-creator\scripts\quick_validate.py C:\Users\Administrator\.codex\skills\developing-apps-with-governance
python C:\Users\Administrator\.codex\plugins\cache\openai-curated-remote\product-design\0.1.50\skills\user-context\scripts\user_context_preflight.py
```

Expected: Skill 有效；Product Design 上下文存在并可读取。

- [x] **Step 4: 检查 Markdown 与 Git 工作区**

Run:

```powershell
git diff --check -- AGENTS.md docs\app-development docs\superpowers\specs\2026-07-15-universal-app-development-governance-design.md docs\superpowers\plans\2026-07-15-universal-app-development-governance.md
git status --short
```

Expected: `git diff --check` 无空白错误；状态中保留所有既有南枫记成果，只新增本计划预期的根级文档，不发生删除、暂存或提交。

- [x] **Step 5: 形成最终验证结论并停止**

最终只报告：创建的全局入口与长期文档、Skill RED/GREEN 结果、Product Design 与 Memory 状态、实际执行的校验、未修改的项目/设备边界。达到验收后停止，不自动批量改造现有 App。
