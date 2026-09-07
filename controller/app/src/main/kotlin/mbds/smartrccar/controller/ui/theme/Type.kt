package mbds.smartrccar.controller.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import mbds.smartrccar.controller.R

/**
 * The two families of the handover, bundled rather than downloaded: the demo
 * has to work on a network that may not let Google Fonts through, and a
 * fallback font would silently change every measurement on screen.
 */
val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold),
    Font(R.font.barlow_black, FontWeight.Black),
)

val JetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
)

/**
 * The five text sizes of the handover, and no sixth one.
 *
 * Above the video nothing is lighter than weight 700 and nothing is smaller
 * than 12 sp. Barlow carries everything the driver reads while
 * moving, JetBrains Mono the figures that must line up column by column.
 */
object RcType {
    /** Speed, and only speed. */
    val Speed = TextStyle(fontSize = 62.sp, fontWeight = FontWeight.Black, fontFamily = Barlow)

    /** Speed when the gamepad frees the screen. */
    val SpeedLarge = TextStyle(fontSize = 116.sp, fontWeight = FontWeight.Black, fontFamily = Barlow)

    /** The title of a central card. */
    val StateTitle = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Black, fontFamily = Barlow)

    /** Any figure the driver reads while moving. */
    val Value = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = Barlow)

    /** Labels, always spaced out. */
    val Label = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 2.sp,
        fontFamily = Barlow,
    )

    /** Quiet telemetry. The absolute floor. */
    val Telemetry = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        fontFamily = JetBrainsMono,
    )

    /** Sentences under a card title. */
    val Body = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, fontFamily = Barlow)

    /** The pairing keypad digits. */
    val Key = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMono)
}
