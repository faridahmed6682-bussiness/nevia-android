plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// AdMob IDs: default = Google official TEST IDs (safe, no real revenue).
// Real IDs come from CI env / gradle properties, never hardcoded secrets
// (AdMob IDs are public, but keeping them configurable avoids shipping
// the wrong app's units). New "Nevia" AdMob app must be created in the
// AdMob console, then set these as GitHub repo variables.
fun cfg(name: String, fallback: String): String =
    (System.getenv(name) ?: project.findProperty(name)?.toString())
        ?.trim()?.takeIf { it.isNotEmpty() } ?: fallback

val admobAppId = cfg("ADMOB_APP_ID", "ca-app-pub-3940256099942544~3347511713")
val bannerId = cfg("ADMOB_BANNER_ID", "ca-app-pub-3940256099942544/6300978111")
val interstitialId = cfg("ADMOB_INTERSTITIAL_ID", "ca-app-pub-3940256099942544/1033173712")
val rewardedId = cfg("ADMOB_REWARDED_ID", "ca-app-pub-3940256099942544/5224354917")
val appOpenId = cfg("ADMOB_APP_OPEN_ID", "ca-app-pub-3940256099942544/9257395921")
val usingTestAds = admobAppId.contains("3940256099942544")

val ciVersionCode = System.getenv("ANDROID_VERSION_CODE")?.trim()?.toIntOrNull() ?: 1
val ciVersionName = System.getenv("ANDROID_VERSION_NAME")?.trim()?.takeIf { it.isNotEmpty() } ?: "1.0.0"

android {
    namespace = "com.farid.nevia"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.farid.nevia"
        minSdk = 26
        targetSdk = 34
        versionCode = ciVersionCode
        versionName = ciVersionName
        manifestPlaceholders["admobAppId"] = admobAppId
        buildConfigField("String", "ADMOB_BANNER_ID", "\"$bannerId\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$interstitialId\"")
        buildConfigField("String", "ADMOB_REWARDED_ID", "\"$rewardedId\"")
        buildConfigField("String", "ADMOB_APP_OPEN_ID", "\"$appOpenId\"")
        buildConfigField("boolean", "USING_TEST_ADS", usingTestAds.toString())
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Ephemeral debug signing until a pinned keystore is configured
            // for Nevia (same pattern as Website Builder app).
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    testImplementation("junit:junit:4.13.2")
}
