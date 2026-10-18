<!-- nanfengji-contract-role: reference -->
> 领域参考：不覆盖当前领域合同；[合同索引](../contracts/README.md)。

# 南枫记开发参考母版

本目录是“参考南枫记开发文档”的唯一入口。它不是另一份项目交接，也不复制所有历史记录；它把南枫记已经验证过的产品、架构、UI、数据、测试和交付规则按任务路由到当前权威文件。

## 一句话调用协议

以后用户说“参考南枫记开发文档”“按南枫记标准开发”或同义表达时，默认执行：

1. 先确认目标项目的核心任务、平台、数据与当前代码，不照搬南枫记的账本业务。
2. 读取本页和对应专题，区分“跨项目可复用原则”与“南枫记项目专属基线”。
3. 用唯一所有者、入口矩阵和分层验证建立任务合同。
4. UI 任务复用南枫记的层级、材质、组件所有权和验收方法，但重新匹配目标产品的信息架构与品牌。
5. 真实设备、数据、权限、签名和发布均按目标项目重新验证；南枫记的旧结果不能替代新项目证据。

## 默认读取路线

| 任务 | 必读 | 继续读取 |
|---|---|---|
| 新 App、功能规划、架构治理 | [产品与架构参考](01-product-and-architecture-reference.md) | [产品简述](../product-brief.md)、[架构所有权](../architecture-governance.md) |
| 页面设计、主题、玻璃、导航、折叠屏 | [UI 设计参考](02-ui-design-reference.md) | [Design QA](../../design-qa.md)、[六皮肤与 UI 问题复盘](../project-problem-retrospective/02-skins-and-ui-timeline.md) |
| OCR、自动采集、导入、分类、备份 | [数据与自动化参考](03-data-automation-reference.md) | 自动截图模型录入必须另读[截图模型录入规则合同](../screenshot-model-recording-contract.md)；再读[截图录入问题复盘](../project-problem-retrospective/01-screenshot-capture-ocr-timeline.md)、[分类体系](../category-system.md) |
| 测试、模拟器、真机、APK、GitHub | [质量与交付参考](04-quality-and-delivery-reference.md) | [当前交付合同](../contracts/build-and-delivery.md)、[当前交接](../CURRENT_HANDOFF.md)；旧[设备方法库](../local-build-and-device-check.md)仅作历史 |
| 反复出错、需要复盘根因 | [问题复盘总览](../project-problem-retrospective/README.md) | [开发经验正式审计](../app-development-experience-audit.md)、[决策日志](../decision-log.md) |

## 权威顺序

用户当前明确要求及安全门禁优先。以下是工程事实的证据优先级，不是用代码存在否定用户要求的许可：

1. 当前可运行代码与最新真实设备/真实服务证据。
2. [项目状态](../PROJECT_STATUS.md)、[当前交接](../CURRENT_HANDOFF.md) 与 [项目 Context](../context.md)；摘要必须匹配相应代码基线和验证范围。
3. 本目录的稳定参考规则与 [架构所有权](../architecture-governance.md)。
4. [决策日志](../decision-log.md)、Design QA 和问题时间线中的历史证据。
5. 旧草案、过渡截图和已被用户否定的方案不得作为最终基准。

## 三种复用等级

### 必须继承的原则

- 第一用户任务优先，界面和技术不能反向定义产品。
- 一个业务概念只有一个所有者、一个公开入口和一套验证口径。
- 页面、解析器、兼容层和提示层只能消费或贡献证据，不能各自裁决最终事实。
- 明亮低色相页面底、高明度白卡、小面积主题强调、统一组件几何。
- 失败必须可解释、可恢复；构建、模拟器和真机证据分开报告。
- 不用模糊、遮罩、延时、关键词或页面补丁掩盖共享架构缺陷。

### 需要按目标产品适配的设计语言

- 语义颜色、卡片层级、材质焦点区、共享背景、玻璃/磨砂降级、响应式密度。
- 主操作、筛选、模态、设置分组、图表反馈和可访问性。
- Android、iOS、Windows、macOS 的导航和窗口形态必须遵循各自平台。

### 只属于南枫记的项目事实

- 首页、流水、中央记一笔、图表、设置的五区结构。
- 六浅一暗的皮肤名称、资产、精确颜色、具体 dp、消费分类和截图记账业务。
- Find N5 视口、OPPO 安装规则、当前 APK、测试数量和 GitHub Release。

这些事实可以作为实现样本，不能在无关产品中自动复制。

## 开发开始前最小合同

参考南枫记时，先回答以下问题再写代码：

- 第一用户任务是什么，真正完成的证据是什么？
- 本次概念的唯一所有者、公开入口和消费者是谁？
- 哪些入口受影响，哪些必须精确保真，哪些不存在？
- 错误最早在哪一层产生：输入、领域、持久化、读取模型还是 UI？
- 哪些南枫记规则直接复用，哪些需要适配，哪些明确不复制？
- 最低验证需要领域合同、入口合同、构建、模拟器还是真实设备？

## 文档维护规则

- 全项目能力和验证写 `PROJECT_STATUS.md`，任务接续写 `CURRENT_HANDOFF.md`，稳定结构写 `context.md`；本目录只做路由。
- 所有权变化更新 `architecture-governance.md`；长期选择更新 `decision-log.md`。
- UI 项目基线变化更新 UI 专题与 Design QA；具体色值和几何仍以当前源码为准。
- 同类问题再次发生时更新原专题，不新建日期相近的重复说明。
- 本项目文档维护不自动扩张到Obsidian、用户级Skill或其他软件；有独立同步授权时才更新对应正式页。临时日志、真实截图、数据库和密钥不归档。
