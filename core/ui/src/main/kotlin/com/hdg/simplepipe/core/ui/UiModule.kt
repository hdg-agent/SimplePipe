package com.hdg.simplepipe.core.ui

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val uiModule =
    module {
        viewModel { params -> AddToPlaylistViewModel(video = params.get(), repository = get()) }
    }
