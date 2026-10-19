<!-- nanfengji-contract-role: history -->
> 2026-10-19整理前的历史快照；不是当前状态或执行授权。原字节摘要见本轮审计。
> 当前任务接续；能力／安装快照见[PROJECT_STATUS](../PROJECT_STATUS.md)，规则见[合同索引](../contracts/README.md)。

# 当前交接：同签名覆盖已完成，学习审计部分未完成（2026-10-19）

## 最新用户任务：覆盖安装

用户已明确授权并完成Find N5／PKH120的pm install -r --user 0覆盖。792项输入与上一轮回归逐项相同；已核验现装0f89bc92兼容证书，使用项目既有显式兼容指纹属性构建并验签非debuggable Release；原默认签名拦截没有修改。候选及回读SHA-256为6413b91434b939daed1ba7e1ffefd818be24c341fcd92c97a9a995b36f9a1fc1，版本1.0.18／code20。构建新执行，1726项单测／Lint／测试源码编译复用输入完全相同的上轮证据；未推送／发布。

安装前后14095条账单及账本审计、74条目录及目录审计、旧修正／恢复审计、首装时间与CE／DE inode、5项无障碍设置均一致。临时安装APK已精确删除，无自动启动UI、手动触发采集／模型或更改设置／清数据／恢复；APK及安装元数据在verification/category-edit-overlay-20261019-work/frozen-apk.json／overlay-receipt.json。仅保留冻结候选，重复的安装包拉回副本已按哈希核验后删除。

严格全组门禁因学习行452→453触发STOPPED，安装本身已Success，不重试。新增453明确为应用启动的HISTORICAL_BACKFILL，关联旧账单且即时安装后账本摘要不变。随后只读观察到18:34另增修正454／revision2／PERSONAL_HISTORY；只排除453的比较包含此新增记录，不能证明旧学习记录被改写。最终排除全部新增记录的核验遇到手机断开而未完成，学习组原记录一致性UNKNOWN；保留原失败和readonly-followup.json／correction-drift-readonly.json，不把严格检查改为全绿。若用户后续要求继续核验，只恢复明确只读取证，不运行已有install脚本、不重装或修改账本。原ANR及实机分类完整操作不因此关闭。

## 上一轮：遗漏风险复查（已完成）

接续前轮修复，另外查实三类遗漏：收支切换共用二级选择、停用身份被同名新项替代或新建写入不可用默认值、回退目录用展示序号造key。四项定向红灯已转绿；ExpenseEditScreen分别保存收支选择、统一正式内置key、提交前检查可用身份，并保留历史分类原样保存。旧“新建和编辑使用启用分类”表述已在分类合同明确为新建／主动改变分类的要求，避免误伤既有历史引用。没有DAO、迁移或真实账本改动。

14项Compose／Room行为回归通过，完整1726项中1725通过／1既有私密ZIP夹具缺失跳过，Android测试源码仅编译、Release Lint（99 Warning／5 Information，无Error）和Debug构建通过。792项当前输入、四项红绿及最终回执位于verification/category-edit-risk-audit-20261019-work/source-inputs.json／final-check.json／final-regression.log；只改前轮已存在的编辑页和交互测试，其余WIP输入不变。批量、订阅和复核消费者静态审阅不冒充全页面验收；历史名称无法自行还原过去稳定身份，本轮不推断或迁移。未操作设备、未验收真实云并发、未重新尝试受阻Release签名，也未推送／发布；既有ANR保持未关闭。

## 上一轮：分类选择显示正确但保存旧值（已完成）

当前HEAD为8106e2f6d5c071973c007fd834de1a974229dca3，修复属于WORKTREE。旧源码在真实Compose选择器／Room回归中复现“早中晚餐→外卖，显示外卖、提交仍为早中晚餐”；七项中三项失败。原因是selectedL2Key以分类名称／一级分类作为rememberSaveable输入，重组替换状态容器，而保存回调继续捕获旧容器；仅重读名称或包裹旧函数引用不能解决。

ExpenseEditScreen现将key状态容器按草稿身份保留，每次选择同步更新一级／二级／key，保存读取最新目录。新增ExpenseEditCategoryInteractionTest以实际组件和Room覆盖七条选择／保存／重开、改名同名保护、状态恢复、列表移除及收入路径；两项只检查源码赋值字符串的旧断言已迁至此行为回归，app/build.gradle.kts仅增加本地Compose测试依赖。未改DAO、迁移或已有账本数据。

最终回归通过：Native配置下旧源码再次明确失败（预期外卖、实存早中晚餐），固定状态容器后7项界面／Room回归及两次完整单测通过；最终1719项中1718通过、1既有私密ZIP夹具缺失跳过，Android测试源码编译、Release Lint（99 Warning／5 Information，无Error）及Debug构建通过。此前旧图形模式混合运行的Compose空闲超时仍保存，不归因到产品根因。792项输入及final-check.json／final-verified.log位于verification/category-edit-20261019-work；新增核心回归文件后续提交不可遗漏。正式Release构建被当前Android Debug证书配置的原有门禁拒绝，未改凭据或绕过门禁。未安装或操作模拟器／主设备，原ANR缺口仍保持；本轮不发布。

## 既有已完成增量（保留，不重做）

用户已恢复此前暂停的修改：证据图片存储管理从备份与恢复移到数据清理；另要求“导入与导出”改名并容纳图片导入。实际旧名称为“导出记录”，入口／页标题已同步；用户已纠正范围：图片／表格导入、手动记账、最近导入报告四项全部迁移，不能遗漏。首页原“授权与导入”位置直接替换为“一键采集”并直达配置页，显式返回／系统Back直回首页；旧SOURCES保存态只做兼容跳转，无中间页。OCR诊断的菜单／Activity／Debug Manifest注册已删除，正常图片导入和内部回归工具保留；报告／复核返回回到导入与导出。

