package com.hdg.simplepipe.feature.subscriptions

import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val subscriptionsModule =
    module {
        viewModel {
            SubscriptionsViewModel(
                subscriptionRepository = get(),
                backupManager = get(),
                refreshScheduler = get(),
                settingsRepository = get(),
                contentResolver = androidContext().contentResolver,
                appVersion = get(),
            )
        }
    }
