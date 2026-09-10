package mbds.smartrccar.controller.adapters.input

import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import mbds.smartrccar.controller.domain.DriveInput
import mbds.smartrccar.controller.domain.EmergencyLatch
import mbds.smartrccar.controller.domain.GamepadAxis
import mbds.smartrccar.controller.domain.GamepadMapping
import mbds.smartrccar.controller.domain.PadKey
import mbds.smartrccar.controller.domain.ThrottleAxes
import mbds.smartrccar.controller.ports.InputSource

private const val TAG = "Gamepad"

/** How far the stick travels before it counts as a menu press. */
private const val NAV_THRESHOLD = 0.6f

private val AXIS_IDS = mapOf(
    GamepadAxis.LeftStickX to MotionEvent.AXIS_X,
    GamepadAxis.LeftStickY to MotionEvent.AXIS_Y,
    GamepadAxis.RightStickX to MotionEvent.AXIS_Z,
    GamepadAxis.RightStickY to MotionEvent.AXIS_RZ,
    GamepadAxis.LeftTrigger to MotionEvent.AXIS_LTRIGGER,
    GamepadAxis.RightTrigger to MotionEvent.AXIS_RTRIGGER,
    GamepadAxis.Brake to MotionEvent.AXIS_BRAKE,
    GamepadAxis.Gas to MotionEvent.AXIS_GAS,
    GamepadAxis.RX to MotionEvent.AXIS_RX,
    GamepadAxis.RY to MotionEvent.AXIS_RY,
)

/** The pad currently in the driver's hands, and how to read it. */
data class Pad(val id: Int, val name: String, val mapping: GamepadMapping)

/**
 * A Bluetooth gamepad. Android delivers these events with nothing installed,
 * which is why this is a handful of lines rather than a library.
 *
 * Left stick steers, triggers accelerate and reverse, L1 with R1 stops. The
 * two shoulder buttons together are deliberate: neither is reachable by
 * accident while the thumbs are on the sticks. Options re-arms, once the
 * triggers are back at rest.
 */
