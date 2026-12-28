package com.hdg.simplepipe.core.database

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import com.hdg.simplepipe.core.database.model.DownloadEntity
import com.hdg.simplepipe.core.database.model.FeedItemEntity
import com.hdg.simplepipe.core.database.model.VideoEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Creates a database from an exported schema, as an older app version left it, then opens it
 * with the current [SimplePipeDatabase]. Room runs the migrations and then checks that the
 * result matches the current schema exactly.
 */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val file: File = context.getDatabasePath(DATABASE_NAME)

    @Before
    fun setUp() {
        file.parentFile?.mkdirs()
        file.delete()
    }

    @After
    fun tearDown() {
        file.delete()
    }

    @Test
    fun migratesFromVersion1KeepingData() =
        runTest {
            AndroidSQLiteDriver().open(file.path).use { connection ->
                connection.createSchema(version = 1)
                connection.execSQL(
                    "INSERT INTO subscriptions (id, url, name, subscribed_at, notifications_enabled) " +
                        "VALUES (1, 'https://www.youtube.com/channel/UC1', 'Channel', 0, 0)",
                )
                connection.execSQL(
                    "INSERT INTO videos (id, url, title, stream_type, duration_seconds, uploader_name) " +
                        "VALUES (7, 'https://www.youtube.com/watch?v=aaaaaaaaaaa', 'Video', 'VIDEO_STREAM', 60, 'Channel')",
                )
            }

            val database =
                Room
                    .databaseBuilder(context, SimplePipeDatabase::class.java, DATABASE_NAME)
                    .setDriver(AndroidSQLiteDriver())
                    .build()
            try {
                val video = database.videoDao().getById(7)!!
                assertEquals("Video", video.title)
                assertFalse(video.isShort)
                assertEquals(VideoEntity.AVAILABILITY_PUBLIC, video.availability)

                database.feedDao().insertItems(listOf(FeedItemEntity(subscriptionId = 1, videoId = 7)))
                val feed =
                    database
                        .feedDao()
                        .observeFeed(
                            groupId = null,
                            watched = null,
                            includeShorts = true,
                            limit = 10,
                        ).first()
                assertEquals(listOf(7L), feed.map { it.video.id })
            } finally {
                database.close()
            }
        }

    @Test
    fun migratesFromVersion2KeepingData() =
        runTest {
            AndroidSQLiteDriver().open(file.path).use { connection ->
                connection.createSchema(version = 2)
                connection.execSQL(
                    "INSERT INTO videos (id, url, title, stream_type, duration_seconds, uploader_name) " +
                        "VALUES (7, 'https://www.youtube.com/watch?v=aaaaaaaaaaa', 'Video', 'VIDEO_STREAM', 60, 'Channel')",
                )
            }

            val database =
                Room
                    .databaseBuilder(context, SimplePipeDatabase::class.java, DATABASE_NAME)
                    .setDriver(AndroidSQLiteDriver())
                    .build()
            try {
                assertEquals("Video", database.videoDao().getById(7)?.title)
            } finally {
                database.close()
            }
        }

    @Test
    fun migratesFromVersion3KeepingData() =
        runTest {
            AndroidSQLiteDriver().open(file.path).use { connection ->
                connection.createSchema(version = 3)
                connection.execSQL(
                    "INSERT INTO videos (id, url, title, stream_type, duration_seconds, uploader_name) " +
                        "VALUES (7, 'https://www.youtube.com/watch?v=aaaaaaaaaaa', 'Video', 'VIDEO_STREAM', 60, 'Channel')",
                )
            }

            val database =
                Room
                    .databaseBuilder(context, SimplePipeDatabase::class.java, DATABASE_NAME)
                    .setDriver(AndroidSQLiteDriver())
                    .build()
            try {
                database.downloadDao().insert(DownloadEntity(videoId = 7, createdAt = 0))
                assertEquals("Video", database.downloadDao().getNext()?.title)
            } finally {
                database.close()
            }
        }

    private fun SQLiteConnection.createSchema(version: Int) {
        val schema = File("schemas/${SimplePipeDatabase::class.java.name}/$version.json").readText()
        val database =
            Json
                .parseToJsonElement(schema)
                .jsonObject
                .getValue("database")
                .jsonObject
        database.getValue("entities").jsonArray.forEach { element ->
            val entity = element.jsonObject
            val table = entity.getValue("tableName").jsonPrimitive.content
            val statements =
                listOf(entity.getValue("createSql").jsonPrimitive.content) +
                    entity["indices"]?.jsonArray.orEmpty().map {
                        it.jsonObject
                            .getValue(
                                "createSql",
                            ).jsonPrimitive.content
                    }
            statements.forEach { execSQL(it.replace("\${TABLE_NAME}", table)) }
        }
        database.getValue("setupQueries").jsonArray.forEach { execSQL(it.jsonPrimitive.content) }
        execSQL("PRAGMA user_version = $version")
    }

    private companion object {
        const val DATABASE_NAME = "migration-test.db"
    }
}
