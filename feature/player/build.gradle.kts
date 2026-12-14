plugins {
    alias(libs.plugins.simplepipe.android.feature)
}

android {
    namespace = "com.hdg.simplepipe.feature.player"

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(projects.core.player)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.media3.ui.compose)

    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
