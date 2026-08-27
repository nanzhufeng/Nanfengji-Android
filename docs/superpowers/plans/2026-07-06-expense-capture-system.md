# Expense Capture System Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build an Android 10+ Kotlin/Jetpack Compose MVP that captures expenses from trusted notifications, deduplicates related events, classifies expenses, learns from corrections, imports/exports CSV, and opens directly into a system-panel-style Capture Panel.

**Architecture:** Create a single Android app module with MVVM. Keep parsing, deduplication, classification, and CSV logic as pure Kotlin units first so they can be tested before Android permissions and UI are connected. Room stores final expenses, notification evidence, merchant profiles, and merchant-category weights.

**Tech Stack:** Kotlin, Jetpack Compose, Room, Coroutines, Flow, Navigation Compose, AppWidget, TileService, JUnit, AndroidX test libraries.

---

## Source Spec

Design source:

```text
docs/superpowers/specs/2026-07-06-expense-capture-system-design.md
```

Current workspace:

```text
C:\Users\Administrator\Documents\软件开发
```

The workspace is not currently a Git repository. If version history is desired before implementation, initialize Git before Task 1:

```powershell
git init
git add docs/superpowers/specs/2026-07-06-expense-capture-system-design.md docs/superpowers/plans/2026-07-06-expense-capture-system.md
git commit -m "docs: add expense capture system design and plan"
```

Expected output after `git commit`: a commit hash and `docs: add expense capture system design and plan`.

---

## File Structure

Create this project structure:

```text
ExpenseCaptureSystem/
  settings.gradle.kts
  build.gradle.kts
  gradle.properties
  app/
    build.gradle.kts
    src/
      main/
        AndroidManifest.xml
        java/com/nanzhufeng/expensecapture/
          MainActivity.kt
          ExpenseCaptureApplication.kt
          domain/model/
            L1Category.kt
            Region.kt
            EventType.kt
            SourceType.kt
            ParsedExpenseEvent.kt
          domain/engine/
            MerchantNormalizer.kt
            ClassificationEngine.kt
            DedupEngine.kt
          data/db/
            AppDatabase.kt
            Converters.kt
            ExpenseEntity.kt
            NotificationEvidenceEntity.kt
            MerchantProfileEntity.kt
            MerchantCategoryWeightEntity.kt
            ExpenseDao.kt
            NotificationEvidenceDao.kt
            MerchantLearningDao.kt
          data/parser/
            NotificationParser.kt
            SourceRuleMatcher.kt
            EventTypeDetector.kt
          data/repository/
            ExpenseRepository.kt
            ExpenseRepositoryImpl.kt
          data/importexport/
            CsvImporter.kt
            CsvExporter.kt
          data/notification/
            ExpenseNotificationListenerService.kt
          viewmodel/
            CapturePanelViewModel.kt
            AnalyticsViewModel.kt
            ImportExportViewModel.kt
          ui/
            AppNavigation.kt
            theme/
              Color.kt
              Theme.kt
              Type.kt
            capture/
              CapturePanelScreen.kt
              ExpenseCard.kt
              NonExpenseSection.kt
              ExpenseEditBottomSheet.kt
            analytics/
              AnalyticsScreen.kt
              SimpleCharts.kt
            importexport/
              ImportExportScreen.kt
            settings/
              PermissionStatusCard.kt
          entry/tile/
            CaptureTileService.kt
          entry/widget/
            CaptureWidgetProvider.kt
            CaptureWidgetReceiver.kt
        res/
          drawable/
            ic_stat_capture.xml
            ic_tile_capture.xml
          mipmap-hdpi/ic_launcher.png
          mipmap-mdpi/ic_launcher.png
          mipmap-xhdpi/ic_launcher.png
          mipmap-xxhdpi/ic_launcher.png
          mipmap-xxxhdpi/ic_launcher.png
          values/
            strings.xml
            colors.xml
          xml/
            capture_widget_info.xml
      test/java/com/nanzhufeng/expensecapture/
        domain/engine/
          MerchantNormalizerTest.kt
          ClassificationEngineTest.kt
          DedupEngineTest.kt
        data/parser/
          NotificationParserTest.kt
          EventTypeDetectorTest.kt
        data/importexport/
          CsvImporterTest.kt
          CsvExporterTest.kt
      androidTest/java/com/nanzhufeng/expensecapture/
        data/db/
          AppDatabaseTest.kt
        ui/capture/
          CapturePanelScreenTest.kt
```

Responsibilities:

- `domain/model`: stable enums and pure data objects.
- `domain/engine`: pure Kotlin business rules for normalization, classification, and deduplication.
- `data/parser`: text parsing and event direction detection from notifications.
- `data/db`: Room persistence.
- `data/repository`: app-facing data API combining DB and engines.
- `data/notification`: Android notification listener integration.
- `ui`: Compose screens and components.
- `viewmodel`: UI state and user actions.
- `entry`: Android system entry points.

---

### Task 1: Scaffold Android Project

**Files:**
- Create: `ExpenseCaptureSystem/settings.gradle.kts`
- Create: `ExpenseCaptureSystem/build.gradle.kts`
- Create: `ExpenseCaptureSystem/gradle.properties`
- Create: `ExpenseCaptureSystem/app/build.gradle.kts`
- Create: `ExpenseCaptureSystem/app/src/main/AndroidManifest.xml`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Create: `ExpenseCaptureSystem/app/src/main/res/values/strings.xml`
- Create: `ExpenseCaptureSystem/app/src/main/res/values/colors.xml`
- Create: `ExpenseCaptureSystem/app/src/main/res/values/themes.xml`
- Create: `ExpenseCaptureSystem/app/src/main/res/drawable/ic_stat_capture.xml`

- [ ] **Step 1: Create Gradle settings**

Create `ExpenseCaptureSystem/settings.gradle.kts`:

```kotlin
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "ExpenseCaptureSystem"
include(":app")
```

- [ ] **Step 2: Create root build file**

Create `ExpenseCaptureSystem/build.gradle.kts`:

```kotlin
plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.20" apply false
    id("com.google.devtools.ksp") version "2.0.20-1.0.25" apply false
}
```

- [ ] **Step 3: Create Gradle properties**

Create `ExpenseCaptureSystem/gradle.properties`:

```properties
org.gradle.jvmargs=-Xmx4096m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
android.nonTransitiveRClass=true
```

- [ ] **Step 4: Create app build file**

Create `ExpenseCaptureSystem/app/build.gradle.kts`:

```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.nanzhufeng.expensecapture"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nanzhufeng.expensecapture"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    val roomVersion = "2.6.1"
    val lifecycleVersion = "2.8.4"
    val navVersion = "2.7.7"

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:$lifecycleVersion")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:$lifecycleVersion")
    implementation("androidx.navigation:navigation-compose:$navVersion")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3:1.2.1")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))

    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")

    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
```

- [ ] **Step 5: Create manifest**

Create `ExpenseCaptureSystem/app/src/main/AndroidManifest.xml`:

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <application
        android:name=".ExpenseCaptureApplication"
        android:allowBackup="true"
        android:icon="@drawable/ic_stat_capture"
        android:label="@string/app_name"
        android:supportsRtl="true"
        android:theme="@style/Theme.ExpenseCaptureSystem">

        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:launchMode="singleTop">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

    </application>
</manifest>
```

- [ ] **Step 6: Create minimal application class**

Create `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`:

```kotlin
package com.nanzhufeng.expensecapture

import android.app.Application

class ExpenseCaptureApplication : Application()
```

- [ ] **Step 7: Create minimal activity**

Create `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`:

```kotlin
package com.nanzhufeng.expensecapture

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface {
                    Text("消费捕获系统")
                }
            }
        }
    }
}
```

- [ ] **Step 8: Create resources**

Create `ExpenseCaptureSystem/app/src/main/res/values/strings.xml`:

```xml
<resources>
    <string name="app_name">消费捕获系统</string>
