package com.example

import android.app.Application
import android.content.Context
import com.example.data.db.ChronoDatabase
import com.example.data.prefs.BlockerStateBridge
import com.example.data.prefs.SettingsRepository
import com.example.data.repository.ChronoRepository
import com.example.data.repository.InstalledAppsRepository
import com.example.domain.TimerEngine
import com.example.service.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: ChronoDatabase = ChronoDatabase.getInstance(appContext)
    val bridge: BlockerStateBridge = BlockerStateBridge(appContext)
    val settingsRepository: SettingsRepository = SettingsRepository(appContext)
    val installedAppsRepository: InstalledAppsRepository = InstalledAppsRepository(appContext)
    val repository: ChronoRepository = ChronoRepository(
        dao = database.chronoDao(),
        installedAppsRepository = installedAppsRepository,
        bridge = bridge,
        settings = settingsRepository,
    )
    val timerEngine: TimerEngine = TimerEngine(appContext, repository)
}

class ChronoLockApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
        container = AppContainer(this)
        appScope.launch {
            container.repository.ensureSeededAndSyncApps()
        }
    }
}
