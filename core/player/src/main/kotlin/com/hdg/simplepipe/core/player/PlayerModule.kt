package com.hdg.simplepipe.core.player

import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val playerModule =
    module {
        single { PlayerConnection(androidContext()) }
    }
