# Mac Codex 治理快速落地 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:executing-plans` to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. 保持单主代理，不使用子代理。

**Goal:** 提供一个可通过私有 Git 稀疏检出或 Git Bundle 交付、可安全安装到 Mac Codex 的跨项目治理包。

**Architecture:** 根级 `AGENTS.md` 与 `docs/app-development/` 是唯一源。Mac 安装器从当前 Git 检出复制运行时资料至 `~/.codex/nanzhufeng-app-governance/`，安装 Mac 路径版本的治理 Skill，并以追加式方式写入 Product Design 上下文和 Memory Note。默认发现内容冲突就退出，`--replace` 才备份并更新。

**Tech Stack:** POSIX Bash、Git sparse-checkout / bundle、UTF-8 Markdown、Codex `~/.codex`。

## Global Constraints

- 仅新增根级 `tools/macos-codex-governance/` 与本规格/计划；不改 `ExpenseCaptureSystem/**`。
- 不配置远程、不推送网络、不生成仓库内 Bundle。
- 不静默覆盖已有 `~/.codex` 内容；`--replace` 先备份。
- 以临时 `HOME` 验证脚本，不修改真实 `C:\\Users\\Administrator\\.codex`。

---

### Task 1: 建立 Mac 安装资源

**Files:**
- Create: `tools/macos-codex-governance/install-governance.sh`
- Create: `tools/macos-codex-governance/test-install.sh`
- Create: `tools/macos-codex-governance/skill/SKILL.md`
- Create: `tools/macos-codex-governance/skill/agents/openai.yaml`
- Create: `tools/macos-codex-governance/product-design-context.md`
- Create: `tools/macos-codex-governance/memory-note.md`
- Create: `docs/app-development/incremental-governance-p1-p6.md`
- Create: `docs/app-development/architecture-governance-sop.md`
- Modify: `docs/app-development/architecture-baseline.md`

**Interfaces:**
- Consumes: repository-root `AGENTS.md`, `docs/app-development/`, and the resource files above.
- Produces: installed governance source, Skill, Product Design fragment and Memory Note under `${HOME}/.codex`.

- [x] **Step 1: 编写失败场景检查脚本**

Create a temporary test harness that runs the installer with an empty `HOME`, then with a modified target file, and asserts failure without `--replace`.

- [x] **Step 2: 运行检查确认安装器尚不存在**

Run: `bash tools/macos-codex-governance/test-install.sh`

Expected: FAIL because `install-governance.sh` does not exist.

- [x] **Step 3: 实现最小安全安装器与资源文件**

Implement `--replace` and `--skip-product-design-context`; compare files before writing; backup only when replacing; append the Product Design fragment only once.

- [x] **Step 4: 运行临时 HOME 安装回归**

Run: `bash tools/macos-codex-governance/test-install.sh`

Expected: PASS for first install, idempotent install, conflict stop, and explicit replacement backup.

### Task 2: 编写 Git 与 Mac 操作说明

**Files:**
- Create: `tools/macos-codex-governance/README.md`

**Interfaces:**
- Consumes: installer flags and source paths from Task 1.
- Produces: copyable private-remote sparse checkout, update, Git Bundle and recovery instructions.

- [x] **Step 1: 写出 README 命令一致性检查**

Use fixed-string searches to ensure README contains `--replace`, `--skip-product-design-context`, `sparse-checkout set --no-cone`, and `git bundle create`.

- [x] **Step 2: 实现 README**

Document the private remote as the preferred path, Bundle as offline fallback, and explicitly state that a remote URL is still required before push.

- [x] **Step 3: 运行 README 检查**

Run the fixed-string checks and `bash -n tools/macos-codex-governance/install-governance.sh`.

Expected: all checks pass.

### Task 3: 最小验证与独立提交

**Files:**
- Modify: `docs/superpowers/plans/2026-07-15-macos-codex-governance-bootstrap.md`

**Interfaces:**
- Consumes: Tasks 1-2 outputs.
- Produces: recorded verification result and a focused Git commit.

- [x] **Step 1: 核对 Git 范围**

Run: `git diff --name-only` and inspect that only the Mac package plus this specification and plan are present.

- [x] **Step 2: 执行脚本验证**

Run: `bash tools/macos-codex-governance/test-install.sh` and `bash -n tools/macos-codex-governance/install-governance.sh`.

Expected: both exit 0.

- [x] **Step 3: 更新本计划勾选项并提交**

Run: `git add docs/superpowers/specs/2026-07-15-macos-codex-governance-bootstrap-design.md docs/superpowers/plans/2026-07-15-macos-codex-governance-bootstrap.md tools/macos-codex-governance && git commit -m "tools: add macos codex governance bootstrap"`.

Expected: one commit that excludes `ExpenseCaptureSystem/**`.
