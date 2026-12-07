package com.medreminder.app.alarm

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.medreminder.app.App
import com.medreminder.app.R

/**
 * Everything a reminder needs to actually ring, in one place. S01 (first run) lists all of them;
 * Today shows a card for each missing *required* one. Re-evaluated on every resume.
 */
enum class Need(val title: Int, val reason: Int, val required: Boolean) {
    Notifications(R.string.need_notif_title, R.string.need_notif_reason, true),
    ExactAlarms(R.string.perm_exact_title_short, R.string.perm_exact_reason, true),
    FullScreen(R.string.need_fullscreen_title, R.string.need_fullscreen_reason, true),
    XiaomiLockScreen(R.string.perm_miui_lock_title, R.string.perm_miui_lock_reason, true),
    Battery(R.string.battery_opt, R.string.need_battery_reason, false),
    XiaomiAutostart(R.string.perm_miui_autostart_title, R.string.perm_miui_autostart_reason, false),
}

object PermissionChecks {

    /** The needs that apply to this phone, each with granted = true / false. */
    fun evaluate(context: Context): List<Pair<Need, Boolean>> = buildList {
        add(Need.Notifications to NotificationManagerCompat.from(context).areNotificationsEnabled())
        if (Build.VERSION.SDK_INT >= 31) add(Need.ExactAlarms to (context.applicationContext as App).container.scheduler.canScheduleExact())
        if (Build.VERSION.SDK_INT >= 34) add(Need.FullScreen to context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent())
        if (OemPermissions.isXiaomi) add(Need.XiaomiLockScreen to (OemPermissions.allowed(context, OemPermissions.OP_LOCK_SCREEN) != false &&
            OemPermissions.allowed(context, OemPermissions.OP_BACKGROUND_POPUP) != false))
        add(Need.Battery to context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName))
        if (OemPermissions.isXiaomi) add(Need.XiaomiAutostart to (OemPermissions.allowed(context, OemPermissions.OP_AUTOSTART) != false))
    }

    /** Android 13+ asks for notifications in a system dialog; everything else is a settings page. */
    fun needsRuntimeNotificationPrompt(context: Context): Boolean =
        Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    fun settingsIntent(context: Context, need: Need): Intent {
        val pkg = Uri.parse("package:${context.packageName}")
        return when (need) {
            Need.Notifications -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            Need.ExactAlarms -> if (Build.VERSION.SDK_INT >= 31) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg) else OemPermissions.appDetails(context)
            Need.FullScreen -> if (Build.VERSION.SDK_INT >= 34) Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg) else OemPermissions.appDetails(context)
            Need.XiaomiLockScreen -> OemPermissions.permissionEditor(context)
            Need.Battery -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            Need.XiaomiAutostart -> OemPermissions.autostart()
        }
    }
}
