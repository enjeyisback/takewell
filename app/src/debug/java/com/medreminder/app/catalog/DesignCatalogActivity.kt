package com.medreminder.app.catalog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.medreminder.app.ui.components.AlarmActionButton
import com.medreminder.app.ui.components.AlarmActionKind
import com.medreminder.app.ui.components.AppBottomNav
import com.medreminder.app.ui.components.AppButton
import com.medreminder.app.ui.components.AppCard
import com.medreminder.app.ui.components.AppIconButton
import com.medreminder.app.ui.components.AppTextField
import com.medreminder.app.ui.components.Avatar
import com.medreminder.app.ui.components.BarChart
import com.medreminder.app.ui.components.ButtonVariant
import com.medreminder.app.ui.components.CalendarDay
import com.medreminder.app.ui.components.ChartCard
import com.medreminder.app.ui.components.ChipStatus
import com.medreminder.app.ui.components.ChoiceChips
import com.medreminder.app.ui.components.DayLevel
import com.medreminder.app.ui.components.DoseRow
import com.medreminder.app.ui.components.DoseRowModel
import com.medreminder.app.ui.components.DoseTrailing
import com.medreminder.app.ui.components.EmptyState
import com.medreminder.app.ui.components.GroupedList
import com.medreminder.app.ui.components.IconButtonStyle
import com.medreminder.app.ui.components.LineChart
import com.medreminder.app.ui.components.LogRow
import com.medreminder.app.ui.components.MascotPlaceholder
import com.medreminder.app.ui.components.MedSummaryBanner
import com.medreminder.app.ui.components.MonthCalendar
import com.medreminder.app.ui.components.OptionRow
import com.medreminder.app.ui.components.PermissionCard
import com.medreminder.app.ui.components.PermissionState
import com.medreminder.app.ui.components.PersonRow
import com.medreminder.app.ui.components.PillTabs
import com.medreminder.app.ui.components.ProfileHeader
import com.medreminder.app.ui.components.ProfilePill
import com.medreminder.app.ui.components.ReminderHeroCard
import com.medreminder.app.ui.components.ScreenHeader
import com.medreminder.app.ui.components.SectionHeader
import com.medreminder.app.ui.components.SettingsRow
import com.medreminder.app.ui.components.SettingsRowKind
import com.medreminder.app.ui.components.StatusPill
import com.medreminder.app.ui.components.StepHeader
import com.medreminder.app.ui.components.Stepper
import com.medreminder.app.ui.components.Tab
import com.medreminder.app.ui.components.TimeChip
import com.medreminder.app.ui.components.VitalTile
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Radius
import com.medreminder.app.ui.theme.Space

/**
 * Debug-only catalog. Sections 0-4 rebuild the five screens of the owner's UI sample with
 * the real components, so they can be compared side by side. 5 = primitives, 6 = alarm.
 * adb: am start -n com.medreminder.app/.catalog.DesignCatalogActivity --es theme dark --ei section 0
 */
class DesignCatalogActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val forced = intent.getStringExtra("theme")
        val section = intent.getIntExtra("section", 0)
        setContent {
            var dark by remember { mutableStateOf(forced == "dark") }
            // System bar icons must follow the app theme, not the phone theme.
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            AppTheme(darkTheme = dark) {
                when (section) {
                    1 -> PlainScreen { ScheduleScreen() }
                    2 -> TabScreen(Tab.Record) { RecordScreen() }
                    3 -> TabScreen(Tab.Health) { HealthScreen() }
                    4 -> TabScreen(Tab.Care) { CareScreen() }
                    5 -> PlainScreen { Primitives(dark) { dark = it } }
                    6 -> PlainScreen { AlarmSample() }
                    else -> TabScreen(Tab.Today) { TodayScreen() }
                }
            }
        }
    }
}

@Composable
private fun PlainScreen(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(AppTheme.colors.bg).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = Space[4]).padding(bottom = Space[7]),
        verticalArrangement = Arrangement.spacedBy(Space[4]),
    ) { content() }
}

