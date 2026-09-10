package mbds.smartrccar.controller.domain

import kotlin.math.abs
import kotlin.math.roundToInt

/** The gamepad axes this app knows how to read. */
enum class GamepadAxis {
    LeftStickX,
    LeftStickY,
    RightStickX,
    RightStickY,
    LeftTrigger,
    RightTrigger,
    Brake,
    Gas,
    RX,
    RY,
}

/**
 * Which axes carry forward and reverse on the pad in hand.
 *
 * No two pads agree. A DualSense reports its triggers on LeftTrigger and
 * RightTrigger when Android has its driver, and on RX and RY when it falls
 * back to plain HID, so reading a fixed pair is how a pad ends up with no
 * throttle at all.
 */
data class ThrottleAxes(
    val forward: GamepadAxis,
    val reverse: GamepadAxis,
    /** The stick a thumb pushes to accelerate, never the one that steers. */
    val stick: GamepadAxis = GamepadAxis.RightStickY,
) {
    companion object {
        /**
         * No trigger pair: the same axis on both sides, so the trigger term
         * cancels to nothing and the stick carries the whole command.
         */
        private val NO_TRIGGERS =
            ThrottleAxes(GamepadAxis.LeftStickY, GamepadAxis.LeftStickY)

        private val PAIRS = listOf(
            ThrottleAxes(GamepadAxis.RightTrigger, GamepadAxis.LeftTrigger),
            ThrottleAxes(GamepadAxis.Gas, GamepadAxis.Brake),
            ThrottleAxes(GamepadAxis.RY, GamepadAxis.RX),
        )

        fun of(available: Set<GamepadAxis>): ThrottleAxes {
            val triggers =
                PAIRS.firstOrNull { it.forward in available && it.reverse in available }
                    ?: NO_TRIGGERS
            // Steering owns the left stick. Accelerating on the same one makes
            // every turn a nudge on the throttle, so the right stick is used
            // whenever the pad has one.
            val stick =
                if (GamepadAxis.RightStickY in available) GamepadAxis.RightStickY
                else GamepadAxis.LeftStickY
            return triggers.copy(stick = stick)
        }
    }
}

/**
 * One pad's readings turned into the driver's intent. Pure on purpose: this
 * decides where the car goes, so it is tested on the JVM without a device.
 */
class GamepadMapping(val throttleAxes: ThrottleAxes, deadZone: Float) {

    private val deadZone = deadZone.coerceIn(MIN_DEAD_ZONE, MAX_DEAD_ZONE)

    fun steering(x: Float): Int = percent(live(x))

    /**
     * Triggers and stick both accelerate, and the one pushed further wins. A
     * thumb resting on the stick therefore never fights a squeezed trigger.
     */
    fun throttle(forward: Float, reverse: Float, stickY: Float): Int {
        // Zero when the pad has no triggers: forward and reverse are then the
        // same axis, and the stick term below carries the whole command.
        val triggers = live(forward) - live(reverse)
        // A stick pushed forward reads negative on Android. The car disagrees.
        val stick = -live(stickY)
        return percent(if (abs(stick) > abs(triggers)) stick else triggers)
    }

    private fun live(value: Float): Float = if (abs(value) < deadZone) 0f else value

    private fun percent(value: Float): Int = (value.coerceIn(-1f, 1f) * FULL).roundToInt()

    companion object {
        const val MIN_DEAD_ZONE = 0.05f
        const val MAX_DEAD_ZONE = 0.30f
        private const val FULL = 100
    }
}
