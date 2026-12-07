package com.medreminder.app.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medreminder.app.App
import com.medreminder.app.BuildConfig
import com.medreminder.app.R
import com.medreminder.app.data.AppSettings
import com.medreminder.app.ui.components.SettingsRow
import com.medreminder.app.ui.components.SettingsRowKind
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Space
import kotlinx.coroutines.launch
import java.io.File

private sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release, val progress: Float) : UpdateState
    data class Ready(val release: Release, val file: File) : UpdateState
    data class Failed(val reason: UpdateException.Reason) : UpdateState
}

/** Settings rows: "Check for updates" (with the installed version) and the daily automatic check toggle. */
@Composable
fun UpdateRows(s: AppSettings, checkOnOpen: Boolean) {
    val context = LocalContext.current
    val store = (context.applicationContext as App).container.settings
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }

    fun check() {
        state = UpdateState.Checking
        scope.launch {
            state = runCatching { Updater.latest() }.fold(
                onSuccess = { r -> if (r != null && Updater.isNewer(r.version)) UpdateState.Available(r) else UpdateState.UpToDate },
                onFailure = { UpdateState.Failed((it as? UpdateException)?.reason ?: UpdateException.Reason.Network) },
            )
        }
    }
    fun download(r: Release) {
        state = UpdateState.Downloading(r, 0f)
        scope.launch {
            state = runCatching { Updater.download(context, r) { p -> state = UpdateState.Downloading(r, p) } }.fold(
                onSuccess = { UpdateState.Ready(r, it) },
                onFailure = { UpdateState.Failed((it as? UpdateException)?.reason ?: UpdateException.Reason.Network) },
            )
        }
    }
    LaunchedEffect(checkOnOpen) { if (checkOnOpen) check() }

    val status = when (state) {
        UpdateState.Checking -> stringResource(R.string.update_checking)
        UpdateState.UpToDate -> stringResource(R.string.update_up_to_date)
        else -> null
    }
    SettingsRow(stringResource(R.string.update_check), SettingsRowKind.Navigation,
        subtitle = listOfNotNull(stringResource(R.string.update_version, BuildConfig.VERSION_NAME), status).joinToString(" · "),
        onClick = { if (state != UpdateState.Checking) check() })
    SettingsRow(stringResource(R.string.update_auto), SettingsRowKind.Toggle, subtitle = stringResource(R.string.update_auto_sub),
        checked = s.autoUpdate, onCheckedChange = { scope.launch { store.setAutoUpdate(it) } })

    val st = state
    val close = { state = UpdateState.Idle }
    when (st) {
        is UpdateState.Available -> AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.update_available_title, st.release.version)) },
            text = { Notes(st.release.notes) },
            confirmButton = { TextButton({ download(st.release) }) { Text(stringResource(R.string.update_download)) } },
            dismissButton = { TextButton(close) { Text(stringResource(R.string.update_not_now)) } },
        )
        is UpdateState.Downloading -> AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.update_downloading, st.release.version)) },
            text = { LinearProgressIndicator(progress = { st.progress }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {},
        )
        is UpdateState.Ready -> AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.update_ready_title, st.release.version)) },
            text = { Text(stringResource(if (Updater.canInstall(context)) R.string.update_ready_body else R.string.update_permission_body)) },
            confirmButton = { TextButton({
                if (Updater.canInstall(context)) Updater.install(context, st.file) else Updater.openInstallPermission(context)
            }) { Text(stringResource(if (Updater.canInstall(context)) R.string.update_install else R.string.update_allow)) } },
            dismissButton = { TextButton(close) { Text(stringResource(R.string.update_not_now)) } },
        )
        is UpdateState.Failed -> AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.update_failed_title)) },
            text = { Text(stringResource(when (st.reason) {
                UpdateException.Reason.Network -> R.string.update_err_network
                UpdateException.Reason.WrongSignature -> R.string.update_err_signature
                UpdateException.Reason.NotNewer -> R.string.update_up_to_date
                else -> R.string.update_err_package
            })) },
            confirmButton = { TextButton(close) { Text(stringResource(R.string.ok)) } },
        )
        else -> Unit
    }
}

@Composable
private fun Notes(notes: String) {
    Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space[2])) {
        Text(stringResource(R.string.update_available_body), style = AppTheme.type.body, color = AppTheme.colors.text)
        if (notes.isNotBlank()) Text(notes, style = AppTheme.type.bodySm, color = AppTheme.colors.textMuted)
    }
}
