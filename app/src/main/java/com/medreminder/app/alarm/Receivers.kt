package com.medreminder.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.medreminder.app.App
import kotlinx.coroutines.launch

/** Runs [block] off the main thread while keeping the broadcast alive (goAsync, < 10 s). */
private fun BroadcastReceiver.async(context: Context, block: suspend (App) -> Unit) {
    val pending = goAsync()
    val app = context.applicationContext as App
    app.container.scope.launch {
        try { block(app) } catch (t: Throwable) { Log.e(AlarmScheduler.TAG, "receiver failed", t) } finally { pending.finish() }
    }
}

/** The exact alarm fired: mark everything due as ringing and start the ringing service. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        async(context) { app ->
            val ringing = app.container.repo.fireDue()
            Log.i(AlarmScheduler.TAG, "fire: $ringing ringing")
            if (ringing > 0) AlarmService.start(context)
        }
    }

    companion object { const val ACTION_FIRE = "com.medreminder.app.FIRE" }
}

/** Take / Snooze buttons on the alarm notification. */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        async(context) { app ->
            val repo = app.container.repo
            val ids = repo.ringingIds()
            when (intent.action) {
                ACTION_TAKE -> repo.take(ids, "notification")
                ACTION_SNOOZE -> repo.snooze(ids, SNOOZE_MINUTES)
            }
            // No explicit stop: AlarmService watches the ringing doses and stops itself when none are left.
        }
    }

    companion object {
        const val ACTION_TAKE = "com.medreminder.app.TAKE"
        const val ACTION_SNOOZE = "com.medreminder.app.SNOOZE"
        const val SNOOZE_MINUTES = 5
    }
}

/** Boot, app update, clock or zone change: alarms are not kept by the system across these. */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.i(AlarmScheduler.TAG, "system event: ${intent.action}")
        async(context) { app ->
            when (intent.action) {
                Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> app.container.repo.onClockChanged()
                else -> app.container.repo.regenerateAll() // boot, package replaced, exact-alarm permission granted
            }
        }
    }
}
