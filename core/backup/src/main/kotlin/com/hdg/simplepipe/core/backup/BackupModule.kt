package com.hdg.simplepipe.core.backup

import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import java.io.File

val backupModule =
    module {
        single { NewPipeBackupManager(database = get(), tempDir = File(androidContext().cacheDir, "backup")) }
    }
