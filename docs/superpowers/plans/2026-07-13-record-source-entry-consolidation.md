<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Record Source Entry Consolidation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make "记录来源" the only settings-home entry for screenshot auto capture, image import, and import reports.

**Architecture:** `SettingsRootScreen` stops rendering the duplicate screenshot card. An internal immutable presentation spec supplies the record-source card title, subtitle, and screenshot metric label so its text is regression-tested without changing navigation or capture behavior.

**Tech Stack:** Kotlin, Jetpack Compose, JUnit 4, Gradle Android unit tests.

## Global Constraints

- Modify only `SettingsScreen.kt` and `SettingsScreenLayoutTest.kt`.
- Preserve the existing record-source route, screenshot enable/disable controls, permissions, and recent-evidence detail page.
- Do not touch screenshot OCR, ledger data, device data, navigation routes, or the current Meituan diagnosis files.
- Run JVM assertions only from `C:\nfg-ecs-unified-analysis-20260713`; record them separately from real-device results.

---

### Task 1: Consolidate the Settings Home Entry

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt:237-299,1117-1161`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreenLayoutTest.kt:13-19`

**Interfaces:**
- Consumes: existing `onOpenSources: () -> Unit` route callback.
- Produces: `recordSourceEntrySpec(): RecordSourceEntrySpec`, used by `SourceEntryCard` and the unit test.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test
fun recordSourceEntryPlacesScreenshotAsThePrimaryPath() {
    val entry = recordSourceEntrySpec()

    assertEquals("记录来源", entry.title)
    assertEquals("截图+OCR 自动收录（主路径）、图片导入与最近报告。", entry.subtitle)
    assertEquals("截图主路径", entry.screenshotMetricLabel)
}
```

- [ ] **Step 2: Verify the test fails**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME='C:\Users\Administrator\AppData\Local\Android\Sdk'
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.ui.settings.SettingsScreenLayoutTest.recordSourceEntryPlacesScreenshotAsThePrimaryPath" --no-daemon
```

Expected: compilation fails because `recordSourceEntrySpec` does not exist.

- [ ] **Step 3: Implement the minimal presentation change**

```kotlin
internal data class RecordSourceEntrySpec(
    val title: String,
    val subtitle: String,
    val screenshotMetricLabel: String
)

internal fun recordSourceEntrySpec() = RecordSourceEntrySpec(
    title = "记录来源",
    subtitle = "截图+OCR 自动收录（主路径）、图片导入与最近报告。",
    screenshotMetricLabel = "截图主路径"
)
```

Remove `rootCaptureEntrySpec()` and its `SettingCard` from `SettingsRootScreen`. Read this new spec in `SourceEntryCard` for the title, subtitle, and first `SourceMetricChip`; retain its existing `onClick = onOpenSources` route.

- [ ] **Step 4: Verify the test passes**

Run the command from Step 2. Expected: one test passes.

- [ ] **Step 5: Verify changed-file whitespace and commit**

```powershell
git diff --check -- app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreenLayoutTest.kt
git add app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreenLayoutTest.kt
git commit -m "refactor: consolidate record source entry"
```

Expected: no whitespace errors; the commit contains only the two UI-entry files.

## Self-Review

- Spec coverage: the plan removes the duplicate card, preserves the existing detail route and controls, and updates the record-source copy and screenshot label.
- Placeholder scan: no incomplete tasks or unspecified implementation choices remain.
- Type consistency: `RecordSourceEntrySpec` and `recordSourceEntrySpec()` are defined and consumed by both the Compose card and the test.
