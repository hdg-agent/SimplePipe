package com.hdg.simplepipe.di

import com.hdg.simplepipe.BuildConfig
import com.hdg.simplepipe.core.data.model.AppVersion
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.koin.dsl.module

/** Dispatchers injected instead of hard-coded, so that tests can replace them. */
data class AppDispatchers(
    val io: CoroutineDispatcher = Dispatchers.IO,
    val default: CoroutineDispatcher = Dispatchers.Default,
    val main: CoroutineDispatcher = Dispatchers.Main,
)

val appModule =
    module {
        single { AppDispatchers() }
        single { AppVersion(name = BuildConfig.VERSION_NAME, code = BuildConfig.VERSION_CODE) }
    }
