import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Properties
import java.io.ByteArrayOutputStream
import java.io.File

// Credentials are user-owned: complete environment set first, then this app's namespace.
val signingNames = mapOf(
    "storeFile" to "NANFENGJI_SIGNING_STORE_FILE",
    "storePassword" to "NANFENGJI_SIGNING_STORE_PASSWORD",
    "keyAlias" to "NANFENGJI_SIGNING_KEY_ALIAS",
    "keyPassword" to "NANFENGJI_SIGNING_KEY_PASSWORD"
)
val signingEnvironment = signingNames.mapValues { (_, key) -> System.getenv(key) }
val signingUserProperties = Properties().apply {
    val userFile = File(System.getProperty("user.home"), ".gradle/gradle.properties")
    if (userFile.isFile) userFile.inputStream().use(::load)
}
val signingValues = if (signingEnvironment.values.any { it != null }) {
    check(signingEnvironment.values.all { !it.isNullOrBlank() }) { "Incomplete NANFENGJI_SIGNING environment configuration" }
    signingEnvironment.mapValues { (_, value) -> value!! }
} else {
    signingNames.mapValues { (key, _) ->
        signingUserProperties.getProperty("nanfengji.signing.$key")?.takeIf { it.isNotBlank() }
            ?: error("Missing user Gradle signing configuration: nanfengji.signing.$key")
    }
}

val localPropertiesFile = rootProject.file("local.properties")
val localProperties = Properties().apply {
    if (localPropertiesFile.isFile) localPropertiesFile.inputStream().use(::load)
}

fun optionalLocalProperty(name: String): String = localProperties.getProperty(name)?.trim().orEmpty()

fun quotedBuildConfig(value: String): String = "\"" +
    value.replace("\\", "\\\\").replace("\"", "\\\"") +
    "\""

fun requiredSigningProperty(name: String): String = signingValues.getValue(name)

/** The package must identify the exact source baseline it was built from. */
fun gitOutput(vararg command: String): String = runCatching {
    val process = ProcessBuilder(*command)
        .directory(rootProject.projectDir)
        .redirectErrorStream(true)
        .start()
    val output = process.inputStream.bufferedReader().use { it.readText().trim() }
    check(process.waitFor() == 0) { "git command failed" }
    output
}.getOrDefault("")

val nanfengjiBuildGitCommit = gitOutput("git", "rev-parse", "--verify", "HEAD")
    .takeIf { it.matches(Regex("[0-9a-f]{40}")) }
    ?: "UNKNOWN"
val nanfengjiBuildGitDirty = gitOutput("git", "status", "--porcelain").isNotBlank()
val nanfengjiBuildTimestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))

