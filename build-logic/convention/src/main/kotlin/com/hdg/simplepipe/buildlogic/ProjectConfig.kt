package com.hdg.simplepipe.buildlogic

/** SDK levels and JVM toolchain shared by every module. See docs/adr/0002-architecture-and-stack.md. */
internal object ProjectConfig {
    const val COMPILE_SDK = 37

    // Compose 1.13 requires Android API 37.1 or later at compile time.
    const val COMPILE_SDK_MINOR = 1
    const val MIN_SDK = 26
    const val TARGET_SDK = 36
    const val JVM_TOOLCHAIN = 21
}
