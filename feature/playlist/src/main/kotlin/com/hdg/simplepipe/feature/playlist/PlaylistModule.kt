package com.hdg.simplepipe.feature.playlist

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val playlistModule =
    module {
        viewModel { params -> PlaylistViewModel(url = params.get(), youtube = get(), playlists = get()) }
    }
