<!-- nanfengji-contract-role: history -->
> 合同复核前历史快照，不是当前指令；最新内容见[当前入口](../PROJECT_STATUS.md)。
> 当前能力与验证快照；历史状态不在此滚动叠加；[合同索引](../contracts/README.md)。

# Project Status

## 当前增量：字体Popup阴影再优化（2026-10-18，已覆盖安装）

另将Google账号与同步入口共享ACCOUNT图标由CloudSync换为蓝色SwapVert上下双箭头；已随下方新包覆盖，定向验证见`verification/settings-sync-icon-20261018-work/receipt.json`。

用户实机截图反馈原阴影方框感重，并要求扩大范围。旧多层低透明矩形绘制在像素回归中无法维持外圈渐隐；现改为缓存软件高斯模糊遮罩、统一16%透明度合成，四周透明缓冲最大72dp，窄屏按窗口宽度收敛。新增原生Android图形像素回归，检查四侧渐隐、远端余量与透明边缘，旧实现红灯／新实现绿灯；设置回归与Release Kotlin编译通过。证据见`verification/font-popup-shadow-20261018-work/receipt.json`。当前WORKTREE增量已冻结776项输入并覆盖到下方56dd1565包；未做完整页面／真机视觉验收。

## 最新设备覆盖（2026-10-18，渐隐阴影与同步传输图标）

- 用户本轮明确授权覆盖安装已完成：Find N5／用户0，1.0.18/code20，非debuggable Release，沿用现装兼容更新证书；未卸载／清数据／换签名／自动启动UI。
- 当前手机实际APK SHA-256：`56dd156518b3a222bd1c24d0258da86af0e6f5ae448eb219a773c043a1e78d9c`，回读与本地冻结候选一致。776项当前WORKTREE输入见`verification/shadow-sync-overlay-20261018-work/source-inputs.json`；新阴影渲染器已核对存在于DEX中。
- 本轮完整门禁1714项／1713通过／1既有私密夹具缺失跳过；Android测试源码仅编译、Release Lint（100 Warning／5 Information，无Error）及Release构建通过，未运行connected测试。
- 覆盖前后14089条账单、全部业务组摘要、5项无障碍设置摘要、首装时间和CE／DE数据inode一致，临时APK已清理。阴影与图标实际界面待用户确认，未发布GitHub。[当前安装回执](../../verification/shadow-sync-overlay-20261018-work/overlay-receipt.json)。
- 先前b8c41a73包及774输入保留为[前次覆盖证据](../../verification/ui-overlay-20261018-work/overlay-receipt.json)，不再代表手机最新包。

## 2026-10-18 其他会员图标增量

- 后续视觉调整：会员订阅皇冠／共享分类强调色改金黄色、AI图标／强调文字改橙色、酷狗／拼多多／知识星球的方形底素材统一20%圆角，图表返回复用流水圆底；同属本地WORKTREE，现已随上方新包保数据覆盖，尚未发布。另将人民币／美元／港币图标统一缩小30%；字体大小三档增加图标示意，Popup四周阴影扩大为36dp渐隐／44dp缓冲。本轮新执行26项相关测试通过，Release Kotlin编译通过；原生UI／真机未验证。本轮最终验证记录在`verification/ui-refinements-20261018-work/receipt.json`。
- WORKTREE：共享FlatIcons中的“其他会员”已按用户参考图替换为深色圆底、金黄色VIP字样；几何与配色见[UI合同](../development-reference/02-ui-design-reference.md)。本次5项分类图标／展示测试及Release Kotlin编译通过，证据在`verification/member-vip-20261018-work/receipt.json`。原生UI／真机效果未验收，已随上方新包覆盖但未发布；本次源码变化不属于下文历史冻结APK，旧输入摘要不能代表当前工作树。

## 2026-10-18 消费日历条状图震动

共享图表手势已接入SNAP反馈，仅切换选中柱时触发，持续在同柱移动不重复震动；尊重系统触摸反馈设置。本轮28项日历数据／格式及触觉策略相关测试与Release Kotlin编译通过，见`verification/calendar-bar-haptic-20261018-work/receipt.json`；滑动UI与物理马达未验证，已随上方新包覆盖但未发布。验证范围为当前WORKTREE。

