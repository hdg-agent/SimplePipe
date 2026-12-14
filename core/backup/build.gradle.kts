plugins {
    alias(libs.plugins.simplepipe.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.hdg.simplepipe.core.backup"

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    api(projects.core.database)
    implementation(libs.androidx.sqlite.bundled)
    implementation(libs.koin.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.sqlite.framework)
    testImplementation(libs.kotlinx.coroutines.test)
}
