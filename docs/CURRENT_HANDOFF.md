<!-- nanfengji-contract-role: state -->
> 当前接续；长期规则见[AGENTS](../AGENTS.md)，唯一正文见[合同索引](contracts/README.md)，版本／验证见[状态](PROJECT_STATUS.md)。

# Current Handoff

## 当前完成：v1.0.21正式发布

用户2026-10-29明确要求打包上传GitHub。当前发布候选为1.0.21/code23，SHA `573537efa8cc79a0b10692651e6df62d0a97cc3065d5a3f201d1ce33dc2eed02`，828输入与完整1810项门禁通过；源码由独立GitHub main构建发布快照，不推共享父仓库历史。已核验冻结包并以3条合成数据生成当前炭黑截图，PR33已合入main，正式Release已发布；唯一APK完整远端下载回读通过，临时片段与上传辅助分支已清理。发布链接与传输边界见[发布回执](releases/v1.0.21-publication.json)。未覆盖主手机，不重建／重签冻结包。状态与证据见[项目状态](PROJECT_STATUS.md)和[发布验证](releases/v1.0.21-verification.json)。

## 当前完成：中性炭黑色相

2026-10-28用户反馈暗色偏蓝后，按参考图将暗色承载面改为中性炭黑／灰，强调改暖杏；保留明暗层级、品牌及业务语义色。仅AppSkin暗色配方变化，828输入、1810测试（1809通过、1既有跳过）、Android测试源码仅编译、Release构建／Lint／兼容验签通过；导出及原生弹窗组件渲染复核通过，未新增模拟器或主设备UI验收。最终SHA `11588c6044c35be9769b2c9c552922f32e1f5bf5ea34d964d8737225698438c3`，沿用同一暗色任务当前覆盖授权，已于2026-10-28T19:31:14.450503+08:00保数据覆盖Find N5。14116笔及全部已审计业务摘要、数据身份和5项无障碍设置保持，8项核对通过，临时APK已清理；采集授权／手势保持，服务绑定未显示（安装前后相同）。[色相修正回执](../verification/dark-neutral-hue-20261028-work/verification.json)／[安装回执](../verification/dark-neutral-hue-20261028-work/phone/overlay-receipt.json)。

当前任务收口；未提交／推送／发布。后续按用户新反馈推进，不重复安装前轮蓝灰候选。

## 前轮：暗色层级与可读性

用户先要求修复导出白卡／深底黑字及原生验证白弹窗，后明确扩大为整体暗色模块识别。共享令牌、首页适配、Material容器层级、导出及原生验证已改；浅色配方、布局／入口／账本／采集规则保留。828输入完整1810项（1809通过、1既有跳过），Android测试源码仅编译、Debug／Release／Lint／历史兼容验签通过；[本轮回执](../verification/dark-skin-polish-20261028-work/verification.json)。候选Release `7357045e69fb7036421d4bd2722f0fa3507e43dfc046976982f1ae46a4570b21`，用户本轮明确要求覆盖安装后，已保数据覆盖Find N5；14116笔及全部已审计业务摘要、数据身份和5项无障碍设置保持，8项核对通过，临时APK清理。

独立模拟器已保数据覆盖最终Release，12笔合成账单的前后元数据一致。最终首页／导出页面已目视核对，白卡／黑字修复及模块层级可见；有效帧为`emulator-final/awake.png`和`export-awake.png`。此前熄屏黑帧、设置切换过渡帧及旧基线一次冷启动ANR不纳入视觉通过。原生验证由Robolectric真实原生控件绘制、标题居中及回调检查提供证据；未验证真实OTP／系统认证、全页面／大字体／折叠矩阵。

代码与本地验证收口，未提交／推送／发布。最终包为`verification/dark-skin-polish-20261028-work/Nanfengji-dark-hierarchy-final-release.apk`；主手机已按本轮明确授权保数据覆盖，安装回读及数据核对见[安装回执](../verification/dark-skin-polish-20261028-work/phone/overlay-receipt.json)。未自动启动UI或触发采集。所有前轮源文件在UI范围以外保持原输入，不重做采集业务或真实模型。独立AVD清理结果见本轮回执。

## 上轮已完成：采集来源区分

2026-10-28，用户确认保留具体平台，新增独立“一键采集”，手动导图仍为“图片导入”；随后明确授权本次主手机保数据安装与历史来源核对。最终候选`3110079fa7008eca1528a90f9a91a4ddb3b6513fa43597c102cf124db29dbbe4`，825输入、1806通过／1既有跳过，Release／Lint／兼容验签通过。已覆盖Find N5并回读：14116笔保持，15笔来源修正，除对应更新时间外所有账单字段逐笔保持，17项核对通过，已检查无障碍设置不变，临时APK清理。[状态](PROJECT_STATUS.md)／[回执](../verification/capture-source-separation-20261028-work/verification.json)／[真实安装核对](../verification/capture-source-separation-20261028-work/phone/overlay-receipt.json)。原97354候选因补充私有审计已被替代，保持原字节，不再安装。

本轮已收口，不重复安装或触发真实模型。207笔人工修改／待恢复学习的图片来源记录保留，不能都称作采集账单；最近20项中的2个IMAGE结果均为重复关联旧账，不能推断原始入口。采集来源修正私有COMMITTED回执与安装前后摘要匹配，所有其他账单字段的摘要一致；不把该证据当新手势／UI业务验收。代码LOCAL ONLY，未提交／推送／发布。新来源值旧版本可能无法识别，不能用旧APK直接降级充当数据回滚。下一条安全操作为只读查看本轮回执；后续按新任务授权推进。

## 本轮checkpoint

2026-10-25，按用户要求固化当前代码与文档，并跳过已完成工作。代码checkpoint `d2a94bcb179796e954a5946e264942f956d231d1`：35项路径，其中10项新增源码／资源／测试；823项提交输入逐字节匹配今天已完成的最终应用回归。随后独立文档checkpoint纳入已有合同整理、开发档案和本次回执。记录见[增量固化](contracts/checkpoint-experience-audit-2026-10-25.md)及[回归回执](contracts/checkpoint-regression-2026-10-25.json)。

完整1802项回归（1801通过、1既有跳过）、Android测试源码编译、Release Lint／构建／兼容验签复用原13:02回执；未重建、重签或覆盖安装。新执行Git覆盖及提交内容核验、维护工具测试、全量注册／链接／锚点和输入保真。前轮9类合同冲突审计已完成，不重做。所有提交仅本地，未推送或发布，其他项目修改保持。

## 后续边界

- 当前源码与已发布v1.0.20不是同一输入；不覆盖旧标签／资产，不以版本号相同推定APK一致。原已验冻结包保持原字节。
- 12平台用户实测、去哪儿／携程仅代码与本地回归的验收边界保持，用户已明确免除两平台逐项手测；不再重复催验。
- 功能审阅已删除，不由模板重新加入；日历底部确认、饼图13项图例等用户决定只读现行合同。
- 原ANR、学习PARTIAL、历史解绑上游调用者及长期OEM、全视觉／真实云等未知仍见[Verification Gaps](PROJECT_STATUS.md#verification-gaps)，不因checkpoint关闭。

后续只按新任务推进；发布需独立Git根、源码快照及新版本边界，设备／外部服务仍按对应任务授权。历史采集与合同整理过程保留在[原交接](archive/2026-10-25-before-contract-unification-CURRENT_HANDOFF.md)及[合同审计](contracts/audit-2026-10-25.md)。
