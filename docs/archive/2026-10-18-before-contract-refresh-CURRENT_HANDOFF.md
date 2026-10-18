<!-- nanfengji-contract-role: history -->
> 合同复核前历史快照，不是当前指令；最新内容见[当前入口](../CURRENT_HANDOFF.md)。
> 当前任务接续；[合同索引](../contracts/README.md)。

# 当前交接：v1.0.18 首页收紧、设备覆盖已安装待 UI 确认

## 当前已覆盖增量：字体Popup阴影（2026-10-18）

用户随后要求Google账号与同步入口改成上下双箭头传输样式，FlatIcons.ACCOUNT已改用Material Rounded SwapVert，蓝色和同步状态不变；已随下方56dd1565包覆盖。

用户对已装b8c41a73截图反馈阴影生硬并要求范围扩大。已替换FontSizePickerPopup的多层半透明矩形为FontPopupShadow缓存高斯模糊遮罩；缓冲按窗口宽度最多72dp、模糊半径最大36dp，统一16%透明合成，菜单宽度与原入口／选择保持。原生像素回归先红后绿，设置定向回归及Release Kotlin编译通过；完整页面／实机效果尚未验证，现已随下方56dd1565包覆盖。证据见`verification/font-popup-shadow-20261018-work/receipt.json`。新增生产／测试文件已纳入当前776项冻结输入，不能复用旧774项清单宣称新包等价。

## 最新覆盖已完成（2026-10-18，阴影与同步图标）

用户本轮明确要求“覆盖安装”，已将扩大渐隐阴影及SwapVert上下传输图标以同签名、非debuggable Release保数据覆盖到Find N5，版本仍为1.0.18/code20。当前安装包SHA为`56dd156518b3a222bd1c24d0258da86af0e6f5ae448eb219a773c043a1e78d9c`，回读一致；14089条账单及全部业务摘要、5项无障碍设置摘要、首装身份和CE／DE数据inode均保持。临时APK已清理，未自动启动UI。完整门禁1713通过／1既有夹具跳过，Android测试源码仅编译、Release Lint／构建通过；[当前安装回执](../../verification/shadow-sync-overlay-20261018-work/overlay-receipt.json)及同目录776项输入清单冻结当前WORKTREE。不要重建／重签已冻结候选；界面效果待用户确认，GitHub未发布。[先前b8c41a73覆盖](../../verification/ui-overlay-20261018-work/overlay-receipt.json)仅保留为历史证据。

## 2026-10-18 其他会员图标

后续新增消费日历条状图点击／滑动换柱的SNAP震动反馈，同柱连续移动去重，使用当前选择与回调避免长手势捕获旧状态。现已随上方新包覆盖，物理马达体验待验证；证据见`verification/calendar-bar-haptic-20261018-work/receipt.json`。

用户继续要求会员订阅改金黄色、AI改橙色、酷狗与拼多多圆角统一、图表返回加流水同款圆底；FlatIcons统一酷狗／拼多多／知识星球20%圆角，共享categoryAccent及AnalyticsScreen已调整，验证见项目状态。另外已将币种图标统一缩小30%，字体大小三档增加图标示意，并扩大Popup自然渐隐阴影。现已随上方新包覆盖，尚未发布。

后续用户要求按圆形VIP参考图将字样改为金黄色；共享FlatIcons已完成这一局部替换，验证范围见[项目状态](../PROJECT_STATUS.md)。新图标已随上方新包覆盖，尚未发布；下方较早历史APK不含新图标。当前输入已冻结，保留已有首页改动。

## 2026-10-18 首页日历年月格留白

用户反馈日历年月格模式仍有大量留白。已修正共享首页布局：按当前周期实际行数计算日历卡高度，趋势卡标题区改为自然高度并由曲线填满剩余等高区域；10 月 5 行、3 月 6 行及月视图 4 列已有定向测试。候选包为 `20261018_南枫记-Android_v1.0.18_兼容更新版.apk`，SHA-256 `b91b3f0d75ae59d013cbcb374172db1a59627a9b067cfcf12ae769e8064a2c7c`，版本 1.0.18/code20，兼容更新证书 `0f89bc92…fdf3`，非 debuggable；`assembleRelease` 与 Release Lint 通过。已在 Find N5（PKH120，Android 16）执行 `pm install -r --user 0`，回读安装包 SHA 一致，首装时间与数据目录 inode 未变，临时 APK 已清理；真实 UI 效果仍待用户确认。[证据](../contracts/home-card-whitespace-2026-10-18.json)。

