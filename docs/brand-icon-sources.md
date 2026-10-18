<!-- nanfengji-contract-role: reference -->
> 素材来源参考：[合同索引](contracts/README.md)。

# 平台图标来源

平台图标由 `FlatIcons.brandIconResource` 集中映射；使用原标志，不套用 Material 语义图标、不以业务主题色重染，不加统一底框。类别/来源的普通功能图标仍由共享映射负责。原资源像素／路径保留与绘制层圆角是不同职责；酷狗、拼多多、知识星球的方形底按[UI合同](development-reference/02-ui-design-reference.md)的用户确认例外统一裁切，不重画品牌、不新增底框。

| 平台 | 素材来源 | 本地资源 |
| --- | --- | --- |
| alipay | [原始素材](https://raw.githubusercontent.com/simple-icons/simple-icons/develop/icons/alipay.svg) | `brand_alipay` |
| wechat | [原始素材](https://raw.githubusercontent.com/simple-icons/simple-icons/develop/icons/wechat.svg) | `brand_wechat` |
| taobao | [原始素材](https://raw.githubusercontent.com/simple-icons/simple-icons/develop/icons/taobao.svg) | `brand_taobao` |
| apple | [原始素材](https://raw.githubusercontent.com/simple-icons/simple-icons/develop/icons/apple.svg) | `brand_apple` |
| claude | [原始素材](https://raw.githubusercontent.com/simple-icons/simple-icons/develop/icons/claude.svg) | `brand_claude` |
| openrouter | [官网现行品牌素材](https://openrouter.ai/brand/)，原始glyph-ink.svg / glyph-cloud.svg | `brand_openrouter` / `brand_openrouter_dark`，原始矢量路径、官方颜色及1024:730比例保留 |
| openai | [原始素材](https://raw.githubusercontent.com/simple-icons/simple-icons/9.21.0/icons/openai.svg) | `brand_openai` |
| jd | [京东开发者Google Play发布图标](https://play.google.com/store/apps/details?id=com.jingdong.app.mall) | `app/src/main/res/drawable-nodpi/brand_jd.png`，512×512纯净JOY本体，无活动信息 |
| meituan | [原始素材](https://www.meituan.com/favicon.ico) | `app/src/main/res/drawable-nodpi/brand_meituan.png` |
| kugou | [开发者发布原图](https://apps.apple.com/cn/app/%E9%85%B7%E7%8B%97%E9%9F%B3%E4%B9%90-%E5%B0%B1%E6%98%AF%E6%AD%8C%E5%A4%9A/id472208016?uo=4)，Apple Lookup 的 artworkUrl512 请求1024尺寸 | `app/src/main/res/drawable-nodpi/brand_kugou.png`，1024×1024 |
| knowledge_planet | [开发者发布原图](https://apps.apple.com/cn/app/%E7%9F%A5%E8%AF%86%E6%98%9F%E7%90%83-%E8%BF%9E%E6%8E%A5%E4%B8%80%E5%8D%83%E4%BD%8D%E9%93%81%E6%9D%86%E7%B2%89%E4%B8%9D/id1039749242?uo=4)，Apple Lookup 的 artworkUrl512 请求1024尺寸 | `app/src/main/res/drawable-nodpi/brand_knowledge_planet.png`，1024×1024 |
| pinduoduo | [原始素材](https://www.pinduoduo.com/favicon.png) | `app/src/main/res/drawable-nodpi/brand_pinduoduo.png` |

Simple Icons 素材按其 [CC0 许可](https://github.com/simple-icons/simple-icons/blob/develop/LICENSE.md)使用；品牌标志及商标仍属各自所有者。SVG 的原始路径转换为 VectorDrawable；官网 ICO 仅选取原始帧并无损保存为 PNG。Apple/OpenAI 根据应用皮肤选择原单色标志的黑/白版本，应用皮肤与系统夜间配置不一致时也保持可读。没有生成或自行改画平台标志。

下载字节摘要及转换后资源摘要保存于本轮验证目录的 `brand-sources/asset-manifest.json`，对应冻结包见本轮 UI 验证记录。

2026-10-17：酷狗/京东/知识星球旧favicon分别只有16/48/32px；酷狗和知识星球改开发者App Store发布的1024px原始图标，京东改开发者Google Play发布的512px纯净JOY图标；只将原始解码像素无损编码为PNG，不插值放大、不重绘、不额外加底。下载URL、开发者/bundle ID、原始及资源SHA、解码像素摘要见 `verification/category-icons-20261017-work/brand-sources/asset-manifest.json`。京东App Store的活动版素材已按用户要求弃用；最终不包含11.11文字、活动贴纸和宣传元素。

2026-10-17 OpenRouter：替换旧灰色分叉标，采用官网品牌页当前Glyph的Ink/Cloud原始矢量，按App皮肤选择浅/深版本，不套主题色、不重绘、不拉伸。来源、字节摘要和路径/颜色等价证明见 `verification/ledger-joined-group-20261017-work/brand-sources/asset-manifest.json`。
