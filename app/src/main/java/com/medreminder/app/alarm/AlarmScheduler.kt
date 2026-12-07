package com.medreminder.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.medreminder.app.MainActivity
import com.medreminder.app.data.DoseDao
import com.medreminder.app.data.DoseRepository
import com.medreminder.app.data.Rearmer

/**
 * Exactly one pending system alarm: the earliest open dose's fire_at. Every write replaces it,
 * so rearm() is idempotent and can be called from anywhere (writes, boot, app start).
 */
class AlarmScheduler(private val context: Context, private val doses: () -> DoseDao) : Rearmer {

    private val am get() = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()

    override suspend fun rearm() {
        rearmAlarm()
        com.medreminder.app.widget.refreshWidgets(context) // widgets mirror the same data
    }

    private suspend fun rearmAlarm() {
        val now = System.currentTimeMillis()
        val next = doses().nextFireAt(now - DoseRepository.STALE_MS)
        val pi = firePendingIntent(context)
        if (next == null) {
            am.cancel(pi)
            Log.i(TAG, "rearm: nothing pending")
            return
        }
        val trigger = maxOf(next, now + 1_000)
        if (canScheduleExact()) {
            // setAlarmClock is exact and exempt from Doze; the system shows it as the next alarm.
            val show = PendingIntent.getActivity(
                context, REQ_SHOW, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            am.setAlarmClock(AlarmManager.AlarmClockInfo(trigger, show), pi)
        } else {
            // Exact alarms not allowed (Android 12+ without the grant): best effort, Today shows a banner.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
        }
        Log.i(TAG, "rearm: next at $trigger (in ${(trigger - now) / 1000}s), exact=${canScheduleExact()}")
    }

    companion object {
        const val TAG = "MedAlarm"
        private const val REQ_FIRE = 1
        private const val REQ_SHOW = 2

        fun firePendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, REQ_FIRE,
            Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_FIRE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
