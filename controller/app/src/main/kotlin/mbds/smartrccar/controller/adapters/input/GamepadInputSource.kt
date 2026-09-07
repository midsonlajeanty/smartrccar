package mbds.smartrccar.controller.adapters.input

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.roundToInt
import mbds.smartrccar.controller.domain.DriveInput
import mbds.smartrccar.controller.ports.InputSource

private const val DEAD_ZONE = 0.12f
private const val FULL = 100

/**
 * A Bluetooth gamepad. Android delivers these events with nothing installed,
 * which is why this is a handful of lines rather than a library.
 *
 * Left stick steers, triggers accelerate and reverse, L1 with R1 stops. The
 * two shoulder buttons together are deliberate: neither is reachable by
 * accident while the thumbs are on the sticks.
 */
class GamepadInputSource : InputSource {
    private val current = MutableStateFlow(DriveInput.NEUTRAL)
    private var leftShoulder = false
    private var rightShoulder = false

    @Volatile var deviceName: String? = null
        private set

    override val name: String get() = deviceName ?: "gamepad"

    override fun inputs(): Flow<DriveInput> = current.asStateFlow()

    /** True when the event was a gamepad one and has been consumed. */
    fun onMotionEvent(event: MotionEvent): Boolean {
        if (!event.isFromGamepad()) return false
        deviceName = event.device?.name

        val steering = event.centeredAxis(MotionEvent.AXIS_X)
        val forward = event.axisValue(MotionEvent.AXIS_RTRIGGER)
        val backward = event.axisValue(MotionEvent.AXIS_LTRIGGER)

        current.value = current.value
            .steered((steering * FULL).roundToInt())
            .throttled(((forward - backward) * FULL).roundToInt())
        return true
    }

    fun onKeyEvent(event: KeyEvent): Boolean {
        if (!event.isFromGamepad()) return false
        deviceName = event.device?.name
        val pressed = event.action == KeyEvent.ACTION_DOWN

        when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_L1 -> leftShoulder = pressed
            KeyEvent.KEYCODE_BUTTON_R1 -> rightShoulder = pressed
            KeyEvent.KEYCODE_BUTTON_Y -> if (pressed) toggleHeadlights()
            KeyEvent.KEYCODE_BUTTON_X -> current.value = current.value.copy(horn = pressed)
            else -> return false
        }

        if (leftShoulder && rightShoulder) {
            current.value = current.value.copy(emergencyStop = true, throttle = 0)
        }
        return true
    }

    fun releaseEmergencyStop() {
        current.value = current.value.copy(emergencyStop = false)
    }

    fun forget() {
        deviceName = null
        current.value = DriveInput.NEUTRAL
    }

    private fun toggleHeadlights() {
        current.value = current.value.copy(headlights = !current.value.headlights)
    }

    private fun MotionEvent.centeredAxis(axis: Int): Float {
        val value = axisValue(axis)
        return if (abs(value) < DEAD_ZONE) 0f else value
    }

    private fun MotionEvent.axisValue(axis: Int): Float = getAxisValue(axis)

    private fun MotionEvent.isFromGamepad(): Boolean = isGamepadSource(source)

    private fun KeyEvent.isFromGamepad(): Boolean = isGamepadSource(source)

    private fun isGamepadSource(source: Int): Boolean =
        source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
}
