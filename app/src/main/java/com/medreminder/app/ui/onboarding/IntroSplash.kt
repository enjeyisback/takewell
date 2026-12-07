package com.medreminder.app.ui.onboarding

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.medreminder.app.R
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Navy = Color(0xFF13306B)
private val BlobBlue = Color(0xFFDDEEFD)
private val BlobBlueDeep = Color(0xFFC6E2FB)

/**
 * Cold-start intro, about 2 s: blobs drift in, the logo pops and rings, the name slides up, the illustration
 * rises, then everything fades into the app. Tap to skip. Skipped when the phone has animations turned off.
 * Drawn on white in both themes because the brand art is made for white.
 */
@Composable
fun IntroSplash(onFinished: () -> Unit) {
    val context = LocalContext.current
    val done by rememberUpdatedState(onFinished)
    val animationsOff = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    if (animationsOff) { LaunchedEffect(Unit) { done() }; return }

    val blobs = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.55f) }
    val logoAlpha = remember { Animatable(0f) }
    val ring = remember { Animatable(0f) }
    val word = remember { Animatable(0f) }
    val tagline = remember { Animatable(0f) }
    val illus = remember { Animatable(0f) }
    val exit = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        launch { blobs.animateTo(1f, tween(900, easing = LinearOutSlowInEasing)) }
        launch { logoAlpha.animateTo(1f, tween(250)) }
        launch { logoScale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow)) }
        launch {
            delay(550)
            // Two short swings, like the bell in the logo ringing.
            ring.animateTo(0f, keyframes {
                durationMillis = 600
                5f at 80; -5f at 200; 3.5f at 320; -2f at 440; 0f at 600
            })
        }
        launch { delay(320); word.animateTo(1f, tween(450, easing = FastOutSlowInEasing)) }
        launch { delay(650); tagline.animateTo(1f, tween(400)) }
        val rise = async { delay(480); illus.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
        rise.await()
        delay(650)
        exit.animateTo(0f, tween(280))
        done()
    }

    val density = LocalDensity.current
    val name = stringResource(R.string.app_name)
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = exit.value }
            .background(Color.White)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { done() }
            .semantics { contentDescription = name },
    ) {
        // Soft corner shapes, drifting in from outside the screen.
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height; val t = blobs.value
            val top = Path().apply {
                moveTo(0f, 0f); lineTo(w * 0.62f, 0f)
                cubicTo(w * 0.55f, h * 0.10f, w * 0.20f, h * 0.06f, 0f, h * 0.22f); close()
            }
            val bottom = Path().apply {
                moveTo(w, h); lineTo(w * 0.30f, h)
                cubicTo(w * 0.42f, h * 0.90f, w * 0.80f, h * 0.95f, w, h * 0.80f); close()
            }
            val shift = (1 - t) * w * 0.35f
            translate(-shift, -shift * 0.6f) { drawPath(top, BlobBlue.copy(alpha = t)) }
            translate(shift, shift * 0.6f) { drawPath(bottom, BlobBlueDeep.copy(alpha = t)) }
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.9f))
            Image(
                painterResource(R.drawable.splash_symbol), contentDescription = null,
                modifier = Modifier.fillMaxWidth(0.62f).graphicsLayer {
                    scaleX = logoScale.value; scaleY = logoScale.value; alpha = logoAlpha.value
                    rotationZ = ring.value
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.9f)
                },
            )
            Spacer(Modifier.height(20.dp))
            Image(
                painterResource(R.drawable.splash_wordmark), contentDescription = null,
                modifier = Modifier.fillMaxWidth(0.74f).graphicsLayer {
                    alpha = word.value; translationY = with(density) { (1 - word.value) * 24.dp.toPx() }
                },
            )
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.splash_tagline),
                style = TextStyle(color = Navy, fontSize = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.2.sp),
                modifier = Modifier.graphicsLayer { alpha = tagline.value },
            )
            Spacer(Modifier.weight(1f))
            Image(
                painterResource(R.drawable.splash_illustration), contentDescription = null,
                modifier = Modifier.fillMaxWidth(0.88f).graphicsLayer {
                    alpha = illus.value; translationY = with(density) { (1 - illus.value) * 64.dp.toPx() }
                },
            )
            Spacer(Modifier.weight(0.6f))
        }
    }
}
