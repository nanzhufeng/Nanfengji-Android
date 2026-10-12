<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记六套皮肤全 App Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:executing-plans` to implement this plan task-by-task. 本项目按既有约束由单主代理内联执行，不派生子代理；每个 Task 验收后先报告，再进入下一 Task。

**Goal:** 在不改变任何业务逻辑、布局、导航、点击区域或数据协议的前提下，为南枫记全部 Compose 页面、App 内对话框与底部表单接入六套可即时切换、重启保持的视觉皮肤。

**Architecture:** `AppSkin` 是皮肤身份唯一所有者，`AppSkinPreferenceStore` 是本机持久化唯一入口，`AppSkinTokens` / `LocalAppSkinTokens` 是结构色、状态色、图表色、表面层级和材质的唯一视觉入口。根主题负责把令牌映射为 Material 3 色板；共享组件和页面族只消费令牌，不解释皮肤 ID、不复制业务布局。首页专属材质由共享 `AppSkinHeaderArtwork` 解释 `HeaderMaterial`，页面本身不写 `when (skin)`。

**Tech Stack:** Kotlin、Jetpack Compose、Material 3、Android `SharedPreferences`、JUnit4、现有源码契约测试。

## Global Constraints

- 覆盖范围：应用骨架、首页、流水与录入、分析与详情、设置与辅助页、App 内 Material 弹层、底部表单、原生 `EditText` 与 App 发起的日期窗。
- 明确不受影响：系统截图悬浮窗、通知、Android 系统权限界面、账本数据、Room、汇率、统计口径、导入导出协议、备份恢复协议。
- 共用现有布局、功能位置、点击区域、导航语义、字段顺序、金额精度与状态文案；不得为皮肤复制页面或业务组件。
- 每个常规界面使用一个主色和一个强调色；多色仅允许出现在具有分类语义的图表、分类图标和来源图标中。
- 皮肤偏好只保存在独立 `SharedPreferences`，不进入 `SharedPreferencesAppSettingsSnapshotStore`、完整备份或便携账本。
- 所有业务风险色都必须同时保留文案或图标语义；不得只靠红绿颜色表达结果。
- 本计划确认前不修改生产代码；执行时严格测试先行。设备验证另需南烛枫明确授权，只允许可见模拟器和 `adb install -r`，不得卸载或清数据。
- 当前红灯契约 `AppSkinTest.kt` 尚未执行；不得把计划、红灯源码、编译、构建或设备安装互相外推为实现完成。

## 2026-07-16 真实资产修订执行段（当前唯一执行入口）

> **优先级：** 最新修订规格 `docs/superpowers/specs/2026-07-16-nanfengji-six-skins-design.md` > 本执行段 > 下方历史 Task 1–10。下方已勾选内容只证明旧 token / Canvas 方案曾完成对应代码与构建，不证明最终六套视觉已经完成。凡是与本执行段冲突的旧要求均停止执行，尤其是 Task 4 的“用 Canvas 实现六种无位图材质”和 Task 7 的“设置页常驻六项选择器”。

**当前检查点：** 分支 `codex/nanfengji-six-skins-design-red-contract-checkpoint-20260716`，视觉 WIP 为 `2754771`，迁移交接为 `d047ba0`。六张 `1983 × 793` 正式头图和最终红灯契约已存在；生产代码仍是旧 Canvas 与设置页常驻六卡。

### Revision Task A：在 Mac 真实 checkout 复现最终红灯

- [ ] 安装并确认 JDK 17、Android SDK Platform 35、Gradle Wrapper 8.7 可用；只生成本机 `local.properties`，不复制 Windows SDK、模拟器或 ASCII 镜像。
- [ ] 运行 `AppSkinTest`、`AppSkinVisualRecipeContractTest`、`HomeSkinLayoutContractTest`、`AppSkinPickerContractTest`。
- [ ] 预期功能红灯为 7 项：正式资产接线 2 项、皮肤弹窗 3 项、四字名称 1 项、视觉配方 1 项。资源尺寸测试在真实 checkout 必须读取六张现有资源，不接受 Windows 镜像通配遗漏噪声。

### Revision Task B：建立视觉配方唯一所有者

- [ ] 在 `AppSkin.kt` 新增非空 `AppSkinVisualRecipe`，每个 `AppSkin` 枚举项持有唯一 `visualRecipe` 与正式 `R.drawable.skin_header_*` 资源；用户可见名称固定为 `玄岩浮影 / 青林木语 / 枫绯凝霜 / 绛绡叠韵 / 铜棕弦影 / 青玉流岚`。
- [ ] 在 `Theme.kt` 新增 `LocalAppSkinVisualRecipe`，根主题与 `LocalAppSkinTokens` 同时提供当前配方；页面不得解释皮肤 ID，也不得私建第二套材质规则。
- [ ] 配方只拥有材质、资产、颜色层级、边缘、阴影与内部装饰，不得拥有页面宽高、边距、字段顺序、触控区域、导航或业务状态。

### Revision Task C：用正式资产替换旧 Canvas 并锁定首页几何

- [ ] `AppSkinHeaderArtwork` 改为消费 `AppSkinVisualRecipe`，使用 `painterResource(recipe.headerArtworkRes)` 与 `ContentScale.Crop`；移除正式路径中的 `Canvas`、`Path` 和 `when (material)`。
- [ ] `HomeScreen` 只读取 `LocalAppSkinTokens` 与 `LocalAppSkinVisualRecipe`，顶部统一 `148.dp` 高、`RoundedCornerShape(24.dp)`、`17.dp` 内边距；六套共享完全相同的 Modifier、文字/按钮/NZF 锚点和触控区域。
- [ ] 资源只在顶部槽位内部裁切，不作为整屏背景，不覆盖标题、金额或主要操作。

### Revision Task D：改为紧凑入口与皮肤弹窗

- [ ] 设置页删除常驻 `AppSkinPicker` 六卡，只保留 `SkinPickerSettingRow`：显示当前四字名称、简短预览和进入箭头。
- [ ] 新增 `AppSkinPickerDialog`：标题“选择视觉皮肤”，按 `AppSkin.entries` 展示六项真实头图缩略图、双强调色与“已使用”状态；默认两列，窄屏或 `fontScale > 1.3f` 时单列。
- [ ] 选择只调用根 `onSkinSelected(skin)`，立即应用、持久化并关闭；不得直接读写 SharedPreferences，不改变设置页其他动作和危险操作守卫。

### Revision Task E：全 App 回归与最终验收

- [ ] 重跑皮肤、共享表面、首页、流水/录入、分析、设置、模态面、导航和统一表单契约；确认记一笔与编辑流水继续复用同一视觉组件，金额精度、字段顺序和保存规则不变。
- [ ] 运行 `:app:compileDebugAndroidTestKotlin` 与 `:app:assembleDebug`；编译和构建结果与 JVM 契约分开记录。
- [ ] 经南烛枫授权后，仅向前台可见模拟器执行 `adb install -r`，不卸载、不清数据；完成重启保持与 6 × 7 视觉矩阵，逐套检查首页、流水、记一笔/编辑、分析、设置/辅助页、App 内弹层和日期窗。
- [ ] 对照截图必须使用同一视口、字体缩放、数据状态与滚动位置。顶部外接矩形宽高误差为 0，内部功能锚点误差不超过 2 dp；视觉差异只允许来自材质、配色和局部装饰。
- [ ] 最终只更新受影响的所有权表与 `CURRENT_HANDOFF.md`，分开记录已实现、定向契约、构建、模拟器和未验证边界；系统悬浮窗、通知、Android 权限界面、账本数据与协议仍明确排除。

### Revision Task F：全幅头图与轻量主题白卡（2026-07-16 已确认）

**Files:**

- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/home/HomeSkinLayoutContractTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/theme/AppSkinTest.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/AppSkinHeaderArtwork.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/theme/AppSkin.kt`
- Modify: `docs/superpowers/specs/2026-07-16-nanfengji-six-skins-design.md`

