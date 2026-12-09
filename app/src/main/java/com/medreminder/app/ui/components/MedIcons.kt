package com.medreminder.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Vaccines
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Hand-drawn pill glyphs: Material has no plain tablet or capsule, only the bottle with a cross. */
object MedIcons {
    private val ink = SolidColor(Color.Black)

    private fun capsule(filled: Boolean) = ImageVector.Builder("Capsule${if (filled) "Filled" else ""}", 24.dp, 24.dp, 24f, 24f).apply {
        group(rotate = -45f, pivotX = 12f, pivotY = 12f) {
            if (filled) path(fill = ink) { // left half solid
                moveTo(12f, 7.5f); lineTo(7.5f, 7.5f)
                arcTo(4.5f, 4.5f, 0f, false, false, 7.5f, 16.5f)
                lineTo(12f, 16.5f); close()
            }
            path(stroke = ink, strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round) {
                moveTo(7.5f, 7.5f); lineTo(16.5f, 7.5f)
                arcTo(4.5f, 4.5f, 0f, false, true, 16.5f, 16.5f)
                lineTo(7.5f, 16.5f)
                arcTo(4.5f, 4.5f, 0f, false, true, 7.5f, 7.5f); close()
                moveTo(12f, 7.5f); lineTo(12f, 16.5f)
            }
        }
    }.build()

    /** Two-tone capsule, outlined. */
    val Capsule: ImageVector by lazy { capsule(false) }

    /** Capsule with one half filled (selected tab). */
    val CapsuleFilled: ImageVector by lazy { capsule(true) }

    /** Round tablet with a score line. */
    val Tablet: ImageVector by lazy {
        ImageVector.Builder("Tablet", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                // top face
                moveTo(3f, 10f)
                arcTo(9f, 4.5f, 0f, true, true, 21f, 10f)
                arcTo(9f, 4.5f, 0f, true, true, 3f, 10f); close()
                // edge
                moveTo(3f, 10f); lineTo(3f, 13.5f)
                arcTo(9f, 4.5f, 0f, false, false, 21f, 13.5f)
                lineTo(21f, 10f)
                // score line
                moveTo(8.5f, 10f); lineTo(15.5f, 10f)
            }
        }.build()
    }

    /** Syrup bottle: cap, shoulders, body with the liquid level filled. */
    val Liquid: ImageVector by lazy {
        ImageVector.Builder("Liquid", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = ink) { // liquid
                moveTo(7f, 13f); lineTo(17f, 13f); lineTo(17f, 19f)
                arcTo(1f, 1f, 0f, false, true, 16f, 20f); lineTo(8f, 20f)
                arcTo(1f, 1f, 0f, false, true, 7f, 19f); close()
            }
            path(stroke = ink, strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9f, 2.5f); lineTo(15f, 2.5f); lineTo(15f, 6f); lineTo(9f, 6f); close() // cap
                moveTo(10f, 6f); lineTo(10f, 8f)
                lineTo(8f, 8f); arcTo(2f, 2f, 0f, false, false, 6f, 10f)
                lineTo(6f, 19f); arcTo(2f, 2f, 0f, false, false, 8f, 21f)
                lineTo(16f, 21f); arcTo(2f, 2f, 0f, false, false, 18f, 19f)
                lineTo(18f, 10f); arcTo(2f, 2f, 0f, false, false, 16f, 8f)
                lineTo(14f, 8f); lineTo(14f, 6f)
            }
        }.build()
    }

    /** The glyph for a medicine's form, the same one the Add-medicine form picker shows. */
    fun forUnit(unit: String?): ImageVector = when (unit) {
        "capsule" -> Capsule
        "ml" -> Liquid
        "drop" -> Icons.Outlined.WaterDrop
        "puff" -> Icons.Outlined.Air
        "unit" -> Icons.Outlined.Vaccines
        else -> Tablet
    }
}