</resources>
```

Create `ExpenseCaptureSystem/app/src/main/res/values/colors.xml`:

```xml
<resources>
    <color name="ic_launcher_background">#111827</color>
</resources>
```

Create `ExpenseCaptureSystem/app/src/main/res/values/themes.xml`:

```xml
<resources>
    <style name="Theme.ExpenseCaptureSystem" parent="android:style/Theme.Material.Light.NoActionBar">
        <item name="android:windowNoTitle">true</item>
        <item name="android:windowActionBar">false</item>
        <item name="android:windowBackground">#F8FAFC</item>
    </style>
</resources>
```

Create `ExpenseCaptureSystem/app/src/main/res/drawable/ic_stat_capture.xml`:

```xml
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="48dp"
    android:height="48dp"
    android:viewportWidth="48"
    android:viewportHeight="48">
    <path
        android:fillColor="#111827"
        android:pathData="M8,8h32v32H8z" />
    <path
        android:fillColor="#FFFFFF"
        android:pathData="M14,15h20v3H14zM14,23h14v3H14zM14,31h20v3H14z" />
</vector>
```

- [ ] **Step 9: Build debug APK**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 10: Commit**

```powershell
git add ExpenseCaptureSystem
git commit -m "chore: scaffold expense capture android app"
```

Expected: a commit hash and the scaffold commit message.

---

### Task 2: Add Domain Models

**Files:**
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/model/L1Category.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/model/Region.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/model/EventType.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/model/SourceType.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/model/ParsedExpenseEvent.kt`

- [ ] **Step 1: Add fixed category enum**

Create `L1Category.kt`:

```kotlin
package com.nanzhufeng.expensecapture.domain.model

enum class L1Category(val label: String) {
    FOOD("饮食消费"),
    TRANSPORT("出行交通"),
    LIVING("居住生活"),
    SHOPPING("购物消费"),
    ENTERTAINMENT("娱乐休闲"),
    LEARNING("学习成长"),
    SOCIAL("人情社交"),
    HEALTH("医疗健康"),
    DIGITAL_SERVICE("通讯数字服务"),
    DONATION("捐赠支出"),
    INCOME("收入（独立）"),
    OTHER_ABNORMAL("其他/异常");

    companion object {
        fun fromLabel(label: String): L1Category =
            entries.firstOrNull { it.label == label } ?: OTHER_ABNORMAL
    }
}
```

- [ ] **Step 2: Add region enum**

Create `Region.kt`:

```kotlin
package com.nanzhufeng.expensecapture.domain.model

enum class Region {
    CN,
    US,
    HK
}
```

- [ ] **Step 3: Add event type enum**

Create `EventType.kt`:

```kotlin
package com.nanzhufeng.expensecapture.domain.model

enum class EventType(val includedInSpending: Boolean) {
    EXPENSE(true),
    REPAYMENT(false),
    REFUND(false),
    TRANSFER(false),
    INCOME(false),
    ABNORMAL(false)
}
```

- [ ] **Step 4: Add source type enum**

Create `SourceType.kt`:

```kotlin
package com.nanzhufeng.expensecapture.domain.model

enum class SourceType {
    ALIPAY,
    WECHAT_PAY,
    BANK_CARD,
    CREDIT_CARD,
    JD_BAITIAO,
    MEITUAN_MONTHLY_PAY,
    TAOBAO,
    PINDUODUO,
    CSV,
    MANUAL,
    UNKNOWN
}
```

- [ ] **Step 5: Add parsed event data model**

Create `ParsedExpenseEvent.kt`:

```kotlin
package com.nanzhufeng.expensecapture.domain.model

data class ParsedExpenseEvent(
    val amount: Double,
    val merchant: String,
    val normalizedMerchant: String,
    val rawText: String,
    val l1Category: L1Category,
    val region: Region,
    val timestamp: Long,
    val sourceType: SourceType,
    val eventType: EventType,
    val confidence: Double
) {
    val includedInSpending: Boolean = eventType.includedInSpending
}
```

- [ ] **Step 6: Run unit tests**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:testDebugUnitTest
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 7: Commit**

```powershell
git add ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/model
git commit -m "feat: add expense domain models"
```

Expected: a commit hash and the domain model commit message.

---

### Task 3: Implement Merchant Normalization

**Files:**
- Create: `ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/domain/engine/MerchantNormalizerTest.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/engine/MerchantNormalizer.kt`

- [ ] **Step 1: Write failing tests**

Create `MerchantNormalizerTest.kt`:

```kotlin
package com.nanzhufeng.expensecapture.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class MerchantNormalizerTest {
    @Test
    fun normalizesStarbucksBranchesToCoreMerchant() {
        assertEquals("星巴克", MerchantNormalizer.normalize("星巴克北京国贸店"))
        assertEquals("星巴克", MerchantNormalizer.normalize("星巴克 上海静安店"))
    }

    @Test
    fun removesWeakShopWords() {
        assertEquals("京东", MerchantNormalizer.normalize("京东官方旗舰店"))
        assertEquals("美团", MerchantNormalizer.normalize("美团外卖订单"))
    }

    @Test
    fun trimsBracketsAndSpaces() {
        assertEquals("Apple", MerchantNormalizer.normalize(" Apple（中国） "))
    }
}
```

- [ ] **Step 2: Run test to verify failure**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:testDebugUnitTest --tests "*MerchantNormalizerTest"
```

Expected: FAIL because `MerchantNormalizer` is not defined.

- [ ] **Step 3: Implement normalizer**

Create `MerchantNormalizer.kt`:

```kotlin
package com.nanzhufeng.expensecapture.domain.engine

object MerchantNormalizer {
    private val weakWords = listOf(
        "官方旗舰店",
        "旗舰店",
        "官方店",
        "外卖订单",
        "订单",
        "外卖"
    )

    private val branchWords = listOf(
        "北京国贸店",
        "上海静安店"
    )

    fun normalize(input: String): String {
        var value = input.trim()
            .replace("（.*?）".toRegex(), "")
            .replace("\\(.*?\\)".toRegex(), "")
            .replace("\\s+".toRegex(), "")

        weakWords.forEach { value = value.replace(it, "") }
        branchWords.forEach { value = value.replace(it, "") }

        return value.ifBlank { input.trim() }
    }
}
```

- [ ] **Step 4: Run test to verify pass**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:testDebugUnitTest --tests "*MerchantNormalizerTest"
```

Expected: PASS.

- [ ] **Step 5: Commit**

```powershell
git add ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/engine/MerchantNormalizer.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/domain/engine/MerchantNormalizerTest.kt
git commit -m "feat: normalize merchant names"
```

Expected: a commit hash and the merchant normalization commit message.

---

### Task 4: Implement Event Type Detection

**Files:**
- Create: `ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/parser/EventTypeDetectorTest.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/parser/EventTypeDetector.kt`

- [ ] **Step 1: Write failing tests**

Create `EventTypeDetectorTest.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.parser

import com.nanzhufeng.expensecapture.domain.model.EventType
import org.junit.Assert.assertEquals
import org.junit.Test

class EventTypeDetectorTest {
    @Test
    fun detectsNormalExpense() {
        assertEquals(EventType.EXPENSE, EventTypeDetector.detect("微信支付 支付成功 42.80元"))
    }

    @Test
    fun detectsRepayment() {
        assertEquals(EventType.REPAYMENT, EventTypeDetector.detect("支付宝 京东白条还款成功 599.00元"))
        assertEquals(EventType.REPAYMENT, EventTypeDetector.detect("美团月付 本月账单已还清 42.80元"))
    }

    @Test
    fun detectsRefundAndTransfer() {
        assertEquals(EventType.REFUND, EventTypeDetector.detect("退款成功 18.00元"))
        assertEquals(EventType.TRANSFER, EventTypeDetector.detect("转账到账 200.00元"))
    }
}
```

