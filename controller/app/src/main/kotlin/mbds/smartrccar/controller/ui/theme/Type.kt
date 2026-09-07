package mbds.smartrccar.controller.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * The five text sizes of the handover, and no sixth one.
 *
 * Above the video nothing is lighter than weight 700 and nothing is smaller
 * than 12 sp. The design calls for Barlow and JetBrains Mono; they are not
 * bundled yet, so the system families stand in and the weights carry the
 * hierarchy on their own.
 */
object RcType {
    /** Speed, and only speed. */
    val Speed = TextStyle(fontSize = 62.sp, fontWeight = FontWeight.Black)

    /** Speed when the gamepad frees the screen. */
    val SpeedLarge = TextStyle(fontSize = 116.sp, fontWeight = FontWeight.Black)

    /** The title of a central card. */
    val StateTitle = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Black)

    /** Any figure the driver reads while moving. */
    val Value = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold)

    /** Labels, always spaced out. */
    val Label = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 2.sp,
    )

    /** Quiet telemetry. The absolute floor. */
    val Telemetry = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        fontFamily = FontFamily.Monospace,
    )

    /** Sentences under a card title. */
    val Body = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium)

    /** The pairing keypad digits. */
    val Key = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold)
}