@Composable
private fun TabScreen(tab: Tab, content: @Composable () -> Unit) {
    var sel by remember { mutableStateOf(tab) }
    Column(Modifier.fillMaxSize().background(AppTheme.colors.bg)) {
        Column(
            Modifier.weight(1f).statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = Space[4]).padding(bottom = Space[4]),
            verticalArrangement = Arrangement.spacedBy(Space[4]),
        ) { content() }
        AppBottomNav(sel, { sel = it }, {})
    }
}

// ---- Screens (sample data, debug only) ----

@Composable
private fun TodayScreen() {
    val c = AppTheme.colors
    var seconds by remember { mutableIntStateOf(298) }
    var taken by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(top = Space[4]), verticalAlignment = Alignment.CenterVertically) {
        ProfilePill("Claire (Me)", "C", c.avatarPink, {})
        Spacer(Modifier.weight(1f))
        AppIconButton(Icons.AutoMirrored.Outlined.VolumeUp, "Reminder sound on", {})
    }
    ReminderHeroCard(
        prompt = if (taken) "Nice. Morning dose logged." else "It's time — take your medicine now",
        remaining = "%02d : %02d".format(seconds / 60, seconds % 60),
        remainingA11y = "${seconds / 60} minutes ${seconds % 60} seconds left",
        progress = seconds / 375f,
        medTitle = "Lisinopril 10 mg", medDetail = "1 tablet · Morning", medTime = "08:00 AM",
        onAddMinute = { seconds += 60 }, onSnooze = {}, onTake = { taken = true },
        page = 1, pageCount = 3, snoozeLabel = "Snooze 5m",
        mascot = { MascotPlaceholder() },
    )
    SectionHeader("Today's Doses", trailingText = "1 of 4 taken")
    GroupedList(rows = listOf(
        { DoseRow(DoseRowModel("Omega-3 1000 mg", "Taken at 07:04 AM", ChipStatus.Taken, DoseTrailing.Pill), {}, {}) },
        { DoseRow(DoseRowModel("Vitamin D3 2000 IU", "08:00 AM · With breakfast", ChipStatus.Due, DoseTrailing.CheckButton), {}, {}) },
        { DoseRow(DoseRowModel("Atorvastatin 20 mg", "09:00 PM · Before bed", ChipStatus.Upcoming, DoseTrailing.Time, time = "9:00 PM"), {}, {}) },
    ))
}

@Composable
private fun ScheduleScreen() {
    StepHeader(2, 3, {})
    MedSummaryBanner("Amoxicillin 500 mg", "For Claire (Me) · Capsule", {})
    Text("Set Schedule", style = AppTheme.type.headlineLg, color = AppTheme.colors.text, modifier = Modifier.semantics { heading() })
    var tab by remember { mutableIntStateOf(0) }
    PillTabs(listOf("Daily", "Periodic", "As needed"), tab, { tab = it })
    var opt by remember { mutableIntStateOf(1) }
    Text("Daily", style = AppTheme.type.label, color = AppTheme.colors.text)
    Column(verticalArrangement = Arrangement.spacedBy(Space[3])) {
        listOf("1 time, Daily", "2 times, Daily", "3 times, Daily", "More than 3 times, Daily", "Custom, Daily Pattern")
            .forEachIndexed { i, s -> OptionRow(s, opt == i, { opt = i }) }
    }
    Text("Periodic", style = AppTheme.type.label, color = AppTheme.colors.text)
    Column(verticalArrangement = Arrangement.spacedBy(Space[3])) {
        listOf("Every X days", "Specific days of the week", "Active / rest cycle (e.g. 21 on, 7 off)")
            .forEachIndexed { i, s -> OptionRow(s, opt == 10 + i, { opt = 10 + i }) }
    }
}

