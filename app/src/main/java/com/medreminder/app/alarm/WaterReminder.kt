package com.medreminder.app.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.medreminder.app.App
import com.medreminder.app.MainActivity
import com.medreminder.app.R
import com.medreminder.app.data.AppSettings
import com.medreminder.app.data.HealthKind
import com.medreminder.app.ui.health.WATER_GOAL_ML
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Water reminders: a gentle notification every few hours inside a daytime window, until the day's goal is reached.
 * Not an alarm: WorkManager timing (can drift by minutes) is fine for this, and it never wakes the phone loudly.
 */
object WaterReminder {
    private const val WORK = "water-reminder"
    const val CHANNEL = "water"
    private const val NOTIFICATION_ID = 40

    /** Call after any change to the water settings, and at app start. */
    fun apply(context: Context, s: AppSettings) {
        val wm = WorkManager.getInstance(context)
        if (!s.waterOn) { wm.cancelUniqueWork(WORK); return }
        wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<WaterWorker>(s.waterEveryHours.toLong(), TimeUnit.HOURS).build())
    }

    /** Inside the window, e.g. 08:00–21:00. A window that ends before it starts runs past midnight. */
    fun inWindow(now: LocalTime, from: LocalTime, to: LocalTime): Boolean =
        if (!from.isAfter(to)) !now.isBefore(from) && !now.isAfter(to) else !now.isBefore(from) || !now.isAfter(to)

    fun notify(context: Context, drankMl: Double) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.channel_water), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, 41, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val add = PendingIntent.getBroadcast(context, 42, Intent(context, WaterActionReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle(context.getString(R.string.water_notif_title))
            .setContentText(context.getString(R.string.water_notif_body, drankMl.toInt(), WATER_GOAL_ML))
            .setContentIntent(open)
            .addAction(0, context.getString(R.string.water_add_250), add)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIFICATION_ID, n) }
    }

    fun cancel(context: Context) = context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
}

class WaterWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = (applicationContext as App).container
        val s = c.settings.current()
        if (!s.waterOn) return Result.success()
        val from = runCatching { LocalTime.parse(s.waterFrom) }.getOrDefault(LocalTime.of(8, 0))
        val to = runCatching { LocalTime.parse(s.waterTo) }.getOrDefault(LocalTime.of(21, 0))
        if (!WaterReminder.inWindow(LocalTime.now(), from, to)) return Result.success()
        val me = c.repo.ensureSelf()
        val drank = c.health.waterOn(me.id, LocalDate.now())
        if (drank < WATER_GOAL_ML) WaterReminder.notify(applicationContext, drank)
        return Result.success()
    }
}

/** "+250 ml" on the notification: logs a glass for "Me" and clears the notification. */
class WaterActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val c = (context.applicationContext as App).container
        val done = goAsync()
        c.scope.launch {
            try {
                c.health.log(c.repo.ensureSelf().id, HealthKind.Water, 250.0)
                WaterReminder.cancel(context)
            } catch (e: Exception) { android.util.Log.e("WaterAction", "failed", e) } finally { done.finish() }
        }
    }
}
