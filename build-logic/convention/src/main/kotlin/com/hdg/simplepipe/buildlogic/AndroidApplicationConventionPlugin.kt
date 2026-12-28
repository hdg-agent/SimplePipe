package com.hdg.simplepipe.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** Android application module: SDK levels, Kotlin toolchain and lint policy. */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            extensions.configure<ApplicationExtension> {
                compileSdk {
                    version =
                        release(ProjectConfig.COMPILE_SDK) {
                            minorApiLevel = ProjectConfig.COMPILE_SDK_MINOR
                        }
                }
                val appVersion = AppVersion.parse(providers.gradleProperty("simplepipe.versionName").get())
                defaultConfig {
                    minSdk = ProjectConfig.MIN_SDK
                    targetSdk = ProjectConfig.TARGET_SDK
                    versionName = appVersion.name
                    versionCode = appVersion.code
                    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                }
                // Keep the APK free of the Google-encrypted dependency metadata block (F-Droid, privacy).
                dependenciesInfo {
                    includeInApk = false
                    includeInBundle = false
                }
                lint {
                    abortOnError = true
                    checkDependencies = true
                    warningsAsErrors = false
                }
            }
            configureKotlin()
            configureTestLogging()
        }
    }
}
