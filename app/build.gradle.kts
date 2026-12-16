plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

// AdMob IDs: defaults are the real Nevia units (public IDs, owner-ordered
// 2026-12-17). CI env / gradle properties can override, e.g. back to Google
// test IDs (ca-app-pub-3940256099942544...) for safe development.
fun cfg(name: String, fallback: String): String =
    (System.getenv(name) ?: project.findProperty(name)?.toString())
        ?.trim()?.takeIf { it.isNotEmpty() } ?: fallback

val admobAppId = cfg("ADMOB_APP_ID", "ca-app-pub-9495063386887262~2992108650")
val bannerId = cfg("ADMOB_BANNER_ID", "ca-app-pub-9495063386887262/8902910889")
val interstitialId = cfg("ADMOB_INTERSTITIAL_ID", "ca-app-pub-9495063386887262/2080362561")
val rewardedId = cfg("ADMOB_REWARDED_ID", "ca-app-pub-9495063386887262/8759440657")
val appOpenId = cfg("ADMOB_APP_OPEN_ID", "ca-app-pub-9495063386887262/2567447721")
val usingTestAds = admobAppId.contains("3940256099942544")

val ciVersionCode = System.getenv("ANDROID_VERSION_CODE")?.trim()?.toIntOrNull() ?: 1
val ciVersionName = System.getenv("ANDROID_VERSION_NAME")?.trim()?.takeIf { it.isNotEmpty() } ?: "1.0.0"

android {
    namespace = "com.farid.nevia"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.farid.nevia"
        minSdk = 26
        targetSdk = 35
        versionCode = ciVersionCode
        versionName = ciVersionName
        manifestPlaceholders["admobAppId"] = admobAppId
        buildConfigField("String", "ADMOB_BANNER_ID", "\"$bannerId\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$interstitialId\"")
        buildConfigField("String", "ADMOB_REWARDED_ID", "\"$rewardedId\"")
        buildConfigField("String", "ADMOB_APP_OPEN_ID", "\"$appOpenId\"")
        buildConfigField("boolean", "USING_TEST_ADS", usingTestAds.toString())
    }
    signingConfigs {
        create("release") {
            val ksPath = System.getenv("ANDROID_KEYSTORE_PATH")
            if (!ksPath.isNullOrBlank()) {
                storeFile = file(ksPath)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Pinned permanent signing when CI secrets are present
            // (stable SHA for Firebase Google sign-in); debug fallback local.
            signingConfig = if (!System.getenv("ANDROID_KEYSTORE_PATH").isNullOrBlank())
                signingConfigs.getByName("release") else signingConfigs.getByName("debug")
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
    implementation("com.google.android.gms:play-services-auth:21.3.0")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    testImplementation("junit:junit:4.13.2")
}