**Consumes:** `AppSkinVisualRecipe.headerArtworkRes`、`AppSkinTokens.background/surface/surfaceRaised/calendarCell`。

**Produces:** 六套共用的全幅头图渲染与“低饱和灰白背景 / 明亮近白卡片 / 清晰日历格”令牌层级；不新增皮肤 ID 分支或页面几何。

- [ ] **Step 1: 写入红灯合同。** `HomeSkinLayoutContractTest` 要求头图为 `ContentScale.FillBounds`，并断言首页没有 `.background(colors.heavySurface)` 作为头图底衬；`AppSkinTest` 要求每套 `surface` 和 `calendarCell` 都比 `background` 至少亮 `0.035f`，且暖色皮肤背景与中性白的距离小于森林/青玉皮肤。

- [ ] **Step 2: 在本机运行红灯。**

  ```bash
  ./gradlew --no-daemon --max-workers=1 :app:testDebugUnitTest \
    --tests '*HomeSkinLayoutContractTest' --tests '*AppSkinTest' --console=plain
  ```

  预期：因仍使用 `ContentScale.Crop`、`heavySurface` 底衬以及旧色板而失败。

- [ ] **Step 3: 最小生产实现。** `AppSkinHeaderArtwork` 用 `ContentScale.FillBounds` 让六张资源完整填满固定槽位；`NanzhufengHero` 将 `AppSkinHeaderArtwork` 放到圆角卡片满尺寸底层，内容 `Column` 与 `NZF` 继续单独使用 `HeroContentPadding`。移除头图外围的 `colors.heavySurface` 背景。仅在 `AppSkinTokens` 的六组基础值中提高 `surface`、`surfaceRaised`、`calendarCell` 明度并弱化暖色 `background` 色相；森林和青玉保留稍高但克制的色相差。

- [ ] **Step 4: 运行绿灯与全量皮肤回归。**

  ```bash
  ./gradlew --no-daemon --max-workers=1 :app:testDebugUnitTest \
    --tests '*AppSkin*' --tests '*HomeSkinLayoutContractTest' \
    --tests '*ModalSurfaceContractTest' --tests '*UiLayoutMetricsTest' \
    --tests '*HomeInteractionContractTest' --tests '*LedgerFilterAssemblyContractTest' \
    --tests '*AnalyticsFilterAssemblyContractTest' --tests '*SettingsRootInteractionContractTest' \
    --tests '*AppNavigationBoundaryContractTest' --tests '*UnifiedFormBoundaryContractTest' --console=plain
  ```

  预期：全部通过；金额、字段、导航和存储测试不出现回归。

