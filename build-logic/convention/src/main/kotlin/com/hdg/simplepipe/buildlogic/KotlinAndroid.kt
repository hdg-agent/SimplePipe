package com.hdg.simplepipe.buildlogic

import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/** Configures the Kotlin compiler provided by AGP's built-in Kotlin support. */
internal fun Project.configureKotlin() {
    (extensions.getByName("kotlin") as KotlinProjectExtension).jvmToolchain(ProjectConfig.JVM_TOOLCHAIN)
}
