package com.medreminder.app.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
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
import com.medreminder.app.data.StockAlerts
import com.medreminder.app.ui.Format
import java.util.concurrent.TimeUnit

/**
 * Safety net, once a day: record long-past doses as missed, top up the 2-day window, re-arm.
 * The alarm itself never depends on this; every write re-arms directly.
 */
class DailyWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        (applicationContext as App).container.repo.regenerateAll()
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "daily-maintenance", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<DailyWorker>(24, TimeUnit.HOURS, 2, TimeUnit.HOURS).build(),
            )
        }
    }
}

/** Low-stock notification on its own quiet channel. */
class RefillNotifier(private val context: Context) : StockAlerts {
    init {
        val ch = NotificationChannel(CHANNEL, context.getString(R.string.channel_refills), NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    override fun lowStock(medName: String, left: Double, unit: String) {
        val open = PendingIntent.getActivity(context, 20, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle(context.getString(R.string.refill_title, medName))
            .setContentText(context.getString(R.string.refill_body, Format.amount(left, unit)))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { context.getSystemService(NotificationManager::class.java).notify(medName.hashCode(), n) }
    }

    companion object { const val CHANNEL = "refills" }
}
