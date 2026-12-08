package com.medreminder.app.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.medreminder.app.App
import com.medreminder.app.R
import com.medreminder.app.data.DoseStatus
import com.medreminder.app.data.DoseWithMed
import com.medreminder.app.ui.Format
import com.medreminder.app.ui.components.OptionRow
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Space
import kotlinx.coroutines.launch

/** True when a dose's answer can be changed here: a recorded scheduled dose, or any as-needed / extra dose. */
fun isEditable(d: DoseWithMed) = d.dose.scheduledAt == null || d.dose.status !in DoseStatus.OPEN

/**
 * Fix a mistake. A recorded scheduled dose can become taken or skipped, or go back to not taken yet
 * while its time is still ahead. An as-needed / extra dose can be deleted.
 */
@Composable
fun EditDoseDialog(d: DoseWithMed, onOpenMed: (() -> Unit)?, onDismiss: () -> Unit) {
    val repo = (LocalContext.current.applicationContext as App).container.repo
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }
    fun go(block: suspend () -> Unit) { scope.launch { block() }; onDismiss() }
    val title = Format.medTitle(d.medName, d.strength, d.strengthUnit)
    val extra = d.dose.scheduledAt == null

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title) },
            text = { Text(stringResource(R.string.extra_delete_q)) },
            confirmButton = { TextButton({ go { repo.deleteExtra(d.dose.id) } }) { Text(stringResource(R.string.delete), color = AppTheme.colors.danger) } },
            dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
        )
        return
    }
    val status = d.dose.status
    val when_ = listOfNotNull(
        d.dose.scheduledAt?.let(Format::time),
        when (status) {
            DoseStatus.TAKEN -> stringResource(R.string.taken_at, Format.time(d.dose.actionAt ?: System.currentTimeMillis()))
            DoseStatus.SKIPPED -> stringResource(R.string.status_skipped)
            DoseStatus.MISSED -> stringResource(R.string.status_missed)
            else -> null
        },
    ).joinToString(" · ")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space[2])) {
                Text(listOf(stringResource(R.string.edit_dose_q), when_).filter { it.isNotEmpty() }.joinToString("\n"),
                    style = AppTheme.type.bodySm, color = AppTheme.colors.textMuted)
                if (extra) {
                    OptionRow(stringResource(R.string.extra_delete), false, { confirmDelete = true })
                } else {
                    if (status != DoseStatus.TAKEN) OptionRow(stringResource(R.string.edit_mark_taken), false, { go { repo.correct(d.dose.id, DoseStatus.TAKEN) } })
                    if (status != DoseStatus.SKIPPED) OptionRow(stringResource(R.string.edit_mark_skipped), false, { go { repo.correct(d.dose.id, DoseStatus.SKIPPED) } })
                    if ((d.dose.scheduledAt ?: 0) > System.currentTimeMillis())
                        OptionRow(stringResource(R.string.edit_mark_open), false, { go { repo.correct(d.dose.id, DoseStatus.UPCOMING) } })
                }
                if (onOpenMed != null) OptionRow(stringResource(R.string.open_med), false, { onDismiss(); onOpenMed() })
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
