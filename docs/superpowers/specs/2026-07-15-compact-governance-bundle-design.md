# 轻量治理 Bundle 设计

> 状态：南烛枫已确认生成轻量治理 Bundle。该修正替代“从根仓库以 HEAD 直接打 Bundle”的离线交付方式。

## 目标

在 `C:\\Users\\Administrator\\Desktop\\nanzhufeng-codex-governance.bundle` 生成可传到 Mac 的 Git Bundle，只包含跨项目治理资料与安装工具，不包含 `ExpenseCaptureSystem/`、南枫记提交历史、真实数据或动态交接资料。

## 方案

新增 `tools/macos-codex-governance/create-compact-bundle.ps1`：

1. 从当前根工作区读取固定白名单：`AGENTS.md`、`docs/app-development/`、两份通用/Mac 规格与计划、`tools/macos-codex-governance/`；
2. 在系统临时目录创建一个独立最小 Git 仓库并复制白名单；
3. 以本地发布提交生成 Bundle，运行 `git bundle verify`；
4. 默认目标已存在时失败，只有 `-Force` 才能覆盖；临时仓库始终在脚本结束时清理；
5. 输出路径由 `-OutputPath` 指定，默认桌面路径。

这是一份发布快照，不是第二个长期规则源；根仓库中的 `AGENTS.md` 与 `docs/app-development/` 仍是唯一可编辑源。

## 验收

- Bundle 可被 `git clone --no-checkout` 打开；
- `git ls-tree -r HEAD --name-only` 含治理资料与安装器，不含任何 `ExpenseCaptureSystem/` 路径；
- 默认不覆盖已有 Bundle，`-Force` 才能替换；
- Bundle 可运行 Mac 安装器的临时 HOME 回归；
- 最终桌面 Bundle 通过同一内容检查；不改动根仓库未提交的南枫记成果。
