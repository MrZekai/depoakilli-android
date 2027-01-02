import com.android.build.api.dsl.ApplicationBuildType
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val sampleAds = mapOf(
    "appId" to "ca-app-pub-3940256099942544~3347511713",
    "banner" to "ca-app-pub-3940256099942544/9214589741",
    "interstitial" to "ca-app-pub-3940256099942544/1033173712",
    "rewarded" to "ca-app-pub-3940256099942544/5224354917",
    "appOpen" to "ca-app-pub-3940256099942544/9257395921",
    "native" to "ca-app-pub-3940256099942544/2247696110",
)

// The app's own AdMob ids; public identifiers, used by the release build only.
val liveAds: Map<String, String> = Properties().apply {
    file("admob.properties").inputStream().use(::load)
}.let { file -> sampleAds.keys.associateWith { file.getProperty(it).orEmpty().trim() } }

/** Binds one set of AdMob ids to a build type. */
fun ApplicationBuildType.adIds(ids: Map<String, String>) {
    manifestPlaceholders["ADMOB_APP_ID"] = ids.getValue("appId")
    buildConfigField("String", "ADMOB_BANNER_ID", "\"${ids.getValue("banner")}\"")
    buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"${ids.getValue("interstitial")}\"")
    buildConfigField("String", "ADMOB_REWARDED_ID", "\"${ids.getValue("rewarded")}\"")
    buildConfigField("String", "ADMOB_APP_OPEN_ID", "\"${ids.getValue("appOpen")}\"")
    buildConfigField("String", "ADMOB_LIST_NATIVE_ID", "\"${ids.getValue("native")}\"")
    buildConfigField("String", "ADMOB_RESULT_NATIVE_ID", "\"${ids.getValue("native")}\"")
    buildConfigField("String", "ADMOB_RESULT_MREC_ID", "\"${ids.getValue("banner")}\"")
}

val supportEmail = providers.environmentVariable("SUPPORT_EMAIL")
    .orNull
    ?.trim()
    .orEmpty()

