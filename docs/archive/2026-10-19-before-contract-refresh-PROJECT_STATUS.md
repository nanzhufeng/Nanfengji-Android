<!-- nanfengji-contract-role: history -->
> 2026-10-19整理前的历史快照；不是当前状态或执行授权。原字节摘要见本轮审计。
> 当前能力与验证快照；历史过程见[归档](2026-10-18-before-contract-refresh-PROJECT_STATUS.md)，规则见[合同索引](../contracts/README.md)。

# Project Status

## 最新覆盖安装（2026-10-19，Asia/Shanghai）

用户明确要求后，已在Find N5／PKH120以同签名兼容Release执行保数据覆盖；版本仍为1.0.18／code20，安装包回读SHA-256为`6413b91434b939daed1ba7e1ffefd818be24c341fcd92c97a9a995b36f9a1fc1`。792项源码输入与本轮1726项回归的输入逐项一致；Release构建／验签新执行通过，既有历史兼容证书按现装指纹显式校验，非debuggable，不冒称独立生产证书。[安装回执](../../verification/category-edit-overlay-20261019-work/overlay-receipt.json)、[冻结产物](../../verification/category-edit-overlay-20261019-work/frozen-apk.json)。Git仍为WORKTREE，GitHub发布包未更新。

安装前后14095条账单及其审计摘要、74条分类目录与目录摘要、旧修正／恢复记录摘要、首装时间、CE／DE数据inode及5项无障碍设置指纹均一致，实际安装包与冻结包字节一致，唯一临时APK已删除。没有自动启动UI、手动触发采集／模型、改系统设置、卸载、清数据或执行恢复。

学习审计为PARTIAL：即时安装后分类修正学习记录452→453，新增来源为HISTORICAL_BACKFILL；只读追查期间另观察到18:34新增revision2的PERSONAL_HISTORY记录454。严格全组一致性门禁因此保留STOPPED原回执；仅排除453的比较仍含后来新增的454，不能据此认定旧记录被改写。手机随后断开，排除全部新增记录后的原学习历史核对未完成，不宣称该组完全不变；未继续设备写入或重装／回滚。本次安装和账本保留已验证，实机分类操作及既有ANR仍未由代理验收。

## 已发布代码基线（2026-10-18，Asia/Shanghai）

- 产品：南枫记Android，App目录ExpenseCaptureSystem；Git根为父目录software-dev，与独立GitHub仓库历史不同。
- Code baseline：应用代码checkpoint `652926d301e5ff7b7229332c164f341d96bef9c8`，分支`fix/screenshot-cold-start-audit`；776项应用输入已与该COMMIT的Git索引逐项核验；后续文档回执提交不改应用输入。
- 当前配置：1.0.18／code20，Room schema33；配置／迁移链由源码持有。[App构建](../../app/build.gradle.kts)、[数据库](../../app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt)。
- 当前冻结输入：776项，[已纳入Git的逐文件清单](../contracts/checkpoint-source-inputs-2026-10-18.json)。本轮合同／checkpoint前后逐项一致；旧774项清单只属于原候选。
- 2026-10-18安装候选：SHA-256 `56dd156518b3a222bd1c24d0258da86af0e6f5ae448eb219a773c043a1e78d9c`，非debuggable Release，沿用现装历史兼容证书；不能称为独立生产签名身份。[冻结元数据](../../verification/shadow-sync-overlay-20261018-work/frozen-apk.json)。
- 同步：独立GitHub源码PR #27已合入main，v1.0.18正式Release／latest及标签已核验；发布源码提交`7e5fa3b2f14858e40571ca46330ece7764ba21c5`。本地父仓库分支仍无upstream，不推送该历史；发布回执文档后续单独固化，不改变应用输入。

## 当前未发布增量（2026-10-19）

以下分阶段条目中的“未安装／签名受阻”是当时状态；本地最新安装以顶部覆盖回执为准，当前源码尚未提交或发布。

