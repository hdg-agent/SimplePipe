plugins {
    `kotlin-dsl`
}

group = "com.hdg.simplepipe.buildlogic"

kotlin {
    jvmToolchain(21)
}

dependencies {
    compileOnly(libs.android.gradle.plugin)
    compileOnly(libs.kotlin.gradle.plugin)
    compileOnly(libs.compose.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id =
                libs.plugins.simplepipe.android.application
                    .get()
                    .pluginId
            implementationClass = "com.hdg.simplepipe.buildlogic.AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id =
                libs.plugins.simplepipe.android.library
                    .get()
                    .pluginId
            implementationClass = "com.hdg.simplepipe.buildlogic.AndroidLibraryConventionPlugin"
        }
        register("androidFeature") {
            id =
                libs.plugins.simplepipe.android.feature
                    .get()
                    .pluginId
            implementationClass = "com.hdg.simplepipe.buildlogic.AndroidFeatureConventionPlugin"
        }
        register("jvmLibrary") {
            id =
                libs.plugins.simplepipe.jvm.library
                    .get()
                    .pluginId
            implementationClass = "com.hdg.simplepipe.buildlogic.JvmLibraryConventionPlugin"
        }
        register("androidCompose") {
            id =
                libs.plugins.simplepipe.android.compose
                    .get()
                    .pluginId
            implementationClass = "com.hdg.simplepipe.buildlogic.AndroidComposeConventionPlugin"
        }
    }
}
