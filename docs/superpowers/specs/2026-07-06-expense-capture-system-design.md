# 消费捕获系统 Android MVP 设计文档

日期：2026-07-06
目标设备：OPPO Find N5 / ColorOS
应用名称：Expense Capture System（消费捕获系统）

## 1. 结论

第一版应做成一个“系统级消费捕获面板”，不是传统记账 App。

MVP 采用“快捷入口 + 通知读取 + CSV 学习”的稳妥路线：支付宝、微信支付、银行卡/信用卡、京东白条、美团月付作为正式入账来源；还款、退款、转账作为非消费事件保存，默认折叠，不计入消费总额。

记账口径采用发生制：京东白条和美团月付在消费发生当天入账，月底还款不重复计入消费。

## 2. 产品目标

解决用户在随手记类 App 中需要手动输入金额、分类、商户的问题。

核心体验：

```text
打开 App 或快捷入口
→ 直接看到自动捕获的消费流
→ 只处理少量纠错和确认
→ 系统学习用户偏好
```

第一版不追求资产管理、预算管理、云同步或完整账本体系，只追求稳定捕获、去重、分类和学习。

## 3. MVP 范围

### 3.1 必做

- Capture Panel 主面板
- Notification Listener 通知读取
- 支付宝、微信支付、银行卡/信用卡、京东白条、美团月付解析规则
- 还款、退款、转账、异常事件识别
- 去重合并
- Room 本地数据库
- 商户分类学习算法
- 随手记兼容 CSV 导入
- 标准 CSV 导出
- 基础统计页
- App 图标、桌面 Widget、Quick Settings Tile、OPPO 侧边栏快捷入口适配

### 3.2 暂不做

- 无障碍读屏
- 截图 OCR 主流程
- 后台剪贴板监听
- 云同步
- 账号系统
- 多设备同步
- 预算管理
- 复杂资产负债管理
- Apple / iOS 订阅识别

## 4. 记账口径

### 4.1 计入消费总额

- 支付宝消费
- 微信支付消费
- 银行卡/信用卡消费
- 京东白条消费发生
- 美团月付消费发生

### 4.2 不计入消费总额

- 京东白条还款
- 美团月付还款
- 信用卡还款
- 支付宝、微信、银行卡之间的转账
- 提现、充值、余额变动
- 无法判断方向的异常事件

这些事件仍保存为证据和非消费事件，便于解释统计结果和排查重复。

## 5. 事件类型

```text
expense    正常消费，计入消费统计
repayment  信用还款，不计入消费统计
refund     退款，不计入消费统计，可用于后续冲减
transfer   转账/充值/提现，不计入消费统计
income     收入，独立处理
abnormal   异常/待确认
```

核心字段：

```text
includedInSpending = true  只用于正常消费
includedInSpending = false 用于还款、退款、转账、异常等非消费事件
```

## 6. 捕获与去重流程

```mermaid
flowchart TD
    A["系统通知进入"] --> B["识别来源 App"]
    B --> C{"是否可信入账源？"}
    C -->|"支付宝 / 微信 / 银行卡 / 信用卡"| D["解析为支付事件"]
    C -->|"京东白条 / 美团月付"| E["解析为信用消费事件"]
    C -->|"淘宝 / 拼多多 / 普通订单通知"| F["只作为辅助线索或忽略"]

    D --> G["提取金额、商户、时间、原始文本"]
    E --> G
    F --> H["进入辅助证据池"]

    G --> I{"是否还款 / 退款 / 转账？"}
    I -->|"正常消费"| J["进入消费候选池"]
    I -->|"还款"| K["非消费事件：repayment"]
    I -->|"退款"| L["非消费事件：refund"]
    I -->|"转账/充值"| M["非消费事件：transfer/abnormal"]

    J --> N["3-10 分钟窗口内查重"]
    H --> N
    N --> O{"是否同一笔？"}
    O -->|"是"| P["合并来源证据，不重复入账"]
    O -->|"否"| Q["创建新消费记录"]

    P --> R["显示在消费流"]
    Q --> R
    K --> S["折叠显示在非消费事件"]
    L --> S
    M --> S
```

### 6.1 自动入账条件

一条通知要自动成为消费，必须同时满足：

- 来源可信：支付宝、微信支付、银行卡/信用卡、京东白条、美团月付。
- 有明确消费方向：支付成功、消费、扣款、白条交易、月付交易等。
- 能解析金额。
- 不是还款、退款、转账、充值、提现。

### 6.2 去重规则

第一版采用可解释规则，不做复杂 AI：

- 金额相同或非常接近。
- 时间差在 3-10 分钟内。
- 商户、平台、订单关键词相似。
- 支付源和订单源同时出现时，支付源优先。
- 命中还款关键词时，不和原消费相加，只作为 repayment 保存。

