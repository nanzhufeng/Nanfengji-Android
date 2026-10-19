---
name: test-nanfengji
description: "在南枫记验证分类迁移、账本、采集、导入、模型、云同步或交付时使用；选择必要行为测试并分开报告验证层次。"
---

<!-- nanfengji-contract-role: process -->
> 维护流程：不另立业务规则；[合同索引](../../../docs/contracts/README.md)。

# 南枫记测试

## 输入与测试选择

输入为变更范围、失败信号、源码输入身份及既有证据。先建立“风险→公开行为→本地测试→是否需要原生／设备／真实服务”的最小矩阵；每项标新执行或复用，记录日期、候选和跳过原因。静态@Test数量、测试源码数量、参数化实际运行项数分别统计。未知或失败不能用相邻版本结果填成PASS。

## 执行流程

1. 核对代码基线、未提交路径、输入摘要、JDK与SDK；不要把旧包或不同仓库提交号当作同一验证范围。
2. 新执行与复用分别记录候选／输入及时间；静态@Test、源码文件数和实际运行项数不得混算。像素测试只证明绘制边界，完整窗口／交互另验。
3. 从[当前领域正文](../../../docs/contracts/README.md)及实际src/test选择适用的公开行为回归；[完整档案测试表](../../../docs/南枫记完整开发档案.md)仅作历史线索，不沿用其数量／旧入口。迁移和事务用真实Room/Robolectric；Fake只检验编排，不替代真实存储。
4. 日常用 `:app:testDebugUnitTest --tests '<相关测试>'`；准备交付时执行完整单测、`:app:compileDebugAndroidTestKotlin`、`:app:lintRelease`与`:app:assembleRelease`，使用实际存在的JDK17兼容运行时。纯文档任务只运行相关维护工具与输入指纹检查，不为补档重新构建或安装应用。构建需用户级完整签名配置；不打印凭据。
5. 永久禁止全部connected*AndroidTest；Android测试源码只编译。主设备禁止Debug、仪器部署、自动部署、卸载、清数据及wipe-data，不通过序列号或脚本绕过。
6. UI使用当前任务独立、明确空闲的可见模拟器，合成数据和适用尺寸；全皮肤多图先联系表，疑点再读原图。实际UI导入/页面结果与截图来源对应，模拟器不能代替物理手势。
7. 分类迁移验证旧键/精确旧名、自建保护、当前有效目录、停用/来源歧义、重复执行、失败回滚与后续编辑保护。采集验证取消/超时/失效同意/中断/重复/模型失败不写账。
8. 缺真实夹具记SKIPPED并说明；真实模型/账号/云同步需当前授权，没运行写NOT RUN。中文路径和ASCII镜像结果分开，镜像需逐文件输入等价。
9. 产物冻结后核验包名、版本、非debuggable、证书、SHA及构建输入；设备安装按AGENTS授权，远端交付按[交付母版](../../../docs/development-reference/04-quality-and-delivery-reference.md)。

## 针对反复问题的检查

对编辑／选择回归，静态赋值或源码字符串检查不能替代真实组件→提交→持久化→重开。参考[编辑交互回归](../../../app/src/test/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditCategoryInteractionTest.kt)，覆盖同名复用、停用身份、目录加载、类型切换与恢复；图形运行模式和夹具须绑定实际环境，不把本地Compose执行当设备验收。

## 输出

逐层列PASS/FAIL/PARTIAL/NOT RUN，命令、版本、时间、证据与跳过项。Fake、真实Room、测试源码编译、Release、模拟器、设备安装、设备业务和真实服务分别列；多候选复用须给逐文件等价范围。只有新修改、失败或未解决问题才扩大/重复测试。
