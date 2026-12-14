package com.hdg.simplepipe.core.backup.newpipe

import com.hdg.simplepipe.core.backup.BackupException
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * NewPipe's backup zip. Only `newpipe.db` is used: `preferences.json` holds NewPipe's settings,
 * which do not apply to SimplePipe, and `newpipe.settings` is Java serialization, which is never
 * read because deserializing untrusted data is unsafe.
 */
internal object NewPipeBackupArchive {
    const val DATABASE_ENTRY = "newpipe.db"

    /** Larger than any real NewPipe database; guards against zip bombs. */
    const val MAX_DATABASE_BYTES = 512L * 1024 * 1024

    /** First 16 bytes of every SQLite 3 database file. */
    private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    /**
     * Copies the `newpipe.db` entry of the zip read from [input] to [target]. The entry is
     * written to a path SimplePipe chooses, so entry names cannot escape the target directory.
     */
    fun extractDatabase(
        input: InputStream,
        target: File,
        maxBytes: Long = MAX_DATABASE_BYTES,
    ) {
        try {
            ZipInputStream(input.buffered()).use { zip ->
                generateSequence { zip.nextEntry }
                    .firstOrNull { !it.isDirectory && it.name == DATABASE_ENTRY }
                    ?: throw BackupException.NotANewPipeBackup("No $DATABASE_ENTRY entry")
                target.outputStream().buffered().use { output -> copyLimited(zip, output, maxBytes) }
            }
            if (!hasSqliteHeader(
                    target,
                )
            ) {
                throw BackupException.NotANewPipeBackup("$DATABASE_ENTRY is not an SQLite database")
            }
        } catch (exception: ZipException) {
            throw BackupException.NotANewPipeBackup("Invalid zip file", exception)
        }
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
                throw BackupException.NotANewPipeBackup("$DATABASE_ENTRY is larger than $maxBytes bytes")
            }
            output.write(buffer, 0, read)
        }
    }
}
