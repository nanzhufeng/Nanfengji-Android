<!-- nanfengji-contract-role: history -->
> 2026-10-19整理前的历史快照；不是当前状态或执行授权。原字节摘要见本轮审计。
> 当前领域合同：适用范围以合同索引为准；[合同索引](../contracts/README.md)。

# 消费分类体系

更新时间：2026-10-19（编辑选择与保存一致性修复，不迁移既有账本）

> ## 当前代码与已确认需求的冲突（优先）
>
> 南烛枫已确认：买菜、包装食品和偏原材料、需要制作的食品不应强行归“零食水果”或“外卖”，需要新增一个饮食二级分类。当前 `CategoryCatalog.expenseL2Options` 尚未包含该项；因此下方列表是**当前代码事实**，不是该需求已完成的证明。该项是未实现需求，不绑定某次截图排错阶段；后续先共同确认名称和商品边界，再按独立功能增量补迁移、分类器和回归。

## 1. 当前状态

分类不是草图，已经落地到代码和数据库。

分类仓库的共享展示投影将“其他”固定放在一级分类列表最后，其余项保留持久排序；管理分类、记一笔及图表批量分类共用此顺序，不各自重排，不改数据库排序或已有流水分类。选择器内容底部保留 36dp 留白，并沿用宿主导航栏安全区。一级名称直接使用当前目录的完整名称，取消入口私有缩写；一级图标按稳定分类身份、二级图标按一级身份与完整二级名称经 CategoryIconCatalog 精确映射，再由 CategoryPresentation 统一投影，管理与选择使用同一映射。打开的记账草稿保存所选二级稳定 key，目录改名后按 key 更新显示与保存名称；缺失或停用身份不猜选同名项。历史引用的持久改名继续由分类仓库负责。

编辑页的分类名称与稳定key由同一次显式选择同步更新；key的状态容器按草稿身份保存，不以当前分类名称或一级分类重建，避免保存回调继续读取旧容器。保存与展示按最新目录解析所选身份，目录改名和旧名称被另一分类复用时仍跟随原key；目录未加载时维持原有名称回退。验收须覆盖真实选择器点击→保存提交→Room回读→重新打开，而不是仅验证分类名称辅助函数或数据库写入服务。回归由[编辑分类交互测试](../../app/src/test/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditCategoryInteractionTest.kt)持有，运行于本地Robolectric／Compose，不使用设备仪器测试。

收入二级分类与支出分类草稿分别保存，切换收支类型及恢复页面时保留各自选择，不能把收入名称写成支出二级分类。目录未加载时的内置选项使用ManagedCategoryEntity.defaultL2Key与CategoryCatalog.builtInStorageIndex生成正式身份，不用展示序号造临时key；目录加载后仍按同一身份跟随改名。提交前检查已知key是否仍启用，失效时留在草稿并要求明确重选，不按同名新项替代；新建时不可用的初始分类也不能写入。历史原分类的保留边界见下方维护原则。

关键文件：

- `app/src/main/java/com/nanzhufeng/expensecapture/domain/model/L1Category.kt`
- `app/src/main/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalog.kt`
- `app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseEntity.kt`
- `app/src/main/java/com/nanzhufeng/expensecapture/data/db/ManagedCategoryEntity.kt`
- `app/src/main/java/com/nanzhufeng/expensecapture/data/db/CategoryDao.kt`
- `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/CategoryRepositoryImpl.kt`
- `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/CategoryManagerScreen.kt`

## 2. L1 生活行为分类

当前 L1：

- 饮食消费
- 出行交通
- 居住生活
- 购物消费
- 会员订阅
- 娱乐休闲
- 学习成长
- 人情社交
- 医疗健康
- 通信网络
- 捐赠支出
- 金融保险
- 收入
- 其他

说明：

- L1 是生活行为分类，不是交易对象分类、平台分类、账户分类。
- 一级分类使用稳定字符串标识；内建标识保留原枚举名称，自定义标识使用 UUID。改名只修改管理分类的名称，已有流水关联保持不变。收入仍独立于支出分类。
- “其他”用于无法判断或暂未细分的消费，不显示为“异常消费”。

