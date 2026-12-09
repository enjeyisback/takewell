package com.medreminder.app

import android.app.Application
import com.medreminder.app.alarm.AlarmScheduler
import com.medreminder.app.alarm.AlarmService
import com.medreminder.app.alarm.DailyWorker
import com.medreminder.app.alarm.RefillNotifier
import com.medreminder.app.data.SettingsStore
import com.medreminder.app.data.AppDatabase
import com.medreminder.app.data.DoseRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import com.medreminder.app.data.ProfileEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Manual DI: one container per process. (Architecture said Hilt; for this size a container is simpler. See build-log.) */
class AppContainer(app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db: AppDatabase by lazy { AppDatabase.create(app) }
    val scheduler = AlarmScheduler(app) { db.doses() }
    val settings = SettingsStore(app)

    /** A newer release found when the app came to the front (null = none, or not checked yet). */
    val availableUpdate = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    /** The version whose banner the person closed; it stays hidden until an even newer one appears. */
    var dismissedUpdate: String? = null
    private var lastUpdateCheck = 0L

    /**
     * Called each time the app comes to the front. Asks GitHub for the latest release (one anonymous
     * request, only when "Check automatically" is on), at most every 15 minutes.
     */
    fun checkForUpdateOnOpen() {
        val t = System.currentTimeMillis()
        if (t - lastUpdateCheck < 15 * 60_000L) return
        lastUpdateCheck = t
        scope.launch {
            if (!settings.current().autoUpdate) return@launch
            val rel = runCatching { com.medreminder.app.update.Updater.latest() }.getOrNull() ?: return@launch
            availableUpdate.value = rel.version.takeIf { com.medreminder.app.update.Updater.isNewer(it) }
        }
    }
    /** Catch-up doses the user put off with "Later" in this run of the app; asked again next time it starts. */
    val catchUpLater: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())
    val repo: DoseRepository by lazy { DoseRepository(db, scheduler, RefillNotifier(app)) }
    val health: com.medreminder.app.data.HealthRepository by lazy { com.medreminder.app.data.HealthRepository(db) }

    /** The profile whose medicines the tabs show (Today, Record, Medicines). Falls back to "Me". */
    @OptIn(ExperimentalCoroutinesApi::class)
    val activeProfile: StateFlow<ProfileEntity?> by lazy {
        // Follows the whole profile table, so the screens update at once when a profile is renamed
        // or a backup is imported (which replaces every profile, ids included): the chosen profile,
        // else the self profile, else a fresh "Me".
        settings.flow.map { it.activeProfileId }.distinctUntilChanged().flatMapLatest { id ->
            db.profiles().observeAll().map { all -> all.firstOrNull { it.id == id } ?: all.firstOrNull { it.isSelf } ?: repo.ensureSelf() }
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, null)
    }
}

class App : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        AlarmService.createChannel(this)
        DailyWorker.schedule(this)
        com.medreminder.app.update.UpdateWorker.schedule(this)
        container.scope.launch { com.medreminder.app.alarm.WaterReminder.apply(this@App, container.settings.current()) }
        // Safety net on every process start: top up the dose window and re-arm.
        container.scope.launch {
            container.repo.ensureSelf()
            container.repo.recoverStaleRinging()
            container.repo.regenerateAll()
        }
    }
}