- [ ] **Step 5: 编译和可见模拟器验收。** 运行 `:app:compileDebugAndroidTestKotlin :app:assembleDebug`，仅使用 `adb -s emulator-5554 install -r` 覆盖安装。对六套皮肤逐一确认顶部主图完整、四周无深色边、白卡明显亮于背景、消费日历/日期格可清晰分辨；重启应用确认最后选择保持。不得保存账目或导入任何文件。

## 视觉令牌合同

`AppSkinTokens` 固定包含下列字段，页面不得另建同义结构色：

```kotlin
@Immutable
data class AppSkinTokens(
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val heavySurface: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textOnHeavy: Color,
    val outline: Color,
    val divider: Color,
    val inputSurface: Color,
    val modalSurface: Color,
    val scrim: Color,
    val calendarCell: Color,
    val calendarSelected: Color,
    val navContainer: Color,
    val navSelected: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val chartPalette: List<Color>,
    val headerMaterial: HeaderMaterial,
    val backgroundDecorationAlpha: Float
)
```

六套基础调色板锁定如下；实现可通过 `copy(alpha = …)` 生成弱层级，不得新增第三个竞争强调色：

| 皮肤 | background | surface | heavySurface | primaryAccent | secondaryAccent | textPrimary | headerMaterial |
|---|---|---|---|---|---|---|---|
| `CHARCOAL_RELIEF` | `#F2EFEA` | `#FFFDFC` | `#2B2522` | `#6ECC54` | `#EB5C20` | `#261F1C` | `CHARCOAL_RELIEF` |
| `FOREST_MAPLE` | `#EDF2E8` | `#FFFCF6` | `#1F4D3B` | `#2F6A4A` | `#D87832` | `#203329` | `WOOD_FELT_MAPLE` |
| `BURGUNDY_FROST` | `#F5ECEF` | `#FFFAF5` | `#470125` | `#982A54` | `#EB5C20` | `#351520` | `FROST_CURVE` |
| `BURGUNDY_RIBBON` | `#F1E8EB` | `#FFF9F5` | `#35001C` | `#7D153E` | `#F9D46C` | `#32131E` | `RIBBON_LEAF` |
| `BROWN_CONTOUR` | `#F0EAE4` | `#FFFDF9` | `#4A2D22` | `#018B8D` | `#C77A3F` | `#30221D` | `COPPER_CONTOUR` |
| `JADE_SATIN` | `#E8F0ED` | `#FAFBF7` | `#234B47` | `#018B8D` | `#EB5C20` | `#203330` | `JADE_SATIN` |

派生规则固定为：`surfaceRaised` 比 `surface` 稍暖或稍亮；`outline` / `divider` 从 `textPrimary` 以 10% / 7% 混入 `surface`；`inputSurface` 与 `modalSurface` 使用 `surfaceRaised`；`calendarCell` 必须满足 `luminance() > 0.78f`；`calendarSelected` 使用主色的浅混合而不是整块高饱和；导航使用 `heavySurface`，选中态使用 `secondaryAccent`（`FOREST_MAPLE` 使用其橙色强调）；成功、警告、错误分别以 `#21865B`、`#A85B00`、`#B3261E` 为基线并保证可读性。图表色从主色、强调色、克莱因蓝 `#002FA7`、提香红 `#D34947`、中布化黄 `#F9D46C`、蒂芙尼蓝 `#71E2D1` 组成，图表之外不得同屏平铺这组颜色。

---

