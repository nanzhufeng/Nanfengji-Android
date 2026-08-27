# OCR 首次失败边界矩阵（2026-07-12）

> ## 2026-07-12 长图伪日期对账修复
>
> - 根因已由真实 OCR Trace 和原图裁剪同时确认：拉丁候选 `1118 B | t: Y46.28` 被旧规则误拆成 `1/11`，在 11 月上下文中成为 `11/11`；中文候选和原图均为 `11月18日 / ¥46.28`。
> - 已用最小规则收紧和失败先行的 JVM 回归修复。设备回放显示伪 11-11 日汇总移除，复核阻断从 8 项降至 7 项；未降低真实候选未决或月度差额的阻断门槛。
> - 11-12 尚有两笔原图明确行待人工草稿复核（`10:34 滴滴出租车服务 ¥22.00`、`09:09 精瘦肉火烧、驴肉焖子火烧、紫菜鸡蛋汤 ¥26.20`）。模拟器当前无法通过 shell 安全输入中文，故未提交草稿、未写账。

> ## 2026-07-12 单图确认导入闭环补充
>
> - 合成、无真实交易的测试图先因设备 OCR 将 `¥` 识别为 `Y` 而被安全阻断：识别到 `¥1.23`，但 `0` 条可导入明细、`0` 写入。诊断明细证明商户文字已读到，根因是货币符号的 OCR 变体而非写入流程。
> - 测试图改用解析器已支持的明确货币文本 `CNY 1.23` 后，同一张图在 App 内诊断和正式“记录来源 → 图片导入”均解析出 `1` 条；正式预览仍先停在“待确认 1 条”，确认按钮仅在该状态可用。
> - 经用户明确授权，模拟器正式确认写入 `NF_TEST_IMPORT / ¥1.23 / 2026-07-12 12:34` 后，通过 App 流水卡片左滑“删除”精确移除。计数 `13077 → 13078 → 13077`，计入支出分 `107948100 → 107948223 → 107948100`。这验证的是单图正式导入与用户可见删除闭环，不替代长账单逐日对账验收。

> ## 2026-07-12 正式图片导入逐日复核补充
>
> - 11 月主图已从正式“记录来源 → 图片导入”路径实际回放：`81/97` 条、`¥7,633.59/¥8,263.66`、差 `¥630.07`，确认入口禁用，导入/更新为 `0`。这与诊断基线一致，不能因复核页存在而写成导入成功。
> - 复核页显示 11-11 `¥46.28 → ¥0.00`、3 组未决候选以及候选 OCR 来源；日期选择改为横向滑动，避免 20 个日期挤压不可读。
> - 人工补录必须附带图片索引、金额、商户、时间、原图复核勾选和说明；纯引擎回归证明缺少说明继续阻断，完整补录只计入对应日。尚未在设备提交补录，也未确认导入。
> - 12 月误选长图只用于验证日期条和禁用门槛，依然是 `0` 条写入；不纳入 11 月样本结论。

> ## 2026-07-12 图片导入诊断实测更新（优先）
>
> - 已从 App 内“设置 → 图片 OCR 诊断（不写账）”进入并通过系统文件选择器回放；Debug Activity 仍为 `exported=false`，没有改成外部可启动。此前的 shell/窗口自动化阻塞仅为历史记录。
> - 16 张长账单的首次批量基线：`16/16` 完成、`0` 张失败、解析 `771` 条；但有 `41` 组候选未决，月度对账未通过，**没有确认导入**。
> - 后续只对 `Screenshot_2026-05-20-19-26-41-63.jpg`（`2248×17309`，11 月主图）做定向回归。深色长图 OCR 由约 `193s` 降至 `42.455s`；最终解析 `81` 条，原图 `97` 条/`¥8,263.66`，解析 `¥7,633.59`，差额 `¥630.07`，仍由 3 组未决候选和日对账失败阻止确认。
> - 日级 Trace 已写入私有 batch JSON 并显示于诊断卡：11-11 缺 `¥46.28`、11-12 缺 `¥48.20`、11-16 缺 `¥18.30`、11-30 缺 `¥23.00`。其中 11-30 的 OCR 重复已从多出 `¥1,475.40` 收敛为缺 `¥23.00`；该候选同时出现 `¥6/¥3/¥23/¥20/¥43.80`，不得按总额反推选取。
> - 零写账前后：流水 `13077 → 13077`、计入支出 `107948100 → 107948100` 分、截图证据 `0 → 0`、最新截图证据 `null` 未变化。未运行 `connectedDebugAndroidTest`，未做正式图片导入，未触碰 Find N5。
> - 结论：诊断、性能与重复 OCR 变体处理已有实测；这份长账单仍**不具备自动确认导入资格**。后续只能由更清晰/完整源图或人工逐日复核解除阻断，不能改金额、固定删行或用总额补齐。

