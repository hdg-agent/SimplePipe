package com.hdg.simplepipe.core.database

import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val databaseModule =
    module {
        single { SimplePipeDatabase.create(androidContext()) }
        factory { get<SimplePipeDatabase>().subscriptionDao() }
        factory { get<SimplePipeDatabase>().subscriptionGroupDao() }
        factory { get<SimplePipeDatabase>().videoDao() }
        factory { get<SimplePipeDatabase>().videoStateDao() }
        factory { get<SimplePipeDatabase>().watchHistoryDao() }
        factory { get<SimplePipeDatabase>().playlistDao() }
        factory { get<SimplePipeDatabase>().remotePlaylistDao() }
        factory { get<SimplePipeDatabase>().searchHistoryDao() }
        factory { get<SimplePipeDatabase>().feedDao() }
        factory { get<SimplePipeDatabase>().downloadDao() }
    }
