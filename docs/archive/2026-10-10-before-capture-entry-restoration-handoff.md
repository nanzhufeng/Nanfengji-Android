<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：分类调整包已保数据覆盖 OPPO

## 当前结果（2026-10-10）

- 用户明确授权覆盖安装；OPPO PKH120 已成功同签名 `pm install -r --user 0`，包含“其他”移到分类列表最后及底部36dp留白。编辑流水与图表批量分类共用此调整；代码在 `ExpenseCategoryPicker`，规则见 [分类体系](../category-system.md)。
- 不可调试 Release 兼容更新包 v1.0.15 /code17；沿用现装旧 Android Debug 证书，**不是正式签名包**。安装后回拉base.apk与冻结文件字节一致。
- 冻结产物：`/Users/nanzhufeng/CodexProjects/software-dev/ExpenseCaptureSystem/artifacts/delivery/20261010-category-overlay-01a12391/20261010_南枫记-Android_v1.0.15_兼容更新版_分类顺序与底部留白.apk`。
- SHA-256：`72ce10220176eec71f67ec4bce5f3ed421cf65046e94a62af03f4b624b0792ff`；证书 SHA-256：`0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`。
- 首装时间、dataDir、CE inode1663076、DE inode1153036均未变；lastUpdateTime为 `2026-10-10 10:55:12`。设备临时APK已删除并核验不存在；未卸载、清数据或主动启动。
- 本轮完整回归1543通过、1真实回放样本缺失跳过，0失败/错误；assembleRelease、lintRelease成功（102秒）。705文件源码指纹构建期间未变。详细证据见 [安装记录](../overlay-install-2026-10-10-category-picker.md)。

## 风险和停止点

- 当前包已安装，页面分类顺序、末项滚动和底部间距尚未进行真机视觉操作验收。数据保留元数据核验不等于账本内容或所有业务路径验收。
- [全盘复查](../full-risk-audit-2026-10-10.md)的真机/真实服务边界仍保留；宽松底部起手手势未实现。未发布GitHub或操作云账号。
- 安装门禁达到后停止，不自动启动、继续部署或改动业务数据；冻结后不再构建/重签。改动前交接见 [归档](2026-10-10-before-category-picker-overlay-handoff.md)。
