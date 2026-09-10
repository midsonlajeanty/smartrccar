package mbds.smartrccar.controller.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Every measurement of the handover, in one place.
 *
 * The reference screen is 880 x 400 dp, landscape locked. These are thumb
 * sizes before they are layout numbers: a control the thumb cannot reach is
 * a control that does not exist.
 */
object RcDimen {
    /** Steering and throttle zones, one under each thumb. */

    /** The stop band running down each outer edge. */

    /** Thumb travel for full lock, either side of the contact point. */

    /** Thumb travel for full throttle, upward from the contact point. */

    /** The middle of the image carries no interactive element. */
    val FreeCentre = 280.dp

    /** Veils that make text readable over the video, and nothing else. */
    val TopVeil = 96.dp
    val BottomVeil = 120.dp

    /** Pairing keypad. */
    val KeyWidth = 64.dp
    val KeyHeight = 52.dp

    /** Anything the thumb must hit outside driving. */
    val SecondaryButtonHeight = 48.dp

    val PillPaddingHorizontal = 10.dp
    val PillPaddingVertical = 5.dp
    val PillCorner = 4.dp
    val ScreenPadding = 16.dp
    val HatchStroke = 2.dp
    val HatchGap = 9.dp

    /** The stop band is denser than the rest: 7 dp on, 7 dp off. */

    /** The steering joystick: the ring the thumb rests in, and its knob. */
    val JoystickSize = 168.dp
    val JoystickKnob = 62.dp

    /** The pedals, sized for a thumb rather than for a cursor. */
    val PedalWidth = 96.dp
    val PedalHeight = 172.dp
    val ReversePedalHeight = 64.dp

    val StopButtonSize = 76.dp
}

/** Timings. No loop, no blinking, no movement in the middle of the image. */
object RcMotion {
    const val TRANSITION_MS = 120
    const val GAMEPAD_HANDOVER_MS = 150

    /** A swipe only counts as a stop gesture within these bounds. */
    const val STOP_GESTURE_MAX_MS = 300L
    const val STOP_GESTURE_MIN_DP = 24f
    const val STOP_GESTURE_MIN_SPEED_DP_S = 300f
}
