# Mac Codex 治理快速落地设计

> 状态：已确认采用“私有 Git 远程稀疏检出为主、Git Bundle 为兜底”。本设计不创建远程仓库、不推送网络，也不触碰南枫记工作区。

## 1. 目标

让南烛枫在 Mac 的 Codex 上，以一次可审查安装完成以下内容：

1. 跨项目 App 架构基线、P1-P6 增量治理包、治理 SOP、文档规范和项目文档模板；
2. `developing-apps-with-governance` 用户级治理 Skill；
3. Product Design 的跨项目治理上下文；
4. 一条可被 Memory 扩展机制吸收的长期记忆 Note；
5. 后续通过 Git 更新，而不下载或混入南枫记 App 业务目录。

## 2. 已确认事实与边界

- 当前 Git 仓库根目录是 `软件开发`，已经提交了 7 个根级治理文件；当前没有配置 Git 远程。
- 仓库历史包约 142 MiB，且包含南枫记；Mac 首次同步不应默认完整检出该目录。
- Windows 的用户级状态位于 `C:\\Users\\Administrator\\.codex`，不能直接复制到 Mac；Mac 目标是 `~/.codex`。
- Product Design 上下文是用户可编辑文件，安装器只能追加带唯一标题的片段，不能覆盖既有内容。
- 已有同名 Skill、已安装治理资料或同名 Memory Note 内容不同时，默认必须停止；只有显式 `--replace` 才允许先备份后更新。
- 本包只部署跨项目治理资产；不复制南枫记 P1-P6 的业务实现、设备数据或项目内动态交接文档。

## 3. 方案比较与采用方案

| 方案 | 优点 | 限制 | 结论 |
|---|---|---|---|
| 私有 Git 远程 + 稀疏检出 | 后续更新一条命令；只取治理文件；可追溯 | 首次需提供私有远程 URL 和登录权限 | 主路径 |
| Git Bundle + 稀疏检出 | 无云端依赖，可通过 AirDrop/U盘传输 | 更新需再次传 Bundle | 主路径的离线兜底 |
| ZIP 复制 | 一次性很快 | 没有版本与增量更新 | 不采用 |

采用一个版本化 `tools/macos-codex-governance/` 安装包。它从稀疏检出的根级治理文档部署运行时副本至 `~/.codex/nanzhufeng-app-governance/`，并安装 Mac 版本的用户级 Skill。Git 中的根级治理文档仍是唯一可编辑的源；`~/.codex` 内副本只是由安装器部署的运行时资料。

## 4. 文件职责

| 文件 | 职责 |
|---|---|
| `tools/macos-codex-governance/install-governance.sh` | 唯一安装入口；预检、冲突检测、可选备份、部署和安装后校验。 |
| `tools/macos-codex-governance/README.md` | Git 远程与 Bundle 两条最短启动路径、更新与回退说明。 |
| `tools/macos-codex-governance/skill/` | 仅供 Mac 安装的 Skill 模板；路径统一指向 `~/.codex/nanzhufeng-app-governance/`。 |
| `tools/macos-codex-governance/product-design-context.md` | 只含可安全追加的 Product Design 片段。 |
| `tools/macos-codex-governance/memory-note.md` | 可安全部署到 Memory extensions 的长期规则 Note。 |
| 根级 `AGENTS.md` 与 `docs/app-development/` | 唯一的跨项目可编辑规则源；其中包含架构基线、P1-P6、SOP、文档规范和模板，由安装器复制到运行时资料目录。 |

## 5. 安装契约

安装命令：

```bash
bash tools/macos-codex-governance/install-governance.sh
```

可选参数：

- `--replace`：仅当检测到已有同名资产内容不同且用户明确允许更新时使用；安装器先把被替换内容备份到 `~/.codex/nanzhufeng-app-governance-backups/<UTC 时间戳>/`。
- `--skip-product-design-context`：临时跳过 Product Design 片段，其余资产照常安装。

安装器必须：

1. 在写入前验证源文件、`bash`、`cmp`、`diff` 与目标目录可访问；
2. 在没有 `--replace` 时，对不同内容的既有资产整体失败，不产生半安装；
3. 将 Skill 部署到 `~/.codex/skills/developing-apps-with-governance/`，并一并部署 `agents/openai.yaml`；
4. 将根级 `AGENTS.md` 与 `docs/app-development/` 部署到 `~/.codex/nanzhufeng-app-governance/`；
5. 仅在 Product Design 文件中不存在 `# Cross-project App Design Governance` 标题时追加片段；
6. 将 Memory Note 部署为 `~/.codex/memories/extensions/ad_hoc/notes/20260715-universal-app-development-governance.md`；
7. 安装后以精确文件比较和标题检查报告成功；不宣称已在真实 Mac 执行。

## 6. Git 同步契约

### 6.1 私有远程主路径

Mac 使用稀疏检出，只获取：`AGENTS.md`、`docs/app-development/`、本设计与计划、`tools/macos-codex-governance/`。更新时执行 `git pull --ff-only` 后重新运行安装器。远程地址由南烛枫提供；本轮不新增远程或对外推送。

### 6.2 Git Bundle 兜底路径

Windows 运行 `tools/macos-codex-governance/create-compact-bundle.ps1`，由它在临时最小 Git 仓库中创建 Bundle。Bundle 只含固定治理白名单，不含根仓库的 `ExpenseCaptureSystem/` 路径或历史对象。Mac 从 Bundle 克隆同一稀疏路径并运行安装器。Bundle 是离线交付物，不纳入 Git 工作区。

## 7. 失败与恢复

- 预检或冲突失败：不写入目标，打印冲突路径和下一步。
- `--replace`：先逐项备份，再替换；复制失败保留备份并以非零状态退出。
- Product Design 片段已存在：跳过，不重复追加。
- 无 Git 远程：仍可使用 Bundle；不把缺少远程误报为安装失败。
- Mac 运行验证：本轮只能做脚本静态校验与源/目标契约检查；真正的 Mac 安装验收由 Mac 端命令输出证明。

## 8. 验收标准

1. Git 中存在上述安装包，且没有修改 `ExpenseCaptureSystem/**`。
2. `bash -n` 通过，README 的命令与脚本参数一致。
3. 在临时 `HOME` 下首次安装成功，所有目标文件存在且与源一致。
4. 同一临时 `HOME` 的第二次安装无重复 Product Design 片段。
5. 修改一个已安装文件后，无 `--replace` 的安装失败且不覆盖；带 `--replace` 成功并产生备份。
6. 治理包仅作为独立 Git 提交；本轮不设置远程、不推送、不生成仓库内 Bundle。