## 用户目标与当前状态

原目标“打包上传GitHub”仍未完成；用户随后要求去掉消费日历／本月趋势底部大部分留白，两张卡片等高、不拉伸图表。代码已实现并完成本地门禁，但最终原生运行验收出现ANR；不得声明UI验收／发布完成。上次本地代码checkpoint为a3d4710，文档回执a2f4637；本轮修改尚未提交。

## 本次手机覆盖（已完成）

用户在上述ANR披露后明确要求覆盖安装，已保数据更新手机到1.0.18／code20。签名、非debuggable与版本核对通过；实际安装包回读SHA为a85308702349d83a9a2be1ef55498a1d85a25356bfd2b963300efc5c38581ad2。14089条账单、5组业务摘要、5项无障碍设置、首装身份及数据inode均保持，唯一临时APK已删除。[证据](../contracts/home-card-height-overlay-2026-10-17.json)。没有自动UI、触发采集、手动模型调用或设置写入；自动后台网络未评估。原模拟器ANR及当前真机UI仍待确认，不能因覆盖成功关闭缺口。

## 已做修改与证据

- 本地版本1.0.18／code20、schema33。HomeChartLayout按当前柱状图／日历格分配共同高度，不为柱图预留六行日历；图表自然高度保持。SpendingCalendarCard在共享布局下移除旧26dp日期轴补偿，避免挤掉日期刻度；UI合同已更新。
- 两轮本地完整门禁通过：1711项，1710通过／1既有私密ZIP夹具缺失跳过；Android测试源码仅编译，Release Lint／构建通过。源输入见[当前清单](../releases/v1.0.18-source-inputs.json)。
- 最终冻结APK为verification/home-card-release-20261017-work/Nanfengji-v1.0.18.apk，SHA256 a85308702349d83a9a2be1ef55498a1d85a25356bfd2b963300efc5c38581ad2，120459795字节，非debuggable；证书沿用已核验历史兼容身份。此前任务模拟器已安装并回读同SHA；本次后续用户授权的手机覆盖另见上节。
- 初版收紧后底部留白明显减少，但左日期被旧补偿挤压；该问题已在最终代码修正。最终截图final-home-wide.png含ANR对话框，是无效验收图，禁止用于README或宣称通过。原图／联系表／ANR trace均保留。
- SwiftShader任务AVD曾发生启动及输入ANR；trace包含主线程渲染等待和较长调度等待，原原因未确认。切换host GPU后该任务模拟器已经退出；精确清理记录见本轮avd-cleanup.json。不要把环境假设当产品根因，也不要重启其他任务的模拟器。

## GitHub与后续动作

GitHub最新正式版本仍v1.0.17，main为ccf533c3e032c6c90f7c16ce53d200b6464a0bda。只读查询及克隆已完成，未push／创建PR／合并／上传／发布。独立克隆在/tmp/nanfengji-release-20261017-01a148c9，原始证据在verification/home-card-release-20261017-work。首次gh clone TLS超时，后续HTTP/1.1 git clone成功。源码候选1185项、远端无额外文件；尚未复制候选。111个文档带机器路径，发布快照需脱敏且不得改774项应用输入。

接续先确认最终APK可正常运行并核对两张卡片、日期和底部间距；必要时只在新的任务自建AVD复查ANR。随后更新当前真实README截图（不得使用ANR帧或旧图冒充v1.0.18），补版本验收／合同路由，显式本地提交；独立仓库源输入等价→PR→main→正式v1.0.18 Release→下载回读。不要重复构建已经冻结的包，若改代码则重新冻结、安装及核验。本次已授权的同包手机覆盖已完成，不自动启动UI；永久禁止connected*AndroidTest，不调用真实模型／账号／云。
