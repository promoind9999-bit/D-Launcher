package com.dlauncher.tv.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dlauncher.tv.DLauncherApp
import com.dlauncher.tv.server.CompanionService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != "android.intent.action.QUICKBOOT_POWERON") return

        val app = context.applicationContext as? DLauncherApp ?: return
        val settings = app.preferencesStore.settings.value

        if (settings.companionServerEnabled) {
            try {
                CompanionService.start(context)
            } catch (_: Exception) {
            }
        }

        if (settings.bootAutoBoost) {
            app.appScope.launch(Dispatchers.IO) {
                delay(12_000L)
                if (app.adbManager.connect(settings.adbHost, settings.adbPort)) {
                    app.appRepository.refreshApps()
                    app.adbCommands.boostRamAndCache(app.appRepository.launchableApps.value)
                }
            }
        }
    }
}
