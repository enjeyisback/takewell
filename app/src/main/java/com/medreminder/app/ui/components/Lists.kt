package com.medreminder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.medreminder.app.R
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Radius
import com.medreminder.app.ui.theme.Size
import com.medreminder.app.ui.theme.Space

/** The sample's card: white, radius xl, hairline border, no shadow. */
@Composable
fun AppCard(modifier: Modifier = Modifier, padding: Dp = Space[5], content: @Composable ColumnScope.() -> Unit) {
    val c = AppTheme.colors
    Surface(
        shape = RoundedCornerShape(Radius.xl), color = c.surface, border = BorderStroke(1.dp, c.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(padding), content = content)
    }
}

/** Rows inside one card, separated by hairline dividers ("Today's Doses", "Recent Log", "Dependents"). */
@Composable
fun GroupedList(modifier: Modifier = Modifier, rows: List<@Composable () -> Unit>) {
    val c = AppTheme.colors
    Surface(
        shape = RoundedCornerShape(Radius.xl), color = c.surface, border = BorderStroke(1.dp, c.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column {
            rows.forEachIndexed { i, row ->
                if (i > 0) HorizontalDivider(color = c.border, thickness = 1.dp)
                row()
            }
        }
    }
}

/** "Today's Doses ··· 1 of 4 taken", "Dependents ··· +", "Caregivers ··· Invite". */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
    actionLabel: String? = null,
    actionIcon: Boolean = false,
    onAction: () -> Unit = {},
) {
    val c = AppTheme.colors
    Row(modifier.fillMaxWidth().padding(horizontal = Space[1]), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = AppTheme.type.titleLg, color = c.text, modifier = Modifier.weight(1f).semantics { heading() })
        trailingText?.let { Text(it, style = AppTheme.type.labelSm.copy(fontFeatureSettings = "tnum"), color = c.textMuted) }
        if (actionLabel != null) {
            if (actionIcon) AppIconButton(Icons.Rounded.Add, actionLabel, onAction, style = IconButtonStyle.Tonal)
            else AppButton(actionLabel, onAction, variant = ButtonVariant.Ghost, size = ButtonSize.Sm)
        }
    }
}

enum class DoseTrailing { Pill, CheckButton, Time }

data class DoseRowModel(
    val title: String,       // "Vitamin D3 2000 IU"
    val subtitle: String,    // "08:00 AM · With breakfast" / "Taken at 07:04 AM"
    val status: ChipStatus,
    val trailing: DoseTrailing,
    val time: String = "",   // for DoseTrailing.Time
)

/** One dose in a GroupedList: badge · name/subtitle · pill | check button | mono time. */
@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun DoseRow(model: DoseRowModel, onClick: () -> Unit, onTake: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null, moreLabel: String = "") {
    val c = AppTheme.colors
    val statusLabel = stringResource(model.status.label)
    val takeLabel = stringResource(R.string.action_mark_taken, model.title)
    val canTake = model.trailing == DoseTrailing.CheckButton
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "${model.title}, ${model.subtitle}, $statusLabel"
                customActions = listOfNotNull(
                    if (canTake) CustomAccessibilityAction(takeLabel) { onTake(); true } else null,
                    onLongClick?.let { CustomAccessibilityAction(moreLabel) { it(); true } },
                )
            }
            .padding(horizontal = Space[4], vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusBadge(model.status)
        Spacer(Modifier.width(Space[3]))
        Column(Modifier.weight(1f)) {
            Text(model.title, style = AppTheme.type.title, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(model.subtitle, style = AppTheme.type.bodySm.copy(fontFeatureSettings = "tnum"), color = c.textMuted)
        }
        Spacer(Modifier.width(Space[3]))
        when (model.trailing) {
            DoseTrailing.Pill -> StatusPill(model.status)
            DoseTrailing.CheckButton -> AppIconButton(Icons.Rounded.Check, takeLabel, onTake, style = IconButtonStyle.Tonal)
            DoseTrailing.Time -> Text(model.time, style = AppTheme.type.monoSm, color = c.textMuted)
        }
    }
}

/** Text-only log row: "Omega-3 1000 mg / Today · 07:04 AM ··· Taken". */
@Composable
fun LogRow(title: String, subtitle: String, status: ChipStatus, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).semantics(mergeDescendants = true) {}
            .padding(horizontal = Space[5], vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AppTheme.type.title, color = c.text)
            Text(subtitle, style = AppTheme.type.bodySm.copy(fontFeatureSettings = "tnum"), color = c.textMuted)
        }
        StatusPill(status)
    }
}