最新分类遗漏风险复查：另外复现并修复收支切换串用二级状态、停用key被同名新项替代／新建写入不可用默认分类、目录加载前后的内置key不一致三类边界；四个红灯均已保留。收入／支出选择分别保存，内置回退使用正式稳定键，提交检查失效身份；未取得启用key且分类原样保留的历史账本仍可保存。14项本地界面／Room回归与全量1726项中1725通过／1既有私密ZIP夹具缺失跳过；Android测试源码编译、Release Lint（99 Warning／5 Information，无Error）及Debug构建通过。仅改ExpenseEditScreen及既有交互测试，792项当前输入／回执见verification/category-edit-risk-audit-20261019-work/source-inputs.json及final-check.json。批量／订阅／复核消费者另做静态审阅，不能称为其全部原生UI验收；未做历史身份迁移或主设备／真实云并发验收。前轮Release签名受阻，本轮未重新核验签名或重试打包、未操作设备或发布；原ANR缺口保持。

上一轮分类编辑修复：已复现并修正“选择外卖、界面显示外卖，但保存仍是早中晚餐”。selectedL2Key随名称／一级分类重建状态容器，保存回调却保留旧容器；现按草稿身份保留该容器，每次选择同步更新分类与key，并读取最新目录。未改DAO、迁移或已有账本。新增7项本地Compose／真实Room行为回归，替代2项无法捕获此故障的源码字符串断言；当轮1719项中1718通过、1既有私密ZIP夹具缺失跳过，Android测试源码编译、Release Lint（99 Warning／5 Information，无Error）及Debug构建通过。Native图形配置下两次完整单测通过；此前混合旧图形模式的空闲超时及原始分类红灯均保留。792项当轮输入／回执见verification/category-edit-20261019-work/source-inputs.json及final-check.json，验证基线为HEAD 8106e2f6d5c071973c007fd834de1a974229dca3加WORKTREE。Release构建被现有Android Debug证书门禁拒绝，未改凭据／签名门禁；未安装模拟器／手机或发布，原ANR缺口保持。

设置整理：证据图片存储管理从备份页移到数据清理；“导出记录”改名“导入与导出”，图片、表格、手动记账及最近导入报告四项全部进入该页；首页原入口直接改为“一键采集”并直达配置，返回首页，不保留中间页；独立OCR诊断页面和设置入口已删除。导出改为先选时间和格式，再点唯一导出按钮；原数据转换和原图清理规则沿用。当前为WORKTREE，GitHub v1.0.18及手机56dd1565仍是此前候选，本次没有安装手机或发布。

共享表面按最新要求改为明暗分区：卡片取消围框，次级按钮／筛选／表单采用浅灰底与选中浅色底；导出选项为浅杏橙，不再使用蓝色。AppSkinTokens.controlSurface／selectionSurface及AppSurfaceControls统一消费，未改账本、采集、导出、备份与清理业务回调。

本轮明暗分区版本全量本地1714项／1713通过／1既有私密ZIP夹具缺失跳过；Android测试源码仅编译、Release Lint为100 Warning／5 Information无Error、Debug构建通过。此前独立可见模拟器候选0d56e125已回读同SHA，设置／导出选择／手动记账／图片选择取消／数据清理及备份入口已核对；最新候选再次通过真实表格入口重放3条合成账本（重复导入新增0条），报告返回导入页；切换配置不出文件、点按钮才生成XLSX（4行含表头），回执为同目录surface-ui-receipt.json。此证据为独立模拟器验证，不代表主设备或真实账本验收。777项最新源码输入见verification/settings-reorganization-20261019-work/surface-source-inputs.json；证据见同目录surface-final-pass.log／surface-candidate.json。EvidenceStorageManagementCard与AppSurfaceControls属于新增核心源码，后续冻结／提交不可遗漏。七皮肤颜色对比已单测，完整七皮肤×页面的视觉状态尚未全部验收。

后续设置小增量：原“记录与智能”改为“基础功能”，顺序为一键采集、AI模型服务、分类管理、定期扣款；四项原内容／回调逐项保持。12项相关测试与Debug构建通过，候选d2aae46a／777项输入见同目录basic-functions-code-receipt.json及basic-functions-source-inputs.json；此前全量门禁仍绑定0d56e125。本次模拟器冷启动观察到ANR，已保留lastanr／crash日志，不据此认定根因或关闭原ANR缺口。

## 本轮完整复盘与已完成checkpoint

