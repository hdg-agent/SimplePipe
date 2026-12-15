package com.hdg.simplepipe.core.backup

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.hdg.simplepipe.core.backup.sql.execute
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Builds NewPipe databases and backup zips from NewPipe's exported Room schemas. */
internal object NewPipeFixtures {
    /**
     * Creates a NewPipe database at schema [version] (2 or 9) in [file], then runs [fill] on it,
     * as NewPipe's Room would have created it.
     */
    fun createDatabase(
        file: File,
        version: Int,
        fill: SQLiteConnection.() -> Unit = {},
    ) {
        AndroidSQLiteDriver().open(file.path).use { connection ->
            schemaStatements(version).forEach { connection.execute(it) }
            connection.execute("PRAGMA user_version = $version")
            connection.fill()
        }
    }

    /** Zips [database] as NewPipe's backup does, with its settings ([preferences]). */
    fun backupZip(
        database: File,
        includeDatabase: Boolean = true,
        preferences: String = """{"theme":"dark_theme"}""",
    ): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            if (includeDatabase) {
                zip.putNextEntry(ZipEntry("newpipe.db"))
                database.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
            zip.putNextEntry(ZipEntry("preferences.json"))
            zip.write(preferences.toByteArray())
            zip.closeEntry()
        }
        return bytes.toByteArray()
    }

    private fun schemaStatements(version: Int): List<String> {
        val text = checkNotNull(javaClass.getResource("/newpipe-schemas/$version.json")).readText()
        val database =
            Json
                .parseToJsonElement(text)
                .jsonObject
                .getValue("database")
                .jsonObject
        val tables =
            database.getValue("entities").jsonArray.flatMap { element ->
                val entity = element.jsonObject
                val table = entity.string("tableName")
                val indices = entity["indices"]?.jsonArray.orEmpty().map { it.jsonObject.string("createSql") }
                (listOf(entity.string("createSql")) + indices).map { it.replace("\${TABLE_NAME}", table) }
            }
        return tables + database.getValue("setupQueries").jsonArray.map { it.jsonPrimitive.content }
    }

    private fun JsonObject.string(key: String) = getValue(key).jsonPrimitive.content
}