示例：

```text
微信支付：向美团支付 42.8 元
美团：订单已支付 42.8 元
→ 合并成一笔：美团外卖 42.8 饮食消费
→ 来源：微信支付 + 美团
```

## 7. 数据模型

### 7.1 Expense

最终账单或非消费事件记录。

```text
id
amount
merchant
normalizedMerchant
rawText
l1Category
region
timestamp
source
confidence
userCorrected
eventType
includedInSpending
dedupGroupId
createdAt
updatedAt
```

### 7.2 NotificationEvidence

保存原始通知和合并证据。

```text
id
packageName
appName
title
text
rawText
parsedAmount
parsedMerchant
detectedSourceType
eventType
timestamp
linkedExpenseId
dedupGroupId
confidence
```

### 7.3 MerchantProfile

商户级学习结果。

```text
merchant
normalizedMerchant
preferredCategory
lastUpdated
totalCorrections
```

### 7.4 MerchantCategoryWeight

商户到分类的权重表。不要直接把 `Map<String, Double>` 放入 Room 实体，拆表更利于查询、更新和调试。

```text
merchant
l1Category
weight
lastUpdated
```

## 8. 分类体系

一级分类固定为：

```text
1. 饮食消费
2. 出行交通
3. 居住生活
4. 购物消费
5. 娱乐休闲
6. 学习成长
7. 人情社交
8. 医疗健康
9. 通讯数字服务
10. 捐赠支出
11. 收入（独立）
12. 其他/异常
```

未经明确确认，不扩展、不重命名这些分类。

## 9. 地区体系

地区不是分类，是独立标签。

```text
CN = 中国大陆消费
US = 海外订阅或海外服务
HK = 香港银行/金融相关
```

第一版默认多数消费为 CN。只有明确命中海外、港区、外币、境外服务时才标记为 US 或 HK。

## 10. 分类学习算法

分类流程：

```text
1. 先看用户明确纠正历史
2. 再看当前商户权重最高的分类
3. 再看相似商户
4. 再看默认规则
5. 最后落到 其他/异常
```

在线学习规则：

```text
P(new) = P(old) * (1 - α) + α * user_label
```

第一版建议：

```text
α = 0.25
```

当用户把某商户改到某分类时：

```text
目标分类权重上升
其他分类权重衰减
归一化所有分类权重
preferredCategory 更新为最高权重分类
```

伪逻辑：

```text
for each category:
  if category == userSelected:
    weight = weight * 0.75 + 0.25
  else:
    weight = weight * 0.75
normalize(weights)
```

## 11. 商户标准化与相似匹配

第一版不做复杂 embedding，采用轻量规则：

- 去掉空格、括号、门店号。
- 统一大小写。
- 去掉“旗舰店 / 官方店 / 外卖 / 订单”等弱信息。
- 将明显同源门店归一到核心商户。

示例：

```text
星巴克北京国贸店
星巴克上海静安店
→ normalizedMerchant = 星巴克
```

## 12. 置信度规则

建议范围：

```text
用户纠正历史命中：0.95
商户权重强命中：0.80 - 0.90
相似商户命中：0.65 - 0.80
默认规则命中：0.50 - 0.70
无法判断：0.20 - 0.40
```

## 13. 入口与权限

### 13.1 入口

第一版支持：

- App 图标
- 桌面 Widget
- Quick Settings Tile 快捷设置磁贴
- OPPO 智能侧边栏中添加 App 快捷方式

所有入口都直接打开：

```text
CapturePanelScreen
```

不做启动页、登录页、强制引导页。

### 13.2 OPPO 三指上滑边界

OPPO 一键闪记 / 三指上滑可作为交互参考，但第一版不承诺直接接管系统手势。

落地方式是：

```text
三指上滑 = 交互灵感
OPPO 侧边栏 / Widget / 磁贴 = 可实现入口
```

### 13.3 权限

核心敏感权限：

```text
通知使用权 Notification Access
```

用户不开通知权限时，App 仍可使用：

- 可查看已导入 CSV。
- 可手动确认和编辑候选记录。
- 可导入/导出。
- 不能自动捕获通知。

主面板顶部显示权限状态卡，而不是强制 onboarding。

## 14. UI 原型

主界面是系统面板式消费流：

