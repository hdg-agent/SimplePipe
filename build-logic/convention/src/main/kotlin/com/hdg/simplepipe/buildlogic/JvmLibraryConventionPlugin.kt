package com.hdg.simplepipe.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Pure Kotlin/JVM module, for code that needs no Android API: it builds and tests on the
 * plain JVM, without Robolectric.
 */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.jvm")
            configureKotlin()
            configureTestLogging()
            // CI runs `testDebugUnitTest` across modules; JVM modules answer it with their tests.
            tasks.register("testDebugUnitTest") {
                group = "verification"
                description = "Runs the unit tests (alias of `test` for JVM modules)."
                dependsOn("test")
            }
        }
    }
}
