package com.medreminder.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.medreminder.app.App
import com.medreminder.app.MainActivity
import com.medreminder.app.R
import com.medreminder.app.data.DoseStatus
import com.medreminder.app.data.DoseWithMed
import com.medreminder.app.data.MedicationFull
import com.medreminder.app.ui.Format
import com.medreminder.app.ui.theme.DarkColors
import com.medreminder.app.ui.theme.LightColors
import kotlinx.coroutines.flow.first

// Widget colours come from the same tokens as the app (light / dark follow the launcher).
private fun cp(light: Color, dark: Color) = ColorProvider(day = light, night = dark)
private val Bg = cp(LightColors.surface, DarkColors.surface)
private val Text1 = cp(LightColors.text, DarkColors.text)
private val Muted = cp(LightColors.textMuted, DarkColors.textMuted)
private val Accent = cp(LightColors.accent, DarkColors.accent)
private val OnAccent = cp(LightColors.onAccent, DarkColors.onAccent)
private val Sunken = cp(LightColors.surfaceSunken, DarkColors.surfaceSunken)
private val Success = cp(LightColors.success, DarkColors.success)
private val Warning = cp(LightColors.onWarningSoft, DarkColors.onWarningSoft)

private data class Snapshot(val profileName: String, val doses: List<DoseWithMed>, val meds: List<MedicationFull>)

private suspend fun load(context: Context): Snapshot {
    val c = (context.applicationContext as App).container
    val id = c.settings.current().activeProfileId ?: c.repo.ensureSelf().id
    val profile = c.repo.getProfile(id) ?: c.repo.ensureSelf()
    val doses = c.repo.observeDay(profile.id, c.repo.today()).first()
    val meds = c.repo.observeMeds(profile.id).first()
    return Snapshot(profile.name, doses, meds)
}

/** Called after every dose write (see AlarmScheduler.rearm) so both widgets stay current. */
suspend fun refreshWidgets(context: Context) {
    runCatching { TodayWidget().updateAll(context); CabinetWidget().updateAll(context) }
}

private val doseKey = ActionParameters.Key<String>("dose")

/** ✓ on the widget: records the dose as taken (source "widget"), same guarded path as everywhere else. */
class TakeFromWidget : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[doseKey] ?: return
        (context.applicationContext as App).container.repo.take(listOf(id), "widget")
        refreshWidgets(context)
    }
}

/** S22 Today widget: progress and the open doses, each with a ✓. Tap anywhere else to open the app. */
class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = load(context)
        provideContent { TodayContent(context, snap) }
    }
}

@Composable
private fun TodayContent(context: Context, s: Snapshot) {
    val now = System.currentTimeMillis()
    val taken = s.doses.count { it.dose.status == DoseStatus.TAKEN }
    val open = s.doses.filter { it.dose.status in DoseStatus.OPEN }.take(3)
    Column(
        GlanceModifier.fillMaxSize().background(Bg).cornerRadius(24.dp).padding(14.dp).clickable(actionStartActivity<MainActivity>()),
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(context.getString(R.string.tab_today), style = TextStyle(color = Text1, fontSize = 16.sp, fontWeight = FontWeight.Bold), modifier = GlanceModifier.defaultWeight())
            Text(context.getString(R.string.today_progress, taken, s.doses.size), style = TextStyle(color = Muted, fontSize = 12.sp))
        }
        Spacer(GlanceModifier.height(8.dp))
        if (open.isEmpty()) {
            Text(
                context.getString(if (s.doses.isEmpty()) R.string.widget_nothing else R.string.widget_all_done),
                style = TextStyle(color = if (s.doses.isEmpty()) Muted else Success, fontSize = 14.sp),
            )
        }
        open.forEach { d ->
            val due = (d.dose.scheduledAt ?: Long.MAX_VALUE) <= now || d.dose.status == DoseStatus.RINGING
            Row(GlanceModifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) {
                    Text(Format.medTitle(d.medName, d.strength, d.strengthUnit), maxLines = 1, style = TextStyle(color = Text1, fontSize = 14.sp, fontWeight = FontWeight.Medium))
                    Text(
                        (d.dose.scheduledAt?.let(Format::time) ?: "") + " · " + Format.amount(d.dose.amount, d.doseUnit),
                        maxLines = 1, style = TextStyle(color = if (due) Warning else Muted, fontSize = 12.sp),
                    )
                }
                Box(
                    GlanceModifier.size(40.dp).background(if (due) Accent else Sunken).cornerRadius(20.dp)
                        .clickable(actionRunCallback<TakeFromWidget>(actionParametersOf(doseKey to d.dose.id)))
                        .semantics { contentDescription = context.getString(R.string.action_mark_taken, d.medName) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✓", style = TextStyle(color = if (due) OnAccent else Accent, fontSize = 18.sp, fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

/** S22 Cabinet widget: how many medicines, how many low on stock, next dose. */
class CabinetWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = load(context)
        provideContent { CabinetContent(context, snap) }
    }
}

@Composable
private fun CabinetContent(context: Context, s: Snapshot) {
    val active = s.meds.count { it.med.status == "active" }
    val low = s.meds.count { it.med.stockEnabled && it.med.stockQty != null && it.med.stockLowAt != null && it.med.stockQty <= it.med.stockLowAt }
    val next = s.doses.filter { it.dose.status in DoseStatus.OPEN && (it.dose.scheduledAt ?: 0) > System.currentTimeMillis() }.minByOrNull { it.dose.scheduledAt!! }
    Column(
        GlanceModifier.fillMaxSize().background(Bg).cornerRadius(24.dp).padding(14.dp).clickable(actionStartActivity<MainActivity>()),
    ) {
        Text(context.getString(R.string.medicines_title), style = TextStyle(color = Muted, fontSize = 12.sp))
        Text(active.toString(), style = TextStyle(color = Text1, fontSize = 32.sp, fontWeight = FontWeight.Bold))
        Spacer(GlanceModifier.height(4.dp))
        if (low > 0) Text(context.resources.getQuantityString(R.plurals.widget_low, low, low), style = TextStyle(color = Warning, fontSize = 12.sp, fontWeight = FontWeight.Medium))
        Text(
            next?.let { context.getString(R.string.widget_next, Format.time(it.dose.scheduledAt!!)) } ?: context.getString(R.string.widget_no_next),
            style = TextStyle(color = Muted, fontSize = 12.sp),
        )
        Spacer(GlanceModifier.width(1.dp))
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = TodayWidget() }
class CabinetWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = CabinetWidget() }
