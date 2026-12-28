package com.hdg.simplepipe.buildlogic

import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/** Configures the Kotlin compiler provided by AGP's built-in Kotlin support. */
internal fun Project.configureKotlin() {
    (extensions.getByName("kotlin") as KotlinProjectExtension).jvmToolchain(ProjectConfig.JVM_TOOLCHAIN)
}

/** Prints why a test failed, not only its line: the CI log is enough to understand it. */
internal fun Project.configureTestLogging() {
    tasks.withType<Test>().configureEach {
        testLogging.exceptionFormat = TestExceptionFormat.FULL
    }
}