代码13文件增量与最终回归已先后提交为`652926d`／`0489880`，新增阴影所有者及原生像素回归入库，776项索引字节与冻结清单一致。[增量正式审计](../contracts/checkpoint-experience-audit-2026-10-18.md)已完成。

本次随后完整复盘：盘点1,204个文件，扫描1,125个第一方文本，核对当前分支244条／全部本地可达引用245条项目提交范围；私密配置仅统计元数据。已更新[完整开发档案](../南枫记完整开发档案.md)、长期AGENTS、五类项目Skill及[迁移经验](../可迁移开发经验.md)，旧档案归档。范围／检查／未确认项见[机器汇总](../../verification/project-retrospective-20261018-work/retrospective-summary.json)。复盘阶段的文档整理已完成，随后纳入本次发布候选；应用输入保持776项不变。复盘阶段没有新构建、设备或远端动作，后续发布按下面单独记录。

## GitHub v1.0.18发布交付

[源码PR #27](https://github.com/nanzhufeng/Nanfengji-Android/pull/27)已合并，[v1.0.18](https://github.com/nanzhufeng/Nanfengji-Android/releases/tag/v1.0.18)已正式发布并核验为latest。源码1200个文件、776项应用输入与4张README图逐项匹配；APK复用56dd1565原字节，下载大小／SHA／server digest一致，仅保留目标APK附件。30个临时传输块、helper分支及本次独立模拟器已清理。[发布回执](../releases/v1.0.18-publication.json)、[验证边界](../releases/v1.0.18-verification.json)。

本次独立可见模拟器经真实CSV入口导入3条合成账本，四页总额46.80元一致，字体弹窗图示和渐隐阴影已可见核对。主设备、物理触觉、真实模型／账号云本轮NOT RUN；原自动门禁按日期／候选复用，没有重建或重签。兼容证书与独立生产签名继续分开披露。

## 当前能力与唯一正文

本地账本、手工／主动窗口采集／手动图片与表格／复核／分类／查询图表／订阅／导出备份及可选账号云已有实现；通知只保留兼容解析，Release未注册实时监听器。准确业务与代码所有者见[14领域合同](../contracts/README.md)及[架构地图](../architecture-governance.md)。

最近已安装界面增量包括共享日历容量与固定曲线绘图区、会员金色／AI橙色／VIP徽标、方形品牌统一圆角、图表圆底返回、币种图标70%缩放、字体大小图示和扩大渐隐阴影、同步上下传输图标及日历柱图换柱触觉。规则由[UI合同](../development-reference/02-ui-design-reference.md)持有；安装不代表这些状态均已实机验收。

旧相册监听、原图自动清理、自动备注整理、功能审阅及Shizuku实验维持退役，不因旧文档或测试复活。

## 验证分层

| 层级 | 最近适用证据与限制 |
| --- | --- |
| 应用本地门禁（新执行，2026-10-18） | 1714项／1713通过／1既有私密ZIP夹具缺失跳过；Android测试源码仅编译、Release Lint为100 Warning／5 Information无Error、Release构建通过；[本轮最终回归](../contracts/checkpoint-regression-2026-10-18.json)，新构建包未安装，原已装包保持 |
| 手机覆盖（复用，2026-10-18） | 用户明确授权后Find N5同签名保数据覆盖；回读同SHA，14089条账单／业务摘要／5项无障碍设置／首装时间和CE／DE数据inode保持，临时APK清理；未自动启动UI。[安装回执](../../verification/shadow-sync-overlay-20261018-work/overlay-receipt.json) |
| 像素／模拟器／实机UI | 新阴影有原生Android图形像素回归；完整页面／实机阴影仍待用户确认。其他旧模拟器证据各自绑定原候选，不合并冒充最新全状态验收 |
| 完整复盘（新执行） | 全量结构／历史范围与关键消费者复核、文档和Skill维护检查；应用门禁复用前述回执，未在复盘阶段重跑。完整范围与限制见机器汇总 |
| 本轮合同审计 | 全量注册／结构、现行领域重点语义及源码消费者核对、工具／链接／锚点／保真验证；[最新审计](../contracts/audit-2026-10-18.md)。没有应用构建、设备或外部服务动作 |
| 真实模型／账号云／远端 | 本轮NOT RUN；历史价格、登录、模型可用性、同步或发布只对原日期／配置成立 |

## 已知缺口与债务

1. 原开关随机关闭触发源UNKNOWN；有界诊断与回调恢复不等于根治。缺日志不能证明未撤权。
2. 饮食新分类尚未命名／实现；69条缺原分类事实保持，不猜恢复。
3. 灵动岛只支持岛面切换，岛外点击收回仍有标准与实现差距；不暗加触摸接管。
4. 最新完整皮肤×页面×字体、物理手势／折叠、长期OEM及真实模型／账号云未全验收。
5. Activity／解析器／裁决／编辑／设置等大文件、schema未导出、Manifest旧说明及发布过滤／强制清理风险仍在；仅在后续触及概念时独立处理。
6. 旧全局UI启发式17/19反映旧HeroCard／painterResource假设；不为凑分回退当前实现，不替代可见状态验证。

## 下一步（需对应任务范围）

- 等用户确认当前阴影／图标与马达体验，异常按准确候选复现。
- 有新故障证据时沿唯一所有者排查，维持主设备隔离和数据门禁。
- 本次发布已完成反向核验；后续仅按新任务范围操作，不自动安装手机或验证真实服务。

本次显示验证限制：独立模拟器保数据重开后am start等待20秒超时，最新分组实际显示未完成验收；没有继续重试或修改无关启动逻辑。

后续文案增量：“导出保存位置”统一改为“导出路径”，菜单、成功提示和目录授权引导同步；目录选择、授权及文件写入逻辑保持。14项相关测试与Debug构建通过，见verification/settings-reorganization-20261019-work/export-path-name-check.json；本次未安装或重开模拟器／手机，原ANR验证限制保持。

饮食图标增量：外卖／零食水果／早中晚餐改为餐袋、双色苹果柑橘、餐盘刀叉，FlatIcon共享生效，分类映射和数据不变。15项相关测试和Debug构建通过，20／24／32像素生产矢量路径预览已核对；该预览不是原生页面截图，本次未操作设备，原ANR及实机视觉缺口保持。779项输入／构建回执见verification/settings-reorganization-20261019-work/food-icons-source-inputs.json及food-icons-check.json；两个新增drawable核心资源后续提交不可遗漏。

一级图标增量：娱乐休闲／通信网络／金融保险已重绘为手柄播放、手机信号、盾牌钱币；15项相关测试及Debug构建通过，20／24／32像素路径预览已核对。782项当前输入与构建回执见verification/settings-reorganization-20261019-work/primary-icons-source-inputs.json及primary-icons-check.json；不改分类身份或记录。未安装设备、原生页面仍待验证。用户后续要求按同一标准检查其余图标，审阅已结束，后续仅按用户截图指定的十项继续调整。

指定图标已完成：休闲玩乐、考试证书、专业资料、红包礼金、聚会、组织会费、社交往来、其他消费、外包收入、零食水果。15项相关测试／Debug构建通过，20／24／32像素生产路径对比预览已核对；118项共享绘制结果中，108项原有未选图案保持，仅新增FREELANCE_INCOME隔离外包收入与通用工具（一级映射和类别名称不变）。791项当前输入、构建及范围回执见verification/settings-reorganization-20261019-work/selected-icons-source-inputs.json、selected-icons-check.json、selected-icons-scope-check.json；九个新增drawable资源后续提交不可遗漏。该预览不是原生页面截图，本次未操作模拟器／手机，既有ANR及实机验证缺口仍保留。

图表配色增量：共享浅／暗调色板从8色扩至16色，消除当前13个内置消费一级分类的循环用色；按用户截图排序，饮食／学习为灰绿／兰紫，通信／其他为青绿／冷灰。现有展示索引赋色、数据、排序和比例保持。容量断言先红后绿，31项相关测试和Debug构建通过，7皮肤编译后调色板均为16种不同颜色；按截图排序的浅／暗配色对照已核对，仅为颜色预览，不是原生页面或色觉障碍验收。791项当前输入及构建回执见verification/settings-reorganization-20261019-work/chart-palette-source-inputs.json、chart-palette-check.json；本次未安装设备，原ANR及实机验证缺口保持。
