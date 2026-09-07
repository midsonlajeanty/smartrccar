package mbds.smartrccar.controller.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The palette of the design handover. Six colours, each with one job.
 *
 * Nothing on this screen emits light: no glow, no white background, no light
 * blur. The rule is not decorative, it is what keeps a phone readable at arm's
 * length in daylight with a camera feed behind it.
 */
object RcColor {
    /** Backgrounds of pills and veils. Never a white background. */
    val Ink = Color(0xFF000000)

    /** Primary text and strokes, gauge fills. Always at full opacity. */
    val Paper = Color(0xFFFFFFFF)

    /** Degradation and limiting. 9.6:1 on black. */
    val Amber = Color(0xFFFFB000)

    /** Stop, lost link, edge hatching. Never on white. */
    val Red = Color(0xFFFF2D16)

    /** One-off confirmation only. Absent from the driving screen. */
    val Green = Color(0xFF00E36A)

    /** The only mid tone allowed, and only for quiet telemetry on an opaque
     *  black pill. Never for text that matters. */
    val Muted = Color(0xFF8E8E88)
}
