package com.hdg.simplepipe.feature.player

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val playerFeatureModule =
    module {
        viewModelOf(::PlayerViewModel)
        viewModelOf(::VideoDetailsViewModel)
    }