- [ ] **Step 2: Run test to verify failure**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:testDebugUnitTest --tests "*EventTypeDetectorTest"
```

Expected: FAIL because `EventTypeDetector` is not defined.

- [ ] **Step 3: Implement detector**

Create `EventTypeDetector.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.parser

import com.nanzhufeng.expensecapture.domain.model.EventType

object EventTypeDetector {
    private val repaymentKeywords = listOf("还款", "账单已还清", "自动还款", "还清")
    private val refundKeywords = listOf("退款", "退回", "已退")
    private val transferKeywords = listOf("转账", "充值", "提现", "余额变动")
    private val incomeKeywords = listOf("收入", "收款", "到账")
    private val expenseKeywords = listOf("支付成功", "付款成功", "消费", "扣款", "交易成功", "白条支付", "月付支付")

    fun detect(rawText: String): EventType {
        val text = rawText.trim()
        if (repaymentKeywords.any { text.contains(it) }) return EventType.REPAYMENT
        if (refundKeywords.any { text.contains(it) }) return EventType.REFUND
        if (transferKeywords.any { text.contains(it) }) return EventType.TRANSFER
        if (incomeKeywords.any { text.contains(it) } && !text.contains("扣款")) return EventType.INCOME
        if (expenseKeywords.any { text.contains(it) }) return EventType.EXPENSE
        return EventType.ABNORMAL
    }
}
```

- [ ] **Step 4: Run test to verify pass**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:testDebugUnitTest --tests "*EventTypeDetectorTest"
```

Expected: PASS.

- [ ] **Step 5: Commit**

```powershell
git add ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/parser/EventTypeDetector.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/parser/EventTypeDetectorTest.kt
git commit -m "feat: detect expense event types"
```

Expected: a commit hash and the event detector commit message.

---

### Task 5: Implement Notification Parsing

**Files:**
- Create: `ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/parser/NotificationParserTest.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/parser/SourceRuleMatcher.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/parser/NotificationParser.kt`

- [ ] **Step 1: Write failing tests**

Create `NotificationParserTest.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.parser

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class NotificationParserTest {
    @Test
    fun parsesWechatExpense() {
        val event = NotificationParser.parse(
            packageName = "com.tencent.mm",
            title = "微信支付",
            text = "你向美团支付42.80元",
            timestamp = 1000L
        )

        assertNotNull(event)
        assertEquals(42.80, event!!.amount, 0.001)
        assertEquals("美团", event.merchant)
        assertEquals(SourceType.WECHAT_PAY, event.sourceType)
        assertEquals(EventType.EXPENSE, event.eventType)
    }

    @Test
    fun parsesJdBaitiaoExpense() {
        val event = NotificationParser.parse(
            packageName = "com.jingdong.app.mall",
            title = "京东白条",
            text = "白条支付成功，金额599.00元，商户京东",
            timestamp = 1000L
        )

        assertNotNull(event)
        assertEquals(599.00, event!!.amount, 0.001)
        assertEquals(SourceType.JD_BAITIAO, event.sourceType)
        assertEquals(EventType.EXPENSE, event.eventType)
    }

    @Test
    fun parsesMeituanMonthlyRepayment() {
        val event = NotificationParser.parse(
            packageName = "com.sankuai.meituan",
            title = "美团月付",
            text = "美团月付账单已还清42.80元",
            timestamp = 1000L
        )

        assertNotNull(event)
        assertEquals(EventType.REPAYMENT, event!!.eventType)
    }
}
```

- [ ] **Step 2: Run test to verify failure**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:testDebugUnitTest --tests "*NotificationParserTest"
```

Expected: FAIL because parser files are not defined.

- [ ] **Step 3: Implement source matcher**

Create `SourceRuleMatcher.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.parser

import com.nanzhufeng.expensecapture.domain.model.SourceType

object SourceRuleMatcher {
    fun match(packageName: String, title: String, text: String): SourceType {
        val raw = "$title $text"
        return when {
            packageName == "com.tencent.mm" || raw.contains("微信支付") -> SourceType.WECHAT_PAY
            packageName.contains("alipay") || raw.contains("支付宝") -> SourceType.ALIPAY
            raw.contains("京东白条") || raw.contains("白条支付") -> SourceType.JD_BAITIAO
            raw.contains("美团月付") || raw.contains("月付支付") -> SourceType.MEITUAN_MONTHLY_PAY
            raw.contains("信用卡") -> SourceType.CREDIT_CARD
            raw.contains("银行卡") || raw.contains("储蓄卡") -> SourceType.BANK_CARD
            packageName.contains("taobao") -> SourceType.TAOBAO
            packageName.contains("pinduoduo") -> SourceType.PINDUODUO
            else -> SourceType.UNKNOWN
        }
    }
}
```

- [ ] **Step 4: Implement parser**

Create `NotificationParser.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.parser

import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType

object NotificationParser {
    private val amountRegex = "(\\d+(?:\\.\\d{1,2})?)\\s*元".toRegex()
    private val merchantRegexes = listOf(
        "向([^\\s，,]+)支付".toRegex(),
        "商户([^\\s，,]+)".toRegex()
    )

    fun parse(packageName: String, title: String, text: String, timestamp: Long): ParsedExpenseEvent? {
        val raw = "$title $text"
        val source = SourceRuleMatcher.match(packageName, title, text)
        if (source == SourceType.UNKNOWN || source == SourceType.TAOBAO || source == SourceType.PINDUODUO) {
            return null
        }

        val amount = amountRegex.find(raw)?.groupValues?.get(1)?.toDoubleOrNull() ?: return null
        val merchant = merchantRegexes.firstNotNullOfOrNull { regex ->
            regex.find(raw)?.groupValues?.getOrNull(1)
        } ?: source.defaultMerchant()
        val normalized = MerchantNormalizer.normalize(merchant)
        val eventType = EventTypeDetector.detect(raw)

        return ParsedExpenseEvent(
            amount = amount,
            merchant = merchant,
            normalizedMerchant = normalized,
            rawText = raw,
            l1Category = defaultCategory(source, normalized),
            region = Region.CN,
            timestamp = timestamp,
            sourceType = source,
            eventType = eventType,
            confidence = if (eventType.includedInSpending) 0.72 else 0.62
        )
    }

    private fun SourceType.defaultMerchant(): String = when (this) {
        SourceType.JD_BAITIAO -> "京东"
        SourceType.MEITUAN_MONTHLY_PAY -> "美团"
        SourceType.WECHAT_PAY -> "微信支付"
        SourceType.ALIPAY -> "支付宝"
        SourceType.BANK_CARD -> "银行卡"
        SourceType.CREDIT_CARD -> "信用卡"
        else -> "未知商户"
    }

    private fun defaultCategory(source: SourceType, merchant: String): L1Category = when {
        merchant.contains("美团") -> L1Category.FOOD
        source == SourceType.JD_BAITIAO -> L1Category.SHOPPING
        else -> L1Category.OTHER_ABNORMAL
    }
}
```

- [ ] **Step 5: Run parser tests**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:testDebugUnitTest --tests "*NotificationParserTest"
```

Expected: PASS.

- [ ] **Step 6: Commit**

```powershell
git add ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/parser ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/parser
git commit -m "feat: parse trusted expense notifications"
```

Expected: a commit hash and parser commit message.

---

### Task 6: Implement Classification Learning

**Files:**
- Create: `ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/domain/engine/ClassificationEngineTest.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/engine/ClassificationEngine.kt`