@Composable
private fun RecordScreen() {
    ScreenHeader("Record", actionIcon = Icons.Outlined.IosShare, actionLabel = "Share report")
    val full = setOf(1, 4, 5, 6, 7, 8, 11, 12, 15); val high = setOf(13, 19); val part = setOf(18, 20, 21)
    MonthCalendar(
        month = "March", summary = "Monthly adherence · 92%",
        weekdays = listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT"), leadingBlanks = 5,
        days = (1..31).map { d ->
            val lvl = when { d > 22 -> DayLevel.Future; d in full -> DayLevel.Full; d in high -> DayLevel.High; d in part -> DayLevel.Partial; else -> DayLevel.None }
            CalendarDay(d, lvl, "March $d, ${lvl.name}")
        },
        today = 22, onPrev = {}, onNext = {}, onDay = {}, onDetails = {},
    )
    SectionHeader("Recent Log")
    GroupedList(rows = listOf(
        { LogRow("Omega-3 1000 mg", "Today · 07:04 AM", ChipStatus.Taken) },
        { LogRow("Atorvastatin 20 mg", "Yesterday · 09:12 PM", ChipStatus.Taken) },
    ))
}

@Composable
private fun HealthScreen() {
    ScreenHeader("Health", actionIcon = Icons.Outlined.IosShare, actionLabel = "Share report")
    ChartCard("Daily Water", "42 oz, today", {}) {
        BarChart(listOf(40f, 15f, 15f, 40f, 40f, 58f, 58f), listOf("S", "M", "T", "W", "T", "F", "S"), listOf(0, 30, 60),
            a11y = "Daily water, last 7 days", goal = 30f)
    }
    ChartCard("Mood", "Good, today", {}) {
        LineChart(listOf(2f, 2f, 3.5f, 3.5f, 5f), listOf("4/3", "4/4", "4/5", "4/6", "4/7"), listOf(1, 3, 5), a11y = "Mood, last 5 days, rising to 5")
    }
    ChartCard("Sleep & Vitals", null, {}) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space[2])) {
            VitalTile("Sleep", "7h 40m", Modifier.weight(1f))
            VitalTile("BP", "118/76", Modifier.weight(1f))
            VitalTile("Glucose", "94 mg", Modifier.weight(1f))
        }
    }
}

@Composable
private fun CareScreen() {
    val c = AppTheme.colors
    ScreenHeader("Care", actionIcon = Icons.Outlined.Settings, actionLabel = "Settings")
    ProfileHeader("Claire (Me)", "4 active meds · 96% adherence", "C", c.avatarPink, {})
    SectionHeader("Dependents", actionLabel = "Add dependent", actionIcon = true)
    GroupedList(rows = listOf(
        { PersonRow("Luna Claire", "Zyrtec, Tylenol, Pedialyte", { Avatar("L", c.avatarYellow, fg = c.warning) }, {}) },
        { PersonRow("Coco", "Rimadyl (Carprofen)", { Avatar("🐶", c.avatarBlue) }, {}) },
        { PersonRow("Mom", "Lisinopril, Atorvastatin", { Avatar("M", c.avatarMint, fg = c.success) }, {}) },
    ))
    SectionHeader("Caregivers", actionLabel = "Invite")
    GroupedList(rows = listOf(
        { PersonRow("David", "Spouse · Missed dose alerts on", { Avatar("D", c.avatarBlue) }, {}, trailing = { StatusPill(ChipStatus.Taken, text = "Active") }) },
    ))
}