## 当前基线（2026-10-17，Asia/Shanghai）

### 2026-10-18 首页卡片候选

- 首页并排卡片已按当前日历周期实际行数分配共享高度；趋势标题不再强制占用日历控制区高度，曲线使用剩余空间。定向日历行/列测试与 Release 构建通过。
- 2026-10-18 APK：`app/build/outputs/apk/nanfeng/20261018_南枫记-Android_v1.0.18_兼容更新版.apk`，SHA-256 `b91b3f0d75ae59d013cbcb374172db1a59627a9b067cfcf12ae769e8064a2c7c`，1.0.18/code20，兼容证书 `0f89bc92…fdf3`。已在 Find N5 保数据覆盖，回读同 SHA；首装时间与数据 inode 未变，真实 UI 仍待确认。

- 产品：南枫记Android，App目录ExpenseCaptureSystem；Git根是父目录software-dev，独立GitHub仓库历史不能直接混推。
- Code baseline：代码checkpoint为`a3d471092fbab0a2ccb1d3becce0b5223d58380d`，分支`fix/screenshot-cold-start-audit`；349个项目文件已本地提交，60个此前未跟踪核心输入入库，774项提交内容核验一致。构建时HEAD仍为be25b10，后续文档回执提交不改应用输入；详见[checkpoint记录](../contracts/checkpoint-regression-2026-10-17.json)。
- 版本：当前WORKTREE及手机为1.0.18／code20，先前本地checkpoint为1.0.17／code19；AppDatabase当前schema33，迁移链由源码持有，32→33仅增加非唯一dedupGroupId索引，不能直接回装schema32包。
- 当前WORKTREE输入为774项[1.0.18冻结摘要](../releases/v1.0.18-source-inputs.json)，与候选包冻结后输入核对一致；已安装APK SHA-256为`a85308702349d83a9a2be1ef55498a1d85a25356bfd2b963300efc5c38581ad2`。先前checkpoint和14e输入保留为历史证据，不能混作本次候选。
- 最近手机安装：用户在得知模拟器ANR未闭环后明确要求“覆盖安装”，已将同签名、非debuggable 1.0.18保数据覆盖并回读同SHA；14089条账单、5组业务摘要、5项无障碍设置及首装时间／数据inode保持，临时APK已清理，未自动启动UI。[本次安装证据](../contracts/home-card-height-overlay-2026-10-17.json)；[先前14e安装](../contracts/ledger-joined-overlay-2026-10-17.json)保留历史。安装成功不代表ANR修复或真实UI验收。
- 同步：本轮建立项目本地checkpoint；远端未查询／推送／合并／发布，不能以本地提交或已安装包声称GitHub已同步。父仓库其他改动保留不纳入本次提交。

## 待发布增量（2026-10-17，已覆盖安装，发布未完成）

本地源码已升至1.0.18／code20，首页并排卡片底部收紧及日期轴补偿已修改，完整本地门禁1710通过／1跳过。最终APK为a8530870，模拟器及本次授权手机覆盖均回读一致；模拟器最终运行曾遇ANR，根因及真实UI效果仍未确认。尚未提交本轮增量，也未push、PR或Release；GitHub仍为v1.0.17。详见[当前交接](../CURRENT_HANDOFF.md)。上文checkpoint与已安装14e是先前已完成事实，不代表本次发布完成。

## 当前能力与唯一正文

- 手工、主动系统快捷窗口采集、手动图片／CSV／XLSX、复核、通知兼容解析（Release未注册实时监听器）、定期扣款、查询／图表、导出及备份已有实现；账号／云按实际配置开放。准确行为由[14个权威领域](../contracts/README.md)及[代码所有权](../architecture-governance.md)维护，不在状态页重建规则。
- 当前窗口采集已接模型和写账；旧相册监听、UsageEvents准入、OCR预筛、自动删原图、自动备注整理、功能审阅及Shizuku路线不再是当前功能。
- 最近界面增量：居中导航标题／单折角返回／图标化顶部动作、首页品牌区例外；分类名称／顺序／图标共用投影；流水时间摘要连接明细、缩小展开控件、圆形返回搜索；外屏趋势加高、内屏自然等高；导出二级页、无压暗的字体Popup四周阴影、三模型浅底黑字及会员皇冠／星徽卡。[分阶段证据](../contracts/ledger-joined-ui-review-2026-10-17.json)。
- 近期性能／数据增量：后台草稿串行、可见页面读取、头图缓存、分类批次快照与去重索引已实现；仅据各自报告说明验证边界，不承诺所有OEM／手势／慢请求都已修复。

