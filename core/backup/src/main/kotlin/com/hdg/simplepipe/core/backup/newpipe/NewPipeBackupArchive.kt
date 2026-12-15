package com.hdg.simplepipe.core.backup.newpipe

import com.hdg.simplepipe.core.backup.BackupException
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * NewPipe's backup zip: `newpipe.db` holds the data and `preferences.json` NewPipe's settings,
 * of which SimplePipe maps a few. `newpipe.settings`, the same settings in Java serialization, is
 * never read because deserializing untrusted data is unsafe.
 */
internal object NewPipeBackupArchive {
    const val DATABASE_ENTRY = "newpipe.db"
    const val PREFERENCES_ENTRY = "preferences.json"

    /** NewPipe's settings take a few kilobytes. */
    const val MAX_PREFERENCES_BYTES = 1024L * 1024

    /** Larger than any real NewPipe database; guards against zip bombs. */
    const val MAX_DATABASE_BYTES = 512L * 1024 * 1024

    /** First 16 bytes of every SQLite 3 database file. */
    private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    /**
     * Copies the `newpipe.db` entry of the zip read from [input] to [target], and returns the
     * `preferences.json` entry, or null when the zip has none. The database is written to a path
     * SimplePipe chooses, so entry names cannot escape the target directory.
     */
    fun extract(
        input: InputStream,
        target: File,
        maxBytes: Long = MAX_DATABASE_BYTES,
    ): ByteArray? {
        var preferences: ByteArray? = null
        try {
            var hasDatabase = false
            ZipInputStream(input.buffered()).use { zip ->
                generateSequence { zip.nextEntry }
                    .filterNot { it.isDirectory }
                    .forEach { entry ->
                        when (entry.name) {
                            DATABASE_ENTRY -> {
                                target.outputStream().buffered().use { output ->
                                    copyLimited(zip, output, maxBytes, entry.name)
                                }
                                hasDatabase = true
                            }

                            PREFERENCES_ENTRY -> {
                                preferences =
                                    ByteArrayOutputStream()
                                        .also { copyLimited(zip, it, MAX_PREFERENCES_BYTES, entry.name) }
                                        .toByteArray()
                            }
                        }
                    }
            }
            if (!hasDatabase) throw BackupException.NotANewPipeBackup("No $DATABASE_ENTRY entry")
            if (!hasSqliteHeader(
                    target,
                )
            ) {
                throw BackupException.NotANewPipeBackup("$DATABASE_ENTRY is not an SQLite database")
            }
        } catch (exception: ZipException) {
            throw BackupException.NotANewPipeBackup("Invalid zip file", exception)
        }
        return preferences
    }

    /** Writes a zip that NewPipe can import, containing only the database file [database]. */
    fun writeDatabase(
        database: File,
        output: OutputStream,
    ) {
        ZipOutputStream(output.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(DATABASE_ENTRY))
            database.inputStream().buffered().use { it.copyTo(zip) }
            zip.closeEntry()
        }
    }

    private fun hasSqliteHeader(file: File): Boolean {
        if (file.length() < SQLITE_HEADER.size) return false
        val header = ByteArray(SQLITE_HEADER.size)
        RandomAccessFile(file, "r").use { it.readFully(header) }
        return header.contentEquals(SQLITE_HEADER)
    }

    private fun copyLimited(
        input: InputStream,
        output: OutputStream,
        maxBytes: Long,
        entry: String,
    ) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) return
            total += read
            if (total >
                maxBytes
            ) {
                throw BackupException.NotANewPipeBackup("$entry is larger than $maxBytes bytes")
            }
            output.write(buffer, 0, read)
        }
    }
}