实现沿用Activity原状态和回调、EvidenceStorageRepository／文件选择与识别链，不改DAO、清理资格、二次确认或备份协议；原图清理与清除本地数据勾选独立。新增ui/settings/EvidenceStorageManagementCard.kt与ui/common/AppSurfaceControls.kt属于核心源码，后续提交或冻结须显式纳入。SettingsPage.EXPORT键与导出范围状态保留。

导出先选时间范围及CSV／XLSX／图片格式，最后点唯一导出按钮；配置变化不产生文件，处理中禁用配置／提交。用户随后确认全软件通过明暗色差分区、取消黑线框：共享白卡取消围边，次级按钮、表单、筛选和记账选项使用灰底／柔和选中色，导出选项不再用蓝色。通用规则唯一正文在用户级UI Skill第2节，workbench与skins Skill已改为路由；长期记忆更新说明已写入、待记忆系统应用，未改生成的MEMORY。

明暗分区Debug候选0d56e125／777项输入已冻结并在本任务可见Android15模拟器回读；全量1714项中1713通过、1既有夹具缺失跳过，Android测试源码编译／Release Lint／Debug构建通过。设置、导出选中色、手动记账返回、图片选择取消、原图卡迁移和备份入口已做UI核对；最新候选另经真实表格入口重放3条合成账本并正确去重，报告Back回导入页；切换配置不产生文件、提交只新增1个含表头4行的XLSX，见surface-ui-receipt.json。采集一级入口直接打开／返回首页、模型设置表单灰底也已可见核对。机器证据位于verification/settings-reorganization-20261019-work。该模拟器NanfengjiSettings20261019_01a14cbf（emulator-5594）仍可见，便于用户审阅；主设备及真实图片识别／模型／账号云NOT RUN，完整七皮肤视觉矩阵尚未覆盖。

当前改动为WORKTREE，未提交／安装主设备／推送或发布；线上v1.0.18及原手机包证据保持，见[发布回执](../releases/v1.0.18-publication.json)。原开关根因、69条缺原分类、岛外收回及实机／服务验收缺口均不因本次整理关闭。

后续小增量：分组“基础功能”，顺序一键采集、AI模型服务、分类管理、定期扣款；四项内容及回调保持，仅排序／名称变化。12项相关测试及Debug构建通过；777项输入及候选d2aae46a见basic-functions-code-receipt.json。模拟器冷启动出现ANR，已保存basic-functions-last-anr.txt／basic-functions-crash-log.txt；仅在本任务模拟器保数据重开，不改业务排错代码，原ANR根因仍待独立闭环。

本次显示验证限制：独立模拟器保数据重开后am start等待20秒超时，最新分组实际显示未完成验收；没有继续重试或修改无关启动逻辑。

最新文案：“导出路径”替代“导出保存位置”，同步菜单、成功提示、授权引导与现行文件合同；14项相关测试及Debug构建通过。777项当前输入见export-path-name-source-inputs.json；本次没有设备操作，已安装候选与本次仅本地构建分开，见export-path-name-check.json。

饮食图标增量：外卖／零食水果／早中晚餐改为餐袋、双色苹果柑橘、餐盘刀叉，FlatIcon共享生效，分类映射和数据不变。15项相关测试和Debug构建通过，20／24／32像素生产矢量路径预览已核对；该预览不是原生页面截图，本次未操作设备，原ANR及实机视觉缺口保持。779项输入／构建回执见verification/settings-reorganization-20261019-work/food-icons-source-inputs.json及food-icons-check.json；两个新增drawable核心资源后续提交不可遗漏。

一级图标增量：娱乐休闲／通信网络／金融保险已重绘为手柄播放、手机信号、盾牌钱币；15项相关测试及Debug构建通过，20／24／32像素路径预览已核对。782项当前输入与构建回执见verification/settings-reorganization-20261019-work/primary-icons-source-inputs.json及primary-icons-check.json；不改分类身份或记录。未安装设备、原生页面仍待验证。用户后续要求按同一标准检查其余图标，审阅已结束，后续仅按用户截图指定的十项继续调整。

指定图标已完成：休闲玩乐、考试证书、专业资料、红包礼金、聚会、组织会费、社交往来、其他消费、外包收入、零食水果。15项相关测试／Debug构建通过，20／24／32像素生产路径对比预览已核对；118项共享绘制结果中，108项原有未选图案保持，仅新增FREELANCE_INCOME隔离外包收入与通用工具（一级映射和类别名称不变）。791项当前输入、构建及范围回执见verification/settings-reorganization-20261019-work/selected-icons-source-inputs.json、selected-icons-check.json、selected-icons-scope-check.json；九个新增drawable资源后续提交不可遗漏。该预览不是原生页面截图，本次未操作模拟器／手机，既有ANR及实机验证缺口仍保留。

最新图表配色：共享浅／暗调色板8→16色，覆盖当前13个内置消费一级分类不复用；截图排序下饮食灰绿／学习兰紫、通信青绿／其他冷灰。仍按展示索引赋色，超过16项保持原循环；数据／排序／比例未改。31项相关测试及Debug构建通过，7皮肤编译后颜色提取和浅／暗配色对照已核对；仅配色预览，不是原生页面或色觉障碍验收。791项输入及回执见chart-palette-source-inputs.json／chart-palette-check.json；本次仅修改AppSkin及两份既有测试，未操作设备，ANR缺口保持。
