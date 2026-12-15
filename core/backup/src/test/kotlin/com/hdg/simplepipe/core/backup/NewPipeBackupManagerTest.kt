package com.hdg.simplepipe.core.backup

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.hdg.simplepipe.core.backup.newpipe.NEWPIPE_V9_IDENTITY_HASH
import com.hdg.simplepipe.core.backup.sql.execute
import com.hdg.simplepipe.core.backup.sql.query
import com.hdg.simplepipe.core.backup.sql.userVersion
import com.hdg.simplepipe.core.database.SimplePipeDatabase
import com.hdg.simplepipe.core.database.model.PlaylistEntity
import com.hdg.simplepipe.core.database.model.PlaylistItemEntity
import com.hdg.simplepipe.core.database.model.RemotePlaylistEntity
import com.hdg.simplepipe.core.database.model.SearchHistoryEntity
import com.hdg.simplepipe.core.database.model.SubscriptionEntity
import com.hdg.simplepipe.core.database.model.SubscriptionGroupEntity
import com.hdg.simplepipe.core.database.model.SubscriptionGroupMemberEntity
import com.hdg.simplepipe.core.database.model.VideoEntity
import com.hdg.simplepipe.core.database.model.VideoStateEntity
import com.hdg.simplepipe.core.database.model.WatchHistoryEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

