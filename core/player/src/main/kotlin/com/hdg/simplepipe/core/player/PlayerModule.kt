package com.hdg.simplepipe.core.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.Cache
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

@OptIn(UnstableApi::class)
val playerModule =
    module {
        single { PlayerConnection(androidContext()) }
        single<Cache> { createMediaCache(androidContext()) }
    }