### Task 1: 让现有红灯契约准确命中皮肤身份、完整令牌与本机存储

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/theme/AppSkin.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/theme/AppSkinPreferenceStore.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/theme/AppSkinTest.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/theme/AppSkinPreferenceStoreContractTest.kt`

**Interfaces:**
- Produces: `enum class AppSkin(val id: String, val displayName: String, val tokens: AppSkinTokens)`。
- Produces: `AppSkin.fromStoredId(storedId: String?): AppSkin`，未知值和空值回退 `CHARCOAL_RELIEF`。
- Produces: `class AppSkinPreferenceStore` 的 `read(): AppSkin` 与 `write(skin: AppSkin)`。
- Produces: `enum class HeaderMaterial` 和上节固定字段的 `AppSkinTokens`。

- [x] **Step 1: 修正并扩展红灯测试，但仍不创建生产类型**

  在 `AppSkinTest.kt` 增加 `import androidx.compose.ui.graphics.luminance`，保留六个稳定 ID 与未知值回退断言，并增加：每套 `chartPalette.size >= 6`、`background != surface`、`textPrimary != background`、`backgroundDecorationAlpha in 0f..0.08f`、六个 `headerMaterial` 互不重复。

- [x] **Step 2: 写存储源码契约红灯**

  `AppSkinPreferenceStoreContractTest.kt` 必须读取生产源码并断言以下稳定边界：

  ```kotlin
  assertTrue(source.contains("private const val PREFERENCE_NAME = \"app_skin_preferences\""))
  assertTrue(source.contains("private const val KEY_SELECTED_SKIN = \"selected_skin\""))
  assertTrue(source.contains("AppSkin.fromStoredId("))
  assertFalse(source.contains("SharedPreferencesAppSettingsSnapshotStore"))
  ```

- [x] **Step 3: 运行红灯测试**

  Run: `gradlew.bat :app:testDebugUnitTest --tests "*AppSkinTest" --tests "*AppSkinPreferenceStoreContractTest"`

  Expected: FAIL；失败原因只允许是 `AppSkin` / `AppSkinTokens` / `AppSkinPreferenceStore` 尚不存在或存储契约尚未满足。

- [x] **Step 4: 最小实现身份、令牌和持久化**

  `AppSkin.kt` 按视觉令牌合同实现六个枚举项；稳定解析只允许：

  ```kotlin
  companion object {
      fun fromStoredId(storedId: String?): AppSkin =
          entries.firstOrNull { it.id == storedId } ?: CHARCOAL_RELIEF
  }
  ```

  `AppSkinPreferenceStore.kt` 使用独立偏好文件：

  ```kotlin
  class AppSkinPreferenceStore internal constructor(
      private val preferences: SharedPreferences
  ) {
      constructor(context: Context) : this(
          context.getSharedPreferences(PREFERENCE_NAME, Context.MODE_PRIVATE)
      )

      fun read(): AppSkin = AppSkin.fromStoredId(
          preferences.getString(KEY_SELECTED_SKIN, null)
      )

      fun write(skin: AppSkin) {
          preferences.edit().putString(KEY_SELECTED_SKIN, skin.id).apply()
      }
  }
  ```

- [x] **Step 5: 重跑定向测试并停在领域契约层**

  Run: 与 Step 3 相同。

  Expected: PASS；此时只能报告“皮肤身份、令牌和本机存储领域契约通过”，不能报告主题已接线。

- [x] **Step 6: 创建本地检查点提交**

  ```text
  test/feat scope: AppSkinTest.kt, AppSkin.kt, AppSkinPreferenceStore.kt, AppSkinPreferenceStoreContractTest.kt
  commit message: feat: define Nanfengji app skin contracts
  ```

---

### Task 2: 将皮肤状态接到应用根主题，保证即时切换与重启保持

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/theme/Theme.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/theme/AppSkinRootWiringContractTest.kt`

**Interfaces:**
- Consumes: `AppSkinPreferenceStore.read/write`、`AppSkin.tokens`。
- Produces: `LocalAppSkin`、`LocalAppSkinTokens`、`ExpenseCaptureTheme(skin: AppSkin, content)`。
- Produces: `SettingsScreen(selectedSkin: AppSkin, onSkinSelected: (AppSkin) -> Unit, …)` 的根回调，Task 7 实现选择器。

- [x] **Step 1: 写根接线红灯**

  契约测试断言：Application 只创建一个 `appSkinPreferenceStore`；Activity 用 `remember` 读取一次当前值；`ExpenseCaptureTheme(skin = selectedSkin)` 包住整棵 Compose 树；设置回调先写 store 再更新 `selectedSkin`；不得把皮肤放进 ViewModel、Room 或备份设置快照。

- [x] **Step 2: 运行根接线测试确认失败**

  Run: `gradlew.bat :app:testDebugUnitTest --tests "*AppSkinRootWiringContractTest"`

  Expected: FAIL，缺少根主题参数和状态接线。

- [x] **Step 3: 实现 CompositionLocal 与 Material 3 映射**

  `Theme.kt` 使用：

  ```kotlin
  val LocalAppSkin = staticCompositionLocalOf { AppSkin.CHARCOAL_RELIEF }
  val LocalAppSkinTokens = staticCompositionLocalOf { AppSkin.CHARCOAL_RELIEF.tokens }

  @Composable
  fun ExpenseCaptureTheme(
      skin: AppSkin,
      content: @Composable () -> Unit
  ) {
      val tokens = skin.tokens
      CompositionLocalProvider(
          LocalAppSkin provides skin,
          LocalAppSkinTokens provides tokens
      ) {
          MaterialTheme(
              colorScheme = lightColorScheme(
                  primary = tokens.primaryAccent,
                  onPrimary = Color.White,
                  secondary = tokens.secondaryAccent,
                  background = tokens.background,
                  surface = tokens.surface,
                  surfaceVariant = tokens.surfaceRaised,
                  outline = tokens.outline,
                  error = tokens.error
              ),
              typography = rememberAppTypography(),
              content = content
          )
      }
  }
  ```

- [x] **Step 4: 在 Application 和 MainActivity 建立唯一状态链**

  Application 新增只读公开属性并在 `onCreate` 初始化；Activity 的 `setContent` 顶部使用：

  ```kotlin
  var selectedSkin by remember {
      mutableStateOf(app.appSkinPreferenceStore.read())
  }
  ExpenseCaptureTheme(skin = selectedSkin) {
      Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background
      ) { /* existing navigation tree unchanged */ }
  }
  ```

  向 `SettingsScreen` 传递：

  ```kotlin
  selectedSkin = selectedSkin,
  onSkinSelected = { skin ->
      app.appSkinPreferenceStore.write(skin)
      selectedSkin = skin
  }
  ```

- [x] **Step 5: 重跑根接线与 Task 1 测试**

  Expected: PASS；只报告“根主题与本机状态入口已实现、JVM 源码契约通过”。

