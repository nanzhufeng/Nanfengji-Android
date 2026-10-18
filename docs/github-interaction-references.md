<!-- nanfengji-contract-role: history -->
> 历史研究／验收：本文只代表原记录日期，旧“当前”、颜色值和候选计划不覆盖现行实现；[合同索引](contracts/README.md)。
> 当前规则读[所属领域](dynamic-island-feedback.md)，本轮不改写原历史证据。

# GitHub 交互参考与南枫记适配清单

检索日期：2026-09-18。用户要求优先寻找现成灵动岛效果，并同时寻找记账软件中值得复用的交互。本表依据项目 README、许可证和定向源码检查；没有把上游 App 的宣传或源码审阅写成实际试玩结果。

## 当前采用

- [Islet](https://github.com/dylanneve1/islet)，Apache-2.0，固定 revision `0fb3bef2e36aa2d74ccb211c982f8dc2060f182a`。复用 `Island.kt` 的黑色岛体、宽高/圆角伸缩及内容过渡，`CutoutGeometry.kt` 的开孔定位，`ComposeOverlayOwner.kt` 的独立窗口生命周期。
- 南枫记适配：兼容项目当前 Compose 与 Android 10；只消费本应用状态；Android 12+ 从真实 cutout path 测量摄像头，避免把整块状态栏避让区误当镜头；采集状态始终保持状态栏小岛，待核对直接点击进入人工操作；其他长说明展开时给镜头留空。上游的通知接管、媒体控制、常驻服务和更新器不接入。
- 上游项目较新，不作为“成熟免验收组件”承诺。源码许可与修改说明随 APK 打包在 `assets/licenses/`；实际验证单列在 [动态提示实施记录](dynamic-island-feedback.md)。

## 记账交互候选

| 项目 | 已核实的效果 | 南枫记适配建议 | 取舍 |
| --- | --- | --- | --- |
| [Expense Manager](https://github.com/nkuppan/expensemanager) | Kotlin/Compose；流水侧滑露出操作、弹簧回弹、操作区渐显；筛选标签与选中切换 | 优先优化已有复制/退款/删除侧滑：拖动直接跟手，松手才回弹；取消手势回到稳定位置，沿用当前确认流程 | Apache-2.0，可定向移植；不引入另一套导航或新常驻按钮 |
| [Cashew](https://github.com/jameskokoska/Cashew) | 长按与滑动连续选择、批量操作；变更记录提示定位；数字与触觉反馈可关闭 | 后续先做新增/复制后的短暂标记与原位定位，再评估批量选择；大列表不整页重播入场动画 | Flutter，与本项目技术栈不同；GPL-3.0，本轮仅作为交互参考，未复制源码 |
| [Ivy Wallet](https://github.com/Ivy-Apps/ivy-wallet) | Kotlin/Compose 记账流程、金额计算输入、分类/账户选择；项目明确已停止维护 | 参考金额输入与字段选择的连续操作，保留南枫记已有金额规则所有者 | GPL-3.0 且已归档；不作为新运行依赖 |

## 与现状的具体差异

南枫记 `ui/capture/ExpenseCard.kt` 已有侧滑菜单和拖动阈值，但松手直接把位移跳到全开/全闭，没有回弹动画，也没有单独的取消手势处理。因此最小后续增量是改善现有动作的手感，不是新增侧滑功能。

Expense Manager 定向审阅：`feature/transaction/.../list/TransactionItem.kt`，revision `a5f630bfb08a1f3072a6db0c7088aa09d03bc7dd`。上游用 `animateFloatAsState`、spring 与 revealFraction；移植时应避免拖动过程也追赶弹簧造成手指与卡片脱节。

建议顺序：①现有侧滑跟手/回弹/取消；②筛选选中块连续移动并保留列表位置；③新增或复制后的原位反馈；④有明确需求再引入批量选择。金额录入过程中不滚动播放虚假的中间数字，视觉动效不触发删除、退款或写账。

## 未采用的灵动岛候选

- Sileo Android、JetIsland：本次仓库元数据未提供明确许可证，未复制源码。
- Expressive Cutout、SmartIsland：完整通知接管应用，GPL-3.0；本轮没有引入。
- Smart Edge、NothingLand：MIT，但已归档；旧实现逐帧改变 WindowManager 布局，未整体引入旧服务架构。

除当前灵动岛外，其余记账交互保留为可审阅候选，尚未修改业务页面或增加按钮。后续实施按一项效果一个验收增量推进。
