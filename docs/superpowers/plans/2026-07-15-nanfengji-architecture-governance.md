<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记架构治理包 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:executing-plans` to implement this plan task-by-task. 南烛枫已要求单主代理；不得使用子代理，除非南烛枫以后明确改变规则。步骤使用复选框跟踪。

**Goal:** 建立南枫记架构宪章、所有权地图、项目 SOP、项目专用 Skill、授权长期 Memory 和精简交接入口，防止同一概念在多个入口再次产生平行规则。

**Architecture:** 项目文档保存稳定事实与执行流程，用户级 Skill 负责在后续相关任务中加载并执行治理门，Memory 只保存跨会话触发条件与长期教训。当前业务代码保持不变；现有分叉只登记为“兼容过渡”或“待治理”，以后按真实需求逐项收口。

**Tech Stack:** Markdown、Codex 用户级 Skills、UTF-8、PowerShell 只读检查、Python `quick_validate.py`。

## Global Constraints

- 项目路径固定为 `C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem`，Git 根目录为上一级 `C:\Users\Administrator\Documents\软件开发`。
- 当前工作区全部已修改和未跟踪成果受保护；禁止 `reset`、`restore`、`checkout`、`clean`、`stash`、删除未知文件或覆盖无关改动。
- 本计划只允许修改项目文档、创建项目专用 Skill、增加一条授权 Memory；不修改 Kotlin、Room、数据库、真实流水、模拟器或 Find N5。
- 不构建、不安装、不运行设备测试；文档与 Skill 的最小验证是结构、内容、UTF-8、引用和差异检查。
- 使用 `apply_patch` 创建和修改文件；不暂存、不提交，不把当前脏工作区打包进提交。
- 单主代理、一次一事、增量读取、最小验证；不得启动子代理。
- 当前代码与当前真实证据优先于文档；发现冲突只登记，不为了文档一致性修改业务行为。
- 架构宪章写“什么必须统一”，SOP 写“每次需求怎么执行”，Skill 写“何时加载并遵守”，Memory 写“为什么长期需要”，四者不得复制整篇内容。

---

### Task 1: 建立架构宪章与规则所有权地图

**Files:**
- Create: `docs/architecture-governance.md`
- Read: `docs/superpowers/specs/2026-07-15-nanfengji-architecture-governance-design.md`
- Read: `docs/CURRENT_HANDOFF.md`
- Read only when checking owners: `app/src/main/java/com/nanzhufeng/expensecapture/domain/ledger/LedgerRemarkPolicy.kt`
- Read only when checking owners: `app/src/main/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalog.kt`
- Read only when checking owners: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotFeedbackCoordinator.kt`
- Read only when checking owners: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecision.kt`
- Read only when checking owners: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/SuishoujiStyle.kt`
- Read only when checking owners: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/AppDatePickerDialog.kt`

**Interfaces:**
- Consumes: 已确认的七层逻辑架构、现有代码所有者和当前验证边界。
- Produces: `docs/architecture-governance.md`，供 Task 2 SOP、Task 3 Skill 和后续架构任务引用。

- [x] **Step 1: 核对设计与当前所有者，不扩大扫描**

Run:

```powershell
Get-Content -LiteralPath 'docs\superpowers\specs\2026-07-15-nanfengji-architecture-governance-design.md' -Raw -Encoding UTF8
rg -n "object LedgerRemarkPolicy|object CategoryCatalog|class ScreenshotFeedbackCoordinator|object ScreenshotOrderDecisionCore|ModalSurface|showWhiteDatePicker" app/src/main/java/com/nanzhufeng/expensecapture
```

Expected: 六类已有所有者均能定位；没有读取无关历史长文档。

- [x] **Step 2: 创建稳定架构宪章**

Use `apply_patch` to create `docs/architecture-governance.md` with this exact structure and initial ownership states:

```markdown
# 南枫记架构宪章与规则所有权地图

> 本文是长期稳定架构入口，记录“什么必须统一”和“当前由谁负责”。动态进度、验证结果和下一任务仍写入 `docs/CURRENT_HANDOFF.md`。

## 产品不可变量

- 完整、准确记录和查看支出是第一优先级；收入是次要能力。
- 金额精度、用户备注、分类、订单身份和真实账本不得为了界面便利而改变语义。
- 自动化结果必须可解释、可追溯、可人工修正；原始证据与用户展示字段分离。
- 系统返回保留页面状态；底部导航是显式重置边界。
- 已实现、定向测试、编译、模拟器、Find N5 真机验证必须分开陈述。

