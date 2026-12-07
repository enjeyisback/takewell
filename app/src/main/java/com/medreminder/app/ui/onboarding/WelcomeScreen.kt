package com.medreminder.app.ui.onboarding

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.medreminder.app.R
import com.medreminder.app.alarm.Need
import com.medreminder.app.alarm.OemPermissions
import com.medreminder.app.alarm.PermissionChecks
import com.medreminder.app.ui.components.AppButton
import com.medreminder.app.ui.components.MascotPlaceholder
import com.medreminder.app.ui.components.PermissionCard
import com.medreminder.app.ui.components.PermissionState
import com.medreminder.app.ui.components.SectionHeader
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Space

fun Need.icon() = when (this) {
    Need.Notifications -> Icons.Rounded.Notifications
    Need.ExactAlarms -> Icons.Rounded.Alarm
    Need.FullScreen -> Icons.Rounded.Fullscreen
    Need.XiaomiLockScreen -> Icons.Rounded.Lock
    Need.Battery -> Icons.Rounded.BatteryAlert
    Need.XiaomiAutostart -> Icons.Rounded.RestartAlt
}

/** One card per need; tapping Allow opens the system dialog (notifications on 13+) or the right settings page. */
@Composable
fun NeedCard(need: Need, granted: Boolean, onRuntimeNotif: () -> Unit) {
    val context = LocalContext.current
    PermissionCard(
        stringResource(need.title), stringResource(need.reason),
        if (granted) PermissionState.Granted else PermissionState.NotGranted,
        onAction = {
            if (need == Need.Notifications && PermissionChecks.needsRuntimeNotificationPrompt(context)) onRuntimeNotif()
            else OemPermissions.open(context, PermissionChecks.settingsIntent(context, need))
        },
        required = need.required, icon = need.icon(),
    )
}

/** S01 first run: what the app does, then everything it needs to ring reliably on this phone. No account. */
@Composable
fun WelcomeScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val c = AppTheme.colors
    var tick by remember { mutableLongStateOf(0L) }
    LifecycleResumeEffect(Unit) { tick = System.currentTimeMillis(); onPauseOrDispose { } }
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick = System.currentTimeMillis() }
    val needs = remember(tick) { PermissionChecks.evaluate(context) }
    val missingRequired = needs.count { (n, ok) -> n.required && !ok }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = Space[4]).padding(bottom = Space[6]),
        verticalArrangement = Arrangement.spacedBy(Space[4]),
    ) {
        Column(Modifier.padding(top = Space[7]), verticalArrangement = Arrangement.spacedBy(Space[3])) {
            MascotPlaceholder()
            Text(stringResource(R.string.welcome_title), style = AppTheme.type.display, color = c.text, modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.welcome_body), style = AppTheme.type.body, color = c.textMuted)
        }
        SectionHeader(stringResource(R.string.welcome_needs), trailingText = if (missingRequired == 0) stringResource(R.string.all_set) else null)
        needs.forEach { (need, ok) -> NeedCard(need, ok) { notif.launch(Manifest.permission.POST_NOTIFICATIONS) } }
        Text(
            stringResource(if (missingRequired == 0) R.string.welcome_ready else R.string.welcome_missing),
            style = AppTheme.type.bodySm, color = if (missingRequired == 0) c.success else c.textMuted,
        )
        AppButton(stringResource(if (missingRequired == 0) R.string.welcome_go else R.string.welcome_later), onDone, fullWidth = true)
    }
}