class GamepadInputSource(
    private val manager: InputManager,
    private val latch: EmergencyLatch,
) : InputSource {

    private val current = MutableStateFlow(DriveInput.NEUTRAL)
    private val pad = MutableStateFlow<Pad?>(null)

    private var leftShoulder = false
    private var rightShoulder = false
    private var heldDirection: PadKey? = null

    private val presses = MutableSharedFlow<PadKey>(extraBufferCapacity = KEY_BUFFER)

    val connection: StateFlow<Pad?> = pad.asStateFlow()

    /** Menu presses, for the screens that have keys rather than a throttle. */
    val keys: SharedFlow<PadKey> = presses.asSharedFlow()

    val deviceName: String? get() = pad.value?.name

    override val name: String get() = deviceName ?: "gamepad"

    override fun inputs(): Flow<DriveInput> =
        combine(current, latch.stopped) { input, stopped -> input.copy(emergencyStop = stopped) }

    private val listener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = adopt(deviceId)

        override fun onInputDeviceChanged(deviceId: Int) = adopt(deviceId)

        override fun onInputDeviceRemoved(deviceId: Int) = drop(deviceId)
    }

    /** Pads paired before the app started are already there, so look now too. */
    fun watch() {
        manager.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))
        InputDevice.getDeviceIds().forEach(::adopt)
    }

    fun stopWatching() {
        manager.unregisterInputDeviceListener(listener)
    }

    /** True when the event was a gamepad one and has been consumed. */
    fun onMotionEvent(event: MotionEvent): Boolean {
        if (!isGamepadSource(event.source)) return false
        if (pad.value == null) adopt(event.deviceId)
        val active = pad.value ?: return false

        val axes = active.mapping.throttleAxes
        current.value = current.value
            .steered(active.mapping.steering(event.read(GamepadAxis.LeftStickX)))
            .throttled(
                active.mapping.throttle(
                    forward = event.read(axes.forward),
                    reverse = event.read(axes.reverse),
                    stickY = event.read(axes.stick),
                )
            )
        pushDirection(event.direction())
        return true
    }

    fun onKeyEvent(event: KeyEvent): Boolean {
        if (!isGamepadSource(event.source)) return false
        if (pad.value == null) adopt(event.deviceId)
        val pressed = event.action == KeyEvent.ACTION_DOWN

        when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_L1 -> leftShoulder = pressed
            KeyEvent.KEYCODE_BUTTON_R1 -> rightShoulder = pressed
            KeyEvent.KEYCODE_BUTTON_Y -> if (pressed) toggleHeadlights()
            KeyEvent.KEYCODE_BUTTON_X -> current.value = current.value.copy(horn = pressed)
            KeyEvent.KEYCODE_BUTTON_START -> if (pressed) rearm()
            KeyEvent.KEYCODE_DPAD_UP -> if (pressed) push(PadKey.Up)
            KeyEvent.KEYCODE_DPAD_DOWN -> if (pressed) push(PadKey.Down)
            KeyEvent.KEYCODE_DPAD_LEFT -> if (pressed) push(PadKey.Left)
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (pressed) push(PadKey.Right)
            KeyEvent.KEYCODE_BUTTON_A -> if (pressed) push(PadKey.Confirm)
            KeyEvent.KEYCODE_BUTTON_B -> if (pressed) push(PadKey.Cancel)
            else -> return false
        }

        if (leftShoulder && rightShoulder) latch.trip()
        return true
    }

    /**
     * Re-arming asks for the same deliberate gesture as the screen does: back
     * to neutral first, then a button no thumb rests on.
     */
    fun rearm(): Boolean {
        if (current.value.throttle != 0) return false
        latch.release()
        return true
    }

    private fun adopt(deviceId: Int) {
        val device = InputDevice.getDevice(deviceId) ?: return
        if (!isGamepadSource(device.sources)) return

        val axes = device.availableAxes()
        val mapping = GamepadMapping(ThrottleAxes.of(axes), device.restingSlack())
        pad.value = Pad(deviceId, device.name, mapping)
        Log.i(TAG, "adopted ${device.name}, axes $axes, throttle on ${mapping.throttleAxes}")
    }

    private fun drop(deviceId: Int) {
        if (pad.value?.id != deviceId) return
        Log.i(TAG, "lost ${pad.value?.name}, back to the screen")
        pad.value = null
        current.value = DriveInput.NEUTRAL
    }

    private fun push(key: PadKey) {
        presses.tryEmit(key)
    }

    /**
     * A stick held to one side is one press, not a stream of them. Android
     * already turns the D-pad hat into key events, so only the stick is read
     * here and nothing arrives twice.
     */
    private fun pushDirection(direction: PadKey?) {
        if (direction == heldDirection) return
        heldDirection = direction
        direction?.let(::push)
    }

    private fun MotionEvent.direction(): PadKey? {
        val x = read(GamepadAxis.LeftStickX)
        val y = read(GamepadAxis.LeftStickY)
        return when {
            x <= -NAV_THRESHOLD -> PadKey.Left
            x >= NAV_THRESHOLD -> PadKey.Right
            y <= -NAV_THRESHOLD -> PadKey.Up
            y >= NAV_THRESHOLD -> PadKey.Down
            else -> null
        }
    }

    private fun toggleHeadlights() {
        current.value = current.value.copy(headlights = !current.value.headlights)
    }

    private fun MotionEvent.read(axis: GamepadAxis): Float =
        AXIS_IDS[axis]?.let { getAxisValue(it) } ?: 0f

    private fun InputDevice.availableAxes(): Set<GamepadAxis> =
        AXIS_IDS.filterValues { id -> motionRanges.any { it.axis == id } }.keys

    /** What the pad itself calls its resting wobble, rather than a guess. */
    private fun InputDevice.restingSlack(): Float =
        getMotionRange(MotionEvent.AXIS_X)?.flat ?: GamepadMapping.MIN_DEAD_ZONE

    private fun isGamepadSource(source: Int): Boolean =
        source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK

    private companion object {
        const val KEY_BUFFER = 16
    }
}