- [x] **Step 6: 创建本地检查点提交**

  `commit message: feat: wire app skin through root theme`

---

### Task 3: 收敛共享结构色、输入、导航和 App 内日期窗

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/SuishoujiStyle.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/AppSurfaceBackground.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionCard.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/FilterControls.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/SectionHeader.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/NativeFormTextField.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/AppDatePickerDialog.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/navigation/MainBottomBar.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCard.kt`（仅迁移 App 内日期窗模态面）
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt`（仅迁移筛选底表与日期窗入口）
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt`（仅迁移底表与日期窗入口）
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditBottomSheet.kt`（仅迁移模态面）
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt`（仅迁移筛选底表与日期窗入口）
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/CategoryManagerScreen.kt`（仅迁移编辑对话框模态面）
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`（仅迁移对话框与日期窗入口）
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SubscriptionPlansScreen.kt`（仅迁移对话框与日期窗入口）
- Modify: `app/src/main/res/values/themes.xml`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/ModalSurfaceContractTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionCardContractTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/common/FilterControlsContractTest.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/theme/SharedSkinSurfaceContractTest.kt`

> 顺序补正：旧模态常量和白色日期窗入口一旦从共享层移除，现有调用页必须在同一阶段机械迁移才能保持源码可编译；其余页面结构视觉仍分别留在 Task 4–7。

**Interfaces:**
- Consumes: `LocalAppSkinTokens.current`。
- Preserves: `SuishoujiColors` 仅保留分类、来源、地区、业务状态等稳定语义色；不再拥有背景、卡面、正文、边框、模态面或导航结构色。
- Produces: `showAppDatePicker(context, initialDate, colors, onDateSelected)`；调用方传入当前 token 的 `modalSurface`、`primaryAccent`、`textPrimary`。

- [x] **Step 1: 把旧纯白模态契约改写为 token 所有权红灯**

  删除 `modalSurfaceTokenIsPureWhite`；新断言要求所有 Compose `AlertDialog`、`ModalBottomSheet` 和日期窗使用 `LocalAppSkinTokens` 或根 Material 主题，原生 helper 不再引用 `Theme_ExpenseCaptureSystem_WhiteDatePicker`。

- [x] **Step 2: 写共享表面红灯矩阵**

  对八个共享文件逐一断言包含 `LocalAppSkinTokens.current`，并禁止以下结构常量继续出现在业务 UI：`SuishoujiColors.Background`、`Surface`、`Glass`、`GlassStrong`、`TextPrimary`、`TextSecondary`、`WarmLine`、`CardDepth`、`ModalSurface`。

- [x] **Step 3: 运行共享契约确认失败**

  Run: `gradlew.bat :app:testDebugUnitTest --tests "*ModalSurfaceContractTest" --tests "*SharedSkinSurfaceContractTest" --tests "*GroupedActionCardContractTest" --tests "*FilterControlsContractTest"`

  Expected: FAIL，明确列出仍由旧常量或硬编码结构色控制的共享组件。

- [x] **Step 4: 按固定映射迁移共享组件**

  每个 Composable 顶部只取一次 `val colors = LocalAppSkinTokens.current`，机械映射如下：

  ```text
  SuishoujiColors.Background -> colors.background
  SuishoujiColors.Surface / Glass -> colors.surface
  SuishoujiColors.GlassStrong / CardDepth -> colors.surfaceRaised
  SuishoujiColors.TextPrimary -> colors.textPrimary
  SuishoujiColors.TextSecondary -> colors.textSecondary
  SuishoujiColors.WarmLine -> colors.outline or colors.divider
  SuishoujiColors.ModalSurface -> colors.modalSurface
  structural Color.White -> colors.surface or colors.textOnHeavy, according to role
  Color(0xFF171928) navigation -> colors.navContainer
  Color(0xFFF19A45) navigation selected/create -> colors.navSelected
  ```

  `NativeFormTextField.update` 必须同步 `setTextColor`、`setHintTextColor`，避免只在 factory 创建时应用第一套皮肤。

- [x] **Step 5: 让原生日期窗消费当前皮肤**

  helper 接收：

  ```kotlin
  data class AppDatePickerColors(
      val container: Color,
      val accent: Color,
      val text: Color
  )
  ```

  `DatePickerDialog` 显示后设置窗口背景、确认/取消按钮色，并把 XML 主题改为中性基础 `Theme.ExpenseCaptureSystem.DatePicker`；不修改日期选择语义、初始日期或回调。

- [x] **Step 6: 重跑共享契约与既有布局契约**

  追加运行：`*UiLayoutMetricsTest`、`*UnifiedFormBoundaryContractTest`、`*AppNavigationBoundaryContractTest`。

  Expected: PASS；导航高度、输入行为、共享组件职责和页面状态边界不变。

- [x] **Step 7: 创建本地检查点提交**

  `commit message: refactor: route shared app surfaces through skin tokens`

---

### Task 4: 实现六套首页顶部材质、卡片和低对比日历

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/AppSkinHeaderArtwork.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCard.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/home/HomeInteractionContractTest.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/home/HomeSkinLayoutContractTest.kt`

