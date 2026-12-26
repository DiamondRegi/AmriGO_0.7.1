package dev.aums.blink.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.aums.blink.R

/*
 * AmriGO brand surface — the design language from the Stitch sign-in screens.
 *
 * The brand runs on a near-black ink ground, one pale-teal primary, and a warm
 * bone text colour. Display type is Space Grotesk; everything else is Manrope.
 * Both families are bundled (OFL) so the screens render identically offline.
 *
 * This is scoped to the auth surface while the rest of the app is migrated
 * screen by screen; it deliberately does not replace `BlinkTheme`.
 */
object AmriGo {
    // Ground
    val Surface = Color(0xFF0C1215)
    val SurfaceContainer = Color(0xFF121A1E)

    // Text
    val OnSurface = Color(0xFFE8E3D7)
    val OnSurfaceVariant = Color(0xFF899496)
    val Muted = Color(0xFF717C7F)

    // Accent
    val Primary = Color(0xFFA6CAD3)
    val OnPrimary = Color(0xFF0C171C)
    val Secondary = Color(0xFF95ACB2)

    // Lines
    val Outline = Color(0xFF2F3A3F)
    val OutlineSubtle = Color(0xFF253338)

    // Failure
    val Error = Color(0xFFE4A487)

    // Severity accents
    val Warning = Color(0xFFE8C476)
    val Danger = Color(0xFFF28B82)

    /** Saturated yellow dot on course cards that have an incomplete assignment. */
    val Pending = Color(0xFFFFD400)

    /** Muted card ground used for the floating name-pill bar and sheets. */
    val SurfaceRaised = Color(0xFF162126)
}

private val SpaceGrotesk = FontFamily(
    Font(R.font.space_grotesk_bold, FontWeight.Bold),
)

private val Manrope = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_bold, FontWeight.Bold),
)

/** Type scale lifted one-for-one from the Stitch design tokens. */
object AmriGoType {
    /** Hero headline — `display-lg-mobile`. */
    val Display = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.4).sp,
    )

    /** Wordmark — `title-lg`. */
    val Wordmark = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
    )

    /** Field labels and the button — `label-md` / `label-lg`. */
    val Label = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
    )

    val Button = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    )

    /** Field text — `body-md`. */
    val Body = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    )

    /** Supporting copy — `body-sm`. */
    val BodySmall = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    )

    /** Toggle description — `label-sm`. */
    val Caption = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    )

    /** Card headings — `title-md`. */
    val Title = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
    )

    /** Uppercase section eyebrows — `label-sm`. */
    val Eyebrow = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        letterSpacing = 1.sp,
    )

    /** Small bold chip text — `label-sm` bold. */
    val Chip = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    )

    /** Tabular identifiers (roll number, counts). */
    val Mono = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    )

    /**
     * Grade-letter chip. Manrope bold keeps a round "O" clearly distinct from
     * a zero, unlike Space Grotesk where the two glyphs are nearly identical.
     */
    val Grade = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.6.sp,
    )

    /** Large SGPA letter in the Grades summary tile. */
    val SgpaLetter = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp,
    )
}
