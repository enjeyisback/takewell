package com.medreminder.app

import android.app.Application
import com.medreminder.app.alarm.AlarmScheduler
import com.medreminder.app.alarm.AlarmService
import com.medreminder.app.data.AppDatabase
import com.medreminder.app.data.DoseRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Manual DI: one container per process. (Architecture said Hilt; for this size a container is simpler. See build-log.) */
class AppContainer(app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db: AppDatabase by lazy { AppDatabase.create(app) }
    val scheduler = AlarmScheduler(app) { db.doses() }
    val repo: DoseRepository by lazy { DoseRepository(db, scheduler) }
}

class App : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        AlarmService.createChannel(this)
        // Safety net on every process start: top up the dose window and re-arm.
        container.scope.launch {
            container.repo.ensureSelf()
            container.repo.recoverStaleRinging()
            container.repo.regenerateAll()
        }
    }
}