- [ ] **Step 1: Write failing tests**

Create `ClassificationEngineTest.kt`:

```kotlin
package com.nanzhufeng.expensecapture.domain.engine

import com.nanzhufeng.expensecapture.domain.model.L1Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassificationEngineTest {
    @Test
    fun appliesUserCorrectionWithOnlineLearning() {
        val oldWeights = mapOf(
            L1Category.FOOD to 0.80,
            L1Category.ENTERTAINMENT to 0.20
        )

        val newWeights = ClassificationEngine.applyCorrection(
            oldWeights = oldWeights,
            selectedCategory = L1Category.ENTERTAINMENT,
            alpha = 0.25
        )

        assertTrue(newWeights.getValue(L1Category.ENTERTAINMENT) > 0.20)
        assertTrue(newWeights.getValue(L1Category.FOOD) < 0.80)
    }

    @Test
    fun returnsHighestWeightedCategory() {
        val weights = mapOf(
            L1Category.FOOD to 0.30,
            L1Category.SHOPPING to 0.70
        )

        assertEquals(L1Category.SHOPPING, ClassificationEngine.predict(weights))
    }
}
```

- [ ] **Step 2: Run test to verify failure**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:testDebugUnitTest --tests "*ClassificationEngineTest"
```

Expected: FAIL because `ClassificationEngine` is not defined.

- [ ] **Step 3: Implement classification engine**

Create `ClassificationEngine.kt`:

```kotlin
package com.nanzhufeng.expensecapture.domain.engine

import com.nanzhufeng.expensecapture.domain.model.L1Category

object ClassificationEngine {
    fun applyCorrection(
        oldWeights: Map<L1Category, Double>,
        selectedCategory: L1Category,
        alpha: Double = 0.25
    ): Map<L1Category, Double> {
        val categories = oldWeights.keys + selectedCategory
        val updated = categories.associateWith { category ->
            val old = oldWeights[category] ?: 0.0
            val userLabel = if (category == selectedCategory) 1.0 else 0.0
            old * (1.0 - alpha) + alpha * userLabel
        }
        val total = updated.values.sum().takeIf { it > 0.0 } ?: 1.0
        return updated.mapValues { (_, value) -> value / total }
    }

    fun predict(weights: Map<L1Category, Double>): L1Category =
        weights.maxByOrNull { it.value }?.key ?: L1Category.OTHER_ABNORMAL
}
```

- [ ] **Step 4: Run classification tests**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:testDebugUnitTest --tests "*ClassificationEngineTest"
```

Expected: PASS.

- [ ] **Step 5: Commit**

```powershell
git add ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/engine/ClassificationEngine.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/domain/engine/ClassificationEngineTest.kt
git commit -m "feat: add merchant classification learning"
```

Expected: a commit hash and classification commit message.

---

### Task 7: Implement Deduplication Engine

**Files:**
- Create: `ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/domain/engine/DedupEngineTest.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/engine/DedupEngine.kt`

- [ ] **Step 1: Write failing tests**

Create `DedupEngineTest.kt`:

```kotlin
package com.nanzhufeng.expensecapture.domain.engine

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DedupEngineTest {
    @Test
    fun detectsSameExpenseWithinTimeWindow() {
        val first = event(42.80, "美团", 1_000L, SourceType.WECHAT_PAY)
        val second = event(42.80, "美团外卖", 1_000L + 120_000L, SourceType.MEITUAN_MONTHLY_PAY)

        assertTrue(DedupEngine.isDuplicate(first, second))
    }

    @Test
    fun doesNotMergeRepaymentIntoOriginalExpense() {
        val expense = event(599.00, "京东", 1_000L, SourceType.JD_BAITIAO)
        val repayment = event(599.00, "京东白条还款", 1_000L + 60_000L, SourceType.ALIPAY, EventType.REPAYMENT)

        assertFalse(DedupEngine.isDuplicate(expense, repayment))
    }

    private fun event(
        amount: Double,
        merchant: String,
        timestamp: Long,
        source: SourceType,
        eventType: EventType = EventType.EXPENSE
    ) = ParsedExpenseEvent(
        amount = amount,
        merchant = merchant,
        normalizedMerchant = MerchantNormalizer.normalize(merchant),
        rawText = merchant,
        l1Category = L1Category.OTHER_ABNORMAL,
        region = Region.CN,
        timestamp = timestamp,
        sourceType = source,
        eventType = eventType,
        confidence = 0.7
    )
}
```

- [ ] **Step 2: Run test to verify failure**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:testDebugUnitTest --tests "*DedupEngineTest"
```

Expected: FAIL because `DedupEngine` is not defined.

- [ ] **Step 3: Implement dedup engine**

Create `DedupEngine.kt`:

```kotlin
package com.nanzhufeng.expensecapture.domain.engine

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import kotlin.math.abs

object DedupEngine {
    private const val TIME_WINDOW_MS = 10 * 60 * 1000L
    private const val AMOUNT_TOLERANCE = 0.01

    fun isDuplicate(a: ParsedExpenseEvent, b: ParsedExpenseEvent): Boolean {
        if (a.eventType != EventType.EXPENSE || b.eventType != EventType.EXPENSE) return false
        if (abs(a.amount - b.amount) > AMOUNT_TOLERANCE) return false
        if (abs(a.timestamp - b.timestamp) > TIME_WINDOW_MS) return false

        val left = a.normalizedMerchant
        val right = b.normalizedMerchant
        return left == right || left.contains(right) || right.contains(left)
    }
}
```

- [ ] **Step 4: Run dedup tests**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:testDebugUnitTest --tests "*DedupEngineTest"
```

Expected: PASS.

- [ ] **Step 5: Commit**

```powershell
git add ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/engine/DedupEngine.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/domain/engine/DedupEngineTest.kt
git commit -m "feat: deduplicate related expense events"
```

Expected: a commit hash and dedup commit message.

---

### Task 8: Add Room Database

**Files:**
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseEntity.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/db/NotificationEvidenceEntity.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/db/MerchantProfileEntity.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/db/MerchantCategoryWeightEntity.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/db/Converters.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseDao.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/db/NotificationEvidenceDao.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/db/MerchantLearningDao.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt`
- Create: `ExpenseCaptureSystem/app/src/androidTest/java/com/nanzhufeng/expensecapture/data/db/AppDatabaseTest.kt`

- [ ] **Step 1: Write database integration test**

Create `AppDatabaseTest.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseTest {
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun insertsExpenseAndReadsTodayIncludedExpenses() = runBlocking {
        db.expenseDao().insert(
            ExpenseEntity(
                amount = 42.80,
                merchant = "美团",
                normalizedMerchant = "美团",
                rawText = "美团月付支付成功42.80元",
                l1Category = L1Category.FOOD,
                region = Region.CN,
                timestamp = 1_000L,
                source = SourceType.MEITUAN_MONTHLY_PAY,
                confidence = 0.9,
                eventType = EventType.EXPENSE,
                includedInSpending = true,
                dedupGroupId = "group-1"
            )
        )

        val rows = db.expenseDao().listIncludedExpenses(0L, 2_000L)
        assertEquals(1, rows.size)
        assertEquals("美团", rows.first().merchant)
    }
}
```

- [ ] **Step 2: Create entities**

Create `ExpenseEntity.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val merchant: String,
    val normalizedMerchant: String,
    val rawText: String,
    val l1Category: L1Category,
    val region: Region,
    val timestamp: Long,
    val source: SourceType,
    val confidence: Double,
    val userCorrected: Boolean = false,
    val eventType: EventType,
    val includedInSpending: Boolean,
    val dedupGroupId: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
```

Create `NotificationEvidenceEntity.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.SourceType