**Interfaces:**
- Consumes: `LocalAppSkinTokens.current`、`HeaderMaterial`。
- Produces: `AppSkinHeaderArtwork(material: HeaderMaterial, modifier: Modifier)`；唯一允许解释材质枚举的共享绘制组件。
- Preserves: 四个 `GroupedActionItem` 的今天/本周/本年/全部入口、日历 `CalendarTileAspectRatio = 1f`、顶部卡与模块顺序。

- [x] **Step 1: 写首页红灯契约**

  断言 Home 不含 `when (LocalAppSkin` 或 `when (skin)`；只调用 `AppSkinHeaderArtwork(colors.headerMaterial)`。断言四个流水入口和现有日历比例仍存在；日历普通格从 `colors.calendarCell` 取色，选中格从 `colors.calendarSelected` 取色。

- [x] **Step 2: 运行首页契约确认失败**

  Run: `gradlew.bat :app:testDebugUnitTest --tests "*HomeSkinLayoutContractTest" --tests "*HomeInteractionContractTest" --tests "*SpendingCalendarFormatTest"`

- [x] **Step 3: 用 Canvas 实现六种无位图材质**

  `AppSkinHeaderArtwork` 的 `when (material)` 固定为：炭棕浅浮雕线与枫叶轮廓；木纹/毛毡底与枫叶（禁止松树）；酒红曲线与橙叶；酒红丝带叶（禁止大理石噪声）；铜色等高线与叶脉；烟玉斜向弱高光与橙色缎面徽章。所有绘制 `contentDescription = null`，不得创建新点击区。

- [x] **Step 4: 迁移首页结构色**

  首页顶部、月度统计、共享卡片边框、日历分组面、日期/金额选中态、坐标线和空态按 Task 3 映射消费 tokens；分类/金额业务语义和 `FlatIcon` 色保持原逻辑。

- [x] **Step 5: 重跑首页与日历全部定向契约**

  Expected: PASS；只能报告首页源码契约通过，不能报告六款视觉已在设备验收。

- [x] **Step 6: 创建本地检查点提交**

  `commit message: feat: add six token-driven home materials`

---

### Task 5: 覆盖流水、录入、复核与底部表单页面族

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseCard.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditBottomSheet.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/NonExpenseSection.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/review/CaptureReviewScreen.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/capture/CaptureSkinCoverageContractTest.kt`

**Interfaces:**
- Consumes: `LocalAppSkinTokens.current` 与 Task 3 共享表面。
- Preserves: `LedgerQueryRepository` 只读边界、`LedgerMutationService` 写入边界、金额输入、备注、筛选、复制/退款/删除、复核确认/拒绝和所有导航回调。

- [x] **Step 1: 写页面族覆盖红灯**

  六个文件均须直接消费 `LocalAppSkinTokens.current` 或只由已 token 化共享组件构成；契约禁止在这些文件新增 `AppSkin.`、`when (skin)`、SharedPreferences、Room/DAO 或第二套主题对象。

- [x] **Step 2: 运行红灯与现有业务边界测试**

  Run: `gradlew.bat :app:testDebugUnitTest --tests "*CaptureSkinCoverageContractTest" --tests "*LedgerReadBoundaryContractTest" --tests "*LedgerFilterAssemblyContractTest" --tests "*ExpenseCardRemarkTest" --tests "*ExpenseAmountInputPolicyTest" --tests "*UnifiedFormBoundaryContractTest"`

- [x] **Step 3: 迁移结构视觉，保留业务语义色**

  列表/组卡/空态/加载态/表单/输入焦点/选择态/ModalBottomSheet 依次映射到 `surface`、`surfaceRaised`、`background`、`inputSurface`、`primaryAccent`、`calendarSelected`、`modalSurface`。复制/退款/删除继续分别保留动作语义，但删除色改用 `colors.error`；分类、来源、地区图标继续走现有 `FlatIcon` 与业务映射。

- [x] **Step 4: 更新所有 App 发起日期窗调用**

  `CapturePanelScreen`、`ExpenseEditScreen` 调用 Task 3 的 `showAppDatePicker` 并传当前 tokens；不得改日期范围、时区或 Saver。

- [x] **Step 5: 重跑页面族与业务边界测试**

  Expected: PASS；金额、备注、筛选、写入和复核契约无变化。

- [x] **Step 6: 创建本地检查点提交**

  `commit message: feat: skin ledger capture and review surfaces`

---

### Task 6: 覆盖分析、图表、筛选底表与详情页面族

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/SimpleCharts.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsSkinCoverageContractTest.kt`

**Interfaces:**
- Consumes: `LocalAppSkinTokens.current.chartPalette`、共享 FilterBar / SelectionSheetOption。
- Preserves: `LedgerQueryAggregation` 统计口径、三个筛选器、饼图/条形图交互、详情查询与跳转。

- [x] **Step 1: 写分析页面红灯**

  断言 `SimpleCharts.kt` 不再定义固定 `PiePalette`；`DonutChart` 和 `HorizontalBarChart` 接收或读取 `colors.chartPalette`；`AnalyticsScreen` 的总计卡、指标胶囊、详情卡、ModalBottomSheet 和日期窗消费 tokens。

- [x] **Step 2: 运行红灯与既有分析契约**

  Run: `gradlew.bat :app:testDebugUnitTest --tests "*AnalyticsSkinCoverageContractTest" --tests "*AnalyticsFilterAssemblyContractTest" --tests "*AnalyticsReadBoundaryContractTest"`

