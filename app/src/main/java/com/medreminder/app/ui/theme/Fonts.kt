package com.medreminder.app.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.medreminder.app.R

// Families from the owner's UI sample (SIL OFL 1.1, licences in assets/licenses):
//   Rubik (display), Plus Jakarta Sans (body), Spline Sans Mono (times, timer, counts).
// Static files per weight, cut from the official variable fonts with fontTools' instancer.
// (Variable font resources are cached by resource id on Android, so every weight rendered
// as whichever loaded first; one file per weight avoids that.)

val FontDisplay = FontFamily(
    Font(R.font.rubik_medium, FontWeight.Medium),
    Font(R.font.rubik_semibold, FontWeight.SemiBold),
    Font(R.font.rubik_bold, FontWeight.Bold),
)

val FontBody = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
)

val FontMono = FontFamily(
    Font(R.font.spline_sans_mono_medium, FontWeight.Medium),
    Font(R.font.spline_sans_mono_semibold, FontWeight.SemiBold),
)
