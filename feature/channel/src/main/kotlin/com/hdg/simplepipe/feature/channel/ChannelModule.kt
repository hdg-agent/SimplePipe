package com.hdg.simplepipe.feature.channel

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val channelModule =
    module {
        viewModel { params ->
            ChannelViewModel(
                url = params.get(),
                youtube = get(),
                subscriptions = get(),
                refreshScheduler = get(),
                playback = get(),
            )
        }
    }