// JVM tests use the platform SQLite driver provided by Robolectric: the bundled driver ships
// Android native libraries only.
@RunWith(RobolectricTestRunner::class)
class NewPipeBackupManagerTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val databases = mutableListOf<SimplePipeDatabase>()
    private lateinit var database: SimplePipeDatabase
    private lateinit var manager: NewPipeBackupManager

    @Before
    fun setUp() {
        database = newDatabase()
        manager = newManager(database)
    }

    @After
    fun tearDown() {
        databases.forEach { it.close() }
    }

    @Test
    fun importsABackupFromTheOldestNewPipeSchema() =
        runTest {
            val report = manager.importBackup(v2Backup())

            assertEquals(ImportReport.Count(imported = 1, skippedOtherServices = 1), report.subscriptions)
            assertEquals(ImportReport.Count(imported = 2, skippedOtherServices = 1), report.videos)
            assertEquals(1, report.watchedVideos)
            assertEquals(1, report.historyEntries)
            assertEquals(ImportReport.Count(imported = 1), report.playlists)
            assertEquals(1, report.playlistItemsSkipped)
            assertEquals(ImportReport.Count(imported = 1), report.remotePlaylists)
            assertEquals(ImportReport.Count(imported = 1, skippedOtherServices = 1), report.searches)

            assertEquals(listOf(CHANNEL_A), database.subscriptionDao().getAll().map { it.url })
            val finished = videoId(VIDEO_A)
            val started = videoId(VIDEO_B)
            assertEquals(VideoStateEntity(finished, watched = true, positionMs = 0, updatedAt = NOW), state(finished))
            assertEquals(
                VideoStateEntity(started, watched = false, positionMs = 300_000, updatedAt = NOW),
                state(started),
            )
            assertEquals(
                listOf(WatchHistoryEntity(finished, watchedAt = 1_000, repeatCount = 2)),
                database.watchHistoryDao().getAll(),
            )

            val playlist = database.playlistDao().getAll().single()
            assertEquals("Mix", playlist.name)
            assertEquals(finished, playlist.thumbnailVideoId)
            assertEquals(listOf(finished, started), database.playlistDao().getItems(playlist.id).map { it.videoId })
            assertEquals(listOf(YOUTUBE_PLAYLIST), database.remotePlaylistDao().getAll().map { it.url })
            // NewPipe's migration 7 -> 8 trims searches.
            assertEquals(listOf("cats"), database.searchHistoryDao().getAll().map { it.query })
            assertEquals(NewPipeSettings(theme = NewPipeSettings.Theme.DARK), report.settings)
        }

    @Test
    fun importsFeedGroupsAndNotificationsFromTheLatestNewPipeSchema() =
        runTest {
            val report = manager.importBackup(v9Backup())

            assertEquals(ImportReport.Count(imported = 1), report.subscriptionGroups)
            val subscription = database.subscriptionDao().getAll().single()
            assertTrue(subscription.notificationsEnabled)
            val group = database.subscriptionGroupDao().getAll().single()
            assertEquals(SubscriptionGroupEntity(group.id, name = "Music", iconId = 3, sortOrder = 0), group)
            assertEquals(
                listOf(SubscriptionGroupMemberEntity(group.id, subscription.id)),
                database.subscriptionGroupDao().getAllMembers(),
            )
            val playlist = database.playlistDao().getAll().single()
            assertEquals(null, playlist.thumbnailVideoId)
            assertEquals(4L, playlist.displayIndex)
        }

    @Test
    fun importingTheSameBackupTwiceChangesNothing() =
        runTest {
            manager.importBackup(v2Backup())
            val before = snapshot()

            val report = manager.importBackup(v2Backup())

            assertEquals(ImportReport.Count(alreadyPresent = 1, skippedOtherServices = 1), report.subscriptions)
            assertEquals(ImportReport.Count(alreadyPresent = 2, skippedOtherServices = 1), report.videos)
            assertEquals(ImportReport.Count(alreadyPresent = 1), report.playlists)
            assertEquals(ImportReport.Count(alreadyPresent = 1), report.remotePlaylists)
            assertEquals(ImportReport.Count(alreadyPresent = 1, skippedOtherServices = 1), report.searches)
            assertEquals(before, snapshot())
        }

    @Test
    fun importNeverClearsAWatchedFlag() =
        runTest {
            manager.importBackup(v2Backup())
            val started = videoId(VIDEO_B)
            database.videoStateDao().setWatched(started, watched = true, now = NOW)

            manager.importBackup(v2Backup())

            assertTrue(state(started).watched)
        }

    @Test
    fun exportedBackupIsANewPipeVersion9DatabaseWithoutSettings() =
        runTest {
            seed()
            val zip = ByteArrayOutputStream().also { manager.exportBackup(it) }.toByteArray()

            assertEquals(listOf("newpipe.db"), zipEntries(zip))
            val file = temp.newFile("exported.db")
            ZipInputStream(ByteArrayInputStream(zip)).use { input ->
                input.nextEntry
                file.outputStream().use { input.copyTo(it) }
            }
            AndroidSQLiteDriver().open(file.path).use { connection ->
                assertEquals(9, connection.userVersion())
                val hash =
                    connection.query(
                        "SELECT identity_hash FROM room_master_table WHERE id = 42",
                    ) { it.getText(0) }
                assertEquals(listOf(NEWPIPE_V9_IDENTITY_HASH), hash)
                val progress =
                    connection.query(
                        "SELECT s.url, st.progress_time FROM stream_state st JOIN streams s ON s.uid = st.stream_id",
                    ) {
                        it.getText(0) to it.getLong(1)
                    }
                // Watched is exported as fully played, which NewPipe shows as finished.
                assertEquals(setOf(VIDEO_A to 600_000L, VIDEO_B to 5_000L), progress.toSet())
            }
        }

    @Test
    fun exportThenImportKeepsEverySimplePipeItem() =
        runTest {
            seed()
            val zip = ByteArrayOutputStream().also { manager.exportBackup(it) }.toByteArray()
            val restored = newDatabase()

            newManager(restored).importBackup(ByteArrayInputStream(zip))

            assertEquals(snapshot(database), snapshot(restored))
        }

    @Test
    fun importsSubscriptionsJsonKeepingOnlyYouTube() =
        runTest {
            val json =
                """
                {"app_version":"0.27.0","app_version_int":997,"future_field":true,"subscriptions":[
                  {"service_id":0,"url":"$CHANNEL_A","name":"Channel A"},
                  {"service_id":1,"url":"https://soundcloud.com/artist","name":"Artist"}
                ]}
                """.trimIndent()

            val report = manager.importSubscriptions(json.byteInputStream())

            assertEquals(ImportReport.Count(imported = 1, skippedOtherServices = 1), report.subscriptions)
            assertEquals(listOf("Channel A"), database.subscriptionDao().getAll().map { it.name })
        }

    @Test
    fun exportedSubscriptionsJsonCanBeImportedAgain() =
        runTest {
            seed()
            val json = ByteArrayOutputStream().also { manager.exportSubscriptions(it, "0.1.0", 100) }.toByteArray()
            val restored = newDatabase()

            newManager(restored).importSubscriptions(ByteArrayInputStream(json))

            val text = json.decodeToString()
            assertTrue(text, text.contains("\"app_version\":\"0.1.0\"") && text.contains("\"service_id\":0"))
            assertEquals(
                database.subscriptionDao().getAll().map { it.url to it.name },
                restored.subscriptionDao().getAll().map { it.url to it.name },
            )
        }

    @Test(expected = BackupException.InvalidSubscriptionsFile::class)
    fun rejectsInvalidSubscriptionsJson() =
        runTest {
            manager.importSubscriptions("""{"subscriptions": 3}""".byteInputStream())
        }

    @Test(expected = BackupException.NotANewPipeBackup::class)
    fun rejectsAZipWithoutDatabase() =
        runTest {
            val file = temp.newFile("unused.db")
            manager.importBackup(ByteArrayInputStream(NewPipeFixtures.backupZip(file, includeDatabase = false)))
        }

    @Test(expected = BackupException.NotANewPipeBackup::class)
    fun rejectsADatabaseEntryThatIsNotSqlite() =
        runTest {
            val file = temp.newFile("fake.db").apply { writeText("not a database") }
            manager.importBackup(ByteArrayInputStream(NewPipeFixtures.backupZip(file)))
        }

    @Test
    fun rejectsABackupFromANewerNewPipe() =
        runTest {
            val file = temp.newFile("v10.db")
            NewPipeFixtures.createDatabase(file, version = 9) { execute("PRAGMA user_version = 10") }

            val error = runCatching { manager.importBackup(ByteArrayInputStream(NewPipeFixtures.backupZip(file))) }

            assertEquals(10, (error.exceptionOrNull() as BackupException.UnsupportedNewPipeVersion).version)
            assertTrue(database.subscriptionDao().getAll().isEmpty())
        }

    @Test
    fun leavesNoTemporaryFiles() =
        runTest {
            manager.importBackup(v2Backup())
            manager.exportBackup(ByteArrayOutputStream())

            assertFalse(tempDir().listFiles().orEmpty().any())
        }

    private fun v2Backup(): ByteArrayInputStream {
        val file = temp.newFile()
        NewPipeFixtures.createDatabase(file, version = 2) {
            execute("INSERT INTO subscriptions (uid, service_id, url, name) VALUES (1, 0, ?, 'Channel A')", CHANNEL_A)
            execute(
                "INSERT INTO subscriptions (uid, service_id, url, name) VALUES (2, 1, 'https://soundcloud.com/a', " +
                    "'SC')",
            )
            val streams =
                "INSERT INTO streams (uid, service_id, url, title, stream_type, duration, uploader, thumbnail_url) " +
                    "VALUES (?, ?, ?, ?, 'VIDEO_STREAM', ?, 'Channel A', ?)"
            execute(streams, 1, 0, VIDEO_A, "A", 600, THUMBNAIL_A)
            execute(streams, 2, 0, VIDEO_B, "B", 1_200, null)
            execute(streams, 3, 1, "https://soundcloud.com/a/track", "Track", 200, null)
            execute("INSERT INTO stream_state (stream_id, progress_time) VALUES (1, 590000), (2, 300000)")
            execute(
                "INSERT INTO stream_history (stream_id, access_date, repeat_count) VALUES (1, 1000, 2), (3, 2000, 1)",
            )
            execute("INSERT INTO playlists (uid, name, thumbnail_url) VALUES (1, 'Mix', ?)", THUMBNAIL_A)
            execute(
                "INSERT INTO playlist_stream_join (playlist_id, stream_id, join_index) VALUES (1, 1, 0), (1, 3, " +
                    "1), (1, 2, 2)",
            )
            execute(
                "INSERT INTO remote_playlists (uid, service_id, name, url) VALUES (1, 0, 'Playlist', ?)",
                YOUTUBE_PLAYLIST,
            )
            execute(
                "INSERT INTO search_history (id, creation_date, service_id, search) VALUES (1, 500, 0, ' cats '), " +
                    "(2, 600, 1, 'sc')",
            )
        }
        return ByteArrayInputStream(NewPipeFixtures.backupZip(file))
    }

    private fun v9Backup(): ByteArrayInputStream {
        val file = temp.newFile()
        NewPipeFixtures.createDatabase(file, version = 9) {
            execute(
                "INSERT INTO subscriptions (uid, service_id, url, name, notification_mode) VALUES (7, 0, ?, " +
                    "'Channel A', 1)",
                CHANNEL_A,
            )
            execute("INSERT INTO feed_group (uid, name, icon_id, sort_order) VALUES (5, 'Music', 3, 0)")
            execute("INSERT INTO feed_group_subscription_join (group_id, subscription_id) VALUES (5, 7)")
            execute(
                "INSERT INTO playlists (uid, name, is_thumbnail_permanent, thumbnail_stream_id, display_index) " +
                    "VALUES (1, 'Empty', 0, -1, 4)",
            )
        }
        return ByteArrayInputStream(NewPipeFixtures.backupZip(file))
    }

    /** Fills the SimplePipe database with one item of every kind. */
    private suspend fun seed() {
        val subscription =
            database.subscriptionDao().insert(
                SubscriptionEntity(url = CHANNEL_A, name = "Channel A", subscribedAt = 1, notificationsEnabled = true),
            )
        val a = database.videoDao().upsertByUrl(video(VIDEO_A, 600))
        val b = database.videoDao().upsertByUrl(video(VIDEO_B, 1_200))
        database.videoStateDao().upsertAll(
            listOf(
                VideoStateEntity(a, watched = true, positionMs = 0, updatedAt = 1),
                VideoStateEntity(b, watched = false, positionMs = 5_000, updatedAt = 1),
            ),
        )
        database.watchHistoryDao().insertAll(listOf(WatchHistoryEntity(a, watchedAt = 10, repeatCount = 3)))
        val playlist =
            database.playlistDao().insert(
                PlaylistEntity(name = "Mix", thumbnailVideoId = b, displayIndex = 2),
            )
        database.playlistDao().insertItems(
            listOf(PlaylistItemEntity(playlist, 0, b), PlaylistItemEntity(playlist, 1, a)),
        )
        database.remotePlaylistDao().insert(
            RemotePlaylistEntity(url = YOUTUBE_PLAYLIST, name = "Remote", streamCount = 9),
        )
        val group =
            database.subscriptionGroupDao().insert(
                SubscriptionGroupEntity(name = "Music", iconId = 2, sortOrder = 1),
            )
        database.subscriptionGroupDao().insertMembers(listOf(SubscriptionGroupMemberEntity(group, subscription)))
        database.searchHistoryDao().insert(SearchHistoryEntity(query = "cats", searchedAt = 20))
    }

    /** Database content without generated ids and import timestamps, for comparisons. */
    private suspend fun snapshot(db: SimplePipeDatabase = database): List<Any> {
        val videos = db.videoDao().getAll().associateBy { it.id }
        val url = { id: Long -> videos.getValue(id).url }
        val subscriptions = db.subscriptionDao().getAll()
        val groups = db.subscriptionGroupDao().getAll()
        return listOf(
            subscriptions.map { listOf(it.url, it.name, it.notificationsEnabled) },
            videos.values.map { it.copy(id = 0) }.sortedBy { it.url },
            db
                .videoStateDao()
                .getAll()
                .map {
                    Triple(
                        url(it.videoId),
                        it.watched,
                        it.positionMs,
                    )
                }.sortedBy { it.first },
            db.watchHistoryDao().getAll().map { Triple(url(it.videoId), it.watchedAt, it.repeatCount) },
            db.playlistDao().getAll().map { playlist ->
                listOf(
                    playlist.name,
                    playlist.thumbnailVideoId?.let(url),
                    playlist.displayIndex,
                    db.playlistDao().getItems(playlist.id).map { url(it.videoId) },
                )
            },
            db.remotePlaylistDao().getAll().map { it.copy(id = 0) },
            groups.map { listOf(it.name, it.iconId, it.sortOrder) },
            db.subscriptionGroupDao().getAllMembers().map { member ->
                groups.single { it.id == member.groupId }.name to
                    subscriptions.single { it.id == member.subscriptionId }.url
            },
            db.searchHistoryDao().getAll().map { it.query to it.searchedAt },
        )
    }

    private suspend fun videoId(url: String) = database.videoDao().getByUrl(url)!!.id

    private suspend fun state(videoId: Long) = database.videoStateDao().get(videoId)!!

    private fun video(
        url: String,
        durationSeconds: Long,
    ) = VideoEntity(
        url = url,
        title = url.substringAfter("v="),
        streamType = "VIDEO_STREAM",
        durationSeconds = durationSeconds,
        uploaderName = "Channel A",
        uploaderUrl = CHANNEL_A,
        viewCount = 42,
        uploadDate = 1_700_000_000_000,
        isUploadDateApproximation = false,
        textualUploadDate = "1 year ago",
    )

    private fun zipEntries(zip: ByteArray) =
        ZipInputStream(ByteArrayInputStream(zip)).use { input ->
            generateSequence { input.nextEntry }.map { it.name }.toList()
        }

    private fun tempDir() = File(temp.root, "backup-temp")

    private fun newDatabase(): SimplePipeDatabase =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), SimplePipeDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
            .also { databases += it }

    private fun newManager(db: SimplePipeDatabase) =
        NewPipeBackupManager(
            database = db,
            tempDir = tempDir(),
            driver = AndroidSQLiteDriver(),
            now = { NOW },
        )

    private companion object {
        const val NOW = 1_234L
        const val CHANNEL_A = "https://www.youtube.com/channel/UCaaaaaaaaaaaaaaaaaaaaaa"
        const val VIDEO_A = "https://www.youtube.com/watch?v=aaaaaaaaaaa"
        const val VIDEO_B = "https://www.youtube.com/watch?v=bbbbbbbbbbb"
        const val THUMBNAIL_A = "https://i.ytimg.com/vi/aaaaaaaaaaa/hqdefault.jpg"
        const val YOUTUBE_PLAYLIST = "https://www.youtube.com/playlist?list=PLaaaaaaaaaaaaaaaa"
    }
}