## 3. 当前 L2 分类

当前代码 `CategoryCatalog.expenseL2Options`：

- 饮食消费：外卖、烟酒茶、零食水果、早中晚餐。
- 出行交通：打车公交、地铁高铁、飞机出行、充电加油停车、共享出行。
- 居住生活：房租房贷、水电燃气、物业维修、家居家电、生活杂费。
- 购物消费：衣物鞋包、数码硬件、个护清洁、日用百货、电商购物。
- 会员订阅：AI、OpenRouter、ChatGPT、Claude、Apple、酷狗、知识星球、京东、其他会员。
- 娱乐休闲：休闲玩乐、游戏充值、电影演出、旅游度假、数字内容。
- 学习成长：课程培训、书籍资料、考试证书、专业资料、学习工具。
- 人情社交：红包礼金、礼物、聚会、组织会费、社交往来。
- 医疗健康：药品、门诊医院、体检、保险、健康用品。
- 通信网络：手机话费、宽带网络、网络服务。
- 捐赠支出：公益捐赠、寺庙香火、其他捐赠。
- 金融保险：投资亏损、赔偿罚款、缴税、贷款。
- 其他：其他消费、意外损失。

注意：

- 旧文档写过 `数字平台会员`，但当前代码已简化为 `其他会员`。
- 不要再出现“选中 ChatGPT 却显示数字平台会员”的问题。

## 4. 收入分类

收入分组：

- 职业收入：工资收入、奖金收入、外包收入。
- 其他收入：投资收入、利息收入、礼金收入、意外来钱。

收入不应混在支出统计里。

## 5. 分类管理

当前已实现：

- L1 新增与改名；新增一级自动建立“其他消费”二级选项。
- L2 新增。
- L2 改名。
- L2 禁用。
- 恢复默认。
- 分类持久化。

2026-10-09 分类升级：数据库 30→31 将旧“早餐／正餐”合并为“早中晚餐”，旧“饮料咖啡”和“加油停车”映射到新名称。迁移覆盖流水、订阅和修正学习的分类引用，金额、时间、原始证据和记录数量不变。目录播种保留用户已改名、停用的默认分类；旧正餐默认槽保留但停用，防止出现重复餐类。默认名称别名同时供识别与导入边界使用。备份接受金融分类与合法自定义一级标识，可回导文件为自定义或改名的一级分类保留稳定标识。

2026-10-10 分类迁移事故更正：分类视觉顺序不能作为持久身份。已发布饮食槽位为早餐0、正餐1、饮料咖啡2、零食水果3、外卖聚餐4；当前外卖仍用4、烟酒茶2、零食水果3、早中晚餐0，正餐1停用。31→32修正代码按用户随后授权的八对精确退役名称兼容（见下一段），保护同名自建分类，不按槽位改写账单。已经升级到32的受损账本不会因修改旧迁移自行恢复，必须按逐笔未变身份、修改时间及保存证据通过账本事务修正。原事故及当前验证见 [事故记录](../category-migration-incident-2026-10-10.md)。

用户另外明确授权统一退役名称：饮料/饮料咖啡→烟酒茶、早餐/正餐→早中晚餐、外卖聚餐→外卖、加油停车→充电加油停车、AI 工具会员→AI、数字平台会员→其他会员。合并按同一一级分类下的精确旧名称进行，当前有效名称和自建同名分类优先保留；未知名称不猜、不映射默认项。历史流水仅修改二级分类，金额、币种、日期、备注和其他字段保持原值；原始修正审计保留当时事实。旧文件恢复同样使用精确映射，不根据目录位置重分类。CSV/XLSX便携解析和导出保留原分类名，最终写入时才依据当前实际目录识别退役别名，已存在的同名自建分类优先保留。编辑、复核、自动入账及学习偏好使用同一目录口径；未取得目录时不擅自改名。

原则：

