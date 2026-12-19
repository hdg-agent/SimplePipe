package com.hdg.simplepipe.crash

import java.io.File
import java.time.Instant

/**
 * Keeps a report of the last crash on the device, so that the next start can offer to share
 * it. Nothing is sent anywhere: the user decides what to do with the report.
 *
 * The report holds the app and Android versions, the device model and the stack trace: no
 * URL, no setting, no personal data beyond what an exception message may contain.
 *
 * @param environment the versions and device, written at the top of each report.
 */
class CrashReporter(
    private val directory: File,
    private val environment: String,
    private val clock: () -> Instant = Instant::now,
) {
    private val file get() = File(directory, REPORT_FILE)

    /** Records uncaught exceptions, then lets the previous handler (Android's) end the process. */
    fun install() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                record(thread.name, throwable)
            } catch (_: Exception) {
                // The report is a bonus: failing to write it must not hide the crash.
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    /** Writes the report of [throwable], replacing any previous one. */
    fun record(
        threadName: String,
        throwable: Throwable,
    ) {
        directory.mkdirs()
        file.writeText(format(threadName, throwable))
    }

    /** The report of the last crash, or null if there was none since the last [clear]. Reads the disk. */
    fun lastReport(): String? = file.takeIf(File::isFile)?.readText()?.takeIf(String::isNotBlank)

    /** Forgets the last report. Writes to the disk. */
    fun clear() {
        file.delete()
    }

    internal fun format(
        threadName: String,
        throwable: Throwable,
    ): String =
        buildString {
            appendLine("SimplePipe crash report")
            appendLine(environment)
            appendLine("Time: ${clock()}")
            appendLine("Thread: $threadName")
            appendLine()
            append(throwable.stackTraceToString())
        }.take(MAX_REPORT_CHARS)

    private companion object {
        const val REPORT_FILE = "last-crash.txt"

        /** Enough for any stack trace; bounds a pathological message. */
        const val MAX_REPORT_CHARS = 64 * 1024
    }
}