- [x] **Step 3: 实现 token 图表与结构表面**

  `DonutChart` 的类别色按索引循环 `chartPalette`，选中扇区仍使用现有 `lerp(color, Color.White, 0.16f)`；坐标、网格、阴影、空态、图例文字和详情卡分别使用 `divider`、`outline`、`heavySurface` 低透明度、`textSecondary`、`textPrimary`。不得改金额、百分比、排序或选择算法。

- [x] **Step 4: 更新分析日期窗并重跑契约**

  使用 `showAppDatePicker`；Expected: PASS，统计与交互边界不变。

- [x] **Step 5: 创建本地检查点提交**

  `commit message: feat: skin analytics charts and details`

---

### Task 7: 增加设置页选择器并覆盖全部设置与辅助页

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/AppSkinPicker.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SubscriptionPlansScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/CategoryManagerScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/BackupRestoreScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/ImageImportReviewScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/importexport/ImportExportScreen.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/SettingsRootInteractionContractTest.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/AppSkinPickerContractTest.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/SettingsSkinCoverageContractTest.kt`

**Interfaces:**
- Consumes: `selectedSkin: AppSkin`、`onSkinSelected: (AppSkin) -> Unit`、`LocalAppSkinTokens.current`。
- Produces: `AppSkinPicker`，使用 `AppSkin.entries` 生成恰好六个两列预览卡。
- Preserves: 设置已有五组顺序、危险操作保护、Debug 诊断保护、订阅/分类/备份/图片复核业务规则。

- [x] **Step 1: 写选择器与设置族红灯**

  `SettingsRootInteractionContractTest` 的顺序变为：`外观与皮肤`、`采集与权限`、`账本与分类`、`导入、导出与备份`、`存储与诊断`、`危险操作`；原有动作和守卫断言全部保留。选择器契约断言 `AppSkin.entries`、`selectedSkin`、`onSkinSelected(skin)`，禁止私有皮肤列表或直接写 SharedPreferences。

- [x] **Step 2: 运行设置族红灯和现有业务契约**

  Run: `gradlew.bat :app:testDebugUnitTest --tests "*AppSkinPickerContractTest" --tests "*SettingsSkinCoverageContractTest" --tests "*SettingsRootInteractionContractTest" --tests "*SettingsScreenLayoutTest" --tests "*BackupRestoreUiStateTest" --tests "*BackupRestoreLayoutMetricsTest" --tests "*ImageImportReviewUiStateTest"`

- [x] **Step 3: 实现六项两列选择器**

  每张卡显示 `displayName`、`heavySurface` 色带、`primaryAccent` 与 `secondaryAccent` 两个小圆点；选中态使用当前皮肤的 `primaryAccent` 边框和“已使用”文字。点击只调用 `onSkinSelected(skin)`，不导航、不写业务数据。窄屏或字体缩放超过 1.3 时退化为单列。

- [x] **Step 4: 迁移设置与辅助页结构视觉**

  设置分组、二级页、状态卡、订阅编辑/下拉菜单/删除确认、分类编辑对话框、备份各状态卡、图片复核表单、ImportExport 页面按 Task 3 映射消费 tokens。所有 `AlertDialog` / `ModalBottomSheet` 使用 `modalSurface`，DropdownMenu 依赖 token 化 Material `surface`；错误、警告、成功分别使用 token 状态色且保留原文案。

- [x] **Step 5: 更新设置与订阅日期窗**

  使用 `showAppDatePicker` 并传当前 tokens，不改日期业务规则。

- [x] **Step 6: 重跑设置族全部定向测试**

  Expected: PASS；设置选择器已接线，已有危险操作、备份和数据协议没有变化。

- [x] **Step 7: 创建本地检查点提交**

  `commit message: feat: add app skin picker and auxiliary page coverage`

---

### Task 8: 建立全 App 覆盖护栏并清除结构色旁路

**Files:**
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/theme/AppSkinCoverageContractTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/ModalSurfaceContractTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/UiLayoutMetricsTest.kt`

**Interfaces:**
- Consumes: Task 3–7 的页面族与共享组件。
- Produces: 六个页面族的可追溯源码矩阵；防止后续页面重新写死结构色或解释皮肤 ID。

- [x] **Step 1: 写全覆盖矩阵测试**

  测试必须列出规格中的每个真实文件，分为 `applicationShell`、`home`、`capture`、`analytics`、`settings`、`modals` 六组；逐个断言它直接消费 token 或只调用已登记的 token 化共享组件。不存在的页面不得虚构，未被 MainActivity 路由但仍保留的 `ImportExportScreen` 标记为“代码存在、当前非主导航入口、仍完成皮肤覆盖”。

- [x] **Step 2: 增加禁止旁路检查**

  业务 UI 文件禁止出现 `AppSkin.CHARCOAL_RELIEF` 等枚举分支、`getSharedPreferences("app_skin_preferences"`、私有 `lightColorScheme`、结构用途的旧 `SuishoujiColors` 常量。允许保留的 `Color(0x…)` 仅限：`FlatIcon` 绘制、分类/来源/地区语义映射、皮肤目录自身；每个允许目录在测试中显式列出。