val nanfengjiSigningStore = file(requiredSigningProperty("storeFile")).also {
    check(it.isFile) { "Nanfengji keystore does not exist: $it" }
}

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.nanzhufeng.expensecapture"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nanzhufeng.expensecapture"
        minSdk = 29
        targetSdk = 35
        versionCode = 21
        versionName = "1.0.19"

        buildConfigField(
            "String",
            "NANFENG_CLOUD_URL",
            quotedBuildConfig(optionalLocalProperty("nanfeng.cloud.url"))
        )
        buildConfigField(
            "String",
            "NANFENG_CLOUD_PUBLISHABLE_KEY",
            quotedBuildConfig(optionalLocalProperty("nanfeng.cloud.publishableKey"))
        )
        buildConfigField(
            "String",
            "NANFENG_CLOUD_GOOGLE_SERVER_CLIENT_ID",
            quotedBuildConfig(optionalLocalProperty("nanfeng.cloud.googleServerClientId"))
        )
        buildConfigField(
            "boolean",
            "NANFENG_CLOUD_PHONE_AUTH_ENABLED",
            optionalLocalProperty("nanfeng.cloud.phoneAuthEnabled").equals("true", ignoreCase = true).toString()
        )
        buildConfigField("String", "NANFENG_BUILD_GIT_COMMIT", quotedBuildConfig(nanfengjiBuildGitCommit))
        buildConfigField("boolean", "NANFENG_BUILD_GIT_DIRTY", nanfengjiBuildGitDirty.toString())
        buildConfigField("String", "NANFENG_BUILD_TIMESTAMP", quotedBuildConfig(nanfengjiBuildTimestamp))

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("nanfengjiStable") {
            storeFile = nanfengjiSigningStore
            storePassword = requiredSigningProperty("storePassword")
            keyAlias = requiredSigningProperty("keyAlias")
            keyPassword = requiredSigningProperty("keyPassword")
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("nanfengjiStable")
        }
        getByName("release") {
            signingConfig = signingConfigs.getByName("nanfengjiStable")
            isDebuggable = false
            // The first formal build prioritizes byte-for-byte behavior parity with the
            // already accepted package. Shrinking can be introduced as a separate task.
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Robolectric's real SAF file-descriptor tests need this on the JDK 17+ test JVM.
        unitTests.all { it.jvmArgs("--add-opens=java.base/java.io=ALL-UNNAMED") }
    }

    sourceSets {
        getByName("androidTest").assets.srcDir("../verification/image_import_samples")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

// Opt-in isolated reader. Normal debug builds/CI must not require a research NDK.
if (providers.gradleProperty("nanfengji.rawTouchProbe").orNull == "true") {
    val rawTouchProbeLibs = layout.buildDirectory.dir("generated/rawTouchProbeLibs")
    val compileRawTouchProbeNative = tasks.register<Exec>("compileRawTouchProbeNative") {
        val source = file("src/debug/cpp/raw_touch_reader.c")
        val output = rawTouchProbeLibs.get().file("arm64-v8a/libnanfeng_touch_probe.so").asFile
        inputs.file(source)
        outputs.file(output)
        doFirst { output.parentFile.mkdirs() }
        commandLine(
            File(android.sdkDirectory, "ndk/26.1.10909125/toolchains/llvm/prebuilt/darwin-x86_64/bin/aarch64-linux-android29-clang"),
            "-shared", "-fPIC", "-O2", "-Wall", "-Werror", "-Wl,-z,max-page-size=16384",
            source.absolutePath, "-o", output.absolutePath
        )
    }
    android.sourceSets.getByName("debug").jniLibs.srcDir(rawTouchProbeLibs)
    tasks.matching { it.name == "mergeDebugJniLibFolders" }.configureEach { dependsOn(compileRawTouchProbeNative) }
}

dependencies {
    val roomVersion = "2.6.1"
    val lifecycleVersion = "2.8.4"
    val navVersion = "2.7.7"
    val workVersion = "2.10.5"

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:$lifecycleVersion")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:$lifecycleVersion")
    implementation("androidx.navigation:navigation-compose:$navVersion")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("dev.chrisbanes.haze:haze:0.7.3")

    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("net.lingala.zip4j:zip4j:2.11.5")
    implementation("androidx.work:work-runtime-ktx:$workVersion")
    // 1.6.0 requires AGP 8.6+; this project deliberately remains on its accepted AGP 8.5.2 baseline.
    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")
    implementation("com.google.zxing:core:3.5.4")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    testImplementation("androidx.work:work-testing:$workVersion")
    // 用真实 Room/SQLite 验证“账单先保存、学习后补偿”的事务边界，不能只靠 Fake DAO。
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("androidx.compose.ui:ui-test-junit4")

    androidTestImplementation(platform("androidx.compose:compose-bom:2024.06.00"))
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// AGP 8.5.2 does not expose a stable APK filename setter. Keep its internal
// artifacts untouched, then publish user-facing packages with the final product name.
val deliveryVersion = android.defaultConfig.versionName
val deliveryDate = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
val compatibilityUpdateCertificate = providers.gradleProperty("nanfengji.compatibilityUpdateCertificateSha256").orNull
val verifyReleaseSigningIdentity = tasks.register("verifyReleaseSigningIdentity") {
    group = "verification"
    description = "拒绝使用 Android Debug 证书产出南枫记正式包。"
    doLast {
        val output = ByteArrayOutputStream()
        val result = project.exec {
            commandLine(
                File(System.getProperty("java.home"), "bin/keytool").absolutePath,
                "-list", "-v", "-keystore", nanfengjiSigningStore.absolutePath,
                "-storepass", requiredSigningProperty("storePassword")
            )
            standardOutput = output
            errorOutput = output
            isIgnoreExitValue = true
        }
        check(result.exitValue == 0) { "无法验证南枫记正式签名身份" }
        if (compatibilityUpdateCertificate != null) {
            // 显式保数据兼容更新只能沿用已核验的现装证书，不能冒充正式签名。
            check(compatibilityUpdateCertificate.matches(Regex("[0-9a-f]{64}"))) {
                "兼容更新必须提供现装包证书的 SHA-256"
            }
            val certificate = ByteArrayOutputStream()
            project.exec {
                commandLine(
                    File(System.getProperty("java.home"), "bin/keytool").absolutePath,
                    "-exportcert", "-keystore", nanfengjiSigningStore.absolutePath,
                    "-alias", requiredSigningProperty("keyAlias"),
                    "-storepass", requiredSigningProperty("storePassword")
                )
                standardOutput = certificate
            }
            val actual = MessageDigest.getInstance("SHA-256")
                .digest(certificate.toByteArray()).joinToString("") { "%02x".format(it) }
            check(actual == compatibilityUpdateCertificate) { "兼容更新证书与现装包不一致，拒绝构建" }
        } else {
            check(!output.toString(Charsets.UTF_8.name()).contains("CN=Android Debug")) {
                "拒绝使用 Android Debug 证书构建正式 APK；请配置南枫记稳定签名身份。"
            }
        }
    }
}
tasks.configureEach {
    if (name == "assembleDebug") {
        doLast {
            project.copy {
                from(layout.buildDirectory.file("outputs/apk/debug/app-debug.apk"))
                into(layout.buildDirectory.dir("outputs/apk/nanfeng"))
                rename { "${deliveryDate}_南枫记-Android_v${deliveryVersion}_验收版.apk" }
            }
        }
    }
    if (name == "assembleRelease") {
        dependsOn(verifyReleaseSigningIdentity)
        doLast {
            project.copy {
                from(layout.buildDirectory.file("outputs/apk/release/app-release.apk"))
                into(layout.buildDirectory.dir("outputs/apk/nanfeng"))
                rename { "${deliveryDate}_南枫记-Android_v${deliveryVersion}_${if (compatibilityUpdateCertificate != null) "兼容更新版" else "正式版"}.apk" }
            }
        }
    }
}
