package com.medreminder.app.alarm

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.medreminder.app.App
import com.medreminder.app.R
import com.medreminder.app.data.DoseWithMed
import com.medreminder.app.ui.Format
import com.medreminder.app.ui.components.AlarmActionButton
import com.medreminder.app.ui.components.AlarmActionKind
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Space
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** S09: full-screen alarm over the lock screen. Always dark. Closes itself when nothing is ringing. */
class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))

        val repo = (application as App).container.repo
        fun act(block: suspend (List<String>) -> Unit) = lifecycleScope.launch {
            val ids = repo.observeRinging().first().map { it.dose.id }
            block(ids)
            finish()
        }
        setContent {
            AppTheme(darkTheme = true) {
                val ringing by repo.observeRinging().collectAsStateWithLifecycle(initialValue = null)
                LaunchedEffect(ringing) { if (ringing?.isEmpty() == true) finish() }
                AlarmScreen(
                    ringing.orEmpty(),
                    onTake = { act { repo.take(it, "alarm") } },
                    onSnooze = { act { repo.snooze(it, NotificationActionReceiver.SNOOZE_MINUTES) } },
                    onSkip = { act { repo.skip(it, "alarm") } },
                )
            }
        }
    }
}

@Composable
private fun AlarmScreen(ringing: List<DoseWithMed>, onTake: () -> Unit, onSnooze: () -> Unit, onSkip: () -> Unit) {
    val c = AppTheme.colors
    var busy by remember { mutableStateOf(false) }
    val now = remember { System.currentTimeMillis() }
    Column(
        Modifier.fillMaxSize().background(c.alarmBg).safeDrawingPadding().padding(Space[6]),
        verticalArrangement = Arrangement.spacedBy(Space[3]),
    ) {
        Spacer(Modifier.height(Space[6]))
        Text(Format.time(ringing.firstOrNull()?.dose?.scheduledAt ?: now), style = AppTheme.type.alarmTime, color = c.onAlarm)
        Text(
            pluralStringResource(R.plurals.alarm_title, maxOf(ringing.size, 1), maxOf(ringing.size, 1)),
            style = AppTheme.type.headline, color = c.onAlarm,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        )
        ringing.forEach { d ->
            Text(Format.medLine(d), style = AppTheme.type.body, color = c.onAlarmMuted)
        }
        Spacer(Modifier.weight(1f))
        AlarmActionButton(stringResource(if (ringing.size > 1) R.string.action_took_them else R.string.action_took_it), AlarmActionKind.Take,
            { busy = true; onTake() }, icon = Icons.Rounded.Check, enabled = !busy)
        AlarmActionButton(stringResource(R.string.action_snooze_5), AlarmActionKind.Snooze, { busy = true; onSnooze() }, icon = Icons.Rounded.Snooze, enabled = !busy)
        AlarmActionButton(stringResource(R.string.action_skip_this_time), AlarmActionKind.Skip, { busy = true; onSkip() }, enabled = !busy)
    }
}