- 删除/禁用分类不应直接改写历史流水。
- 停用分类保留历史引用；分类改名及已知旧名称升级同步当前流水、订阅与学习结果，原始修正审计仍保留当时名称。
- 新建或主动改变分类时使用当前启用分类；原记录的停用／缺失分类，在未取得启用key且L1／L2保持原值时，允许原样保存，不强制重分类。已打开草稿中已知key后来失效，则必须明确重选，不能自动套用同名项。

## 6. 交易对象层级

结论：不把 L3 交易对象层作为主分类层级。

保留方式：

- `merchant`：原始交易对象/项目。
- `normalizedMerchant`：归一化交易对象名。
- `rawText`：原始输入证据，不是用户最终备注。
- `userRemark`：用户最终备注；null、显式空串和历史回退由LedgerRemarkPolicy持有。

交易对象用于搜索、纠错、学习，不作为底部一级筛选。

## 7. 国内/海外消费逻辑

当前币种区域：

- `CN`：人民币。
- `HK`：港币。
- `US`：美元。

原则：

- 原始金额和币种必须保留。
- 统计可折算人民币，但不能覆盖原币记录。
- PayPal、Wise、港卡、美区账号是支付/账户/地区信息，不直接决定 L1。
- AI 订阅、Apple、Claude、ChatGPT 等要根据用途归类，不应简单落到“其他”。

## 8. 基金定投/投资扣款

文本／通知适配中的基金定投、基金申购、基金认购、买入、理财等投资场景由现有事件分类器识别为 `TRANSFER`；这不是当前原图模型入口的本地关键词接管规则。主动采集的类型与类型修正匹配仍按模型合同。

原因：

- 它们是资产转移/投资行为，不是生活消费。
- 金额可能变化，不能依赖 10 元/1000 元金额规则。
- 当前测试覆盖了广发基金、华安基金、支付宝理财、中国银行扣款类文本。

## 9. 默认分类优先级

不同输入不共用一张宽泛优先级表：

1. 手工／明确人工确认：使用当前有效目录中的明确选择，不被模型或学习反向覆盖。
2. 当前主动窗口模型：模型与当前目录、有效备注分类记忆及字段学习共同进入既有裁决；[模型合同](../screenshot-model-recording-contract.md)持有输入／最终可入账条件，[备注学习合同](../contracts/remark-category-learning.md)持有匹配。不得用“同交易对象历史偏好优先”或“无法判断直接其他”代替该链。
3. AutomaticCategoryDecisionCore：当前有效明确选择先决，已成立配送／商品语义、经上下文验证的个人偏好及模型候选按源码合议；语义冲突保留复核，不用来源或金额单独裁决。它不是让主动采集恢复OCR本地兜底的授权。
4. 第三方CSV／XLSX、手动图片和通知使用各自输入适配与协议边界；可回导已确认值精确保真，原始文件优先级见下节，不把它套用到后续模型采集。

补充规则：

- 先识别完整商品/服务语义，再参考原账单分类提示；不能用 `包`、`衣`、`茶`、`苹果` 等单字直接定类。
- `苹果手机壳`、`电源适配器` 属于数码硬件，只有明确的会员/订阅/App Store 服务才进入会员订阅。
- 插座、插排、开关、阀门、水龙头、花洒、窗帘、门锁、工具配件、汽车配件等小件优先进入日用百货。
- 家居家电用于大件耐用品；当前自动分类要求同时有明确大件商品词和不低于 1000 元的金额。低价家居小件不因原图写了“家居”就进入家居家电。
- 金额只用于商品性质的一致性校验，不能单独决定分类。

### 原始 CSV/XLSX 导入优先级

原始随手记和第三方 CSV/XLSX 的支出分类使用以下固定顺序：

1. App 自己导出的便携账本保留其中已确认的分类和自定义分类；已知退役名称精确映射到当前名称，当前名称和自定义项优先，不能因本机目录缺少自定义项而漏导。
2. 原始备注或交易对象中存在明确商品、服务或消费场景时，按当前 `CategoryClassifier` 归类；例如“电源适配器”优先为购物消费 > 数码硬件，即使旧标签写成餐饮。
3. 没有明确商品/服务证据时，才使用完整且高置信的旧随手记一级/二级分类映射。
4. 金额只校验已命中商品性质，例如家居大件；不能独立决定分类。
5. 交易对象、备注和旧分类都不足以判断时，才进入其他消费。