## 验证分层

| 范围 | 最近证据与限制 |
|---|---|
| 当前最终回归 | 新执行1711项：1710通过／1既有私密ZIP夹具跳过，294套件；Android测试源码仅编译、Release Lint／构建通过（Lint有100 Warning／5 Information、无Error）。首轮文档合同测试1失败，修正临时阶段断言后定向及全量通过，原失败保留；见checkpoint记录 |
| 模拟器 | 原布局／120行合成CSV导出在42333192验证；最终仅3输入变化，其余771同字节，14e字体、模型、会员与流水／趋势／导出定向复核通过。均保留原候选ID；任务AVD已精确停止／删除 |
| 手机安装 | 14e54888同签名保数据覆盖与回读通过，见上方安装证据；没有自动UI、真实模型或物理手势验收 |
| 原关闭事件 | 现场授权／服务恢复后正常；最多64条诊断已加入。原10:35失效前日志不足，触发源UNKNOWN，不能把诊断完善或监听重试当彻底修复 |
| 合同审计 | 全量注册文档／结构化证据盘点、14领域及已登记所有者文件路由复查；合同工具、全量本地链接／锚点及774输入保真检查见[审计记录](../contracts/audit-2026-10-17.md)。无应用行为变更 |
| 本轮完整复盘 | 盘点1,127个第一方文本；当前分支240／全部本地引用241条项目提交，按组成根／所有者重点复查。档案、长期AGENTS和五类Skill整理，旧稿保留；文档及输入检查见[复盘验收](../../verification/project-retrospective-20261017-work/retrospective-summary.json)。未重跑应用门禁／设备／服务 |
| 真实外部服务／远端 | 沿用各历史报告的时间与对象，本轮NOT RUN；未重验价格、账号、云冲突或模型可用性 |

## 已知缺口与技术债

1. 原开关随机关闭仍待覆盖故障前后的诊断证据；禁止因缺记录反推未撤权或擅自补授权。
2. 饮食新增二级分类尚未命名／实现；分类事故69条缺原值事实保留，不猜改。
3. 灵动岛目前点岛面收回，通用标准要求的岛外点击收回尚缺窗口实现；此次不补功能、不改触摸接管。
4. 物理折叠／长期OEM、完整皮肤×页面×字体矩阵、真实账号云与当前模型服务并未由本轮合同审计验收。
5. MainActivity、图片解析器、订单裁决、编辑和设置等大文件仍存在，后续按实际触及的概念增量拆职责，不进行无需求全面重构。
6. 全局旧UI基线脚本对旧HeroCard／painterResource假设过时；17/19启发式结果已解释，不为凑19/19回退当前品牌区／缓存实现，亦不替代真实视觉测试。

## 下一步与维护边界

- 完整复盘已完成，本轮仅补[checkpoint增量审计](../contracts/checkpoint-experience-audit-2026-10-17.md)、最终回归及Git跟踪／提交；不重做既有沉淀。签名示例、Manifest旧文案、Room schema导出和其他已知债务未顺带修功能。
- 后续如复现开关失效，优先读取已授权诊断并核对原事件，禁止在主设备用uiautomator或connected测试接管服务。
- 新功能、食品分类命名、岛外收回、代码拆分、真机UI或发布分别按用户后续目标推进；本轮不自动扩张。

## 历史入口

复查前全部状态与各阶段证据在[原状态快照](../archive/2026-10-17-before-contract-refresh-PROJECT_STATUS.md)完整保留。[开发档案](../南枫记完整开发档案.md)已更新为当前事实与历史分层的参考入口；[决策日志](../decision-log.md)、[Design QA](../../design-qa.md)仍是历史，不刷新其验证日期或授权。