@Composable
private fun Primitives(dark: Boolean, setDark: (Boolean) -> Unit) {
    val c = AppTheme.colors
    Text("Primitives", style = AppTheme.type.display, color = c.text, modifier = Modifier.padding(top = Space[5]))
    Row(horizontalArrangement = Arrangement.spacedBy(Space[2])) {
        AppButton("Take now", {}); AppButton("Snooze 5m", {}, variant = ButtonVariant.Tonal); AppButton("Edit", {}, variant = ButtonVariant.Ghost)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Space[2])) {
        AppButton("Cancel", {}, variant = ButtonVariant.Secondary); AppButton("Delete", {}, variant = ButtonVariant.Danger); AppButton("Saving", {}, loading = true)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Space[2]), verticalAlignment = Alignment.CenterVertically) {
        AppIconButton(Icons.Outlined.Settings, "Settings", {})
        AppIconButton(Icons.Rounded.Check, "Mark taken", {}, style = IconButtonStyle.Tonal)
        AppIconButton(Icons.Rounded.Medication, "Add", {}, style = IconButtonStyle.Filled)
        AppButton("Disabled", {}, enabled = false)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Space[2])) {
        StatusPill(ChipStatus.Taken); StatusPill(ChipStatus.Due); StatusPill(ChipStatus.Snoozed); StatusPill(ChipStatus.Missed)
    }
    val days = remember { mutableStateListOf(true, false, true, false, true, false, false) }
    ChoiceChips(listOf("M", "T", "W", "T", "F", "S", "S"), { days[it] }, { days[it] = !days[it] },
        a11yLabels = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"))
    var name by remember { mutableStateOf("Amoxicillin") }
    AppTextField(name, { name = it }, "Medicine name", modifier = Modifier.fillMaxWidth())
    AppTextField("", {}, "Strength", suffix = "mg", error = "Enter a number", modifier = Modifier.fillMaxWidth())
    var amt by remember { mutableDoubleStateOf(1.5) }
    Stepper(amt, { amt = it }, step = 0.5, unit = "tablets", label = "Amount per dose", min = 0.5)
    TimeChip("8:00 AM", "1 capsule", {}, modifier = Modifier.fillMaxWidth())
    PermissionCard("Exact alarms", "Lets reminders ring at the exact minute, even when the phone is idle.", PermissionState.NotGranted, {}, icon = Icons.Rounded.Alarm)
    PermissionCard("Notifications", "Needed to show reminders.", PermissionState.Granted, {}, icon = Icons.Rounded.Notifications)
    PermissionCard("Battery optimisation", "Some phones stop apps in the background. Turn it off for this app.", PermissionState.DeniedPermanently, {}, required = false, icon = Icons.Rounded.BatteryAlert)
    AppCard(padding = 0.dp) {
        var hide by remember { mutableStateOf(true) }
        SettingsRow("Dark theme", SettingsRowKind.Toggle, checked = dark, onCheckedChange = setDark)
        SettingsRow("Hide medicine names", SettingsRowKind.Toggle, subtitle = "On the lock screen and in notifications", checked = hide, onCheckedChange = { hide = it })
        SettingsRow("Alarm sound", SettingsRowKind.Value, value = "Gentle rise")
        SettingsRow("Delete all data", SettingsRowKind.Destructive)
    }
    EmptyState(Icons.Rounded.Medication, "No medicines yet", "Add your first medicine and we'll remind you when it's time.", actionLabel = "Add medicine")
}

@Composable
private fun AlarmSample() {
    val c = AppTheme.colors
    Column(
        Modifier.fillMaxWidth().padding(top = Space[5]).background(c.alarmBg, RoundedCornerShape(Radius.xl)).padding(Space[6]),
        verticalArrangement = Arrangement.spacedBy(Space[3]),
    ) {
        Text("08:00", style = AppTheme.type.alarmTime, color = c.onAlarm)
        Text("Time for 2 medicines", style = AppTheme.type.headline, color = c.onAlarm)
        Text("Lisinopril 10 mg · 1 tablet\nVitamin D3 2000 IU · with breakfast", style = AppTheme.type.bodySm, color = c.onAlarmMuted)
        Spacer(Modifier.height(Space[2]))
        AlarmActionButton("I took them", AlarmActionKind.Take, {}, icon = Icons.Rounded.Check)
        AlarmActionButton("Snooze 5m", AlarmActionKind.Snooze, {}, icon = Icons.Rounded.Snooze)
        AlarmActionButton("Skip this time", AlarmActionKind.Skip, {})
    }
}
