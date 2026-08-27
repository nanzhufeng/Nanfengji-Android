# Mac Codex 跨项目治理包

这个目录把南烛枫已确认的跨项目 App 开发基线部署到 Mac 的 Codex 用户目录。它不包含南枫记业务代码、真机数据、截图证据或项目动态交接资料。

安装后会得到：

- `~/.codex/nanzhufeng-app-governance/`：根级治理资料的运行时副本；
- `~/.codex/skills/developing-apps-with-governance/`：Mac 路径版本的治理 Skill；
- `~/.codex/memories/extensions/ad_hoc/notes/20260715-universal-app-development-governance.md`：长期记忆 Note；
- `~/.codex/state/plugins/product-design/user-context.md`：一次性追加的 Product Design 治理片段。

根 Git 仓库的 `AGENTS.md` 与 `docs/app-development/` 仍是唯一可编辑源；`~/.codex` 中的内容只由安装器部署和更新。

## 首选：私有 Git 远程 + 稀疏检出

前提：先在 GitHub、GitLab 或你的私有 Git 服务创建空私有仓库。然后在 Windows 的治理提交所在分支推送该分支。当前本机尚未配置远程，因此需要由南烛枫提供远程 URL 后再执行此步骤。

Mac 上把下面两项替换为实际值后执行：

```bash
export GOVERNANCE_REPO_URL='你的私有 Git 远程 URL'
export GOVERNANCE_REF='已推送的治理分支或标签'
export GOVERNANCE_SOURCE="$HOME/.codex/nanzhufeng-governance-source"

git clone --filter=blob:none --sparse --branch "$GOVERNANCE_REF" "$GOVERNANCE_REPO_URL" "$GOVERNANCE_SOURCE"
git -C "$GOVERNANCE_SOURCE" sparse-checkout set --no-cone \
  AGENTS.md \
  docs/app-development \
  docs/superpowers/specs/2026-07-15-universal-app-development-governance-design.md \
  docs/superpowers/specs/2026-07-15-macos-codex-governance-bootstrap-design.md \
  docs/superpowers/plans/2026-07-15-universal-app-development-governance.md \
  docs/superpowers/plans/2026-07-15-macos-codex-governance-bootstrap.md \
  tools/macos-codex-governance
bash "$GOVERNANCE_SOURCE/tools/macos-codex-governance/install-governance.sh"
```

这会稀疏检出治理资料和安装工具；不会将 `ExpenseCaptureSystem/` 检出到 Mac 工作目录。

### 后续更新

```bash
export GOVERNANCE_SOURCE="$HOME/.codex/nanzhufeng-governance-source"
git -C "$GOVERNANCE_SOURCE" pull --ff-only
bash "$GOVERNANCE_SOURCE/tools/macos-codex-governance/install-governance.sh" --replace
```

`--replace` 是明确更新授权：安装器会先把不同的受管文件备份到 `~/.codex/nanzhufeng-app-governance-backups/<UTC 时间戳>/`，再替换它们。

## 离线兜底：Git Bundle

没有可用远程时，在 Windows 终端从治理提交所在仓库运行轻量生成器：

```powershell
powershell -ExecutionPolicy Bypass -File tools\macos-codex-governance\create-compact-bundle.ps1
```

它会在桌面生成 `nanzhufeng-codex-governance.bundle`，只包含治理基线、P1-P6、SOP、Skill、长期记忆模板、Product Design 片段和安装工具；不包含 `ExpenseCaptureSystem/`、南枫记历史或真实数据。目标已存在时默认拒绝覆盖；确认替换时才传入 `-Force`。

需要指定输出位置时：

```powershell
powershell -ExecutionPolicy Bypass -File tools\macos-codex-governance\create-compact-bundle.ps1 -OutputPath "D:\transfer\nanzhufeng-codex-governance.bundle"
```

把该 Bundle 用 AirDrop、U 盘或局域网传到 Mac 后，执行：

```bash
export GOVERNANCE_BUNDLE="$HOME/Downloads/nanzhufeng-codex-governance.bundle"
export GOVERNANCE_SOURCE="$HOME/.codex/nanzhufeng-governance-source"

git clone --no-checkout "$GOVERNANCE_BUNDLE" "$GOVERNANCE_SOURCE"
git -C "$GOVERNANCE_SOURCE" sparse-checkout set --no-cone \
  AGENTS.md \
  docs/app-development \
  docs/superpowers/specs/2026-07-15-universal-app-development-governance-design.md \
  docs/superpowers/specs/2026-07-15-macos-codex-governance-bootstrap-design.md \
  docs/superpowers/plans/2026-07-15-universal-app-development-governance.md \
  docs/superpowers/plans/2026-07-15-macos-codex-governance-bootstrap.md \
  tools/macos-codex-governance
git -C "$GOVERNANCE_SOURCE" checkout HEAD
bash "$GOVERNANCE_SOURCE/tools/macos-codex-governance/install-governance.sh"
```

Bundle 是离线快照。需要更新时，在 Windows 重新运行轻量生成器并重复上述流程；它不是远程同步的替代品。

## 安全行为与恢复

- 首次安装：创建缺失的治理资料，不改动无关 Codex 配置。
- 内容相同：可重复运行，不重复写入 Product Design 片段。
- 受管目标内容不同：默认退出并列出冲突路径，不覆盖。
- 明确更新：使用 `--replace`，先备份再更新。
- 临时跳过 Product Design：使用 `--skip-product-design-context`。

安装器只管理以下目标：

```text
~/.codex/nanzhufeng-app-governance/
~/.codex/skills/developing-apps-with-governance/
~/.codex/memories/extensions/ad_hoc/notes/20260715-universal-app-development-governance.md
```

Product Design 上下文只会在不存在 `# Cross-project App Design Governance` 标题时追加一次。若需恢复某次显式更新，使用对应备份目录中的文件覆盖上述受管目标；不要删除整个 `~/.codex`。

## Mac 端最小验收

```bash
test -f "$HOME/.codex/skills/developing-apps-with-governance/SKILL.md"
test -f "$HOME/.codex/nanzhufeng-app-governance/docs/app-development/architecture-baseline.md"
grep -Fxc '# Cross-project App Design Governance' "$HOME/.codex/state/plugins/product-design/user-context.md"
```

预期前两条命令无输出并返回 `0`，最后一条输出 `1`。重启或新开一次 Codex 后，`developing-apps-with-governance` 应出现在可用 Skill 中。
