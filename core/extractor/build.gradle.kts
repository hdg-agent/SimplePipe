plugins {
    alias(libs.plugins.simplepipe.jvm.library)
}

dependencies {
    // Extractor types stay internal: other modules only see SimplePipe's model.
    implementation(libs.newpipe.extractor)
    // The player installs YouTubeStreamingInterceptor in its own OkHttp client.
    api(libs.okhttp)
    implementation(libs.okhttp.brotli)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.koin.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.gson)
}
