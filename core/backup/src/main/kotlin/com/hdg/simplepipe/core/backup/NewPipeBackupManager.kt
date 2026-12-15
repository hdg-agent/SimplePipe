package com.hdg.simplepipe.core.backup

import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.hdg.simplepipe.core.backup.newpipe.NewPipeBackupArchive
import com.hdg.simplepipe.core.backup.newpipe.NewPipeDatabaseReader
import com.hdg.simplepipe.core.backup.newpipe.NewPipeDatabaseWriter
import com.hdg.simplepipe.core.backup.newpipe.NewPipeExporter
import com.hdg.simplepipe.core.backup.newpipe.NewPipeImporter
import com.hdg.simplepipe.core.backup.newpipe.NewPipePreferencesJson
import com.hdg.simplepipe.core.backup.newpipe.NewPipeSubscriptionsJson
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/**
 * Imports and exports NewPipe's two backup formats (ADR 0003):
 * - the backup zip (Settings > Backup and restore), whose `newpipe.db` may come from any NewPipe
 *   schema version from 1 to 9, and whose `preferences.json` gives [NewPipeSettings];
 * - the subscriptions JSON export.
 *
 * Imports merge into the existing data and can be repeated safely. Exports target NewPipe's
 * current schema (version 9). The caller owns the streams and closes them.
 *
 * @param tempDir where backup databases are unpacked; files are deleted when done.
 */
class NewPipeBackupManager(
    private val database: SimplePipeDatabase,
    private val tempDir: File,
    private val driver: SQLiteDriver = BundledSQLiteDriver(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    now: () -> Long = System::currentTimeMillis,
) {
    private val importer = NewPipeImporter(database, now)
    private val exporter = NewPipeExporter(database)

    /**
     * Imports a NewPipe backup zip. Throws [BackupException] when it cannot be read. The
     * report carries the backup's settings that SimplePipe can map, which are not applied:
     * the user chooses whether to.
     */
    suspend fun importBackup(input: InputStream): ImportReport {
        val (data, preferences) =
            withContext(ioDispatcher) {
                withTempDatabase { file ->
                    val preferences = NewPipeBackupArchive.extract(input, file)
                    val data =
                        driver.open(file.path).use { connection ->
                            NewPipeDatabaseReader.upgrade(connection)
                            NewPipeDatabaseReader.read(connection)
                        }
                    data to preferences?.let(NewPipePreferencesJson::read)
                }
            }
        return importer.import(data).copy(settings = preferences?.takeUnless { it.isEmpty })
    }

    /** Imports NewPipe's subscriptions JSON. Throws [BackupException] when it is invalid. */
    suspend fun importSubscriptions(input: InputStream): ImportReport {
        val file = withContext(ioDispatcher) { NewPipeSubscriptionsJson.read(input) }
        return importer.importSubscriptions(file)
    }

    /** Writes a backup zip that NewPipe can restore. It holds no settings, so NewPipe keeps its own. */
    suspend fun exportBackup(output: OutputStream) {
        val data = exporter.export()
        withContext(ioDispatcher) {
            withTempDatabase { file ->
                driver.open(file.path).use { connection -> NewPipeDatabaseWriter.write(connection, data) }
                NewPipeBackupArchive.writeDatabase(file, output)
            }
        }
    }

    /** Writes the subscriptions as NewPipe's JSON export, stamped with SimplePipe's version. */
    suspend fun exportSubscriptions(
        output: OutputStream,
        appVersion: String,
        appVersionCode: Int,
    ) {
        val file = exporter.exportSubscriptions(appVersion, appVersionCode)
        withContext(ioDispatcher) { NewPipeSubscriptionsJson.write(file, output) }
    }

    private inline fun <T> withTempDatabase(block: (File) -> T): T {
        tempDir.mkdirs()
        val file = File.createTempFile("newpipe-", ".db", tempDir)
        return try {
            block(file)
        } finally {
            SQLITE_FILE_SUFFIXES.forEach { File(file.path + it).delete() }
        }
    }

    private companion object {
        /** The database and the files SQLite may leave next to it. */
        val SQLITE_FILE_SUFFIXES = listOf("", "-journal", "-wal", "-shm")
    }
}
