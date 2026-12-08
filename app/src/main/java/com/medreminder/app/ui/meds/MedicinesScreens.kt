package com.medreminder.app.ui.meds

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.medreminder.app.App
import com.medreminder.app.R
import com.medreminder.app.data.MedicationFull
import com.medreminder.app.ui.Format
import com.medreminder.app.ui.components.AppButton
import com.medreminder.app.ui.components.AppCard
import com.medreminder.app.ui.components.AppIconButton
import com.medreminder.app.ui.components.AppTextField
import com.medreminder.app.ui.components.ButtonSize
import com.medreminder.app.ui.components.ButtonVariant
import com.medreminder.app.ui.components.ChipStatus
import com.medreminder.app.ui.components.EmptyState
import com.medreminder.app.ui.components.GroupedList
import com.medreminder.app.ui.components.IconBadge
import com.medreminder.app.ui.components.PersonRow
import com.medreminder.app.ui.components.SectionHeader
import com.medreminder.app.ui.components.ScreenHeader
import com.medreminder.app.ui.components.StatusPill
import com.medreminder.app.ui.record.DoseLogRow
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Space
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private fun MedicationFull.isLow() = med.stockEnabled && med.stockQty != null && med.stockLowAt != null && med.stockQty <= med.stockLowAt

@Composable
private fun BackHeader(title: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = Space[5], bottom = Space[2]), verticalAlignment = Alignment.CenterVertically) {
        AppIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onBack)
        Spacer(Modifier.padding(start = Space[2]))
        Text(title, style = AppTheme.type.headline, color = AppTheme.colors.text, modifier = Modifier.weight(1f).semantics { heading() })
        action?.invoke()
    }
}

/** S03 cabinet: every medicine of the active profile, paused ones last. */
@Composable
fun MedicinesScreen(onOpen: (String) -> Unit, onAdd: () -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val allScope = rememberCoroutineScope()
    var confirmAll by remember { mutableStateOf(0) } // 1 pause all, 2 resume all
    if (confirmAll != 0) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmAll = 0 },
        title = { Text(stringResource(if (confirmAll == 1) R.string.pause_all_q else R.string.resume_all_q)) },
        text = { Text(stringResource(if (confirmAll == 1) R.string.pause_all_body else R.string.resume_all_body)) },
        confirmButton = { androidx.compose.material3.TextButton({
            val pause = confirmAll == 1; confirmAll = 0
            app.container.activeProfile.value?.let { p -> allScope.launch { app.container.repo.setAllPaused(p.id, pause) } }
        }) { Text(stringResource(if (confirmAll == 1) R.string.pause_all else R.string.resume_all)) } },
        dismissButton = { androidx.compose.material3.TextButton({ confirmAll = 0 }) { Text(stringResource(R.string.cancel)) } },
    )
    val profile by app.container.activeProfile.collectAsStateWithLifecycle()
    val meds by remember(profile?.id) { profile?.let { app.container.repo.observeMeds(it.id) } ?: flowOf(null) }.collectAsStateWithLifecycle(initialValue = null)
    val c = AppTheme.colors
    Box(Modifier.fillMaxSize()) {
    com.medreminder.app.ui.components.ScreenBackdrop()
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = Space[4]).padding(bottom = Space[6]),
        verticalArrangement = Arrangement.spacedBy(Space[4]),
    ) {
        val active = meds.orEmpty().count { it.med.status != "archived" }
        ScreenHeader(stringResource(R.string.medicines_title), actionIcon = Icons.Rounded.Add, actionLabel = stringResource(R.string.action_add_medicine), onAction = onAdd,
            subtitle = meds?.let { stringResource(R.string.medicines_row_sub, active) })
        val list = meds ?: return@Column
        if (list.isEmpty()) {
            EmptyState(Icons.Outlined.Medication, stringResource(R.string.empty_today_title), stringResource(R.string.empty_today_body),
                actionLabel = stringResource(R.string.action_add_medicine), onAction = onAdd)
        } else {
            // Grouped like the Today tab thinks about them: on a schedule, as needed, paused.
            val scheduled = list.filter { it.med.status == "active" && it.schedule?.schedule?.kind != "prn" }
            val prn = list.filter { it.med.status == "active" && it.schedule?.schedule?.kind == "prn" }
            val paused = list.filter { it.med.status == "paused" }
            com.medreminder.app.ui.components.StatTiles(listOf(
                com.medreminder.app.ui.components.Stat(scheduled.size.toString(), stringResource(R.string.meds_scheduled), c.accent),
                com.medreminder.app.ui.components.Stat(prn.size.toString(), stringResource(R.string.meds_as_needed), c.chartWater),
                com.medreminder.app.ui.components.Stat(list.count { it.isLow() }.toString(), stringResource(R.string.status_low_stock), c.warning),
            ))
            listOf(R.string.meds_scheduled to scheduled, R.string.meds_as_needed to prn, R.string.meds_paused to paused).forEach { (title, group) ->
                if (group.isEmpty()) return@forEach
                SectionHeader(stringResource(title), trailingText = group.size.toString())
                GroupedList(rows = group.map { m -> { MedRow(m, onOpen) } })
            }
            val anyActive = scheduled.isNotEmpty() || prn.isNotEmpty()
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                AppButton(stringResource(if (anyActive) R.string.pause_all else R.string.resume_all), { confirmAll = if (anyActive) 1 else 2 },
                    variant = ButtonVariant.Tonal, size = ButtonSize.Sm, icon = if (anyActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow)
            }
        }
    }
    }
}