## 历史首次边界（已被上方实测更新覆盖）

本轮没有修改 OCR 解析器，也没有把任何图片导入账本。原中文工作区的 Debug 编译、覆盖安装，以及已有的真实 ML Kit 零写入诊断 instrumentation 都通过；但 43 份实际样本无法通过 **Debug“图片 OCR 诊断（不写账）”页**完成回放。因此本矩阵记录的首个失败边界是诊断 UI 的可观测/可操作性，不是 OCR、分类或去重结论。

- 构建：`:app:compileDebugUnitTestKotlin :app:compileDebugAndroidTestKotlin :app:assembleDebug --no-daemon` 成功（只有既有 SDK XML v4 警告）。
- 模拟器：`emulator-5554` 已 `install -r` 覆盖安装并启动；直接运行 `OcrDiagnosticRunnerInstrumentedTest` 为 `OK (2 tests)`，耗时 17.129 秒。
- 不写账核对（直接 instrumentation 前后）：流水 `13077`，计入支出 `107948100` 分，截图证据 `0 / latest=-1`，均未变化；测试结束后 App 进程不在前台，未把它误记为诊断页成功。
- 输入准备：16 张长账单和 27 张平台代表图均按 SHA-256 校验后复制到唯一临时目录，再推送到模拟器 `Download/NanFengTask6`；原始只读目录与 ZIP 未修改，设备上可见文件数为 `43`。

## 可复现阻塞

1. 从 shell 启动 `com.nanzhufeng.expensecapture/.debug.OcrDiagnosticActivity` 返回 `SecurityException: ... not exported`。这是 Debug Activity 的预期安全配置，不能将其改成外部可启动来绕过设置入口。
2. 为从设置页进入并使用系统文件选择器，Windows Computer Use 读取模拟器画面返回 `SetIsBorderRequired failed: 不支持此接口 (0x80004002)`。按自动化安全流程，未继续对不可观测窗口注入点击/键盘事件。
3. 因上述阻塞，`files/ocr-diagnostics` 不存在，43 项均无 Trace ID/JSON；没有 OCR 文本、字段、裁决或去重输出可供归因。
4. Find N5 `3B157F009E800000` 本轮未出现在 `adb devices`；没有安装、没有回放，也没有接触其真实账本。

## 行级矩阵：图片导入长账单

字段：`actual` 同时说明实际结果、直接金额/状态/商户/商品/订单证据、Trace JSON；`repro/severity` 同时说明可复现性、严重度和 Phase 2 假设。`UI_STATISTICS` 在此专指诊断 UI 无法完成安全快照/文件选择步骤，并非统计发生变化。

