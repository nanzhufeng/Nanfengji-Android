<!-- nanfengji-contract-role: reference -->
> 领域参考：不覆盖当前领域合同；[合同索引](contracts/README.md)。

# 南枫记项目 Context

## 项目身份与读取顺序

工程ExpenseCaptureSystem，产品南枫记；App目录不是共享父Git根，独立GitHub仓库历史也不同。先读AGENTS、[状态](PROJECT_STATUS.md)、任务交接及[合同索引](contracts/README.md)。Context只做结构路由，不保存旧包、固定模拟器号或重复领域规则。

## 技术栈与目录结构

实际技术版本以[根构建](../build.gradle.kts)、[App构建](../app/build.gradle.kts)、[settings](../settings.gradle.kts)、[Gradle wrapper](../gradle/wrapper/gradle-wrapper.properties)为准。Kotlin/Compose、Room、Coroutines/WorkManager、ML Kit、模型适配、文件协议和云账号均已有实现；依赖存在不代表当前真实服务可用。

- domain定义模型、裁决及写入/查询合同；data适配Room、采集、模型、文件、证据、汇率、订阅与云。
- UI/ViewModel消费统一状态；Application是组成根，Activity负责系统选择器/生命周期，DataTransfer编排文件转换。
- main为产品，debug为隔离探针，test/testDebug为本地回归，androidTest只编译；禁止connected执行。
- docs保存当前合同、状态、历史与发布证据；.agents/skills保存重复流程；verification/artifacts为本地历史验收资产，发布显式排除。

## 当前数据流

通知解析／证据代码仅保留兼容，Release manifest没有注册系统通知监听器；不把代码文件存在称为实时通知采集已启用。

主动快捷操作→[实施合同](one-shot-capture-implementation.md)定义的默认窗口或初始无窗口单次屏幕→私有原图/pending身份→原图模型→证据协调/唯一订单裁决→账本写入或重复/非交易/完整复核。主动采集不使用相册发现、UsageEvents准入或本地OCR交易字段兜底。手动图片列表仍有独立OCR解析/逐条导入路径，两者不得混用准入门槛。

分类使用当前运行目录与来源有效学习；保存通过LedgerMutationService，读取通过LedgerQueryRepository。日期、交易日汇率、备注及证据关联各有唯一所有者。当前角色地图见[架构治理](architecture-governance.md)，模型和人工确认见[模型合同](screenshot-model-recording-contract.md)。

## 界面、维护与验证路由

界面使用“分类、平台、备注”，内部交易对象不是用户必填项。导航/共享组件参考[UI母版](development-reference/02-ui-design-reference.md)，主题见[暗色合同](dark-skin.md)，反馈见[灵动岛](dynamic-island-feedback.md)。截图不是物理手势或全功能验收。

开发、排错、测试、审查、同步分别从项目.agents/skills读取。日常仅跑相关行为回归，交付完整本地门禁；设备、服务和发布须按当前授权。构建/冻结/签名/快照/回读见[交付合同](contracts/build-and-delivery.md)。

当前版本、代码输入、测试时间、设备/服务缺口及远端范围只读[PROJECT_STATUS](PROJECT_STATUS.md)。旧Context中的相册/OCR发现图及包哈希已归档为[历史原文](archive/2026-10-12-before-contract-unification-context.md)，不得作当前操作命令。

## 数据安全与风险

真实账本、原图、签名和账号配置不进入公开源码／通用经验；普通账本修改走已登记领域写入，恢复／事故修正需专属预览、身份及回滚边界。主设备和connected测试门禁遵守AGENTS，不从历史操作记录获得新授权。已定位三次外部接管导致解绑及其他未定位故障、历史分类未知、岛外收回与真实服务缺口均从状态页读取，不因文档／构建通过而消失。