导入必须保留原始备注、交易对象、金额、币种、账户和行证据。支付平台、账户和地区词不能决定 L1；旧分类文字不得混入商品识别文本。禁止用单字“包”“衣”“茶”“苹果”等含糊词定类。

### 历史随手记精确映射白名单

对没有交易对象和备注的历史账本，只允许精确的旧一级/二级组合映射到当前目录。例如：

- `生活/会员`、`生活/会员账号` -> 会员订阅 > 其他会员。
- `生活/数码产品` -> 购物消费 > 数码硬件。
- `生活/药品`、`医疗教育/药品费` -> 医疗健康 > 药品。
- `生活/洗护用品`、`生活/护肤品`、`生活/理发` -> 购物消费 > 个护清洁。
- `生活/党费` -> 人情社交 > 组织会费。
- `生活/书`、`生活/书籍`、`购物消费/书报杂志` -> 学习成长 > 书籍资料。
- `医疗教育/学费` -> 学习成长 > 课程培训。
- `出行/公交地铁` -> 出行交通 > 打车公交；`行车交通/私家车费用` -> 出行交通 > 充电加油停车。
- `出差旅游/住宿费` -> 娱乐休闲 > 旅游度假。

旧数据集的只读审计曾统计：12,988 笔支出中，12,501 笔可由明确备注/交易对象证据或上述高置信组合归档，覆盖率为 96.25%；这是该数据集证据，不是当前手机统计。其余 487 笔、26 种组合继续保留“其他消费”，包括 `生活/其他`、`其他杂项/其他支出`、水果奶茶混合、飞机高铁混合、意外丢失和玄学等。现有 L2 无法诚实拆分时，不得为了提高覆盖率猜测分类。

后续可做轻量 ML，但必须：

- 可解释。
- 可回滚。
- 可人工修正。
- 不自动强制覆盖用户修正。

## 10. 示例

- `PayPal *OPENAI`：会员订阅 > AI；`ChatGPT Plus`：会员订阅 > ChatGPT。
- `App Store 订阅`：会员订阅 > 其他会员，除非商品明确是硬件或学习工具。
- `Ultra Mobile PayGo`：通信网络 > 手机话费。
- `白卤肥肠,农家小酥肉`：饮食消费 > 早中晚餐；明确外卖订单归外卖。
- `双门襟防风鹅绒服`：购物消费 > 衣物鞋包。
- `基金定投扣款`：TRANSFER，不计入支出。
- `港卡还款`、`美元信用卡还款`：默认非消费，避免重复统计。

## 二级分类图标完整清单（2026-10-17）

60项内置支出及7项收入各自明确分配图形，不依赖关键词先后顺序。14项一级图标、67项二级图标及2项收入组导航不复用图形；本轮对主设备有效60项支出目录只读核对，无自建项目。此规则约束当前内置目录，未知自建名称仍按现有语义/父类回退，不承诺任意未来自建名称可自动产生唯一图标。旧名称仅沿现有明确别名兼容，不改分类身份、顺序或账本。新增内置项必须补清单并通过完整覆盖及实际绘制路径去重回归。

