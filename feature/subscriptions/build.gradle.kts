plugins {
    alias(libs.plugins.simplepipe.android.feature)
}

android {
    namespace = "com.hdg.simplepipe.feature.subscriptions"
}

dependencies {
    implementation(projects.core.backup)
    implementation(libs.androidx.activity.compose)
}
