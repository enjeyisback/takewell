package com.medreminder.app.alarm

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.util.Log

/**
 * Xiaomi (MIUI / HyperOS) adds its own app permissions on top of Android, and new apps start with them denied:
 *  - 10020 "Show on lock screen": without it the full-screen alarm only appears after unlocking
 *    (seen on the K20: "MIUILOG- Show when locked PermissionDenied").
 *  - 10021 "Display pop-up windows while running in the background": the alarm screen can't open itself.
 *  - 10008 "Autostart": boot / update broadcasts are dropped, so alarms are not re-armed after a restart.
 * State is read through the hidden AppOpsManager.checkOpNoThrow(int, int, String); null = unknown.
 */
object OemPermissions {
    const val OP_AUTOSTART = 10008
    const val OP_LOCK_SCREEN = 10020
    const val OP_BACKGROUND_POPUP = 10021

    val isXiaomi: Boolean
        get() = Build.MANUFACTURER.equals("Xiaomi", true) || Build.BRAND.equals("Redmi", true) || Build.BRAND.equals("POCO", true)

    fun allowed(context: Context, op: Int): Boolean? = runCatching {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val m = AppOpsManager::class.java.getMethod("checkOpNoThrow", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, String::class.java)
        (m.invoke(ops, op, Process.myUid(), context.packageName) as Int) == AppOpsManager.MODE_ALLOWED
    }.onFailure { Log.w(AlarmScheduler.TAG, "cannot read MIUI op $op", it) }.getOrNull()

    /** MIUI "Other permissions" screen for this app (lock screen + background pop-ups live here). */
    fun permissionEditor(context: Context): Intent =
        Intent("miui.intent.action.APP_PERM_EDITOR")
            .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
            .putExtra("extra_pkgname", context.packageName)

    fun autostart(): Intent =
        Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")

    fun appDetails(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))

    /** Starts [intent], falling back to the standard app-details page if this MIUI build lacks the screen. */
    fun open(context: Context, intent: Intent) {
        val i = intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(i) }.onFailure { context.startActivity(appDetails(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
