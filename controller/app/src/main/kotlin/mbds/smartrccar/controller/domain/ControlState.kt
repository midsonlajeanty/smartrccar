package mbds.smartrccar.controller.domain

import mbds.smartrccar.contract.CarState as WireCarState
import mbds.smartrccar.contract.ControlCommand
import mbds.smartrccar.contract.Telemetry

/** Mirror of CarState in rc.proto, so the app never handles a raw int. */
enum class CarState {
    UNSPECIFIED,
    READY,
    DRIVING,
    FAILSAFE,
    LOW_BATTERY,
    ERROR,
    ;

    companion object {
        fun of(wire: WireCarState): CarState = when (wire) {
            WireCarState.CAR_STATE_UNSPECIFIED -> UNSPECIFIED
            WireCarState.CAR_STATE_READY -> READY
            WireCarState.CAR_STATE_DRIVING -> DRIVING
            WireCarState.CAR_STATE_FAILSAFE -> FAILSAFE
            WireCarState.CAR_STATE_LOW_BATTERY -> LOW_BATTERY
            WireCarState.CAR_STATE_ERROR -> ERROR
        }
    }
}

/**
 * What the driver is asking for. Bounds are checked here, so a DriveInput
 * that exists is one the car will accept.
 */
data class DriveInput(
    val steering: Int = 0,
    val throttle: Int = 0,
    val headlights: Boolean = false,
    val horn: Boolean = false,
    val emergencyStop: Boolean = false,
) {
    init {
        require(steering in Envelope.STEERING_MIN..Envelope.STEERING_MAX) {
            "steering out of range: $steering"
        }
        require(throttle in Envelope.THROTTLE_MIN..Envelope.THROTTLE_MAX) {
            "throttle out of range: $throttle"
        }
    }

    val flags: Int
        get() = (if (headlights) FLAG_HEADLIGHTS else 0) or
            (if (horn) FLAG_HORN else 0) or
            (if (emergencyStop) FLAG_ESTOP else 0)

    /** An emergency stop cuts the throttle here, before anything is sent. */
    fun sanitised(): DriveInput = if (emergencyStop) copy(throttle = 0) else this

    fun steered(value: Int): DriveInput =
        copy(steering = value.coerceIn(Envelope.STEERING_MIN, Envelope.STEERING_MAX))

    fun throttled(value: Int): DriveInput =
        copy(throttle = value.coerceIn(Envelope.THROTTLE_MIN, Envelope.THROTTLE_MAX))

    companion object {
        const val FLAG_HEADLIGHTS = 0x01
        const val FLAG_HORN = 0x02
        const val FLAG_ESTOP = 0x04

        val NEUTRAL = DriveInput()
    }
}

/**
 * Turns the driver's input into numbered commands. It is a plain object with
 * a counter: the thirty times a second belongs to the sender adapter, not
 * here, so this stays testable without a coroutine.
 */
class ControlStream(private val sessionStartMs: Long) {
    private var seq = 0

    fun next(input: DriveInput, nowMs: Long): ControlCommand {
        seq = (seq + 1) % Envelope.SEQ_MODULO
        val safe = input.sanitised()
        return ControlCommand(
            seq = seq,
            t_ms = (nowMs - sessionStartMs).coerceAtLeast(0).toInt(),
            steering = safe.steering,
            throttle = safe.throttle,
            flags = safe.flags,
        )
    }
}

/** The last thing the car said about itself. */
data class CarSnapshot(
    val seq: Int,
    val timeMs: Int,
    val speedCms: Int,
    val batteryMv: Int,
    val rssiDbm: Int,
    val temperatureC: Int,
    val state: CarState,
    val rejectedPackets: Int,
) {
    val batteryVolts: Double get() = batteryMv / 1000.0

    companion object {
        fun of(telemetry: Telemetry): CarSnapshot = CarSnapshot(
            seq = telemetry.seq,
            timeMs = telemetry.t_ms,
            speedCms = telemetry.speed_cms,
            batteryMv = telemetry.battery_mv,
            rssiDbm = telemetry.rssi_dbm,
            temperatureC = telemetry.temp_c,
            state = CarState.of(telemetry.state),
            rejectedPackets = telemetry.rejected_packets,
        )
    }
}
