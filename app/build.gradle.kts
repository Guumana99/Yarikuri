import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.oss.licenses)
    alias(libs.plugins.roborazzi)
}

// AdMob ids: the one place they live (as in PocketGarden). debug keeps Google's public TEST ids,
// which always serve test ads and never earn or cost anything. release takes the app's own ids,
// which the owner makes in AdMob and puts in the three values below (blank until then); a release
// made while they are blank or still the test ones stops with a message (see the check below).
// Never tap real ads in a development build.
val testAdmobAppId = "ca-app-pub-3940256099942544~3347511713"
val testBannerAdUnitId = "ca-app-pub-3940256099942544/9214589741"
val prodAdmobAppId = "" // TODO: AdMob app id of this app, "ca-app-pub-<publisher>~<app>"
val prodBannerAdUnitId = "" // TODO: ad unit id of the banner, "ca-app-pub-<publisher>/<unit>"
// A release build only to see that it builds (never to upload): -PallowTestAds=true makes it with
// Google's test ids.
val allowTestAds = providers.gradleProperty("allowTestAds").orNull == "true"

// The upload key for Play (docs/store/リリースの手順.md). keystore.properties sits at the project's
// root and is never committed (.gitignore): storeFile, storePassword, keyAlias, keyPassword.
// Without it the release build is simply left unsigned.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use(::load)
}

android {
    namespace = "com.studioguu.nenkanyarikuri"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.studioguu.nenkanyarikuri"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        manifestPlaceholders["admobAppId"] = testAdmobAppId
        buildConfigField("String", "ADMOB_BANNER_AD_UNIT_ID", "\"$testBannerAdUnitId\"")
    }

    signingConfigs {
        if (keystoreProperties.getProperty("storeFile") != null) {
            create("upload") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("upload")
            if (!allowTestAds) {
                manifestPlaceholders["admobAppId"] = prodAdmobAppId
                buildConfigField("String", "ADMOB_BANNER_AD_UNIT_ID", "\"$prodBannerAdUnitId\"")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        // Compose UI tests run under Robolectric and need the app's strings and themes.
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // Fetch Robolectric runtime jars from the Google-hosted Maven Central mirror.
            it.systemProperty(
                "robolectric.dependency.repo.url",
                "https://maven-central.storage-download.googleapis.com/maven2"
            )
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

// A release that would ship Google's test ads (or none) is a mistake: stop it.
gradle.taskGraph.whenReady {
    val building = allTasks.any { it.project == project && it.name.matches(Regex("(assemble|bundle|package)Release")) }
    if (building && !allowTestAds) {
        val ids = listOf(prodAdmobAppId, prodBannerAdUnitId)
        check(ids.none { it.isBlank() || it.startsWith("ca-app-pub-3940256099942544") }) {
            "release needs the production AdMob ids (blank or Google test ids found); see the top of app/build.gradle.kts"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// No instrumented tests yet; without src/androidTest no androidTest variant is made.
androidComponents {
    beforeVariants { variant ->
        if (!file("src/androidTest").exists()) variant.androidTest.enable = false
    }
}

dependencies {
    // Core / Lifecycle
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Navigation
    implementation(libs.androidx.navigation.compose)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Ads (adaptive banner) and the consent form (UMP).
    implementation(libs.play.services.ads)
    implementation(libs.ump)

    // Store review. The open-source licence list is written at build time by the oss-licenses plugin.
    implementation(libs.play.review)

    // Test
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    // The empty activity the Compose test rule shows its content in; debug builds only.
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
