<!-- nanfengji-contract-role: history -->
> 本地checkpoint与增量沉淀记录；不是新业务规则或发布授权；[合同索引](README.md)。

# 当前代码checkpoint与最终固化（2026-10-19）

## 本次范围

用户要求建立当前代码checkpoint、最终回归、合同及文档增量固化，已完成部分忽略。本轮不重新设计图标、不重做分类修复、不重复完整项目复盘、不操作设备或发布；仅把已有成果纳入Git并完成此前中断的合同收尾。

- Code baseline：`dcc9827c55d711a1f9af49068b3d61179f219b5b`；分支fix/screenshot-cold-start-audit，真实Git根software-dev，App目录ExpenseCaptureSystem。
- 792项[应用输入](checkpoint-source-inputs-2026-10-19.json)在提交前与索引逐项核对，字节相同且覆盖完整；当前源树没有清单外的app/src文件。代码提交67个变更文件，包括此前17个未跟踪核心文件，以及移除独立OCR诊断页。
- 核心新增：AppSurfaceControls、EvidenceStorageManagementCard、14个category_*矢量、ExpenseEditCategoryInteractionTest。缓存、APK、私密配置、验证资产和其他项目不进入候选。
- 代码提交与文档提交分开；文档整理不改变源码输入，不为取得自引用SHA反复构建或提交。

## 新执行与复用

| 范围 | 本轮处理 |
| --- | --- |
| 设置／视觉／分类修复 | 已完成实现原样固化；此前根因、红绿、图形预览保留各自日期，不重演设备或真实服务 |
| 最终本地回归 | 新执行完整单测、Android测试源码编译、Release Lint／构建／验签；1726项中1725通过、1既有私密ZIP夹具缺失跳过；含14项Compose与真实Room行为回归 |
| Lint与构建 | 99 Warning／5 Information／0 Error；99个任务实际执行，Release为non-debuggable；[机器回执](checkpoint-regression-2026-10-19.json) |
| 冻结APK | 本轮新候选SHA-256 `902b2d3411113adf741c179fb8eb36dd427c5be21a15128489d8e73ff913c332`；复用既有兼容证书核验通过，非独立生产身份；未安装、未上传 |
| 最近安装／公开包 | 仅引用原回执；6413b914装机、56dd1565公开包与本轮候选分别定位，不混用同版本号 |
| 合同及正式文档 | 补齐[全域语义审计](audit-2026-10-19.md)、来源登记、状态收口与档案／经验增量；此前220份history原文保持 |

## 本次正式沉淀

1. 分类UI回归必须走真实组件→提交→持久化→重开。可变选择值不作为其自身状态容器身份；稳定草稿、目录身份及失效选择检查由[分类合同](../category-system.md)持有，不能仅用源码字符串断言证明保存正确。
2. 将重复图标全表收敛到CategoryIconCatalog／FlatIcons和[UI合同](../development-reference/02-ui-design-reference.md)，避免枚举的旧Material分支被误当实际渲染。
3. 启动恢复／历史登记与新人工动作分开；覆盖核对的学习差异保留来源和UNKNOWN，不将后台事件变化一概解释为账本损坏，也不静默忽略。[学习合同](remark-category-learning.md)。
4. 代码输入、Git覆盖、构建字节、实际安装和远端发布分别冻结。前轮792项虽然已验证但有17个核心文件未入Git，本轮专门补齐索引覆盖；不再次重复已完成的旧checkpoint或发布。

[完整档案](../南枫记完整开发档案.md)增量登记本轮事实，[迁移经验](../可迁移开发经验.md)区分通用状态所有权原则与本项目恢复筛选条件。AGENTS与五类Skill无需新增重复规则，保持现有职责。

## 未关闭事项

学习原历史核对PARTIAL；此前启动ANR、采集随机关闭原根因及完整实机／服务矩阵未完成。新饮食分类、69条缺原值、岛外收回、导出全皮肤一致性及原有技术债均保留。没有运行connected测试、模拟器、主设备、模型／云或GitHub动作；本地checkpoint不等于远端交付。下一步只按新任务范围处理。