/** Pastel circle with an initial, emoji or (later) a photo. */
@Composable
fun Avatar(label: String, bg: Color, modifier: Modifier = Modifier, size: Dp = Size.avatar, fg: Color = AppTheme.colors.accent) {
    Box(modifier.size(size).background(bg, CircleShape), contentAlignment = Alignment.Center) {
        Text(label, style = if (size >= 64.dp) AppTheme.type.headlineLg else AppTheme.type.title, color = fg)
    }
}

/** Dependents / caregivers row: avatar · name/meds · trailing (chevron or pill). */
@Composable
fun PersonRow(
    name: String,
    detail: String,
    avatar: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = AppTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = Space[5], vertical = Space[3]),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        avatar()
        Spacer(Modifier.width(Space[4]))
        Column(Modifier.weight(1f)) {
            Text(name, style = AppTheme.type.title, color = c.text)
            Text(detail, style = AppTheme.type.bodySm, color = c.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(Space[2]))
        if (trailing != null) trailing() else Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.text)
    }
}

/** Header chip "(avatar) Claire (Me) ⌄" that opens the profile switcher. */
@Composable
fun ProfilePill(name: String, avatarLabel: String, avatarBg: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val desc = stringResource(R.string.profile_switch, name)
    Row(
        modifier
            .heightIn(min = Size.touchMin)
            .background(c.surface, CircleShape)
            .border(1.dp, c.border, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = desc }
            .padding(start = 6.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Avatar(avatarLabel, avatarBg, size = Size.avatarSm)
        Text(name, style = AppTheme.type.label, color = c.text)
        Icon(Icons.Rounded.ExpandMore, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
    }
}

/** "(pill) Amoxicillin 500 mg / For Claire (Me) · Capsule ··· Edit" context banner in the add-med wizard. */
@Composable
fun MedSummaryBanner(title: String, detail: String, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Row(
        modifier.fillMaxWidth().background(c.surfaceSunken, RoundedCornerShape(Radius.lg)).padding(horizontal = Space[4], vertical = Space[3]),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(Icons.Outlined.Medication, c.accent, c.avatarBlue, size = 36.dp)
        Spacer(Modifier.width(Space[3]))
        Column(Modifier.weight(1f)) {
            Text(title, style = AppTheme.type.title, color = c.text)
            Text(detail, style = AppTheme.type.labelSm.copy(fontWeight = FontWeight.Normal), color = c.textMuted)
        }
        AppButton(stringResource(R.string.action_edit), onEdit, variant = ButtonVariant.Ghost, size = ButtonSize.Sm)
    }
}

/** "Record [share]", "Care [settings]": big Rubik title + outlined square icon button. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    actionLabel: String = "",
    onAction: () -> Unit = {},
) {
    Row(modifier.fillMaxWidth().padding(top = Space[5], bottom = Space[3]), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = AppTheme.type.headlineLg, color = AppTheme.colors.text, modifier = Modifier.weight(1f).semantics { heading() })
        actionIcon?.let { AppIconButton(it, actionLabel, onAction) }
    }
}

/** Wizard header: [←] ··· "Step 2 of 3". */
@Composable
fun StepHeader(step: Int, of: Int, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(top = Space[5], bottom = Space[2]), verticalAlignment = Alignment.CenterVertically) {
        AppIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onBack)
        Spacer(Modifier.weight(1f))
        Text(stringResource(R.string.step_of, step, of), style = AppTheme.type.labelSm.copy(fontWeight = FontWeight.Medium), color = AppTheme.colors.textMuted)
    }
}

/** Care tab top: big avatar with a "+" badge, name, "4 active meds · 96% adherence". */
@Composable
fun ProfileHeader(name: String, stats: String, avatarLabel: String, avatarBg: Color, onAddPhoto: (() -> Unit)?, modifier: Modifier = Modifier, avatarFg: Color = AppTheme.colors.accent) {
    val c = AppTheme.colors
    val changePhoto = stringResource(R.string.action_change_photo)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space[2])) {
        Box {
            Avatar(avatarLabel, avatarBg, size = Size.avatarLg, modifier = Modifier.border(4.dp, c.surface, CircleShape), fg = avatarFg)
            if (onAddPhoto != null) Box(Modifier.align(Alignment.BottomEnd).size(32.dp).background(c.accent, CircleShape).border(2.dp, c.surface, CircleShape)
                .clickable(role = Role.Button, onClick = onAddPhoto).semantics { contentDescription = changePhoto },
                contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Add, null, tint = c.onAccent, modifier = Modifier.size(18.dp))
            }
        }
        Text(name, style = AppTheme.type.headline, color = c.text)
        Text(stats, style = AppTheme.type.bodySm, color = c.textMuted)
    }
}