private fun quotedBuildConfig(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

val releaseKeystorePath = providers.environmentVariable("ANDROID_KEYSTORE_PATH")
val releaseKeystorePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD")
val releaseKeyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS")
val releaseKeyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD")
val qaKeystore = rootProject.file("keystore/ci-test.jks")

android {
    namespace = "com.bangiapps.aicleaner"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.bangiapps.aicleaner"
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
        buildConfigField("String", "SUPPORT_EMAIL", quotedBuildConfig(supportEmail))
        buildConfigField("String", "LAB_BUILD", quotedBuildConfig(providers.environmentVariable("GITHUB_RUN_NUMBER").getOrElse("yerel")))
    }

    // App language can be changed from Android's app-language settings. Keep
    // every declared locale in the installed base APK/AAB so a user can switch
    // languages without first downloading a Play language split.
    bundle {
        language {
            enableSplit = false
        }
    }

    androidResources {
        localeFilters += listOf("en", "tr", "es", "it", "fr", "de", "ru", "pt-rBR", "in", "ar")
        // Faz 3B: on-device models are memory-mapped, so they stay uncompressed.
        noCompress += "tflite"
    }

    signingConfigs {
        getByName("debug") {
            storeFile = qaKeystore
            storePassword = "public-ci-test"
            keyAlias = "citest"
            keyPassword = "public-ci-test"
        }
        if (
            releaseKeystorePath.isPresent &&
            releaseKeystorePassword.isPresent &&
            releaseKeyAlias.isPresent &&
            releaseKeyPassword.isPresent
        ) {
            create("release") {
                storeFile = file(releaseKeystorePath.get())
                storePassword = releaseKeystorePassword.get()
                keyAlias = releaseKeyAlias.get()
                keyPassword = releaseKeyPassword.get()
            }
        }
    }

    buildTypes {
        debug {
            // Local development surface. It must NOT share an applicationId with
            // the `qa` external-test build: both are signed with the same stable
            // QA certificate, so an identical id let the two replace each other
            // on a device and let a debuggable APK masquerade as the verified
            // slim QA APK in a manual install.
            applicationIdSuffix = ".debug"
            adIds(sampleAds)
            versionNameSuffix = "-debug"
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
        create("qa") {
            // External-test APK: release-like binary, stable QA signing.
            initWith(getByName("release"))
            applicationIdSuffix = ".qa"
            adIds(sampleAds)
            versionNameSuffix = "-qa"
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
                // Readable names in the Test Lab's freeze and crash notes.
                "lab-rules.pro",
            )
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
        release {
            // Unit tests and lint also compile this variant, so it falls back to the
            // sample ids; validateRelease refuses to package it without the real ones.
            adIds(if (liveAds.values.all(String::isNotBlank)) liveAds else sampleAds)
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.findByName("release")
        }
        create("closedTest") {
            // Play closed testing exercises the real Play package and upload certificate.
            initWith(getByName("release"))
            adIds(sampleAds)
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.findByName("release")
            matchingFallbacks += listOf("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // The Test Lab (taps, frames, freezes) exists in test builds only; what goes to
    // Play compiles an empty stand-in. scripts/validate-project.py checks both.
    sourceSets {
        listOf("debug", "qa").forEach { getByName(it).java.srcDir("src/lab/java") }
        listOf("release", "closedTest").forEach { getByName(it).java.srcDir("src/nolab/java") }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        abortOnError = true
        checkDependencies = true
        warningsAsErrors = false
        // T3.2: unused strings, drawables and layouts fail the build.
        error += "UnusedResources"
        textReport = true
        textOutput = file("build/reports/lint-results-debug.txt")
        htmlReport = true
        xmlReport = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.add("-Xannotation-default-target=param-property")
    }
}

dependencies {
    // Enforced platform prevents transitive dependencies from upgrading this
    // API 36 build to Compose 1.12, which requires API 37 and AGP 9.x.
    val composeBom = enforcedPlatform(libs.androidx.compose.bom)

    implementation(composeBom)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    // Activity Result APIs require Fragment 1.3.0 or newer when an older
    // Fragment arrives transitively through another Android dependency.
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.kotlinx.coroutines.android)

    // Ads (AdMob) and the consent form that comes before them where the law asks for it.
    implementation(libs.google.play.services.ads)
    implementation(libs.google.ump)
    implementation(libs.google.play.review)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    // Faz 3A-2: shrinking big videos on the phone (owner approved; same Media3 version).
    implementation(libs.androidx.media3.transformer)
    // Faz 3B-1: on-device image embedder (similar photos). No network use by the app.
    implementation(libs.mediapipe.tasks.vision)
    // Faz 3B-2: bundled ML Kit models (closed eyes inside similar groups, photo types).
    implementation(libs.mlkit.face.detection)
    implementation(libs.mlkit.image.labeling)
    // Inside the app on purpose: document protection must work in the very first scan, offline too.
    implementation(libs.mlkit.text.recognition)
    // One one-time product: removing ads.
    implementation(libs.android.billing)
    // The daily trash purge.
    implementation(libs.androidx.work.runtime)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    // Audit 2.0 v64 item 1: two DeviceRepository objects on one trash index, on the emulator.
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}

val validateRelease by tasks.registering {
    group = "verification"
    description = "Fails release builds without a support address, the upload keystore or the app's own AdMob ids."
    doLast {
        val publisher = liveAds.getValue("appId").substringBefore("~")
        check(liveAds.values.all { it.matches(Regex("^ca-app-pub-\\d{16}[~/]\\d{10}$")) && it.startsWith(publisher) }) {
            "Release blocked: fill app/admob.properties with this app's AdMob ids."
        }
        check("3940256099942544" !in publisher) {
            "Release blocked: Google sample AdMob ids cannot be used in production."
        }
        check(supportEmail.matches(Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))) {
            "Release blocked: configure a valid public SUPPORT_EMAIL."
        }
        check(
            releaseKeystorePath.isPresent &&
                releaseKeystorePassword.isPresent &&
                releaseKeyAlias.isPresent &&
                releaseKeyPassword.isPresent,
        ) {
            "Release blocked: configure the upload keystore environment variables."
        }
    }
}

tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    dependsOn(validateRelease)
}

val validateClosedTestConfiguration by tasks.registering {
    group = "verification"
    description = "Validates Play closed-test signing and support address."
    doLast {
        check(supportEmail.matches(Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))) {
            "Closed test blocked: configure a valid public SUPPORT_EMAIL."
        }
        check(
            releaseKeystorePath.isPresent &&
                releaseKeystorePassword.isPresent &&
                releaseKeyAlias.isPresent &&
                releaseKeyPassword.isPresent,
        ) {
            "Closed test blocked: configure the Play upload keystore environment variables."
        }
    }
}

tasks.matching { it.name == "preClosedTestBuild" }.configureEach {
    dependsOn(validateClosedTestConfiguration)
}