```text
┌──────────────────────────────┐
│ 今日消费  ¥326.80             │
│ 比昨日 +12%                   │
│ CN ¥286.80  HK ¥0  US ¥40.00 │
├──────────────────────────────┤
│ 自动捕获状态                  │
│ 通知读取已开启 · 5 个来源正常 │
├──────────────────────────────┤
│ 待确认消费流                  │
│                              │
│ 美团外卖       ¥42.80         │
│ 饮食消费                      │
│ CN · 美团月付 · 置信度 0.94   │
│                              │
│ 京东白条       ¥599.00        │
│ 购物消费                      │
│ CN · 京东白条 · 置信度 0.90   │
│                              │
│ 微信支付       ¥18.00         │
│ 出行交通                      │
│ CN · 微信支付 · 置信度 0.78   │
├──────────────────────────────┤
│ 非消费事件 2 条  ▾            │
│ 白条还款 ¥599 · 不计入消费    │
│ 信用卡还款 ¥2000 · 不计入消费 │
├──────────────────────────────┤
│ [全部确认]        [统计分析]  │
└──────────────────────────────┘
```

### 14.1 消费卡片交互

```text
点击卡片 → 打开底部编辑面板
左滑 → 删除 / 忽略该条
长按 → 标记为判断错误并进入纠正模式
```

### 14.2 编辑底部面板

```text
商户：美团外卖
金额：¥42.80
来源：美团月付
原始通知：美团月付支付成功...

分类：
[饮食消费] [出行交通] [购物消费]
[娱乐休闲] [居住生活] [其他/异常]

区域：
[CN] [US] [HK]

事件类型：
[消费] [还款] [退款] [转账/异常]

[确认修改]
```

只要用户修改分类，就写入 correction event 并更新商户学习权重。

### 14.3 非消费事件区域

默认折叠，只显示摘要：

```text
非消费事件 2 条
```

展开后显示：

```text
京东白条还款 ¥599
repayment · 不计入今日消费

美团月付还款 ¥42.8
repayment · 不计入今日消费
```

## 15. 统计页

第一版统计页只做：

- 每日消费趋势折线图
- 一级分类占比饼图
- 高频商户排行柱状图

统计页只统计：

```text
includedInSpending = true
eventType = expense
```

## 16. CSV 导入导出

### 16.1 导入

兼容随手记类 CSV：

```text
date, amount, merchant, category, note
```

处理规则：

- 解析日期和金额。
- 标准化商户。
- 旧分类映射到固定 L1 分类。
- 历史数据写入 Expense。
- 历史商户行为写入 MerchantProfile 和 MerchantCategoryWeight。

### 16.2 导出

标准导出格式：

```text
timestamp, amount, merchant, l1Category, region, source, eventType, includedInSpending
```

## 17. Android 技术架构

```text
语言：Kotlin
UI：Jetpack Compose
架构：MVVM
数据库：Room
异步：Kotlin Coroutines + Flow
导航：Navigation Compose
图表：Compose 图表库或轻量自绘
最低系统：Android 10+
目标设备：OPPO Find N5 / ColorOS
```

建议目录：

```text
app/
  ui/
    capture/
    edit/
    analytics/
    importexport/
    settings/
  viewmodel/
  data/
    db/
    repository/
    parser/
    classifier/
    importexport/
    notification/
  domain/
    model/
    engine/
    dedup/
  entry/
    tile/
    widget/
```

核心链路：

```text
NotificationListenerService
→ NotificationParser
→ SourceRuleMatcher
→ EventTypeDetector
→ DedupEngine
→ ClassificationEngine
→ ExpenseRepository
→ CapturePanelViewModel
→ CapturePanelScreen
```

## 18. 验收标准

- 打开 App 直接进入 Capture Panel。
- 未开通知权限时 App 仍可用。
- 开通知权限后可读取并保存通知证据。
- 能识别正常消费、还款、退款、转账/异常。
- 京东白条、美团月付消费计入消费发生日。
- 白条/月付/信用卡还款不计入消费总额。
- 同金额、近时间、多来源通知不会重复入账。
- 修改分类后，后续同商户预测会变化。
- CSV 能导入历史数据并训练商户分类。
- 统计页只统计真实消费。
- App 图标、Widget、Quick Settings Tile 都直接进入 Capture Panel。

## 19. 待验证点

- OPPO Find N5 上各 App 通知实际文案。
- 京东白条、美团月付是否在通知里暴露完整金额。
- 银行/信用卡 App 是否隐藏金额或商户。
- ColorOS 对 Notification Listener 的后台稳定性。
- Quick Settings Tile 在当前 ColorOS 版本上的打开体验。

## 20. 下一步

在进入代码生成前，建议先收集 20-50 条真实通知样本，覆盖：

- 支付宝消费
- 微信支付消费
- 京东白条消费
- 京东白条还款
- 美团月付消费
- 美团月付还款
- 信用卡消费
- 信用卡还款
- 退款
- 转账/充值

这些样本决定第一版解析规则的准确率。