/** S08 detail: schedule, pills left + refill, log a dose, recent history, pause / resume / delete. */
@Composable
fun MedicationDetailScreen(medId: String, onBack: () -> Unit, onEdit: () -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val repo = app.container.repo
    val scope = rememberCoroutineScope()
    val c = AppTheme.colors
    val full by remember(medId) { repo.observeMed(medId) }.collectAsStateWithLifecycle(initialValue = null)
    val history by remember(medId) { repo.observeHistoryForMed(medId, 10) }.collectAsStateWithLifecycle(initialValue = emptyList())
    var refill by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val m = full ?: return
    val paused = m.med.status == "paused"
    val amount = m.schedule?.times?.firstOrNull()?.amount ?: 1.0

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = Space[4]).padding(bottom = Space[6]),
        verticalArrangement = Arrangement.spacedBy(Space[4]),
    ) {
        BackHeader(Format.medTitle(m.med.name, m.med.strength, m.med.strengthUnit), onBack) {
            AppButton(stringResource(R.string.action_edit), onEdit, variant = ButtonVariant.Ghost, size = ButtonSize.Sm)
        }
        if (paused) StatusPill(ChipStatus.Paused, showIcon = true)

        AppCard {
            Text(stringResource(R.string.schedule_title), style = AppTheme.type.titleLg, color = c.text, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.padding(top = Space[1]))
            Text(Format.scheduleSummary(m), style = AppTheme.type.body, color = c.text)
            Text(listOfNotNull(Format.amount(amount, m.med.doseUnit), Format.meal(m.med.mealInstruction)).joinToString(" · "), style = AppTheme.type.bodySm, color = c.textMuted)
            m.med.notes?.let { Spacer(Modifier.padding(top = Space[2])); Text(it, style = AppTheme.type.bodySm, color = c.textMuted) }
            Spacer(Modifier.padding(top = Space[3]))
            AppButton(stringResource(R.string.log_dose_now), { scope.launch { repo.logDose(m.med.id, amount, kind = if (m.schedule?.schedule?.kind == "prn") "prn" else "extra") } },
                variant = ButtonVariant.Tonal, fullWidth = true)
        }

        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.medreminder.app.ui.components.IconTile(Icons.Rounded.Inventory2, if (m.isLow()) c.onWarningSoft else c.accent, if (m.isLow()) c.warningSoft else c.accentSoft)
                Spacer(Modifier.padding(start = Space[3]))
                Column(Modifier.weight(1f)) {
                    if (m.med.stockEnabled && m.med.stockQty != null) {
                        Text(stringResource(R.string.n_left, Format.amount(m.med.stockQty, m.med.doseUnit)), style = AppTheme.type.title, color = c.text)
                        m.med.stockLowAt?.let { Text(stringResource(R.string.refill_at, Format.num(it)), style = AppTheme.type.bodySm, color = c.textMuted) }
                    } else {
                        Text(stringResource(R.string.stock_off), style = AppTheme.type.title, color = c.text)
                        Text(stringResource(R.string.track_stock_sub), style = AppTheme.type.bodySm, color = c.textMuted)
                    }
                }
                AppButton(stringResource(R.string.refill), { refill = true }, variant = ButtonVariant.Tonal, size = ButtonSize.Sm)
            }
        }

        SectionHeader(stringResource(R.string.recent_doses))
        if (history.isEmpty()) Text(stringResource(R.string.no_history), style = AppTheme.type.bodySm, color = c.textMuted, modifier = Modifier.padding(horizontal = Space[1]))
        else GroupedList(rows = history.map { d -> { DoseLogRow(d, System.currentTimeMillis(), showMed = false) } })

        Row(horizontalArrangement = Arrangement.spacedBy(Space[3])) {
            AppButton(stringResource(if (paused) R.string.resume else R.string.pause),
                { scope.launch { repo.setStatus(m.med.id, if (paused) "active" else "paused") } }, variant = ButtonVariant.Secondary, modifier = Modifier.weight(1f))
            AppButton(stringResource(R.string.delete), { confirmDelete = true }, variant = ButtonVariant.Danger, modifier = Modifier.weight(1f))
        }
    }

    if (refill) {
        var text by remember { mutableStateOf("") }
        val n = text.replace(',', '.').toDoubleOrNull()
        AlertDialog(
            onDismissRequest = { refill = false },
            title = { Text(stringResource(R.string.refill_dialog_title)) },
            text = { AppTextField(text, { text = it }, stringResource(R.string.refill_dialog_field), suffix = m.med.doseUnit + "s",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)) },
            confirmButton = { TextButton({ if (n != null && n > 0) { scope.launch { repo.refill(m.med.id, n) }; refill = false } }, enabled = n != null && n > 0) { Text(stringResource(R.string.add)) } },
            dismissButton = { TextButton({ refill = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_title, m.med.name)) },
            text = { Text(stringResource(R.string.delete_body)) },
            confirmButton = { TextButton({ scope.launch { repo.setStatus(m.med.id, "archived"); onBack() } }) { Text(stringResource(R.string.delete), color = c.danger) } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun MedRow(m: MedicationFull, onOpen: (String) -> Unit) {
    val c = AppTheme.colors
    val left = if (m.med.stockEnabled && m.med.stockQty != null) " · " + stringResource(R.string.n_left, Format.amount(m.med.stockQty, m.med.doseUnit)) else ""
    PersonRow(
        Format.medTitle(m.med.name, m.med.strength, m.med.strengthUnit), Format.scheduleSummary(m) + left,
        avatar = { com.medreminder.app.ui.components.MedTile(m.med.doseUnit) },
        onClick = { onOpen(m.med.id) },
        trailing = when {
            m.med.status == "paused" -> ({ StatusPill(ChipStatus.Paused) })
            m.isLow() -> ({ StatusPill(ChipStatus.LowStock) })
            else -> null
        },
    )
}