## 唯一所有者原则

一个业务概念只能有一个所有者和一个公开入口。输入适配器只贡献草稿或证据，协调器只编排，Repository 只持久化，界面只展示；兼容路径不得覆盖或否决权威结果。

## 当前规则所有权地图

| 概念 | 唯一所有者 / 公开入口 | 消费者 | 禁止行为 | 状态 |
|---|---|---|---|---|
| 用户备注 | `ExpenseEntity.userRemark`、`LedgerRemarkPolicy.resolve/withUserRemark` | 列表、两个编辑入口、手工记录、导出、备份恢复 | 页面直接拼接 `merchant/rawText` 作为另一套备注；保存备注时改写原始证据 | 已统一 |
| 分类目录、默认值和显示顺序 | `CategoryCatalog`、`CategoryRepository` | 记一笔、编辑、分类管理、导入、自动分类 | 页面保存私有分类顺序；只改新安装默认值而忽略旧数据库展示 | 已统一 |
| 截图 0.8 秒首提示 | `ScreenshotFeedbackCoordinator` | FileObserver、MediaStore、浮层 | 完整 OCR 或最终提示补发已错过时限的处理中提示 | 已统一，按平台继续真机验收 |
| 截图字段、订单身份、去重和最终动作 | `ScreenshotOrderDecisionCore` | 截图分析与证据执行 | OCR、平台、裁剪、兼容模块独立裁决；页面状态参与去重 | 已统一，按平台继续真机验收 |
| 截图证据持久化与动作执行 | `ScreenshotEvidenceCoordinator` | `screenshot_evidence`、账本、最终提示 | 执行层替换核心动作或泛化具体失败原因 | 已统一 |
| 模态内容面 | `SuishoujiColors.ModalSurface`；原生日期窗经 `showWhiteDatePicker` | Compose 对话框、底部浮层、原生日期窗 | 页面写死另一种模态容器色 | 已统一颜色；共享组件仍可扩展 |
| 消费日历日期 | `SpendingCalendarUiState.anchorDate/selectDate` | 标题、左右翻页、日期选择器、Saver | 日期选择器建立第二份业务日期 | 已统一 |
| App 导航与页面连续性 | 当前由 `MainActivity` 局部状态与页面 Saver 共同承担 | 首页、流水、图表、设置、编辑、分类、订阅、备份 | 新页面继续增加互不关联的布尔开关；系统返回重置业务状态 | 兼容过渡，P2 治理 |
| 金额展示与精度 | 当前各界面格式函数；消费日历已单独收口 | 日历、流水、图表、导出 | 为省空间四舍五入、缩写或改变真实金额 | 待建立统一展示策略，P3 治理 |
| 流水新增、修改、删除和证据关联 | 当前分散在 Repository、手工工厂、截图、导入、订阅和恢复 | 全部写入入口 | 新增未登记的 `ExpenseEntity` 构造或直接 DAO 写入；删除后留下悬空证据 | 待建立统一变更边界，P1 优先 |
| 流水统一展示模型 | 当前列表、编辑、图表和导出分别读取实体 | 全部读取入口 | 界面从底层字段推导不同用户含义 | 待治理，随 P1/P3 推进 |

## 输入入口矩阵

| 入口 | 允许职责 | 必须复用 | 特殊边界 |
|---|---|---|---|
| 手工记一笔 | 收集用户输入并生成标准草稿 | 备注、分类、流水写入规则 | 默认备注为空，不制造 OCR 证据 |
| 流水编辑 | 修改明确的用户字段 | 备注策略、分类、统一变更入口 | 覆盖而非拼接；不得改原始证据 |
| 自动截图 | 发现截图、OCR、提交字段证据 | 首提示核心、最终裁决核心、证据协调器 | 普通图静默；不得用页面状态限制录入或去重 |
| 手动图片导入 | OCR、候选仲裁、人工复核 | 分类、备注、标准流水变更规则 | 保留完整原图和诊断 |
| 通知 | 保存受支持来源证据并辅助裁决 | 标准事件与持久化边界 | 当前是辅助通道，不阻塞截图 |
| CSV/XLSX | 解析行并给出行级诊断 | 分类、备注和标准流水语义 | 无效行不应中止整批；保留文件/表/行证据 |
| 订阅计划 | 按周期键生成计划流水 | 分类、备注和流水写入边界 | `(planId, periodKey)` 是幂等边界 |
| 备份恢复 | 精确保真恢复快照 | 恢复格式、关联完整性、事务与回滚 | 不按当前规则重分类历史记录 |
| 列表/编辑/图表/导出 | 展示统一领域事实 | 统一展示模型或领域策略 | 不得各自重新解释实体字段 |

