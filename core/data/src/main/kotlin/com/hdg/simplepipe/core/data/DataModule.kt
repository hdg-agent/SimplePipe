package com.hdg.simplepipe.core.data

import org.koin.dsl.module

val dataModule =
    module {
        single { FeedRepository(database = get(), youtube = get()) }
        single { SubscriptionRepository(database = get(), youtube = get()) }
    }
