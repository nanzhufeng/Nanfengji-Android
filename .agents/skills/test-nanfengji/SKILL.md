---
name: test-nanfengji
description: "在南枫记验证分类迁移、账本、采集、导入、模型、云同步或交付时使用；选择必要行为测试并分开报告验证层次。"
---

<!-- nanfengji-contract-role: process -->
> 维护流程：不另立业务规则；[合同索引](../../../docs/contracts/README.md)。

# 南枫记测试

## 执行流程

1. 核对代码基线、未提交路径、输入摘要、JDK与SDK；不要把旧包或不同仓库提交号当作同一验证范围。
2. 从[完整档案测试表](../../../docs/南枫记完整开发档案.md)选择已有公开行为回归。迁移和事务用真实Room/Robolectric；Fake只检验编排，不替代真实存储。
3. 日常用 `:app:testDebugUnitTest --tests '<相关测试>'`；准备交付时执行完整单测、`:app:compileDebugAndroidTestKotlin`、`:app:lintRelease`与`:app:assembleRelease`，使用实际存在的JDK17兼容运行时。构建需用户级完整签名配置；不打印凭据。
4. 永久禁止全部connected*AndroidTest；Android测试源码只编译。主设备禁止Debug、仪器部署、自动部署、卸载、清数据及wipe-data，不通过序列号或脚本绕过。
5. UI使用当前任务独立、明确空闲的可见模拟器，合成数据和适用尺寸；全皮肤多图先联系表，疑点再读原图。实际UI导入/页面结果与截图来源对应，模拟器不能代替物理手势。
6. 分类迁移验证旧键/精确旧名、自建保护、当前有效目录、停用/来源歧义、重复执行、失败回滚与后续编辑保护。采集验证取消/超时/失效同意/中断/重复/模型失败不写账。
7. 缺真实夹具记SKIPPED并说明；真实模型/账号/云同步需当前授权，没运行写NOT RUN。中文路径和ASCII镜像结果分开，镜像需逐文件输入等价。
8. 产物冻结后核验包名、版本、非debuggable、证书、SHA及构建输入；设备安装按AGENTS授权，远端交付按[交付母版](../../../docs/development-reference/04-quality-and-delivery-reference.md)。

## 输出

逐层列PASS/FAIL/PARTIAL/NOT RUN，命令、版本、时间、证据与跳过项；只有新修改、失败或未解决问题才扩大/重复测试。