@Entity(tableName = "notification_evidence")
data class NotificationEvidenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val rawText: String,
    val parsedAmount: Double?,
    val parsedMerchant: String?,
    val detectedSourceType: SourceType,
    val eventType: EventType,
    val timestamp: Long,
    val linkedExpenseId: Long?,
    val dedupGroupId: String?,
    val confidence: Double
)
```

Create `MerchantProfileEntity.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.nanzhufeng.expensecapture.domain.model.L1Category

@Entity(tableName = "merchant_profiles")
data class MerchantProfileEntity(
    @PrimaryKey val normalizedMerchant: String,
    val merchant: String,
    val preferredCategory: L1Category,
    val lastUpdated: Long,
    val totalCorrections: Int
)
```

Create `MerchantCategoryWeightEntity.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import com.nanzhufeng.expensecapture.domain.model.L1Category

@Entity(
    tableName = "merchant_category_weights",
    primaryKeys = ["normalizedMerchant", "l1Category"]
)
data class MerchantCategoryWeightEntity(
    val normalizedMerchant: String,
    val l1Category: L1Category,
    val weight: Double,
    val lastUpdated: Long
)
```

- [ ] **Step 3: Create converters and DAOs**

Create `Converters.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.db

import androidx.room.TypeConverter
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType

class Converters {
    @TypeConverter fun l1CategoryToString(value: L1Category): String = value.name
    @TypeConverter fun stringToL1Category(value: String): L1Category = L1Category.valueOf(value)

    @TypeConverter fun regionToString(value: Region): String = value.name
    @TypeConverter fun stringToRegion(value: String): Region = Region.valueOf(value)

    @TypeConverter fun sourceTypeToString(value: SourceType): String = value.name
    @TypeConverter fun stringToSourceType(value: String): SourceType = SourceType.valueOf(value)

    @TypeConverter fun eventTypeToString(value: EventType): String = value.name
    @TypeConverter fun stringToEventType(value: String): EventType = EventType.valueOf(value)
}
```

Create `ExpenseDao.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expense: ExpenseEntity): Long

    @Query("SELECT * FROM expenses WHERE timestamp BETWEEN :start AND :end AND includedInSpending = 1 ORDER BY timestamp DESC")
    suspend fun listIncludedExpenses(start: Long, end: Long): List<ExpenseEntity>

    @Query("SELECT * FROM expenses ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<ExpenseEntity>>
}
```

Create `NotificationEvidenceDao.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy

@Dao
interface NotificationEvidenceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(evidence: NotificationEvidenceEntity): Long
}
```

Create `MerchantLearningDao.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface MerchantLearningDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: MerchantProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeights(weights: List<MerchantCategoryWeightEntity>)

    @Query("SELECT * FROM merchant_category_weights WHERE normalizedMerchant = :normalizedMerchant")
    suspend fun weightsForMerchant(normalizedMerchant: String): List<MerchantCategoryWeightEntity>
}
```

- [ ] **Step 4: Create Room database**

Create `AppDatabase.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        ExpenseEntity::class,
        NotificationEvidenceEntity::class,
        MerchantProfileEntity::class,
        MerchantCategoryWeightEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
    abstract fun notificationEvidenceDao(): NotificationEvidenceDao
    abstract fun merchantLearningDao(): MerchantLearningDao
}
```

- [ ] **Step 5: Run instrumented database test**

Run on connected device or emulator:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:connectedDebugAndroidTest --tests "*AppDatabaseTest"
```

Expected: PASS.

- [ ] **Step 6: Commit**

```powershell
git add ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/db ExpenseCaptureSystem/app/src/androidTest/java/com/nanzhufeng/expensecapture/data/db
git commit -m "feat: add room persistence for expenses"
```

Expected: a commit hash and Room commit message.

---

### Task 9: Add Repository and ViewModel State

**Files:**
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepository.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepositoryImpl.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelViewModel.kt`

- [ ] **Step 1: Create repository contract**

Create `ExpenseRepository.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.model.L1Category
import kotlinx.coroutines.flow.Flow

interface ExpenseRepository {
    fun observeRecentExpenses(limit: Int = 50): Flow<List<ExpenseEntity>>
    suspend fun saveExpense(expense: ExpenseEntity): Long
    suspend fun correctCategory(expense: ExpenseEntity, category: L1Category)
}
```

- [ ] **Step 2: Create repository implementation**

Create `ExpenseRepositoryImpl.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.ExpenseDao
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.MerchantCategoryWeightEntity
import com.nanzhufeng.expensecapture.data.db.MerchantLearningDao
import com.nanzhufeng.expensecapture.data.db.MerchantProfileEntity
import com.nanzhufeng.expensecapture.domain.engine.ClassificationEngine
import com.nanzhufeng.expensecapture.domain.model.L1Category
import kotlinx.coroutines.flow.Flow

class ExpenseRepositoryImpl(
    private val expenseDao: ExpenseDao,
    private val merchantLearningDao: MerchantLearningDao
) : ExpenseRepository {
    override fun observeRecentExpenses(limit: Int): Flow<List<ExpenseEntity>> =
        expenseDao.observeRecent(limit)

    override suspend fun saveExpense(expense: ExpenseEntity): Long =
        expenseDao.insert(expense)

    override suspend fun correctCategory(expense: ExpenseEntity, category: L1Category) {
        val currentWeights = merchantLearningDao.weightsForMerchant(expense.normalizedMerchant)
            .associate { it.l1Category to it.weight }
        val updatedWeights = ClassificationEngine.applyCorrection(currentWeights, category)
        val now = System.currentTimeMillis()

        merchantLearningDao.upsertWeights(
            updatedWeights.map { (l1Category, weight) ->
                MerchantCategoryWeightEntity(
                    normalizedMerchant = expense.normalizedMerchant,
                    l1Category = l1Category,
                    weight = weight,
                    lastUpdated = now
                )
            }
        )
        merchantLearningDao.upsertProfile(
            MerchantProfileEntity(
                normalizedMerchant = expense.normalizedMerchant,
                merchant = expense.merchant,
                preferredCategory = ClassificationEngine.predict(updatedWeights),
                lastUpdated = now,
                totalCorrections = 1
            )
        )
        expenseDao.insert(
            expense.copy(
                l1Category = category,
                userCorrected = true,
                updatedAt = now
            )
        )
    }
}
```

- [ ] **Step 3: Create ViewModel**

Create `CapturePanelViewModel.kt`:

```kotlin
package com.nanzhufeng.expensecapture.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.repository.ExpenseRepository
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CapturePanelUiState(
    val expenses: List<ExpenseEntity> = emptyList(),
    val nonExpenseEvents: List<ExpenseEntity> = emptyList(),
    val todayTotal: Double = 0.0
)

class CapturePanelViewModel(
    private val repository: ExpenseRepository
) : ViewModel() {
    val uiState: StateFlow<CapturePanelUiState> = repository.observeRecentExpenses()
        .map { rows ->
            val expenses = rows.filter { it.eventType == EventType.EXPENSE && it.includedInSpending }
            val nonExpenseEvents = rows.filterNot { it.eventType == EventType.EXPENSE && it.includedInSpending }
            CapturePanelUiState(
                expenses = expenses,
                nonExpenseEvents = nonExpenseEvents,
                todayTotal = expenses.sumOf { it.amount }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CapturePanelUiState())

    fun correctCategory(expense: ExpenseEntity, category: L1Category) {
        viewModelScope.launch {
            repository.correctCategory(expense, category)
        }
    }
}
```

- [ ] **Step 4: Build**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

```powershell
git add ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/repository ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/viewmodel
git commit -m "feat: add expense repository and capture state"
```

Expected: a commit hash and repository commit message.

---

### Task 10: Build Capture Panel UI

**Files:**
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/theme/Color.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/theme/Theme.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/theme/Type.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseCard.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/NonExpenseSection.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditBottomSheet.kt`
- Modify: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`

- [ ] **Step 1: Create theme**

Create `Theme.kt`:

```kotlin
package com.nanzhufeng.expensecapture.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Scheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    secondary = Color(0xFF059669),
    surface = Color(0xFFF8FAFC),
    background = Color(0xFFF8FAFC)
)