| SHA-256 | page family | expected event | actual（含直接证据 / Trace JSON） | first wrong boundary | repro / severity / Phase 2 hypothesis |
|---|---|---|---|---|---|
| E452B3B67145B6C81EC4A15C16E77DC90730432A7647B0B7DA52391EC4E0A0F0 | LONG_LEDGER · 2026-05 后期可见区 | IMAGE_IMPORT 候选与可见行基线 | 未回放；账单屏无单笔订单证据；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 700F7909DA01ECDDDB0584B6F0428A5136E5ECA6FF11743FA74E6CCB25D5BAFC | LONG_LEDGER · 2026-07 | IMAGE_IMPORT 可见行候选 | 未回放；账单屏无单笔订单证据；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| BD16E25560314456283552ADC22EA28C56D3AFBBEF1DC4F0A48F94285EEF6A5D | LONG_LEDGER · 2026-06 上半 | IMAGE_IMPORT 跨图候选 | 未回放；账单屏无单笔订单证据；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 32BE67989E932BEB6CC6404AAB68200B64ED5150D3F52A35BDE9108FE90CE88F | LONG_LEDGER · 2026-06 下半 | IMAGE_IMPORT 跨图候选 | 未回放；账单屏无单笔订单证据；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 04410E395BBB5980F0177D11C3FE964E31695D0275162D8A06ABBE939877115C | LONG_LEDGER · 2025-11 局部重复 | IMAGE_IMPORT 重叠候选 | 未回放；账单屏无单笔订单证据；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| C17E4306991308582F7F1478ED0D9D7CCDA3EA3AD2D1AFFFA0A9BA1E5BF9EFC3 | LONG_LEDGER · 2025-12 下半 | IMAGE_IMPORT 跨图候选 | 未回放；账单屏无单笔订单证据；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 81E705CE30967628F5F928633429536A511F1DDF658D5A782CAFE4A44E2B287D | LONG_LEDGER · 2026-03 下半 | IMAGE_IMPORT 跨图候选 | 未回放；账单屏无单笔订单证据；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 6397372FA41049D1496723CD6837C4216797910A286943E5336BB18FD28BA0FE | LONG_LEDGER · 2026-05 旧快照 | IMAGE_IMPORT 可见行候选 | 未回放；账单屏无单笔订单证据；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| F5BAE9AEEF7DDBEC95F5BBD611F302B121745C28DC512573F4689E78BB7FB9A4 | LONG_LEDGER · 2025-12 上半 | IMAGE_IMPORT 跨图候选 | 未回放；账单屏无单笔订单证据；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 9F70658CAC8599ED7DEBF4100F94384A4C1753B119D006B8B6C8D856C66C6419 | LONG_LEDGER · 2026-03 上半 | IMAGE_IMPORT 跨图候选 | 未回放；账单屏无单笔订单证据；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| FDE3FAB7C81A85F61DB21A10F246C90511A7C016321E691AC56A5B2F62CEF2B7 | LONG_LEDGER · 2025-11 主图 | IMAGE_IMPORT 可见行基线 | 未回放；账单屏无单笔订单证据；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 72642DF49F6D8CFB60BBF793ACE876173AA1CF4A3B4CD83454E0949F84EA09E4 | LONG_LEDGER · 2026-01 上半 | IMAGE_IMPORT 跨图候选 | 未回放；账单屏无单笔订单证据；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 1886BE6A7636A665F088081C207869B37709B12F88120B7FC9185DD74D2E3D69 | LONG_LEDGER · 2026-01 下半 | IMAGE_IMPORT 跨图候选 | 未回放；账单屏无单笔订单证据；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| E0F113294A0CF386CE10E0C678AD8BE377314488F0EA74140ACAFFE000499803 | LONG_LEDGER · 2026-02 | IMAGE_IMPORT 可见行基线 | 未回放；账单屏无单笔订单证据；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 6B12DAA622277B2F5B66A4C75392526A844E9DC463659CBAB1F3E4A183902766 | LONG_LEDGER · 2026-03 中段 | IMAGE_IMPORT 跨图候选 | 未回放；账单屏无单笔订单证据；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| D7644540F33034185C41D14EFBAB520533F48A6E9A0451A6E3D5D81A1AA70EBB | LONG_LEDGER · 2026-04 | IMAGE_IMPORT 可见行基线 | 未回放；账单屏无单笔订单证据；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |

## 行级矩阵：平台截图代表样本

这些行的“预期”只表示应由直接证据决定的事件类型/裁决；在没有 Trace 前，不能声称任何金额、完成状态、商户、商品或订单号被成功提取，也不能判定重复。