## 依赖方向

`输入适配器 -> 领域规则/用例 -> Repository/证据存储 -> 统一展示模型 -> UI`。UI、持久化和兼容模块不得反向成为领域真源。

## 变更规则

- 新需求先登记概念所有者，再枚举入口。
- 新生产入口不得直接创建第二套业务结论。
- 旧路径暂未迁移时标为兼容过渡，不得假装已统一。
- 每次只迁移当前任务触及的边界；不为架构整齐顺带重写其他模块。
- 同一问题两次最小修复无效，停止补条件，回查所有权、入口和真实数据流。

## 验证等级

领域契约、入口契约和真实链路分别验证；结果明确标为已实现、定向测试、编译、模拟器、Find N5 真机或尚未验证。

## 文档路由

- 执行步骤：`docs/architecture-governance-sop.md`
- 动态事实：`docs/CURRENT_HANDOFF.md`
- 稳定业务决策：`docs/decision-log.md`
- 本设计依据：`docs/superpowers/specs/2026-07-15-nanfengji-architecture-governance-design.md`
```

- [x] **Step 3: 验证所有权地图覆盖已确认概念**

Run:

```powershell
rg -n "用户备注|分类目录|截图 0.8 秒|截图字段|模态内容面|消费日历日期|App 导航|金额展示|流水新增|统一展示模型|输入入口矩阵|验证等级" docs/architecture-governance.md
```

Expected: 每个词至少命中一次，且各表格行包含所有者或明确的“待治理”状态。

- [x] **Step 4: 核对文档没有把计划写成已实现**

Run:

```powershell
rg -n "P1|P2|P3|待治理|兼容过渡" docs/architecture-governance.md
```

Expected: 导航、金额、流水变更和展示模型仍明确标为兼容过渡或待治理。

---

### Task 2: 建立项目级架构治理 SOP

**Files:**
- Create: `docs/architecture-governance-sop.md`
- Read: `docs/architecture-governance.md`
- Read: `AGENTS.md`

**Interfaces:**
- Consumes: Task 1 的所有权地图和项目工作区保护规则。
- Produces: 可由人和 Task 3 Skill 直接执行的固定步骤。

- [x] **Step 1: 创建 SOP**

Use `apply_patch` to create `docs/architecture-governance-sop.md` with this exact workflow:

```markdown
# 南枫记架构治理 SOP

## 适用范围

用于南枫记的跨入口业务规则、重复顽症、架构边界、新流水写入路径、导航状态、统一展示和共享组件治理。单纯文案、间距或孤立颜色调整，在不改变共享规则时不必完整执行本 SOP。

## 0. 启动保护

1. 只读 `AGENTS.md`、`docs/CURRENT_HANDOFF.md`、`docs/next-codex-prompt.md` 和 `git status --short`。
2. 确认项目路径和 Git 根目录；全部未提交与未跟踪成果视为受保护。
3. 禁止清理、回退、覆盖未知文件；设备操作仍遵守覆盖安装和真实账本保护规则。

## 1. 写任务契约

动手前写清：目标、允许修改范围、唯一验收、停止条件。一次只处理一个最小可验收问题。

## 2. 定位唯一所有者

在 `docs/architecture-governance.md` 查找概念。若没有所有者，先补设计并由南烛枫确认；不得直接把规则写进当前页面或解析器。

## 3. 枚举全部入口

检查手工、编辑、截图、图片导入、通知、CSV/XLSX、订阅、备份恢复、列表、图表和导出。逐项标记受影响、不受影响或特殊保真通道。

## 4. 画出真实数据流

从用户或系统输入追到最终展示：`输入 -> 适配器 -> 领域规则/用例 -> 持久化 -> 展示模型 -> UI/提示`。在每个边界写明输入、输出和所有者，先找第一个发生分叉的位置。

## 5. 检查禁止项

