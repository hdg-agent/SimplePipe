plugins {
    alias(libs.plugins.simplepipe.android.application)
    alias(libs.plugins.simplepipe.android.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "com.hdg.simplepipe"

    defaultConfig {
        applicationId = "com.hdg.simplepipe"
        // versionName and versionCode come from the simplepipe.versionName Gradle property.
    }

    buildFeatures {
        buildConfig = true
    }

    // NewPipe Extractor uses Java APIs newer than minSdk 26 (java.nio.file, recent collection
    // and stream methods).
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
    }

    // Release signing is configured only when the keystore is provided, i.e. by the release
    // workflow (see docs/RELEASING.md). Other release builds stay unsigned.
    val keystoreFile = providers.environmentVariable("SIMPLEPIPE_KEYSTORE_FILE")
    if (keystoreFile.isPresent) {
        signingConfigs {
            create("release") {
                storeFile = file(keystoreFile.get())
                storePassword = providers.environmentVariable("SIMPLEPIPE_KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("SIMPLEPIPE_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("SIMPLEPIPE_KEY_PASSWORD").get()
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    androidResources {
        localeFilters += listOf("en", "fr")
    }
}

// The Baseline Profile plugin derives benchmarkRelease and nonMinifiedRelease from release,
// with its signing config. Without a release key (CI, local builds) they would be unsigned,
// so they could not be installed to generate profiles or run benchmarks: use the debug key.
androidComponents {
    finalizeDsl { extension ->
        if (extension.signingConfigs.findByName("release") == null) {
            val debug = extension.signingConfigs.getByName("debug")
            listOf("benchmarkRelease", "nonMinifiedRelease").forEach { name ->
                extension.buildTypes.findByName(name)?.signingConfig = debug
            }
        }
    }
}

baselineProfile {
    // Profiles are generated on demand (.github/workflows/performance.yml) and committed
    // under src/release/generated/baselineProfiles, never during a normal build.
    automaticGenerationDuringBuild = false
    saveInSrc = true
    dexLayoutOptimization = true
}

dependencies {
    coreLibraryDesugaring(libs.android.desugar)
    baselineProfile(projects.baselineprofile)

    implementation(projects.core.backup)
    implementation(projects.core.data)
    implementation(projects.core.database)
    implementation(projects.core.designsystem)
    implementation(projects.core.extractor)
    implementation(projects.core.player)
    implementation(projects.core.ui)
    implementation(projects.feature.channel)
    implementation(projects.feature.feed)
    implementation(projects.feature.library)
    implementation(projects.feature.player)
    implementation(projects.feature.playlist)
    implementation(projects.feature.search)
    implementation(projects.feature.settings)
    implementation(projects.feature.subscriptions)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
    implementation(libs.koin.androidx.workmanager)
    implementation(libs.okhttp)

    testImplementation(libs.junit)
}