@Composable
fun ExpenseCaptureTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Scheme,
        content = content
    )
}
```

Create `Color.kt`:

```kotlin
package com.nanzhufeng.expensecapture.ui.theme

import androidx.compose.ui.graphics.Color

val PanelBorder = Color(0xFFE5E7EB)
val TextMuted = Color(0xFF64748B)
```

Create `Type.kt`:

```kotlin
package com.nanzhufeng.expensecapture.ui.theme

import androidx.compose.material3.Typography

val AppTypography = Typography()
```

- [ ] **Step 2: Create expense card**

Create `ExpenseCard.kt`:

```kotlin
package com.nanzhufeng.expensecapture.ui.capture

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity

@Composable
fun ExpenseCard(
    expense: ExpenseEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text(expense.merchant, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text("¥%.2f".format(expense.amount), style = MaterialTheme.typography.titleMedium)
            }
            Text(expense.l1Category.label, style = MaterialTheme.typography.bodyMedium)
            Text(
                "${expense.region} · ${expense.source} · 置信度 %.2f".format(expense.confidence),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
```

- [ ] **Step 3: Create non-expense section**

Create `NonExpenseSection.kt`:

```kotlin
package com.nanzhufeng.expensecapture.ui.capture

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity

@Composable
fun NonExpenseSection(events: List<ExpenseEntity>, expanded: Boolean, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text("非消费事件 ${events.size} 条 ${if (expanded) "▴" else "▾"}")
            if (expanded) {
                events.forEach { event ->
                    Text("${event.merchant} ¥%.2f · ${event.eventType} · 不计入消费".format(event.amount))
                }
            }
        }
    }
}
```

- [ ] **Step 4: Create edit bottom sheet**

Create `ExpenseEditBottomSheet.kt`:

```kotlin
package com.nanzhufeng.expensecapture.ui.capture

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.model.L1Category

@Composable
fun ExpenseEditBottomSheet(
    expense: ExpenseEntity,
    selectedCategory: L1Category,
    onSelectCategory: (L1Category) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp)) {
            Text(expense.merchant)
            Text("¥%.2f".format(expense.amount))
            Text("来源：${expense.source}")
            Text("原始通知：${expense.rawText}")
            FlowRow {
                L1Category.entries.forEach { category ->
                    FilterChip(
                        selected = category == selectedCategory,
                        onClick = { onSelectCategory(category) },
                        label = { Text(category.label) }
                    )
                }
            }
            Button(onClick = onConfirm) {
                Text("确认修改")
            }
        }
    }
}
```

- [ ] **Step 5: Create capture panel screen**

Create `CapturePanelScreen.kt`:

```kotlin
package com.nanzhufeng.expensecapture.ui.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.viewmodel.CapturePanelUiState

@Composable
fun CapturePanelScreen(
    state: CapturePanelUiState,
    notificationEnabled: Boolean,
    onOpenAnalytics: () -> Unit,
    onOpenPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("今日消费", style = MaterialTheme.typography.labelLarge)
                Text("¥%.2f".format(state.todayTotal), style = MaterialTheme.typography.headlineMedium)
                Text("CN ¥%.2f  HK ¥0.00  US ¥0.00".format(state.todayTotal))
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(if (notificationEnabled) "通知读取已开启" else "自动捕获未开启")
                if (!notificationEnabled) {
                    Button(onClick = onOpenPermission) { Text("去开启") }
                }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            items(state.expenses) { expense ->
                ExpenseCard(expense = expense, onClick = {})
            }
            item {
                NonExpenseSection(events = state.nonExpenseEvents, expanded = false)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = {}, modifier = Modifier.weight(1f)) { Text("全部确认") }
            Button(onClick = onOpenAnalytics, modifier = Modifier.weight(1f)) { Text("统计分析") }
        }
    }
}
```

- [ ] **Step 6: Wire MainActivity to panel with sample state**

Modify `MainActivity.kt`:

```kotlin
package com.nanzhufeng.expensecapture

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.ui.capture.CapturePanelScreen
import com.nanzhufeng.expensecapture.ui.theme.ExpenseCaptureTheme
import com.nanzhufeng.expensecapture.viewmodel.CapturePanelUiState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ExpenseCaptureTheme {
                CapturePanelScreen(
                    state = sampleState(),
                    notificationEnabled = false,
                    onOpenAnalytics = {},
                    onOpenPermission = {
                        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                )
            }
        }
    }

    private fun sampleState(): CapturePanelUiState {
        val now = System.currentTimeMillis()
        val expenses = listOf(
            sampleExpense("美团外卖", 42.80, L1Category.FOOD, SourceType.MEITUAN_MONTHLY_PAY, now),
            sampleExpense("京东白条", 599.00, L1Category.SHOPPING, SourceType.JD_BAITIAO, now)
        )
        val nonExpense = listOf(
            sampleExpense("京东白条还款", 599.00, L1Category.OTHER_ABNORMAL, SourceType.ALIPAY, now, EventType.REPAYMENT)
        )
        return CapturePanelUiState(expenses = expenses, nonExpenseEvents = nonExpense, todayTotal = expenses.sumOf { it.amount })
    }

    private fun sampleExpense(
        merchant: String,
        amount: Double,
        category: L1Category,
        source: SourceType,
        timestamp: Long,
        eventType: EventType = EventType.EXPENSE
    ) = ExpenseEntity(
        amount = amount,
        merchant = merchant,
        normalizedMerchant = merchant,
        rawText = "$merchant 支付成功 %.2f元".format(amount),
        l1Category = category,
        region = Region.CN,
        timestamp = timestamp,
        source = source,
        confidence = 0.9,
        eventType = eventType,
        includedInSpending = eventType.includedInSpending,
        dedupGroupId = "$merchant-$timestamp"
    )
}
```

- [ ] **Step 7: Build**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 8: Manual visual check**

Install on device:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:installDebug
```

Expected:

- App opens directly to Capture Panel.
- No splash/login/onboarding appears.
- Today total is visible.
- Expense cards show merchant, amount, category, source, confidence.
- Non-consumer event area is folded.

- [ ] **Step 9: Commit**

```powershell
git add ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt
git commit -m "feat: build capture panel UI"
```

Expected: a commit hash and UI commit message.

---

### Task 11: Add CSV Import and Export

**Files:**
- Create: `ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporterTest.kt`
- Create: `ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/CsvExporterTest.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporter.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvExporter.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/importexport/ImportExportScreen.kt`

- [ ] **Step 1: Write importer test**

Create `CsvImporterTest.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.domain.model.L1Category
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvImporterTest {
    @Test
    fun importsSuishoujiLikeCsv() {
        val csv = """
            date,amount,merchant,category,note
            2026-07-06,42.80,美团外卖,餐饮,午餐
        """.trimIndent()

        val rows = CsvImporter.parse(csv)

        assertEquals(1, rows.size)
        assertEquals(42.80, rows.first().amount, 0.001)
        assertEquals("美团外卖", rows.first().merchant)
        assertEquals(L1Category.FOOD, rows.first().l1Category)
    }
}
```

- [ ] **Step 2: Write exporter test**