- UI 不得重新解释数据库字段形成另一套业务含义。
- OCR、平台、裁剪、导入兼容代码不得独立作最终裁决。
- 原始证据不得塞入用户备注；用户备注不得反写原始证据。
- 不新增未登记的流水写入或直接 DAO 旁路。
- 不用状态文案、整页 OCR 或金额数量差猜测订单与坏数据。
- 不通过删除、重录、重放旧图或改数据库制造测试条件。

## 6. 最小实现

先写能命中真实失败边界的定向测试或契约检查，再做最小接线或所有权收拢。兼容代码只能补字段，不能否决权威结果。不得顺带重构未触及模块。

## 7. 三层验证

1. 领域契约：唯一规则本身正确。
2. 入口契约：相关入口确实调用唯一所有者，旧路径不能覆盖。
3. 真实链路：输入、裁决、持久化、列表/提示最终一致。

只运行当前任务最小充分验证，并分别报告定向测试、编译、模拟器和 Find N5 结果。

## 8. 两次止损

同一问题两次最小修复无效，停止继续补关键词、状态门槛、时间窗或 UI 条件。记录事实、最多三个假设和阻塞边界，重新检查所有权或请南烛枫决定。

## 9. 更新治理记录

- 稳定所有者或入口变化：更新 `docs/architecture-governance.md`。
- 产品取舍变化：追加 `docs/decision-log.md`。
- 当前完成状态、验证等级和下一步：更新 `docs/CURRENT_HANDOFF.md`。
- 不把长篇历史复制进 `AGENTS.md` 或启动提示词。

## 10. 完成回报

只报告：修改文件、唯一所有者变化、实际验证、未验证边界、文档冲突、停止原因和下一件最小任务。通过即停止，不自动开始下一个优化项。
```

- [x] **Step 2: 验证 SOP 的执行门和停止条件完整**

Run:

```powershell
rg -n "启动保护|任务契约|唯一所有者|枚举全部入口|真实数据流|检查禁止项|最小实现|三层验证|两次止损|更新治理记录|完成回报" docs/architecture-governance-sop.md
```

Expected: 11 个流程标题全部存在。

- [x] **Step 3: 验证 SOP 没有复制动态设备事实**

Run:

```powershell
rg -n "100015|13230|762ms|3B157F|SHA-256" docs/architecture-governance-sop.md
```

Expected: no matches。

---

### Task 3: 创建南枫记项目专用架构治理 Skill

**Files:**
- Read completely before editing: `C:\Users\Administrator\.codex\skills\.system\skill-creator\SKILL.md`
- Read completely before editing: `C:\Users\Administrator\.codex\plugins\cache\openai-curated-remote\superpowers\6.1.1\skills\writing-skills\SKILL.md`
- Create: `C:\Users\Administrator\.codex\skills\nanfengji-architecture-governance\SKILL.md`
- Create: `C:\Users\Administrator\.codex\skills\nanfengji-architecture-governance\agents\openai.yaml`
- Validate with: `C:\Users\Administrator\.codex\skills\.system\skill-creator\scripts\quick_validate.py`

**Interfaces:**
- Consumes: Task 1 的架构宪章、Task 2 的 SOP、既有 `debugging-android-screenshot-ledgers` 和 `deep-debugging-workflow` 路由边界。
- Produces: 只在南枫记跨入口一致性、重复顽症或架构治理任务中触发的用户级 Skill。

- [x] **Step 1: 完整读取 Skill 编写规则**

Run:

```powershell
Get-Content -LiteralPath 'C:\Users\Administrator\.codex\skills\.system\skill-creator\SKILL.md' -Raw -Encoding UTF8
Get-Content -LiteralPath 'C:\Users\Administrator\.codex\plugins\cache\openai-curated-remote\superpowers\6.1.1\skills\writing-skills\SKILL.md' -Raw -Encoding UTF8
```

Expected: 两个文件完整读到 EOF；若其中要求读取额外必需引用，先读完再继续。

- [x] **Step 2: 创建 Skill 主文件**

Use `apply_patch` to create `C:\Users\Administrator\.codex\skills\nanfengji-architecture-governance\SKILL.md`:

```markdown
---
name: nanfengji-architecture-governance
description: "Use for 南枫记 Android work that changes one business concept across multiple entry points, adds a ledger mutation path, repeats an inconsistency, or needs architecture ownership, SOP, or module-boundary review. Do not use for unrelated projects or isolated visual polish that does not change shared behavior."
---