- [x] **Step 3: 运行全覆盖与布局契约**

  Run: `gradlew.bat :app:testDebugUnitTest --tests "*AppSkin*" --tests "*ModalSurfaceContractTest" --tests "*UiLayoutMetricsTest" --tests "*HomeInteractionContractTest" --tests "*LedgerFilterAssemblyContractTest" --tests "*AnalyticsFilterAssemblyContractTest" --tests "*SettingsRootInteractionContractTest" --tests "*AppNavigationBoundaryContractTest" --tests "*UnifiedFormBoundaryContractTest"`

  Expected: PASS；若旁路扫描命中，只修改命中的结构视觉，不扩大到业务色或图标重绘。

- [x] **Step 4: 创建本地检查点提交**

  `commit message: test: enforce full app skin coverage`

---

### Task 9: 做最小构建验证，并在另行授权后完成可见模拟器视觉验收

**Files:**
- No production file changes unless verification reveals a scoped skin defect.
- Create after authorization: `artifacts/skin-validation/2026-07-16/` screenshots only if the project现有交付规则允许保存；否则截图留在任务证据，不纳入 Git。

- [x] **Step 1: 运行皮肤与受影响契约集合**

  Run: Task 8 Step 3 的命令。

  Expected: PASS，记录实际测试数量；不得写成全仓库 JVM 回归。

- [x] **Step 2: 编译 Android 测试源码并构建 Debug APK**

  Run: `gradlew.bat :app:compileDebugAndroidTestKotlin :app:assembleDebug`

  Expected: BUILD SUCCESSFUL；单独报告“Android 测试源码编译与 Debug 构建通过”。如果中文路径仍触发既有编码问题，只在现有 ASCII 镜像机制下验证并记录环境差异，不改业务代码绕过。

- [ ] **Step 3: 在设备操作前停下取得南烛枫授权**

  明确询问：是否允许向可见 `ExpenseCapture_API35` / `emulator-5554` 使用 `adb install -r` 覆盖安装并打开 App。未授权时本 Task 停在构建等级。

- [ ] **Step 4: 覆盖安装与重启保持检查**

  授权后只执行 `adb install -r <debug-apk>`；不卸载、不清数据。逐套选择后重启 App，确认最后选择保持。

- [ ] **Step 5: 完成 6 × 7 视觉矩阵**

  每套皮肤在相同视口、相同示例状态检查：应用骨架/首页、流水列表与筛选底表、记一笔/编辑底表、分析与详情、设置及一个辅助页、AlertDialog/DropdownMenu、日期窗。检查文字对比、禁用/错误/警告/成功、输入焦点、导航选中、普通日历格弱化、金额完整精度；不写真实账、不导入、不联网、不触发备份恢复、不操作系统悬浮窗或通知。

- [ ] **Step 6: 止损**

  同一视觉缺陷两次最小修复无效，停止补色值或局部条件，回查 token 所有权和覆盖矩阵后请示南烛枫。

---

### Task 10: 更新所有权与最终交接

**Files:**
- Modify: `docs/architecture-governance.md`
- Modify: `docs/CURRENT_HANDOFF.md`
- Modify: `docs/next-codex-prompt.md`

- [ ] **Step 1: 更新唯一所有者表**

  新增“App 视觉皮肤”条目：`AppSkin`、`AppSkinPreferenceStore`、`AppSkinTokens` / `LocalAppSkinTokens`；消费者为全部 Compose 页面与 App 内弹层；禁止页面解释皮肤 ID、复制布局或把偏好写入账本备份。

- [ ] **Step 2: 按实际证据更新动态交接**

  分开记录：已实现、皮肤定向契约、Android 测试源码编译、Debug 构建、模拟器覆盖安装、六套视觉矩阵、重启持久化、未验证的真实设备与系统界面排除项。未执行的层级写“未运行”，不得引用 `72735ad` 的旧构建/设备结果冒充本任务证据。

- [ ] **Step 3: 文档和工作区最小检查**

  Run: `git diff --check -- ExpenseCaptureSystem/docs ExpenseCaptureSystem/app/src`

  Run: `git status --short`

  Expected: 无新增空白错误；只出现本计划登记的文件。

- [ ] **Step 4: 停止**

  报告改动文件、唯一所有者、实际验证等级、未验证边界和任何文档冲突；不自动继续截图专项、汇率、云同步、物理模块拆分或其他候选任务。

## Plan Self-Review

- 规格覆盖：六个页面族、所有已发现 App 内对话框/底部表单、原生输入、日期窗、即时切换与重启持久化均有对应 Task。
- 明确排除：系统截图悬浮窗、通知、系统权限、数据库和数据协议没有被纳入皮肤实现。
- 现有冲突：`ModalSurfaceContractTest` 的“纯白唯一模态面”已安排在 Task 3 先改为 token 所有权；旧计划偏首页/设置页的问题由 Task 5–8 补齐。
- 类型一致：`AppSkin.tokens`、`LocalAppSkinTokens`、`HeaderMaterial`、`AppDatePickerColors`、`selectedSkin/onSkinSelected` 在首次定义后保持同名。
- 占位检查：计划没有未定义的待填实现；每个生产改动都有红灯、最小实现、定向验证与停止边界。
