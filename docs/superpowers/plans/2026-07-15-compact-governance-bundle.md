# 轻量治理 Bundle Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:executing-plans` to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. 保持单主代理。

**Goal:** 生成不含南枫记代码与历史的可验证 Git Bundle，供 Mac 离线安装治理资料。

**Architecture:** PowerShell 生成器将固定白名单复制到临时最小 Git 仓库，再从该仓库输出 Bundle。测试克隆 Bundle、枚举树路径并运行已存在的 Mac 安装回归，证明交付物独立且可安装。

**Tech Stack:** PowerShell、Git Bundle、Git Bash、UTF-8 Markdown。

## Global Constraints

- 不读取或复制 `ExpenseCaptureSystem/**`。
- 默认不覆盖桌面已有 Bundle；只有显式 `-Force` 可覆盖。
- 临时目录必须由脚本创建、验证并清理；不删除未知路径。
- 不配置 Git 远程、不推送网络。

---

### Task 1: 轻量 Bundle 生成器

**Files:**
- Create: `tools/macos-codex-governance/create-compact-bundle.ps1`
- Create: `tools/macos-codex-governance/test-create-compact-bundle.ps1`

**Interfaces:**
- Consumes: repository root and fixed governance white-list.
- Produces: `-OutputPath <bundle>` containing one minimal Git release repository.

- [x] **Step 1: 写失败测试**

Create a PowerShell test that invokes the missing generator with a temporary output path, clones the resulting bundle, requires `AGENTS.md`, `docs/app-development/architecture-baseline.md`, and `tools/macos-codex-governance/install-governance.sh`, and rejects every `ExpenseCaptureSystem/` path.

- [x] **Step 2: 运行 RED 检查**

Run: `powershell -ExecutionPolicy Bypass -File tools/macos-codex-governance/test-create-compact-bundle.ps1`

Expected: FAIL because `create-compact-bundle.ps1` does not exist.

- [x] **Step 3: 实现生成器**

Implement `-OutputPath` and `-Force`; copy only the fixed white-list into a temporary Git repository; commit locally; create and verify the Bundle; delete only the known temporary repository.

- [x] **Step 4: 运行 GREEN 检查**

Run: `powershell -ExecutionPolicy Bypass -File tools/macos-codex-governance/test-create-compact-bundle.ps1`

Expected: PASS; cloned Bundle has no `ExpenseCaptureSystem/` path and passes the Mac installer regression.

### Task 2: 更新离线说明与生成桌面交付物

**Files:**
- Modify: `tools/macos-codex-governance/README.md`
- Modify: `docs/superpowers/specs/2026-07-15-macos-codex-governance-bootstrap-design.md`

**Interfaces:**
- Consumes: Task 1 generator output.
- Produces: exact Windows generation and Mac clone commands with no root-repository history claim.

- [x] **Step 1: 更新 README 与原规格**

Replace the direct `git bundle create ... HEAD` instruction with the compact generator command and state that the output excludes `ExpenseCaptureSystem/`.

- [x] **Step 2: 验证文档命令与生成器一致**

Run fixed-string checks for `create-compact-bundle.ps1`, `-OutputPath`, and `ExpenseCaptureSystem/`.

- [x] **Step 3: 生成并验证桌面 Bundle**

Run: `powershell -ExecutionPolicy Bypass -File tools/macos-codex-governance/create-compact-bundle.ps1`

Expected: `C:\\Users\\Administrator\\Desktop\\nanzhufeng-codex-governance.bundle` exists, verifies with Git, and has no `ExpenseCaptureSystem/` path.

### Task 3: 独立提交

**Files:**
- Modify: `docs/superpowers/plans/2026-07-15-compact-governance-bundle.md`

- [x] **Step 1: 核对暂存范围并提交**

Stage only the compact Bundle generator, its test, updated README/specification, and this plan. Commit with `tools: add compact governance bundle exporter`.
