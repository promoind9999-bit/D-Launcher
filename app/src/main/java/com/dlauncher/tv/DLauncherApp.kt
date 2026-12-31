package com.dlauncher.tv

import android.app.Application
import com.dlauncher.tv.adb.AdbCommands
import com.dlauncher.tv.adb.AdbManager
import com.dlauncher.tv.data.AppRepository
import com.dlauncher.tv.data.LiveScoreRepository
import com.dlauncher.tv.data.PreferencesStore
import com.dlauncher.tv.data.WebWallpaperRepository
import com.dlauncher.tv.server.CompanionEventBus
import com.dlauncher.tv.util.SystemMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DLauncherApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var preferencesStore: PreferencesStore
        private set

    lateinit var adbManager: AdbManager
        private set

    lateinit var appRepository: AppRepository
        private set

    lateinit var adbCommands: AdbCommands
        private set

    lateinit var liveScoreRepository: LiveScoreRepository
        private set

    lateinit var webWallpaperRepository: WebWallpaperRepository
        private set

    lateinit var systemMonitor: SystemMonitor
        private set

    val companionEventBus = CompanionEventBus()

    override fun onCreate() {
        super.onCreate()
        preferencesStore = PreferencesStore(this)
        adbManager = AdbManager(this, appScope)
        appRepository = AppRepository(this, preferencesStore, appScope)
        adbCommands = AdbCommands(this, adbManager, preferencesStore, appRepository)
        liveScoreRepository = LiveScoreRepository(this, appScope)
        webWallpaperRepository = WebWallpaperRepository(this)
        systemMonitor = SystemMonitor(this, appScope)

        appScope.launch(Dispatchers.IO) {
            adbManager.startAutoReconnect()
            appRepository.refreshApps(pruneStale = true)
        }
    }
}