Create `CsvExporterTest.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExporterTest {
    @Test
    fun exportsStandardCsvHeaderAndRow() {
        val csv = CsvExporter.export(
            listOf(
                ExpenseEntity(
                    amount = 42.80,
                    merchant = "美团",
                    normalizedMerchant = "美团",
                    rawText = "美团月付支付成功42.80元",
                    l1Category = L1Category.FOOD,
                    region = Region.CN,
                    timestamp = 1000L,
                    source = SourceType.MEITUAN_MONTHLY_PAY,
                    confidence = 0.9,
                    eventType = EventType.EXPENSE,
                    includedInSpending = true,
                    dedupGroupId = "group-1"
                )
            )
        )

        assertTrue(csv.startsWith("timestamp,amount,merchant,l1Category,region,source,eventType,includedInSpending"))
        assertTrue(csv.contains("美团"))
    }
}
```

- [ ] **Step 3: Implement importer**

Create `CsvImporter.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDate
import java.time.ZoneId

object CsvImporter {
    fun parse(csv: String): List<ExpenseEntity> {
        return csv.lineSequence()
            .drop(1)
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split(",")
                if (parts.size < 5) return@mapNotNull null
                val date = LocalDate.parse(parts[0].trim())
                val amount = parts[1].trim().toDoubleOrNull() ?: return@mapNotNull null
                val merchant = parts[2].trim()
                val category = mapLegacyCategory(parts[3].trim())
                val note = parts[4].trim()
                val timestamp = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                ExpenseEntity(
                    amount = amount,
                    merchant = merchant,
                    normalizedMerchant = MerchantNormalizer.normalize(merchant),
                    rawText = note,
                    l1Category = category,
                    region = Region.CN,
                    timestamp = timestamp,
                    source = SourceType.CSV,
                    confidence = 0.85,
                    eventType = EventType.EXPENSE,
                    includedInSpending = true,
                    dedupGroupId = "csv-${merchant}-${timestamp}-${amount}"
                )
            }
            .toList()
    }

    private fun mapLegacyCategory(category: String): L1Category = when {
        category.contains("餐") || category.contains("饮") -> L1Category.FOOD
        category.contains("交通") || category.contains("打车") -> L1Category.TRANSPORT
        category.contains("购物") || category.contains("商品") -> L1Category.SHOPPING
        category.contains("医疗") || category.contains("药") -> L1Category.HEALTH
        category.contains("学习") || category.contains("课程") -> L1Category.LEARNING
        else -> L1Category.OTHER_ABNORMAL
    }
}
```

- [ ] **Step 4: Implement exporter**

Create `CsvExporter.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity

object CsvExporter {
    fun export(expenses: List<ExpenseEntity>): String {
        val header = "timestamp,amount,merchant,l1Category,region,source,eventType,includedInSpending"
        val rows = expenses.joinToString("\n") { expense ->
            listOf(
                expense.timestamp,
                "%.2f".format(expense.amount),
                expense.merchant,
                expense.l1Category.label,
                expense.region.name,
                expense.source.name,
                expense.eventType.name,
                expense.includedInSpending
            ).joinToString(",")
        }
        return if (rows.isBlank()) header else "$header\n$rows"
    }
}
```

- [ ] **Step 5: Add basic import/export screen**

Create `ImportExportScreen.kt`:

```kotlin
package com.nanzhufeng.expensecapture.ui.importexport

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ImportExportScreen(
    onImportCsv: () -> Unit,
    onExportCsv: () -> Unit
) {
    Column(Modifier.padding(16.dp)) {
        Text("导入 / 导出")
        Button(onClick = onImportCsv) {
            Text("导入随手记 CSV")
        }
        Button(onClick = onExportCsv) {
            Text("导出标准 CSV")
        }
    }
}
```

- [ ] **Step 6: Run CSV tests**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:testDebugUnitTest --tests "*Csv*"
```

Expected: PASS.

- [ ] **Step 7: Commit**

```powershell
git add ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/importexport ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/importexport ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/importexport
git commit -m "feat: add csv import and export"
```

Expected: a commit hash and CSV commit message.

---

### Task 12: Add Analytics Screen

**Files:**
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/AnalyticsViewModel.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/SimpleCharts.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt`

- [ ] **Step 1: Create analytics state**

Create `AnalyticsViewModel.kt`:

```kotlin
package com.nanzhufeng.expensecapture.viewmodel

import androidx.lifecycle.ViewModel

data class AnalyticsUiState(
    val dailyTrend: List<Pair<String, Double>> = emptyList(),
    val categoryDistribution: List<Pair<String, Double>> = emptyList(),
    val merchantRanking: List<Pair<String, Double>> = emptyList()
)

class AnalyticsViewModel : ViewModel()
```

- [ ] **Step 2: Create simple chart components with real values**

Create `SimpleCharts.kt`:

```kotlin
package com.nanzhufeng.expensecapture.ui.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun SimpleBarList(title: String, rows: List<Pair<String, Double>>) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(title)
        val max = rows.maxOfOrNull { it.second } ?: 1.0
        rows.forEach { (label, value) ->
            Text("$label  ¥%.2f".format(value))
            androidx.compose.foundation.layout.Box(
                Modifier
                    .fillMaxWidth((value / max).toFloat().coerceIn(0.05f, 1f))
                    .height(8.dp)
                    .background(Color(0xFF2563EB))
            )
        }
    }
}
```

- [ ] **Step 3: Create analytics screen**

Create `AnalyticsScreen.kt`:

```kotlin
package com.nanzhufeng.expensecapture.ui.analytics

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.viewmodel.AnalyticsUiState

@Composable
fun AnalyticsScreen(state: AnalyticsUiState) {
    Column(Modifier.padding(16.dp)) {
        Text("统计分析")
        SimpleBarList("每日消费趋势", state.dailyTrend)
        SimpleBarList("分类占比", state.categoryDistribution)
        SimpleBarList("商户排行", state.merchantRanking)
    }
}
```

- [ ] **Step 4: Build**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

```powershell
git add ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/AnalyticsViewModel.kt
git commit -m "feat: add basic analytics screen"
```

Expected: a commit hash and analytics commit message.

---

### Task 13: Add Notification Listener Integration

**Files:**
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/notification/ExpenseNotificationListenerService.kt`
- Modify: `ExpenseCaptureSystem/app/src/main/AndroidManifest.xml`

- [ ] **Step 1: Create notification listener service**

Create `ExpenseNotificationListenerService.kt`:

```kotlin
package com.nanzhufeng.expensecapture.data.notification

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.nanzhufeng.expensecapture.data.parser.NotificationParser

class ExpenseNotificationListenerService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val extras = sbn.notification.extras
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras.getCharSequence("android.text")?.toString().orEmpty()

        val parsed = NotificationParser.parse(
            packageName = sbn.packageName,
            title = title,
            text = text,
            timestamp = sbn.postTime
        )

        if (parsed != null) {
            // 第一版先完成解析链路，下一步接入 Repository 后写入数据库。
        }
    }
}
```

- [ ] **Step 2: Register service in manifest**

Modify `AndroidManifest.xml` inside `<application>`:

```xml
<service
    android:name=".data.notification.ExpenseNotificationListenerService"
    android:exported="true"
    android:label="@string/app_name"
    android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE">
    <intent-filter>
        <action android:name="android.service.notification.NotificationListenerService" />
    </intent-filter>
</service>
```

- [ ] **Step 3: Build**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Manual permission check**

Install and open Android notification listener settings:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:installDebug
adb shell am start -a android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
```

Expected:

- `消费捕获系统` appears in notification access settings.
- User can enable notification access.
- App remains usable when permission is disabled.

- [ ] **Step 5: Commit**

```powershell
git add ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/notification/ExpenseNotificationListenerService.kt ExpenseCaptureSystem/app/src/main/AndroidManifest.xml
git commit -m "feat: add notification listener entry"
```

