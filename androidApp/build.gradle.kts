import java.util.Properties

/** Store SDK keys live in the gitignored `secrets.properties` at the repo root (test keys only for now). */
val secrets = Properties().apply {
    rootProject.file("secrets.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

/** Shared with iOS: `version.xcconfig` at the repo root (`KEY = value` lines). */
val appVersion = rootProject.file("version.xcconfig").readLines()
    .map { it.substringBefore("//").trim() }
    .filter { "=" in it }
    .associate { it.substringBefore("=").trim() to it.substringAfter("=").trim() }
val appVersionName = appVersion.getValue("APP_VERSION_NAME")
val appBuildNumber = appVersion.getValue("APP_BUILD_NUMBER").toInt()
val appVersionCode = appVersionName.split(".").map { it.toInt() }.let { (major, minor, patch) ->
    major * 1_000_000 + minor * 10_000 + patch * 100 + appBuildNumber % 100
}

/**
 * Release signing comes from Gradle properties outside the repo (`~/.gradle/gradle.properties` or
 * `-P…`): nonocraft.upload.storeFile, .storePassword, .keyAlias, .keyPassword. Without them the
 * release build is unsigned. `-Pnonocraft.localReleaseTest=true` signs it with the debug key and marks it
 * debuggable (still shrunk by R8), so it installs on an emulator and RevenueCat accepts its test key;
 * never upload such a build.
 */
fun signingProp(name: String): String? = providers.gradleProperty("nonocraft.upload.$name").orNull?.takeIf { it.isNotBlank() }

/** Backend per build: debug → staging, release → production; `-Pnonocraft.env=staging` overrides release. */
val releaseEnv = providers.gradleProperty("nonocraft.env").orNull ?: "production"

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Push (FCM): `google-services.json` is gitignored (copied from nonocraft_secrets). Without it the
// app still builds; push then stays off (AndroidPushMessaging finds no FirebaseApp). The same goes for a
// file made for another application id, which the plugin would otherwise refuse to build with.
val playApplicationId = "com.neilb.nonogram"
val googleServices = file("google-services.json")
if (googleServices.exists()) {
    if (googleServices.readText().contains("\"$playApplicationId\"")) {
        apply(plugin = "com.google.gms.google-services")
        // Uploads R8's mapping file with a release build, so crash reports show real names.
        apply(plugin = "com.google.firebase.crashlytics")
    } else {
        logger.warn("google-services.json has no app $playApplicationId: push notifications, usage statistics and crash reports are off in this build.")
    }
}

android {
    namespace = "com.neilb.nonocraft"
    compileSdk = 37

    defaultConfig {
        // Nonocraft ships as an update of "Nonogram: Gridverse", so it keeps that app's Play id (D§15).
        applicationId = playApplicationId
        minSdk = 24
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "REVENUECAT_API_KEY", "\"${secrets.getProperty("REVENUECAT_API_KEY", "")}\"")
        // Google's public test ids; only a store build shows real ads (release type below).
        manifestPlaceholders["admobAppId"] = "ca-app-pub-3940256099942544~3347511713"
        buildConfigField("String", "ADMOB_REWARDED_UNIT", "\"ca-app-pub-3940256099942544/5224354917\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL_UNIT", "\"ca-app-pub-3940256099942544/1033173712\"")
        buildConfigField("String", "ADMOB_NATIVE_UNIT", "\"ca-app-pub-3940256099942544/2247696110\"")
    }

    signingConfigs {
        val storeFile = signingProp("storeFile")
        if (storeFile != null) {
            create("upload") {
                this.storeFile = file(storeFile)
                storePassword = signingProp("storePassword")
                keyAlias = signingProp("keyAlias")
                keyPassword = signingProp("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "APP_ENV", "\"staging\"")
        }
        release {
            buildConfigField("String", "APP_ENV", "\"$releaseEnv\"")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val localTest = providers.gradleProperty("nonocraft.localReleaseTest").orNull == "true"
            // Real ads only in the build players get: clicking your own live ads can close the AdMob account.
            if (releaseEnv == "production" && !localTest) {
                manifestPlaceholders["admobAppId"] = "ca-app-pub-4471178955283665~2229929006"
                buildConfigField("String", "ADMOB_REWARDED_UNIT", "\"ca-app-pub-4471178955283665/1627293771\"")
                buildConfigField("String", "ADMOB_INTERSTITIAL_UNIT", "\"ca-app-pub-4471178955283665/2253291373\"")
                buildConfigField("String", "ADMOB_NATIVE_UNIT", "\"ca-app-pub-4471178955283665/4472948961\"")
            }
            // RevenueCat stops a store build at launch over a Test Store key, so there it means "no shop yet".
            if (!localTest && secrets.getProperty("REVENUECAT_API_KEY", "").startsWith("test_")) {
                logger.warn("Release build without a shop: REVENUECAT_API_KEY is a Test Store key")
                buildConfigField("String", "REVENUECAT_API_KEY", "\"\"")
            }
            isDebuggable = localTest
            signingConfig = if (localTest) signingConfigs.getByName("debug") else signingConfigs.findByName("upload")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.window)
    implementation(libs.androidx.compose.runtime.livedata)

    // UI & Navigation
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.constraintlayout.compose)
    implementation(libs.colorpicker.compose)

    // Store and ads (D§3, D§11)
    implementation(libs.revenuecat.purchases)
    implementation(libs.play.services.ads)
    implementation(libs.ump)

    // Push (D§7)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
    implementation(libs.kotlinx.coroutines.play.services)

    // Auth
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.window.testing)

    //Browser (Custom Tabs)
    implementation(libs.androidx.browser)
}
