package com.hdg.simplepipe.crash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Instant

class CrashReporterTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val reporter by lazy {
        CrashReporter(
            directory = folder.root.resolve("crash"),
            environment = "SimplePipe 0.1.3 (100399), Android 16 (API 36), Google Pixel 9",
            clock = { Instant.parse("2026-12-19T12:00:00Z") },
        )
    }

    @Test
    fun keepsTheLastReportUntilCleared() {
        assertNull(reporter.lastReport())

        reporter.record("main", IllegalStateException("first"))
        reporter.record("main", IllegalArgumentException("second"))

        val report = reporter.lastReport().orEmpty()
        assertTrue(report, report.contains("java.lang.IllegalArgumentException: second"))
        assertTrue("Only the last crash is kept", !report.contains("first"))

        reporter.clear()

        assertNull(reporter.lastReport())
    }

    @Test
    fun describesTheEnvironmentAndTheStackTrace() {
        val report =
            reporter.format(
                "DefaultDispatcher-worker-1",
                RuntimeException("boom", IllegalStateException("cause")),
            )

        val lines = report.lines()
        assertEquals("SimplePipe crash report", lines[0])
        assertEquals("SimplePipe 0.1.3 (100399), Android 16 (API 36), Google Pixel 9", lines[1])
        assertEquals("Time: 2026-12-19T12:00:00Z", lines[2])
        assertEquals("Thread: DefaultDispatcher-worker-1", lines[3])
        assertTrue(report, report.contains("java.lang.RuntimeException: boom"))
        assertTrue(report, report.contains("Caused by: java.lang.IllegalStateException: cause"))
    }

    @Test
    fun boundsAnOversizedReport() {
        val report = reporter.format("main", RuntimeException("x".repeat(200_000)))

        assertEquals(64 * 1024, report.length)
    }
}
