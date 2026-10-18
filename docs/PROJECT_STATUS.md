<!-- nanfengji-contract-role: state -->
> 当前能力与验证快照；历史过程见[归档](archive/2026-10-18-before-contract-refresh-PROJECT_STATUS.md)，规则见[合同索引](contracts/README.md)。

# Project Status

## 当前基线（2026-10-18，Asia/Shanghai）

- 产品：南枫记Android，App目录ExpenseCaptureSystem；Git根为父目录software-dev，与独立GitHub仓库历史不同。
- Code baseline：应用代码checkpoint `652926d301e5ff7b7229332c164f341d96bef9c8`，分支`fix/screenshot-cold-start-audit`；776项应用输入已与该COMMIT的Git索引逐项核验；后续文档回执提交不改应用输入。
- 当前配置：1.0.18／code20，Room schema33；配置／迁移链由源码持有。[App构建](../app/build.gradle.kts)、[数据库](../app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt)。
- 当前冻结输入：776项，[已纳入Git的逐文件清单](contracts/checkpoint-source-inputs-2026-10-18.json)。本轮合同／checkpoint前后逐项一致；旧774项清单只属于原候选。
- 已安装候选：SHA-256 `56dd156518b3a222bd1c24d0258da86af0e6f5ae448eb219a773c043a1e78d9c`，非debuggable Release，沿用现装历史兼容证书；不能称为独立生产签名身份。[冻结元数据](../verification/shadow-sync-overlay-20261018-work/frozen-apk.json)。
- 同步：独立GitHub源码PR #27已合入main，v1.0.18正式Release／latest及标签已核验；发布源码提交`7e5fa3b2f14858e40571ca46330ece7764ba21c5`。本地父仓库分支仍无upstream，不推送该历史；发布回执文档后续单独固化，不改变应用输入。

## 本轮完整复盘与已完成checkpoint

代码13文件增量与最终回归已先后提交为`652926d`／`0489880`，新增阴影所有者及原生像素回归入库，776项索引字节与冻结清单一致。[增量正式审计](contracts/checkpoint-experience-audit-2026-10-18.md)已完成。

本次随后完整复盘：盘点1,204个文件，扫描1,125个第一方文本，核对当前分支244条／全部本地可达引用245条项目提交范围；私密配置仅统计元数据。已更新[完整开发档案](南枫记完整开发档案.md)、长期AGENTS、五类项目Skill及[迁移经验](可迁移开发经验.md)，旧档案归档。范围／检查／未确认项见[机器汇总](../verification/project-retrospective-20261018-work/retrospective-summary.json)。复盘阶段的文档整理已完成，随后纳入本次发布候选；应用输入保持776项不变。复盘阶段没有新构建、设备或远端动作，后续发布按下面单独记录。

## GitHub v1.0.18发布交付

[源码PR #27](https://github.com/nanzhufeng/Nanfengji-Android/pull/27)已合并，[v1.0.18](https://github.com/nanzhufeng/Nanfengji-Android/releases/tag/v1.0.18)已正式发布并核验为latest。源码1200个文件、776项应用输入与4张README图逐项匹配；APK复用56dd1565原字节，下载大小／SHA／server digest一致，仅保留目标APK附件。30个临时传输块、helper分支及本次独立模拟器已清理。[发布回执](releases/v1.0.18-publication.json)、[验证边界](releases/v1.0.18-verification.json)。

本次独立可见模拟器经真实CSV入口导入3条合成账本，四页总额46.80元一致，字体弹窗图示和渐隐阴影已可见核对。主设备、物理触觉、真实模型／账号云本轮NOT RUN；原自动门禁按日期／候选复用，没有重建或重签。兼容证书与独立生产签名继续分开披露。

## 当前能力与唯一正文

本地账本、手工／主动窗口采集／手动图片与表格／复核／分类／查询图表／订阅／导出备份及可选账号云已有实现；通知只保留兼容解析，Release未注册实时监听器。准确业务与代码所有者见[14领域合同](contracts/README.md)及[架构地图](architecture-governance.md)。

最近已安装界面增量包括共享日历容量与固定曲线绘图区、会员金色／AI橙色／VIP徽标、方形品牌统一圆角、图表圆底返回、币种图标70%缩放、字体大小图示和扩大渐隐阴影、同步上下传输图标及日历柱图换柱触觉。规则由[UI合同](development-reference/02-ui-design-reference.md)持有；安装不代表这些状态均已实机验收。

旧相册监听、原图自动清理、自动备注整理、功能审阅及Shizuku实验维持退役，不因旧文档或测试复活。

## 验证分层

| 层级 | 最近适用证据与限制 |
| --- | --- |
| 应用本地门禁（新执行，2026-10-18） | 1714项／1713通过／1既有私密ZIP夹具缺失跳过；Android测试源码仅编译、Release Lint为100 Warning／5 Information无Error、Release构建通过；[本轮最终回归](contracts/checkpoint-regression-2026-10-18.json)，新构建包未安装，原已装包保持 |
| 手机覆盖（复用，2026-10-18） | 用户明确授权后Find N5同签名保数据覆盖；回读同SHA，14089条账单／业务摘要／5项无障碍设置／首装时间和CE／DE数据inode保持，临时APK清理；未自动启动UI。[安装回执](../verification/shadow-sync-overlay-20261018-work/overlay-receipt.json) |
| 像素／模拟器／实机UI | 新阴影有原生Android图形像素回归；完整页面／实机阴影仍待用户确认。其他旧模拟器证据各自绑定原候选，不合并冒充最新全状态验收 |
| 完整复盘（新执行） | 全量结构／历史范围与关键消费者复核、文档和Skill维护检查；应用门禁复用前述回执，未在复盘阶段重跑。完整范围与限制见机器汇总 |
| 本轮合同审计 | 全量注册／结构、现行领域重点语义及源码消费者核对、工具／链接／锚点／保真验证；[最新审计](contracts/audit-2026-10-18.md)。没有应用构建、设备或外部服务动作 |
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