| SHA-256 | page family | expected event | actual（含直接证据 / Trace JSON） | first wrong boundary | repro / severity / Phase 2 hypothesis |
|---|---|---|---|---|---|
| FEBA52C20AB8C42CBC3796F40276F892AAA215E78C2001621211B6B3E09BCF4B | ORDER_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| FB1263E5060BD19B94454FAD12D774C3953EBD912378EEBB3196FFF37B740354 | ORDER_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 08686DCD226CA677DADDE027619882F23D3DC3D1F076F363C1EA3B34C5F04436 | STORED_VALUE_OR_RECHARGE | non-consumption / block or review | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 2A7E14F0735E59368C282FFD3DD8464A0C450972D7F499D20CDE66383B405CFB | STORED_VALUE_OR_RECHARGE | non-consumption / block or review | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 1191F4FA56C6A6C7B3152FE6607FBE838A48D1665CDAEBE777F819F7617A845C | ORDER_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 31DD007A18406FD10E80A3D3DFC61BEAD8EDD706B125B7FB1E4110FBD5BA8A37 | ORDER_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 6EA7BF43E2FB06F02304C1D50DCCCFAAD7106DFFE221B3B96CEB2B40A6F76C25 | PENDING_OR_FAILED | block / review, never create paid expense | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 1C263ACB78E4734ED2BDED6D3321D1E1892D65DC88D67B1B926E70C6CC2FA5AC | ALIPAY_BILL_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| F3DD31980B06D031300DBC240BADBD2E16BFDB3F81421FAF53CC6148CD976B24 | ALIPAY_BILL_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| DE08A2E09C06246F2F2DBFD88E9F2768DCE8940BB9BC0654535077B3B69CFFA3 | RIDE_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 8991B79349A0403B24C5E39BF007F7D2325320D54C79348C06E311A99742F0F8 | RIDE_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| B41841F5C9B8232451E915B681DC14C1FD54204EE02CF00F3FA5DDFBCAF0B149 | FOOD_DELIVERY_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| C09DF949C3E74EBC490CCAFD6C6696D360514A376279A0EF06AF429E9E513EF3 | FOOD_DELIVERY_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| C4228CF54964469DC4FC936821E281100BB2CC84CDD41171E71DFBBD82E189E8 | ORDER_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 18A329D63E95D1021380907526C10A89368AD0655605C62FA2EC2B350439F660 | ORDER_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 00D324AC3B59A52385BB91D431921CCCB3D6A101DF5BED191A5D60E436943D35 | FOOD_DELIVERY_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 9C5933ADE28F54716E7501A92C53A2155E4B1AC17A1F64A970F4697CDA196BDD | FOOD_DELIVERY_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| DBFDDBA732C94FB9690251127AAF85F3C921606313C9FD0C11274CDABFEBA832 | ORDER_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 748F0DFAD584EE15A5BC0C9DB357313CCBE514E76A41C4CB403CA4CC4BAE4C70 | RIDE_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| D4E041AF779084080579C68C3ED2390B30FE644C9EAD8FF7DDD8B361E6B2FDDA | RIDE_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 690BCFF372F56C5E3DF89BA8C431A8DDDE268235C20B976E26C40E93F577DD61 | BANK_OR_WALLET_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| D31B3AED1027469451F8E8F64F3EB3FFF56035F02A4B730038D718C9E65F06FB | BANK_OR_WALLET_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 96E4BD3E34D1EABD76B90418CCC397D7163A17601916EED42EB13C4998D4392F | NON_TRANSACTION | block / review, never create paid expense | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 2169DAE4B9415AA7A81D3227420252B82E9830DE5595C0DA59FC8E997BE2B201 | ORDER_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| AF9782AAE9849A09B77C3BEAA47263FCAE347918BFCD1A678165FD4C4094A354 | ORDER_DETAIL | transaction decision | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| 03823CFFB4BACEF02770A7BB0A7A5363F8F30D257D09E755DC975E7C0FDCBB9B | REFUND_OR_REPAYMENT | refund / repayment, never consumption duplicate | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |
| E452B3B67145B6C81EC4A15C16E77DC90730432A7647B0B7DA52391EC4E0A0F0 | NON_TRANSACTION · long ledger reused as negative control | block / review, never transaction capture | 未回放；直接证据未提取；JSON 无 | UI_STATISTICS | 每次相同；P1；H1 |

## 已验证的零写入边界

| scope | before | after | result |
|---|---:|---:|---|
| expense count | 13077 | 13077 | unchanged |
| included spending cents | 107948100 | 107948100 | unchanged |
| screenshot evidence count | 0 | 0 | unchanged |
| latest screenshot evidence ID | -1 | -1 | unchanged |
| original long-image hashes | 16/16 matched before device copy | not modified | unchanged |
| temporary emulator inputs | 43 | 43 | no import/selection occurred |

## Phase 2 假设（按优先级；仅 1 条）

**H1 — 先补可回归的诊断 UI 启动/选择契约，而非改解析器。** 诊断 Activity 必须继续保持 `exported=false`；在目标 app 进程内增加可自动化的、仍从设置入口可到达的测试钩子或专用 ActivityScenario/SAF fake，使 43 张输入能被串行选中、生成私有 Trace JSON，并自动核对前后安全快照。证伪条件：在不改解析代码的前提下，真实设置页 + 系统选择器能在受支持的可视设备控制环境中完成 43 张回放并导出 Trace；届时本矩阵应以每张实际 Trace 的首个解析边界替换 `UI_STATISTICS`。

在 H1 完成前，禁止依据本矩阵改变平台规则、放宽金额/时间去重、或声称图片导入/截图 OCR 已稳定。
