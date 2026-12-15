package com.hdg.simplepipe.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until

/** The release app; benchmark builds keep its application id. */
internal const val TARGET_PACKAGE = "com.hdg.simplepipe"

private const val TIMEOUT_MS = 5_000L

/**
 * The paths every user takes, without network or account: the tabs, the library and the
 * settings. The device runs in English (emulator default), which the labels below assume.
 */
internal fun MacrobenchmarkScope.browseTheApp() {
    openTab("Subscriptions")
    openTab("Library")
    openTab("Feed")
    device.findObject(By.desc("Settings"))?.click()
    device.wait(Until.hasObject(By.text("Appearance")), TIMEOUT_MS)
    device.findObject(By.scrollable(true))?.let { list ->
        list.setGestureMargin(device.displayWidth / GESTURE_MARGIN_DIVISOR)
        list.fling(Direction.DOWN)
        list.fling(Direction.UP)
    }
    device.pressBack()
    device.waitForIdle()
}

private fun MacrobenchmarkScope.openTab(label: String) {
    device.findObject(By.text(label))?.click()
    device.waitForIdle()
}

private const val GESTURE_MARGIN_DIVISOR = 5