| 一级身份 | 二级分类 | 图形 |
| --- | --- | --- |
| FOOD | 外卖 | TakeoutDining |
| FOOD | 烟酒茶 | WineBar |
| FOOD | 零食水果 | Tabler filled cherry, MIT; category_snack_fruit vector |
| FOOD | 早中晚餐 | SetMeal |
| TRANSPORT | 打车公交 | DirectionsCar |
| TRANSPORT | 地铁高铁 | Train |
| TRANSPORT | 飞机出行 | Flight |
| TRANSPORT | 充电加油停车 | EvStation |
| TRANSPORT | 共享出行 | PedalBike |
| LIVING | 房租房贷 | RealEstateAgent |
| LIVING | 水电燃气 | WaterDrop |
| LIVING | 物业维修 | Handyman |
| LIVING | 家居家电 | Weekend |
| LIVING | 生活杂费 | ReceiptLong |
| SHOPPING | 衣物鞋包 | Checkroom |
| SHOPPING | 数码硬件 | Devices |
| SHOPPING | 个护清洁 | Sanitizer |
| SHOPPING | 日用百货 | Inventory2 |
| SHOPPING | 电商购物 | ShoppingCart |
| MEMBERSHIP | AI | AutoAwesome |
| MEMBERSHIP | OpenRouter | official brand asset |
| MEMBERSHIP | ChatGPT | official brand asset |
| MEMBERSHIP | Claude | official brand asset |
| MEMBERSHIP | Apple | official brand asset |
| MEMBERSHIP | 酷狗 | official brand asset |
| MEMBERSHIP | 知识星球 | official brand asset |
| MEMBERSHIP | 京东 | official brand asset |
| MEMBERSHIP | 其他会员 | MemberGoldVip（共享FlatIcons；样式见UI合同） |
| ENTERTAINMENT | 休闲玩乐 | Celebration |
| ENTERTAINMENT | 游戏充值 | SportsEsports |
| ENTERTAINMENT | 电影演出 | Theaters |
| ENTERTAINMENT | 旅游度假 | Luggage |
| ENTERTAINMENT | 数字内容 | VideoLibrary |
| LEARNING | 课程培训 | School |
| LEARNING | 书籍资料 | MenuBook |
| LEARNING | 考试证书 | WorkspacePremium |
| LEARNING | 专业资料 | LibraryBooks |
| LEARNING | 学习工具 | DesignServices |
| SOCIAL | 红包礼金 | Mail |
| SOCIAL | 礼物 | Redeem |
| SOCIAL | 聚会 | Liquor |
| SOCIAL | 组织会费 | AccountTree |
| SOCIAL | 社交往来 | Handshake |
| HEALTH | 药品 | Medication |
| HEALTH | 门诊医院 | LocalHospital |
| HEALTH | 体检 | MonitorHeart |
| HEALTH | 保险 | VerifiedUser |
| HEALTH | 健康用品 | MedicalServices |
| DIGITAL_SERVICE | 手机话费 | PhoneIphone |
| DIGITAL_SERVICE | 宽带网络 | Router |
| DIGITAL_SERVICE | 网络服务 | CloudQueue |
| DONATION | 公益捐赠 | Favorite |
| DONATION | 寺庙香火 | TempleBuddhist |
| DONATION | 其他捐赠 | Diversity1 |
| FINANCE | 投资亏损 | TrendingDown |
| FINANCE | 赔偿罚款 | Gavel |
| FINANCE | 缴税 | RequestQuote |
| FINANCE | 贷款 | CreditScore |
| OTHER_ABNORMAL | 其他消费 | Receipt |
| OTHER_ABNORMAL | 意外损失 | ReportProblem |
| INCOME | 工资收入 | Work |
| INCOME | 奖金收入 | EmojiEvents |
| INCOME | 外包收入 | Construction |
| INCOME | 投资收入 | TrendingUp |
| INCOME | 利息收入 | Percent |
| INCOME | 礼金收入 | MarkEmailRead |
| INCOME | 意外来钱 | Paid |

零食水果使用 Tabler Icons 的[实心樱桃矢量](https://github.com/tabler/tabler-icons/blob/main/icons/filled/cherry.svg)，按[MIT许可](https://github.com/tabler/tabler-icons/blob/main/LICENSE)保留来源，完整许可随包保存于`app/src/main/assets/licenses/tabler-icons-LICENSE.txt`；会员皇冠及MemberGoldVip为按用户确认样式维护的应用内矢量，其他通用功能图形沿用 Material Rounded 矢量（Apache-2.0）。平台项沿用真实品牌资产，来源见[平台图标](../brand-icon-sources.md)。
