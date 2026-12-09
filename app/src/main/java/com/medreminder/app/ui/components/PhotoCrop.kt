package com.medreminder.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.medreminder.app.R
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Space
import kotlin.math.roundToInt

/**
 * Frame a profile photo before saving: drag to move, pinch to zoom; the circle shows exactly
 * what the avatar will look like. [onSave] gets the chosen square in [bitmap] pixels.
 */
@Composable
fun PhotoCropDialog(bitmap: Bitmap, onCancel: () -> Unit, onSave: (left: Int, top: Int, side: Int) -> Unit) {
    val c = AppTheme.colors
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    var zoom by remember { mutableFloatStateOf(1f) }
    var ox by remember { mutableFloatStateOf(0f) }
    var oy by remember { mutableFloatStateOf(0f) }
    val pickRef = remember { arrayOfNulls<() -> Unit>(1) } // set by the frame below, used by "Use photo"
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding().padding(Space[4]),
            verticalArrangement = Arrangement.spacedBy(Space[5], Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.photo_crop_title), style = AppTheme.type.headline, color = Color.White, modifier = Modifier.padding(top = Space[2]))
            BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f)) {
                val view = constraints.maxWidth.toFloat()
                val ring = view * 0.9f // circle diameter
                val base = ring / minOf(bitmap.width, bitmap.height)
                val scale = base * zoom
                val w = bitmap.width * scale
                val h = bitmap.height * scale
                // keep the circle always covered by the photo
                // (max with 0: when a side exactly fits the circle, float rounding can make the range negative)
                val limX = maxOf(0f, (w - ring) / 2)
                val limY = maxOf(0f, (h - ring) / 2)
                fun clampX(x: Float) = x.coerceIn(-limX, limX)
                fun clampY(y: Float) = y.coerceIn(-limY, limY)
                Canvas(
                    Modifier.fillMaxSize().clipToBounds().pointerInput(bitmap) {
                        detectTransformGestures { _, pan, z, _ ->
                            zoom = (zoom * z).coerceIn(1f, 6f)
                            // keep the offset inside the limits for the new zoom, so dragging back is never "sticky"
                            val sc = base * zoom
                            val lx = maxOf(0f, (bitmap.width * sc - ring) / 2)
                            val ly = maxOf(0f, (bitmap.height * sc - ring) / 2)
                            ox = (ox + pan.x).coerceIn(-lx, lx); oy = (oy + pan.y).coerceIn(-ly, ly)
                        }
                    },
                ) {
                    val left = size.width / 2 - w / 2 + clampX(ox)
                    val top = size.height / 2 - h / 2 + clampY(oy)
                    drawImage(image, dstOffset = IntOffset(left.roundToInt(), top.roundToInt()), dstSize = IntSize(w.roundToInt(), h.roundToInt()))
                    val hole = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(androidx.compose.ui.geometry.Rect(Offset.Zero, size))
                        addOval(androidx.compose.ui.geometry.Rect(center, ring / 2))
                    }
                    drawPath(hole, Color.Black.copy(alpha = 0.6f))
                    drawCircle(Color.White, ring / 2, center, style = Stroke(2.dp.toPx()))
                }
                // what the circle covers, in bitmap pixels
                val pick = {
                    val left = view / 2 - w / 2 + clampX(ox)
                    val top = view / 2 - h / 2 + clampY(oy)
                    val srcLeft = ((view / 2 - ring / 2) - left) / scale
                    val srcTop = ((view / 2 - ring / 2) - top) / scale
                    onSave(srcLeft.roundToInt(), srcTop.roundToInt(), (ring / scale).roundToInt())
                }
                pickRef[0] = pick
            }
            Text(stringResource(R.string.photo_crop_hint), style = AppTheme.type.bodySm, color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space[3])) {
                AppButton(stringResource(R.string.cancel), onCancel, variant = ButtonVariant.Tonal, modifier = Modifier.weight(1f))
                AppButton(stringResource(R.string.photo_crop_use), { pickRef[0]?.invoke() }, modifier = Modifier.weight(1f))
            }
        }
    }
}

