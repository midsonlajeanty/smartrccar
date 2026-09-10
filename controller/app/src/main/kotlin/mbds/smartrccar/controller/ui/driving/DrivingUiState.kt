package mbds.smartrccar.controller.ui.driving

import mbds.smartrccar.controller.domain.LinkQuality
import mbds.smartrccar.controller.ui.components.PillState

/** Which single central card is on screen, if any. */
enum class DrivingAlert { NONE, DEGRADED, LOST, LOW_BATTERY, EMERGENCY_STOP }

private const val LOW_BATTERY_PERCENT = 15

/** The steering angle the front wheels reach at full lock. */
private const val FULL_LOCK_DEGREES = 30

/**
 * Everything the driving screen draws, and nothing about how it is drawn.
 *
 * The priority between alerts lives here rather than in the layout: only one
 * card is ever on screen, and which one it is is a rule, not a detail of
 * composition.
 */
data class DrivingUiState(
    val speedKmh: Int? = null,
    val batteryPercent: Int = 0,
    val latencyMs: Int? = null,
    val lostPackets: Int = 0,
    val receivedPackets: Int = 0,
    val droppedFrames: Int = 0,
    val steeringPercent: Int = 0,
    val throttlePercent: Int = 0,
    val acceleratorFraction: Float = 0f,
    val reverseFraction: Float = 0f,
    val link: LinkQuality = LinkQuality.NEVER_CONNECTED,
    val emergencyStop: Boolean = false,
    val rearmReady: Boolean = false,
    val throttleCeiling: Float = 1f,
    val gamepadName: String? = null,
    val lastFrameAgeMs: Long = 0,
    val lastFrameAt: String = "",
    val triggeredAt: String = "",
) {
    val batteryLow: Boolean get() = batteryPercent in 1..LOW_BATTERY_PERCENT

    val steeringDegrees: Int get() = steeringPercent * FULL_LOCK_DEGREES / 100

    val steeringFraction: Float get() = (steeringPercent + 100) / 200f

    val throttleFraction: Float get() = throttlePercent / 100f

    /** Step one is getting back to neutral; step two is the deliberate press. */
    val rearmStep: Int get() = if (rearmReady) 2 else 1

    /** Stop beats lost, lost beats degraded, degraded beats battery. */
    val alert: DrivingAlert
        get() = when {
            emergencyStop -> DrivingAlert.EMERGENCY_STOP
            link == LinkQuality.LOST || link == LinkQuality.NEVER_CONNECTED -> DrivingAlert.LOST
            link == LinkQuality.DEGRADED -> DrivingAlert.DEGRADED
            batteryLow || throttleCeiling < 1f -> DrivingAlert.LOW_BATTERY
            else -> DrivingAlert.NONE
        }

    val pill: PillState
        get() = when {
            gamepadName != null && alert == DrivingAlert.NONE -> PillState.GAMEPAD
            emergencyStop -> PillState.STOPPED
            alert == DrivingAlert.LOST -> PillState.LOST
            alert == DrivingAlert.DEGRADED -> PillState.AUTO
            alert == DrivingAlert.LOW_BATTERY -> PillState.LIMITED
            else -> PillState.OK
        }

    /** A stale speed is never shown as if it were current. */
    val displayedSpeedKmh: Int? get() = if (alert == DrivingAlert.LOST) null else speedKmh

    val slowingDown: Boolean get() = alert == DrivingAlert.DEGRADED
}
