package com.hdg.simplepipe.feature.library

import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val libraryModule =
    module {
        viewModelOf(::LibraryViewModel)
        viewModelOf(::HistoryViewModel)
        viewModelOf(::DownloadsViewModel)
        viewModel { params -> LocalPlaylistViewModel(id = params.get(), playlists = get(), feed = get()) }
    }
