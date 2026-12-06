package com.shidda.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.shidda.app.R

// Tajawal — Google Fonts, OFL licence. The only app font from Phase 0.
// Regular 400 / Medium 500 / Bold 700 / ExtraBold 800.
// Numbers during a workout use Bold/ExtraBold so they stay readable
// at a glance; body text uses Regular/Medium.
val Tajawal = FontFamily(
    Font(R.font.tajawal_regular, FontWeight.Normal),
    Font(R.font.tajawal_medium, FontWeight.Medium),
    Font(R.font.tajawal_bold, FontWeight.Bold),
    Font(R.font.tajawal_extrabold, FontWeight.ExtraBold),
)

val ShiddaTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = Tajawal, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = Tajawal, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = Tajawal, fontWeight = FontWeight.Bold, fontSize = 22.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = Tajawal, fontWeight = FontWeight.Bold, fontSize = 20.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = Tajawal, fontWeight = FontWeight.Bold, fontSize = 17.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = Tajawal, fontWeight = FontWeight.Normal, fontSize = 17.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = Tajawal, fontWeight = FontWeight.Normal, fontSize = 15.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = Tajawal, fontWeight = FontWeight.Medium, fontSize = 15.sp,
    ),
    // Big workout numbers: weight / reps / timer.
    displayMedium = TextStyle(
        fontFamily = Tajawal, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp,
    ),
)
