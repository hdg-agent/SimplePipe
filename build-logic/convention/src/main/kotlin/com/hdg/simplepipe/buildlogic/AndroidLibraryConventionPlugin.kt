package com.hdg.simplepipe.buildlogic

import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** Android library module: same SDK levels and toolchain as the application. */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")
            extensions.configure<LibraryExtension> {
                compileSdk {
                    version =
                        release(ProjectConfig.COMPILE_SDK) {
                            minorApiLevel = ProjectConfig.COMPILE_SDK_MINOR
                        }
                }
                defaultConfig {
                    minSdk = ProjectConfig.MIN_SDK
                    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                    consumerProguardFiles("consumer-rules.pro")
                }
                lint {
                    targetSdk = ProjectConfig.TARGET_SDK
                }
            }
            configureKotlin()
            configureTestLogging()
        }
    }
}
