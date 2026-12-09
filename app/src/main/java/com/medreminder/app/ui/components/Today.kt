package com.medreminder.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.medreminder.app.R
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Radius
import com.medreminder.app.ui.theme.Size
import com.medreminder.app.ui.theme.Space

/**
 * Today hero (S02 top / in-app version of the S09 alarm): prompt bubble, countdown ring,
 * "+1 min", the due medicine, Snooze / Take. The mascot slot is for an ORIGINAL character
 * (an original character, drawn in the brand step).
 */
@Composable
fun ReminderHeroCard(
    prompt: String,
    remaining: String,          // "04 : 58"
    remainingA11y: String,      // "4 minutes 58 seconds left"
    progress: Float,            // 0..1 of the countdown still left
    medTitle: String,
    medDetail: String,
    medTime: String,
    onAddMinute: () -> Unit,
    onSnooze: () -> Unit,
    onTake: () -> Unit,
    modifier: Modifier = Modifier,
    page: Int = 0,
    pageCount: Int = 1,
    snoozeLabel: String = stringResource(R.string.action_snooze),
    mascot: (@Composable () -> Unit)? = null,
) {
    val c = AppTheme.colors
    AppCard(modifier) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space[4])) {
            if (pageCount > 1) PageDots(page, pageCount)
            Box(
                Modifier.widthIn(max = 260.dp).background(c.surfaceSunken, RoundedCornerShape(Radius.lg))
                    .padding(horizontal = Space[5], vertical = Space[3])
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Text(prompt, style = AppTheme.type.title, color = c.text, textAlign = TextAlign.Center)
            }
            CountdownRing(progress, remaining, remainingA11y, onAddMinute, mascot)
            Row(
                Modifier.fillMaxWidth().background(c.surfaceSunken, RoundedCornerShape(Radius.md)).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBadge(com.medreminder.app.ui.components.MedIcons.Capsule, c.accent, c.avatarBlue, size = 32.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(medTitle, style = AppTheme.type.label, color = c.text)
                    Text(medDetail, style = AppTheme.type.labelSm, color = c.textMuted)
                }
                Text(medTime, style = AppTheme.type.monoSm, color = c.accent)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppButton(snoozeLabel, onSnooze, variant = ButtonVariant.Tonal, modifier = Modifier.weight(1f))
                AppButton(stringResource(R.string.action_take_now), onTake, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun CountdownRing(
    progress: Float,
    remaining: String,
    remainingA11y: String,
    onAddMinute: () -> Unit,
    mascot: (@Composable () -> Unit)? = null,
) {
    val c = AppTheme.colors
    Box(Modifier.size(Size.timerRing), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.fillMaxSize().padding(Size.timerStroke / 2).semantics {
                contentDescription = remainingA11y
                progressBarRangeInfo = ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
            },
        ) {
            val stroke = Stroke(Size.timerStroke.toPx(), cap = StrokeCap.Round)
            drawArc(c.surfaceSunken2, 0f, 360f, useCenter = false, style = Stroke(Size.timerStroke.toPx()))
            drawArc(c.accentTrack, -90f, 360f * progress.coerceIn(0f, 1f), useCenter = false, style = stroke)
        }
        if (mascot != null) Box(Modifier.align(Alignment.TopCenter).offset(y = (-8).dp)) { mascot() }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space[2])) {
            Text(remaining, style = AppTheme.type.monoLg, color = c.text)
            AppButton(stringResource(R.string.action_add_minute), onAddMinute, variant = ButtonVariant.Tonal, size = ButtonSize.Sm, icon = Icons.Rounded.Add)
        }
    }
}

@Composable
fun PageDots(page: Int, count: Int, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            Box(Modifier.size(if (i == page) 8.dp else 6.dp).background(if (i == page) c.text else c.border, CircleShape))
        }
    }
}

/** Placeholder until the brand character is drawn: a plain pill glyph. */
@Composable
fun MascotPlaceholder() {
    val c = AppTheme.colors
    IconBadge(com.medreminder.app.ui.components.MedIcons.Capsule, c.onAccent, c.accent, size = 44.dp)
}
