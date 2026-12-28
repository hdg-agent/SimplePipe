package com.hdg.simplepipe.core.database

import android.content.Context
import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.hdg.simplepipe.core.database.dao.DownloadDao
import com.hdg.simplepipe.core.database.dao.FeedDao
import com.hdg.simplepipe.core.database.dao.PlaylistDao
import com.hdg.simplepipe.core.database.dao.RemotePlaylistDao
import com.hdg.simplepipe.core.database.dao.SearchHistoryDao
import com.hdg.simplepipe.core.database.dao.SubscriptionDao
import com.hdg.simplepipe.core.database.dao.SubscriptionGroupDao
import com.hdg.simplepipe.core.database.dao.VideoDao
import com.hdg.simplepipe.core.database.dao.VideoStateDao
import com.hdg.simplepipe.core.database.dao.WatchHistoryDao
import com.hdg.simplepipe.core.database.model.DownloadEntity
import com.hdg.simplepipe.core.database.model.FeedItemEntity
import com.hdg.simplepipe.core.database.model.PlaylistEntity
import com.hdg.simplepipe.core.database.model.PlaylistItemEntity
import com.hdg.simplepipe.core.database.model.RemotePlaylistEntity
import com.hdg.simplepipe.core.database.model.SearchHistoryEntity
import com.hdg.simplepipe.core.database.model.SubscriptionEntity
import com.hdg.simplepipe.core.database.model.SubscriptionGroupEntity
import com.hdg.simplepipe.core.database.model.SubscriptionGroupMemberEntity
import com.hdg.simplepipe.core.database.model.SubscriptionRefreshEntity
import com.hdg.simplepipe.core.database.model.VideoEntity
import com.hdg.simplepipe.core.database.model.VideoStateEntity
import com.hdg.simplepipe.core.database.model.WatchHistoryEntity
import kotlinx.coroutines.Dispatchers

/**
 * SimplePipe's local database. Its schema is independent of NewPipe's; NewPipe backups are
 * converted by `core:backup` (ADR 0003). Every schema change bumps [version] and adds a
 * migration tested against the exported schema in `core/database/schemas`.
 */
@Database(
    version = 4,
    exportSchema = true,
    autoMigrations = [
        // 2: videos.is_short and videos.availability, feed_items, subscription_refresh.
        AutoMigration(from = 1, to = 2),
        // 3: index on videos.upload_date, for the feed.
        AutoMigration(from = 2, to = 3),
        // 4: downloads.
        AutoMigration(from = 3, to = 4),
    ],
    entities = [
        SubscriptionEntity::class,
        SubscriptionGroupEntity::class,
        SubscriptionGroupMemberEntity::class,
        VideoEntity::class,
        VideoStateEntity::class,
        WatchHistoryEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        RemotePlaylistEntity::class,
        SearchHistoryEntity::class,
        FeedItemEntity::class,
        SubscriptionRefreshEntity::class,
        DownloadEntity::class,
    ],
)
abstract class SimplePipeDatabase : RoomDatabase() {
    abstract fun subscriptionDao(): SubscriptionDao

    abstract fun subscriptionGroupDao(): SubscriptionGroupDao

    abstract fun videoDao(): VideoDao

    abstract fun videoStateDao(): VideoStateDao

    abstract fun watchHistoryDao(): WatchHistoryDao

    abstract fun playlistDao(): PlaylistDao

    abstract fun remotePlaylistDao(): RemotePlaylistDao

    abstract fun searchHistoryDao(): SearchHistoryDao

    abstract fun feedDao(): FeedDao

    abstract fun downloadDao(): DownloadDao

    companion object {
        const val FILE_NAME = "simplepipe.db"

        /**
         * Opens the app database. The bundled SQLite driver gives the same SQLite version on
         * every device, independent of the platform's.
         */
        fun create(
            context: Context,
            driver: SQLiteDriver = BundledSQLiteDriver(),
        ): SimplePipeDatabase =
            Room
                .databaseBuilder(context.applicationContext, SimplePipeDatabase::class.java, FILE_NAME)
                .setDriver(driver)
                .setQueryCoroutineContext(Dispatchers.IO)
                .build()
    }
}