# 南枫记架构治理

## 目标

确保同一业务概念在手工、编辑、截图、导入、通知、订阅、备份、列表、图表和导出中只有一个所有者、一个公开入口和一套验证口径。

## 启动

1. 确认项目是 `C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem`。
2. 先读项目 `AGENTS.md`、`docs/CURRENT_HANDOFF.md`、`docs/next-codex-prompt.md` 和 `git status --short`。
3. 涉及跨入口规则或重复顽症时，再完整读取 `docs/architecture-governance.md` 和 `docs/architecture-governance-sop.md`。
4. 保持单主代理、一次一事、增量读取、最小验证；保护全部未提交成果和真实账本。

## 固定流程

1. 写任务契约：目标、允许范围、唯一验收、停止条件。
2. 从所有权地图定位唯一所有者；若不存在，先设计并取得南烛枫确认。
3. 枚举入口矩阵，逐项标记受影响、不受影响或特殊保真通道。
4. 追踪 `输入 -> 适配器 -> 领域规则/用例 -> 持久化 -> 展示模型 -> UI/提示`，找到第一个分叉边界。
5. 禁止 UI 重解释字段、适配器独立裁决、兼容代码覆盖权威结果、原始证据污染用户备注或新写入旁路。
6. 先写定向失败测试或契约检查，再做最小接线；不顺带重构。
7. 分开验证领域契约、入口契约和真实链路，并明确测试、编译、模拟器、Find N5 等级。
8. 更新所有权地图与动态交接；通过即停止。

## 路由

- 纯截图发现、OCR、浮层、去重、证据或真机闭环故障：同时使用 `debugging-android-screenshot-ledgers`。
- 顽固错误或两次最小修复无效：使用 `deep-debugging-workflow` 或 `superpowers:systematic-debugging`，停止继续堆条件。
- 单纯视觉微调且不改变共享组件或规则：不需要本 Skill。

## 长期原则

- 一个概念一个所有者，不等于整个 App 只有一个巨型核心。
- 来源差异留在适配器，业务差异必须有明确产品依据。
- 兼容过渡必须标记，不能包装成已经统一。
- 当前代码与新真实证据优先于旧文档；冲突要列出，不能静默改写历史。
- 不用删账、重录、旧图回放或改数据库制造通过条件。
```

- [x] **Step 3: 创建 Skill 展示元数据**

Use `apply_patch` to create `C:\Users\Administrator\.codex\skills\nanfengji-architecture-governance\agents\openai.yaml`:

```yaml
interface:
  display_name: "南枫记架构治理"
  short_description: "统一业务所有者、跨入口规则、SOP 与验证边界"
  default_prompt: "Use $nanfengji-architecture-governance 审查这次南枫记改动的唯一所有者、入口矩阵和最小验证。"
```

- [x] **Step 4: 运行 Skill 结构校验**

Run:

```powershell
python 'C:\Users\Administrator\.codex\skills\.system\skill-creator\scripts\quick_validate.py' 'C:\Users\Administrator\.codex\skills\nanfengji-architecture-governance'
```

Expected: validation success；任何 frontmatter、命名或目录错误必须先修复。

- [x] **Step 5: 检查与现有 Skill 的职责不重叠**

Run:

```powershell
rg -n "截图|OCR|真机|架构|所有者|入口|SOP|两次" `
  'C:\Users\Administrator\.codex\skills\nanfengji-architecture-governance\SKILL.md' `
  'C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers\SKILL.md' `
  'C:\Users\Administrator\.codex\skills\nanzhufeng-codex-sop\SKILL.md'
```

Expected: 新 Skill 负责南枫记架构与跨入口一致性；截图 Skill 负责截图运行时故障；Codex SOP 负责通用本地协作。

---

### Task 4: 写入授权的长期 Memory

**Files:**
- Create only: `C:\Users\Administrator\.codex\memories\extensions\ad_hoc\notes\20260715-001224-nanfengji-architecture-governance.md`
- Do not modify: `C:\Users\Administrator\.codex\memories\MEMORY.md`

**Interfaces:**
- Consumes: 已确认的根因、架构原则、治理分层和 Skill 路由。
- Produces: 一条供后续 Memory 索引器吸收的小型授权记录。

- [x] **Step 1: 创建单一 Memory note**

Use `apply_patch` to create the exact note:

```markdown
# 南枫记架构治理长期规则

- 南枫记反复出现的备注、截图裁决、分类顺序、折叠状态、日期和模态样式问题，共同根因是同一概念存在多个所有者、入口自行解释字段、兼容路径覆盖新规则，以及局部测试没有证明真实主链路。
- 长期采用“一个概念一个所有者一个公开入口”，而不是建立一个巨型核心。输入适配器只贡献草稿或字段证据，协调器只编排，Repository 只持久化，UI 只展示，兼容代码只能补证据。
- 每个非简单跨入口改动先查 `docs/architecture-governance.md`，再按 `docs/architecture-governance-sop.md` 枚举手工、编辑、截图、图片导入、通知、CSV/XLSX、订阅、备份、列表、图表和导出入口。
- 验证分为领域契约、入口契约和真实链路，并继续区分定向测试、编译、模拟器与 Find N5。两次最小修复无效时停止堆条件，回查所有权和数据流。
- 项目专用 Skill 为 `nanfengji-architecture-governance`；截图运行时故障继续路由到 `debugging-android-screenshot-ledgers`，通用本地协作继续使用 `nanzhufeng-codex-sop`。
- 当前 P1 优先方向是统一流水新增、修改、删除和证据关联；P2/P3 分别是导航状态与共享展示组件。它们是后续候选，不因写入本 Memory 自动启动。
```

- [x] **Step 2: 验证只新增授权 note，没有修改系统索引**

Run:

```powershell
Get-Content -LiteralPath 'C:\Users\Administrator\.codex\memories\extensions\ad_hoc\notes\20260715-001224-nanfengji-architecture-governance.md' -Raw -Encoding UTF8
git -C 'C:\Users\Administrator\.codex\memories' status --short -- 'extensions/ad_hoc/notes/20260715-001224-nanfengji-architecture-governance.md' 'MEMORY.md'
```

Expected: 新 note 可读；`MEMORY.md` 没有由本任务修改。若 memories 目录不是 Git 仓库，只执行内容与文件时间检查，不创建仓库。

---

### Task 5: 更新动态交接与下一轮入口

**Files:**
- Modify: `docs/CURRENT_HANDOFF.md`
- Modify only if needed for compact routing: `docs/next-codex-prompt.md`
- Read: `docs/architecture-governance.md`
- Read: `docs/architecture-governance-sop.md`

**Interfaces:**
- Consumes: Tasks 1–4 的实际完成结果和验证等级。
- Produces: 下一轮能发现治理入口、但不会被长篇治理内容污染的动态交接。

- [x] **Step 1: 在 CURRENT_HANDOFF 接手结论中增加治理里程碑**

Use `apply_patch` to add this concise bullet near the latest completed milestones, adjusting only file names if actual Task 1–4 paths differ:

```markdown
- 2026-07-15 已建立南枫记增量架构治理底座：`docs/architecture-governance.md` 是长期架构宪章与所有权地图，`docs/architecture-governance-sop.md` 是跨入口改动执行流程，用户级 `nanfengji-architecture-governance` Skill 负责后续路由。该里程碑只涉及文档、SOP、Skill 与授权 Memory，没有修改业务代码、构建、安装或重新验证设备；P1 流水变更入口、P2 导航状态和 P3 共享展示组件仍是后续候选，不得自动启动。
```

- [x] **Step 2: 在文档路由中增加两个稳定入口**

Add exactly:

```markdown
- `docs/architecture-governance.md`：跨入口业务概念的唯一所有者、入口矩阵和当前治理状态。
- `docs/architecture-governance-sop.md`：出现规则不一致、重复顽症或新增流水入口时的固定执行流程。
```

- [x] **Step 3: 精简更新 next-codex-prompt 路由**

Add one sentence after the startup read order; do not copy the owner table or SOP:

```text
若新任务涉及同一业务概念的多个入口、重复出现的不一致、新增流水写入路径或架构边界，使用 `nanfengji-architecture-governance`，并按需读取 `docs/architecture-governance.md` 与 `docs/architecture-governance-sop.md`；普通孤立 UI 微调不额外加载。
```

- [x] **Step 4: 验证交接没有夸大实现或设备结论**

Run:

```powershell
rg -n "架构治理底座|architecture-governance|没有修改业务代码|后续候选|不得自动启动" docs/CURRENT_HANDOFF.md docs/next-codex-prompt.md
```

