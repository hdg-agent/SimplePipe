plugins {
    alias(libs.plugins.simplepipe.android.library)
    alias(libs.plugins.simplepipe.android.compose)
}

android {
    namespace = "com.hdg.simplepipe.core.ui"
}

dependencies {
    api(projects.core.data)
    api(projects.core.designsystem)

    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.coil.compose)
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
