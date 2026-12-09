package com.medreminder.app.ui.care

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.medreminder.app.App
import com.medreminder.app.R
import com.medreminder.app.data.ProfileEntity
import com.medreminder.app.domain.Adherence
import com.medreminder.app.domain.DoseFact
import com.medreminder.app.ui.components.AppTextField
import com.medreminder.app.ui.components.Avatar
import com.medreminder.app.ui.components.ChoiceChips
import com.medreminder.app.ui.components.GroupedList
import com.medreminder.app.ui.components.IconBadge
import com.medreminder.app.ui.components.OptionRow
import com.medreminder.app.ui.components.PersonRow
import com.medreminder.app.ui.components.ProfileHeader
import com.medreminder.app.ui.components.ScreenHeader
import com.medreminder.app.ui.components.SectionHeader
import com.medreminder.app.ui.theme.AppColors
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Space
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Pastel avatar colours cycle by position, so each person keeps theirs. */
fun avatarColors(c: AppColors, index: Int): Pair<Color, Color> = listOf(
    c.avatarPink to c.accent, c.avatarYellow to c.warning, c.avatarMint to c.success, c.avatarBlue to c.accent,
)[index.mod(4)]

/** "Me" stays "Me"; a renamed self profile reads "Asha (me)". */
@Composable
fun selfLabel(p: ProfileEntity): String =
    if (!p.isSelf || p.name.equals("Me", true)) p.name else stringResource(R.string.me_label, p.name)

fun avatarLabel(p: ProfileEntity): String = if (p.kind == "pet") "🐾" else p.name.trim().take(1).uppercase()