Expected: 能找到治理入口，并明确没有业务代码或设备验证。

---

### Task 6: 整体验收与停止

**Files:**
- Verify: `docs/superpowers/specs/2026-07-15-nanfengji-architecture-governance-design.md`
- Verify: `docs/superpowers/plans/2026-07-15-nanfengji-architecture-governance.md`
- Verify: `docs/architecture-governance.md`
- Verify: `docs/architecture-governance-sop.md`
- Verify: `docs/CURRENT_HANDOFF.md`
- Verify: `docs/next-codex-prompt.md`
- Verify: `C:\Users\Administrator\.codex\skills\nanfengji-architecture-governance\SKILL.md`
- Verify: `C:\Users\Administrator\.codex\skills\nanfengji-architecture-governance\agents\openai.yaml`
- Verify: `C:\Users\Administrator\.codex\memories\extensions\ad_hoc\notes\20260715-001224-nanfengji-architecture-governance.md`

**Interfaces:**
- Consumes: Tasks 1–5 的全部产物。
- Produces: 可交接、可触发、无业务副作用的完整 P0 治理底座。

- [x] **Step 1: 运行占位符与冲突词扫描**

Run:

```powershell
rg -n "TBD|TODO|待定|以后补|已全面重构|所有平台已验证" `
  docs/architecture-governance.md `
  docs/architecture-governance-sop.md `
  docs/CURRENT_HANDOFF.md `
  docs/next-codex-prompt.md `
  'C:\Users\Administrator\.codex\skills\nanfengji-architecture-governance\SKILL.md' `
  'C:\Users\Administrator\.codex\memories\extensions\ad_hoc\notes\20260715-001224-nanfengji-architecture-governance.md'
```

Expected: no placeholders；若“后续”出现在明确候选语境中可保留，但不得写成已实现。

- [x] **Step 2: 运行 UTF-8 回读**

Run:

```powershell
@'
from pathlib import Path

paths = [
    Path(r"C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem\docs\architecture-governance.md"),
    Path(r"C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem\docs\architecture-governance-sop.md"),
    Path(r"C:\Users\Administrator\.codex\skills\nanfengji-architecture-governance\SKILL.md"),
    Path(r"C:\Users\Administrator\.codex\skills\nanfengji-architecture-governance\agents\openai.yaml"),
    Path(r"C:\Users\Administrator\.codex\memories\extensions\ad_hoc\notes\20260715-001224-nanfengji-architecture-governance.md"),
]
for path in paths:
    text = path.read_text(encoding="utf-8")
    assert "\ufffd" not in text, path
    assert text.strip(), path
    print(f"OK {path} {len(text)}")
'@ | python -
```

Expected: five `OK` lines, no replacement characters or empty files。

- [x] **Step 3: 重新验证 Skill**

Run:

```powershell
python 'C:\Users\Administrator\.codex\skills\.system\skill-creator\scripts\quick_validate.py' 'C:\Users\Administrator\.codex\skills\nanfengji-architecture-governance'
```

Expected: validation success。

- [x] **Step 4: 检查项目差异与工作区保护**

Run:

```powershell
git -C .. diff --check -- `
  ExpenseCaptureSystem/docs/architecture-governance.md `
  ExpenseCaptureSystem/docs/architecture-governance-sop.md `
  ExpenseCaptureSystem/docs/CURRENT_HANDOFF.md `
  ExpenseCaptureSystem/docs/next-codex-prompt.md `
  ExpenseCaptureSystem/docs/superpowers/specs/2026-07-15-nanfengji-architecture-governance-design.md `
  ExpenseCaptureSystem/docs/superpowers/plans/2026-07-15-nanfengji-architecture-governance.md
git status --short
```

Expected: no whitespace errors；状态中保留原有大量成果，只核对本轮新增和预期文档修改，没有清理、暂存或提交。

- [x] **Step 5: 完成报告并停止**

Report exactly these levels:

- 已建立：架构宪章、所有权地图、SOP、专用 Skill、Memory note、交接入口。
- 已验证：文档结构、UTF-8、Skill 结构、引用和差异检查。
- 未执行：业务代码修改、Gradle 构建、模拟器、Find N5、数据库或真实流水操作。
- 待治理候选：P1 流水变更入口、P2 导航状态、P3 共享展示组件；本轮不自动启动。

Stop after this report. Do not stage, commit, build, install, or begin P1.
