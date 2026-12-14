package com.hdg.simplepipe.core.extractor

import kotlinx.coroutines.Dispatchers
import okhttp3.OkHttpClient
import org.koin.dsl.module
import java.util.Locale

val extractorModule =
    module {
        single { OkHttpClient() }
        single<YouTubeRepository> {
            NewPipeExtractorSetup.init(get(), Locale.getDefault())
            NewPipeYouTubeRepository(Dispatchers.IO)
        }
    }