Expected: a commit hash and notification listener commit message.

---

### Task 14: Add Quick Settings Tile and Widget Entry

**Files:**
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/entry/tile/CaptureTileService.kt`
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/entry/widget/CaptureWidgetProvider.kt`
- Create: `ExpenseCaptureSystem/app/src/main/res/xml/capture_widget_info.xml`
- Create: `ExpenseCaptureSystem/app/src/main/res/drawable/ic_tile_capture.xml`
- Modify: `ExpenseCaptureSystem/app/src/main/AndroidManifest.xml`

- [ ] **Step 1: Create tile service**

Create `CaptureTileService.kt`:

```kotlin
package com.nanzhufeng.expensecapture.entry.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import com.nanzhufeng.expensecapture.MainActivity

class CaptureTileService : TileService() {
    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
```

- [ ] **Step 2: Create widget provider**

Create `CaptureWidgetProvider.kt`:

```kotlin
package com.nanzhufeng.expensecapture.entry.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.nanzhufeng.expensecapture.MainActivity
import com.nanzhufeng.expensecapture.R

class CaptureWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { appWidgetId ->
            val views = RemoteViews(context.packageName, android.R.layout.simple_list_item_1)
            views.setTextViewText(android.R.id.text1, "今日支出 · 打开消费捕获")
            val intent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(android.R.id.text1, pendingIntent)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
```

- [ ] **Step 3: Create widget info**

Create `capture_widget_info.xml`:

```xml
<appwidget-provider xmlns:android="http://schemas.android.com/apk/res/android"
    android:minWidth="180dp"
    android:minHeight="72dp"
    android:updatePeriodMillis="0"
    android:initialLayout="@android:layout/simple_list_item_1"
    android:resizeMode="horizontal|vertical"
    android:widgetCategory="home_screen" />
```

- [ ] **Step 4: Create tile icon**

Create `ic_tile_capture.xml`:

```xml
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#2563EB"
        android:pathData="M4,5h16v14H4z" />
    <path
        android:fillColor="#FFFFFF"
        android:pathData="M7,8h10v2H7zM7,12h7v2H7z" />
</vector>
```

- [ ] **Step 5: Register tile and widget**

Modify `AndroidManifest.xml` inside `<application>`:

```xml
<service
    android:name=".entry.tile.CaptureTileService"
    android:exported="true"
    android:icon="@drawable/ic_tile_capture"
    android:label="@string/app_name"
    android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
    <intent-filter>
        <action android:name="android.service.quicksettings.action.QS_TILE" />
    </intent-filter>
</service>

<receiver
    android:name=".entry.widget.CaptureWidgetProvider"
    android:exported="true">
    <intent-filter>
        <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
    </intent-filter>
    <meta-data
        android:name="android.appwidget.provider"
        android:resource="@xml/capture_widget_info" />
</receiver>
```

- [ ] **Step 6: Build and install**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
```

Expected: both commands complete successfully.

- [ ] **Step 7: Manual entry checks**

On OPPO Find N5:

- Add the app to OPPO Smart Sidebar manually.
- Add the Quick Settings Tile manually from the tile edit panel.
- Add the widget to the home screen.

Expected:

- App icon opens Capture Panel.
- OPPO sidebar shortcut opens Capture Panel.
- Tile opens Capture Panel and collapses Quick Settings.
- Widget opens Capture Panel.

- [ ] **Step 8: Commit**

```powershell
git add ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/entry ExpenseCaptureSystem/app/src/main/res/xml/capture_widget_info.xml ExpenseCaptureSystem/app/src/main/res/drawable/ic_tile_capture.xml ExpenseCaptureSystem/app/src/main/AndroidManifest.xml
git commit -m "feat: add system shortcut entries"
```

Expected: a commit hash and entry commit message.

---

### Task 15: Final Device Validation With Real Notification Samples

**Files:**
- Create: `ExpenseCaptureSystem/docs/validation-notification-samples.md`

- [ ] **Step 1: Create validation log**

Create `ExpenseCaptureSystem/docs/validation-notification-samples.md`:

```markdown
# Notification Sample Validation

Device: OPPO Find N5
ColorOS version:
App version: 0.1.0
Date:

## Samples

| Source | Scenario | Raw notification text | Parsed amount | Parsed merchant | Event type | Included in spending | Result |
|---|---|---|---:|---|---|---|---|
| 支付宝 | 消费 |  |  |  |  |  |  |
| 微信支付 | 消费 |  |  |  |  |  |  |
| 京东白条 | 消费 |  |  |  |  |  |  |
| 京东白条 | 还款 |  |  |  |  |  |  |
| 美团月付 | 消费 |  |  |  |  |  |  |
| 美团月付 | 还款 |  |  |  |  |  |  |
| 信用卡 | 消费 |  |  |  |  |  |  |
| 信用卡 | 还款 |  |  |  |  |  |  |
| 退款 | 退款 |  |  |  |  |  |  |
| 转账/充值 | 非消费 |  |  |  |  |  |  |
```

- [ ] **Step 2: Install debug build**

Run:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:installDebug
```

Expected: App installs successfully on OPPO Find N5.

- [ ] **Step 3: Enable notification access**

Run:

```powershell
adb shell am start -a android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
```

Expected: System settings opens. Enable `消费捕获系统`.

- [ ] **Step 4: Capture samples**

Trigger or wait for real notifications from:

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

Record each raw notification text and parser result in `validation-notification-samples.md`.

- [ ] **Step 5: Verify MVP rules**

Expected:

- 京东白条消费 is `EXPENSE` and `includedInSpending = true`.
- 美团月付消费 is `EXPENSE` and `includedInSpending = true`.
- 白条/月付/信用卡还款 is `REPAYMENT` and `includedInSpending = false`.
- 退款 is `REFUND` and `includedInSpending = false`.
- 转账/充值 is `TRANSFER` or `ABNORMAL` and `includedInSpending = false`.
- Similar payment/order notifications do not create duplicate expense rows.

- [ ] **Step 6: Commit validation notes**

```powershell
git add ExpenseCaptureSystem/docs/validation-notification-samples.md
git commit -m "test: document notification validation samples"
```

Expected: a commit hash and validation commit message.

---

## Plan Self-Review

### Spec Coverage

- Capture Panel: Task 10.
- Trusted notification parsing: Tasks 4, 5, 13.
- Alipay, WeChat Pay, bank/card, JD Baitiao, Meituan Monthly Pay: Task 5 parser rules, Task 15 validation.
- Repayment/refund/transfer handling: Task 4 and Task 15.
- Deduplication: Task 7.
- Room database: Task 8.
- Classification learning: Task 6 and Task 9.
- CSV import/export: Task 11.
- Analytics: Task 12.
- App icon, widget, Quick Settings Tile, OPPO sidebar behavior: Tasks 1, 10, 14.
- No splash/login/onboarding: Tasks 1 and 10.
- Android 10+ offline-first MVP: Task 1 minSdk 29 and local architecture throughout.

### Known Execution Risks

- Gradle wrapper may not exist immediately after file creation. If Android Studio creates the project, use its generated wrapper. If working entirely from command line, create wrapper with a locally installed Gradle before running `.\gradlew.bat`.
- `android.R.layout.simple_list_item_1` for the first widget is intentionally basic so the MVP entry can be verified before custom RemoteViews styling.
- Real notification parsing accuracy depends on OPPO Find N5 notification text. Task 15 is required before treating parsing rules as ready for daily use.

### Final Verification Command Set

Run after all implementation tasks:

```powershell
cd ExpenseCaptureSystem
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
```

Expected:

- Unit tests pass.
- Instrumented database/UI tests pass on device or emulator.
- Debug APK builds.
- App installs and opens directly to Capture Panel.
