package dev.aums.blink.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * AUMS Blink palette — "ink and paper with one warm spark".
 *
 * Three families only:
 *  - Ink:    deep petrol, used for text and the primary brand surface.
 *  - Paper:  warm, low-chroma neutrals for the ground and cards.
 *  - Spark:  one vermilion accent, reserved for eyebrows, badges and selection.
 *
 * Values are hand-picked rather than tonal-palette generated so the warm
 * neutrals stay warm in both themes. Every text pair below clears 4.5:1;
 * outline tones clear 3:1 against their own surface.
 */

// Ink — deep petrol
val Ink900 = Color(0xFF102229)
val Ink800 = Color(0xFF16303A)
val Ink600 = Color(0xFF33515B)
val Ink400 = Color(0xFF5D7880)
val Ink200 = Color(0xFFA8BCC2)
val InkMist = Color(0xFFD3E2E4)

// Paper — warm neutral ground (light theme)
val Paper50 = Color(0xFFFCF9F2)
val Paper100 = Color(0xFFF8F4EB)
val Paper200 = Color(0xFFEFE8DA)
val Paper300 = Color(0xFFE9E2D4)
val Paper400 = Color(0xFFE4DBCC)
val PaperOutline = Color(0xFF8A7F72)
val PaperOutlineVariant = Color(0xFFD9D0C1)
val PaperInverse = Color(0xFF23343B)

// Spark — vermilion accent
val Spark600 = Color(0xFFB5411C)
val Spark800 = Color(0xFF7A2B0C)
val Spark900 = Color(0xFF5E1B04)
val Spark200 = Color(0xFFF6CFBC)
val Spark150 = Color(0xFFF8DACB)

// Night — ink ground (dark theme)
val Night900 = Color(0xFF0B1215)
val Night850 = Color(0xFF070C0E)
val Night800 = Color(0xFF101A1E)
val Night750 = Color(0xFF141F24)
val Night700 = Color(0xFF1A262B)
val Night600 = Color(0xFF213035)
val Night500 = Color(0xFF293940)
val NightOutline = Color(0xFF6F7C80)
val NightOutlineVariant = Color(0xFF2C3A40)
val NightPetrol = Color(0xFF9DCBD4)
val NightPetrolDeep = Color(0xFF1E4049)
val NightPetrolMist = Color(0xFFC6E6EC)
val NightSand = Color(0xFFDCC3AE)
val NightClay = Color(0xFF5A3320)
val NightSpark = Color(0xFFF0A182)
val NightSparkDeep = Color(0xFF6E2A10)
val NightSparkMist = Color(0xFFFBD9C9)
val NightInk = Color(0xFFE9E3D6)
val NightInkVariant = Color(0xFFA9B4B4)

// Support
val ErrorLight = Color(0xFFB3261E)
val ErrorContainerLight = Color(0xFFF9DEDC)
val OnErrorContainerLight = Color(0xFF410E0B)
val ErrorDark = Color(0xFFF2B8B5)
val ErrorContainerDark = Color(0xFF8C1D18)
val OnErrorDark = Color(0xFF601410)
val NightErrorText = Color(0xFFF9DEDC)
