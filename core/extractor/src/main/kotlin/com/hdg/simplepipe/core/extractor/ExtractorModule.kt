package com.hdg.simplepipe.core.extractor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import org.koin.dsl.module
import java.util.Locale

val extractorModule =
    module {
        single { OkHttpClient() }
        single<YouTubeRepository> {
            NewPipeExtractorSetup.init(get(), Locale.getDefault())
            CachingYouTubeRepository(
                delegate = NewPipeYouTubeRepository(Dispatchers.IO),
                scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            )
        }
    }