/** S17 Care: whose medicines are showing, family members and pets, caregivers (later), settings. */
@Composable
fun CareScreen(onOpenMeds: () -> Unit, onOpenSettings: () -> Unit, onSwitched: () -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val repo = app.container.repo
    val scope = rememberCoroutineScope()
    val c = AppTheme.colors
    val active by app.container.activeProfile.collectAsStateWithLifecycle()
    val profiles by repo.observeProfiles().collectAsStateWithLifecycle(initialValue = emptyList())
    val p = active ?: return
    val today = remember { repo.today() }
    val meds by remember(p.id) { repo.observeMeds(p.id) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val history by remember(p.id) { repo.observeRange(p.id, today.minusDays(89), today) }.collectAsStateWithLifecycle(initialValue = emptyList())
    var adding by remember { mutableStateOf(false) }
    var inviting by remember { mutableStateOf(false) }
    var photoMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val photoFailed = stringResource(R.string.photo_failed)
    // Picked photo waits here until it is framed on the crop screen.
    var cropping by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    val pickPhoto = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            cropping = com.medreminder.app.ui.components.AvatarPhotos.decode(context, uri)
            if (cropping == null) android.widget.Toast.makeText(context, photoFailed, android.widget.Toast.LENGTH_LONG).show()
        }
    }
    cropping?.let { bmp ->
        com.medreminder.app.ui.components.PhotoCropDialog(bmp, onCancel = { cropping = null }, onSave = { l, t, side ->
            cropping = null
            scope.launch {
                if (!com.medreminder.app.ui.components.AvatarPhotos.saveCrop(context, p.id, bmp, l, t, side))
                    android.widget.Toast.makeText(context, photoFailed, android.widget.Toast.LENGTH_LONG).show()
            }
        })
    }
    val choose = { pickPhoto.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    if (photoMenu) {
        AlertDialog(
            onDismissRequest = { photoMenu = false },
            title = { Text(stringResource(R.string.photo_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space[2])) {
                    OptionRow(stringResource(R.string.photo_choose), false, { photoMenu = false; choose() })
                    OptionRow(stringResource(R.string.photo_remove), false, { photoMenu = false; scope.launch { com.medreminder.app.ui.components.AvatarPhotos.remove(context, p.id) } })
                }
            },
            confirmButton = {},
            dismissButton = { TextButton({ photoMenu = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    var renaming by remember { mutableStateOf(false) }
    if (renaming) RenameDialog(p.name, onDismiss = { renaming = false }, onSave = { name ->
        renaming = false
        scope.launch { app.container.repo.renameProfile(p.id, name) }
    })

    val activeCount = meds.count { it.med.status == "active" }
    val byDay = Adherence.byDay(history.map { DoseFact(LocalDate.parse(it.dose.localDate), it.dose.status, it.dose.kind == "scheduled", it.dose.scheduledAt) }, System.currentTimeMillis())
    val pct = Adherence.overall(byDay.filterKeys { !it.isBefore(today.minusDays(29)) }.values)
    val streak = Adherence.streak(byDay, today)
    val index = profiles.indexOfFirst { it.id == p.id }.coerceAtLeast(0)
    val (bg, fg) = avatarColors(c, index)

    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = Space[4]).padding(bottom = Space[4]),
        verticalArrangement = Arrangement.spacedBy(Space[4]),
    ) {
        ScreenHeader(p.name, actionIcon = Icons.Outlined.Settings, actionLabel = stringResource(R.string.settings_title), onAction = onOpenSettings)
        com.medreminder.app.ui.components.AppCard {
            ProfileHeader(p.name, pluralStringResource(R.plurals.n_active_meds, activeCount, activeCount), avatarLabel(p), bg,
                onAddPhoto = { if (com.medreminder.app.ui.components.AvatarPhotos.has(context, p.id)) photoMenu = true else choose() }, avatarFg = fg, photoId = p.id,
                onEditName = { renaming = true })
        }
        com.medreminder.app.ui.components.StatTiles(listOf(
            com.medreminder.app.ui.components.Stat(activeCount.toString(), stringResource(R.string.stat_active), c.accent),
            com.medreminder.app.ui.components.Stat(pct?.let { "${(it * 100).toInt()}%" } ?: "—", stringResource(R.string.stat_30d), c.success),
            com.medreminder.app.ui.components.Stat(streak.toString(), stringResource(R.string.stat_streak), c.warning),
        ))
        GroupedList(rows = listOf({
            PersonRow(stringResource(R.string.medicines_title), stringResource(R.string.medicines_row_sub, meds.size),
                avatar = { com.medreminder.app.ui.components.IconTile(com.medreminder.app.ui.components.MedIcons.Capsule, c.accent, c.accentSoft) }, onClick = onOpenMeds)
        }))

        SectionHeader(stringResource(R.string.family_pets), actionLabel = stringResource(R.string.add_person), actionIcon = true, onAction = { adding = true })
        val others = profiles.filter { it.id != p.id }
        if (others.isEmpty()) {
            Text(stringResource(R.string.family_empty), style = AppTheme.type.bodySm, color = c.textMuted, modifier = Modifier.padding(horizontal = Space[1]))
        } else {
            GroupedList(rows = others.map { o -> {
                val i = profiles.indexOf(o)
                val (obg, ofg) = avatarColors(c, i)
                PersonRow(
                    selfLabel(o),
                    stringResource(if (o.kind == "pet") R.string.kind_pet_switch else R.string.kind_person_switch),
                    avatar = { Avatar(avatarLabel(o), obg, fg = ofg, photoId = o.id) },
                    onClick = { scope.launch { app.container.settings.setActiveProfile(o.id); onSwitched() } },
                )
            } })
        }

        SectionHeader(stringResource(R.string.caregivers), actionLabel = stringResource(R.string.action_invite), onAction = { inviting = true })
        Text(stringResource(R.string.caregivers_empty), style = AppTheme.type.bodySm, color = c.textMuted, modifier = Modifier.padding(horizontal = Space[1]))
    }
    }

    if (adding) AddProfileDialog(onDismiss = { adding = false }, onAdd = { name, kind ->
        scope.launch { val id = repo.createProfile(name, kind); app.container.settings.setActiveProfile(id); adding = false; onSwitched() }
    })
    if (inviting) AlertDialog(
        onDismissRequest = { inviting = false },
        title = { Text(stringResource(R.string.caregivers_soon_title)) },
        text = { Text(stringResource(R.string.caregivers_soon_body)) },
        confirmButton = { TextButton({ inviting = false }) { Text(stringResource(R.string.ok)) } },
    )
}

/** Change the profile's name ("Me" -> "Nitin"). */
@Composable
private fun RenameDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    // the default "Me" starts empty so the person just types their name
    var name by remember { mutableStateOf(if (current.equals("Me", true)) "" else current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_name)) },
        text = {
            AppTextField(name, { name = it.take(40) }, stringResource(R.string.field_your_name), Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        },
        confirmButton = { TextButton({ onSave(name) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun AddProfileDialog(onDismiss: () -> Unit, onAdd: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_person_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space[3])) {
                AppTextField(name, { name = it }, stringResource(R.string.field_person_name), Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            }
        },
        confirmButton = { TextButton({ onAdd(name, "person") }, enabled = name.isNotBlank()) { Text(stringResource(R.string.add)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Today's profile chip opens this: pick whose medicines to show. */
@Composable
fun ProfileSwitcher(onDismiss: () -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val scope = rememberCoroutineScope()
    val active by app.container.activeProfile.collectAsStateWithLifecycle()
    val profiles by app.container.repo.observeProfiles().collectAsStateWithLifecycle(initialValue = emptyList())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.whose_medicines)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space[2])) {
                profiles.forEach { o ->
                    OptionRow(selfLabel(o), o.id == active?.id,
                        { scope.launch { app.container.settings.setActiveProfile(o.id); onDismiss() } })
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

