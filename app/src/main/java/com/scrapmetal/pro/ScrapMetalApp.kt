package com.scrapmetal.pro

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import com.scrapmetal.pro.core.worker.SyncManager

@HiltAndroidApp
class ScrapMetalApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var syncManager: SyncManager

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        
        // Mulai sinkronisasi periodik setiap 15 menit
        syncManager.schedulePeriodicSync()
        
        // Panggil sinkronisasi instan satu kali saat aplikasi baru dibuka
        syncManager.triggerImmediateSync()
    }
}
