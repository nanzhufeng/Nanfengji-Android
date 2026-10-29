<!-- nanfengji-contract-role: contract -->
> 当前领域合同：适用范围以合同索引为准；[合同索引](README.md)。

# 构建、设备与发布合同

## 当前规则

- 实际构建配置由app/build.gradle.kts持有：完整NANFENGJI_SIGNING环境变量优先，备用用户级Gradle nanfengji.signing命名空间；部分环境配置拒绝，不回退混用。私密值不入Git/文档/日志。
- 非debuggable Release与生产证书身份分开。兼容更新必须核验现装证书，匹配显式兼容属性；不能称沿用Android Debug证书的包为独立生产签名。
- 任何环境永久禁止connected*AndroidTest；Android测试源码可编译。主设备禁止Debug、仪器、自动部署、卸载、清数据。获得当前任务明确安装授权后，只允许验签Release先推送本次唯一临时路径，再保数据pm install -r --user 0，安装回读包/数据，不自动启动或改系统设置；合同及历史安装回执本身不提供安装授权。
- 主设备排错禁止uiautomator dump、UiAutomation／UI自动化测试会话及等价脚本包装，不得抑制或接管已有无障碍服务；界面取证使用screencap，状态使用定向只读元数据或已授权诊断Provider。具体跨项目门禁以用户级产品标准delivery-and-acceptance.md为唯一正文，历史命令不是重放授权。
- 日常定向JVM/Room回归；交付完整单测、Android测试源码编译、Release Lint/构建。模拟器、真机、模型、云、签名、安装和远端交付分层，未执行写NOT RUN。
- 冻结APK与构建输入后发布原字节；重建或重签是新产物，重新核验，不沿用旧SHA。
- 共享父仓库与独立GitHub源码历史分开，逐文件证明等价；源路径使用NUL分隔Git清单。忽略规则不能排除已跟踪历史验收资产。
- 本地代码checkpoint提交前，以冻结输入清单核对Git索引覆盖与逐文件内容，核心源码／测试／资源不可留在未跟踪状态；明确排除私密配置、验收产物和其他项目改动。文档格式检查不能替代应用回归，回归中发现的文档合同测试须核对真实所有权，不保留临时阶段文案作为永久断言。
- PR/main源码、当前合成截图、版本标签和Release APK分别核验。新版本发布不覆盖既有标签或资产；本次Release只含目标APK，不因此清理旧Release附件。
- 下载回读大小、SHA及服务器digest。构建时Git/脏状态/时间元数据令重建字节不天然一致。

## 脚本边界

prepare-github-draft-pr.sh使用rsync --delete，只排除列出的路径，未完整防护未跟踪缓存；其force worktree cleanup不适用于未知成果。发布前检查候选清单、目标Git根与任务所有权，不盲跑。publish-github-release.sh默认正式版命名和通用说明，兼容冻结包需显式正确产物/说明；不能用脚本默认说明掩盖历史证书。2026-10-18只同步了prepare脚本的PR说明模板：不再声称过滤天然安全，也不要求合并后必然重建已冻结包；未改变同步／清理／发布命令，未执行脚本。

## 依据与状态

代码：[App构建](../../app/build.gradle.kts)、[源码PR工具](../../scripts/prepare-github-draft-pr.sh)、[发布工具](../../scripts/publish-github-release.sh)。方法：[质量母版](../development-reference/04-quality-and-delivery-reference.md)。实际版本／哈希／验证只看[PROJECT_STATUS](../PROJECT_STATUS.md)；releases内文档是各自版本的历史证据，不能将v1.0.16当当前基线。本合同不自动授权安装、合并或发布。
