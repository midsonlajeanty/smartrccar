package mbds.smartrccar.controller.di

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import mbds.smartrccar.controller.adapters.SystemClock
import mbds.smartrccar.controller.adapters.input.GamepadInputSource
import mbds.smartrccar.controller.adapters.input.TouchInputSource
import mbds.smartrccar.controller.adapters.net.UdpControlTransport
import mbds.smartrccar.controller.adapters.net.UdpTelemetrySource
import mbds.smartrccar.controller.domain.ControlSender
import mbds.smartrccar.controller.domain.LinkHealth
import mbds.smartrccar.controller.ports.CarEndpoint
import mbds.smartrccar.controller.ui.driving.DrivingUiState

private const val CMS_PER_S_TO_KMH = 0.036

/**
 * The wiring, in one place, in plain sight. No factory, no plugin registry.
 *
 * It owns the five adapters, runs the sending loop, folds telemetry into the
 * screen state, and hands the whole thing to the interface as one flow.
 */
class DrivingSession(private val scope: CoroutineScope) {
    private val clock = SystemClock()
    private val transport = UdpControlTransport()
    private val telemetry = UdpTelemetrySource()
    private val sender = ControlSender(transport, clock, sessionStartMs = clock.nowMs())

    val touch = TouchInputSource()
    val gamepad = GamepadInputSource()

    private var health = LinkHealth.NEVER
    private val screen = MutableStateFlow(DrivingUiState())
    val state: StateFlow<DrivingUiState> = screen.asStateFlow()

    fun start(endpoint: CarEndpoint) {
        transport.aimAt(endpoint)
        scope.launch { sender.run() }
        scope.launch { followInputs() }
        scope.launch { followTelemetry() }
    }

    /** A connected gamepad takes over from the screen, and the banner says so. */
    private suspend fun followInputs() {
        kotlinx.coroutines.flow.merge(touch.inputs(), gamepad.inputs()).collect { input ->
            sender.update(input)
            screen.value = screen.value.copy(
                emergencyStop = input.emergencyStop,
                gamepadName = gamepad.deviceName,
            )
        }
    }

    private suspend fun followTelemetry() {
        telemetry.snapshots().collect { snapshot ->
            val now = clock.nowMs()
            health = health.received(snapshot.seq, now)
            screen.value = screen.value.copy(
                speedKmh = (snapshot.speedCms * CMS_PER_S_TO_KMH).toInt(),
                batteryPercent = batteryPercent(snapshot.batteryMv),
                latencyMs = health.ageMs(now)?.toInt(),
                lostPackets = snapshot.rejectedPackets + health.droppedOutOfOrder,
                link = health.quality(now),
                lastFrameAgeMs = health.ageMs(now) ?: 0,
            )
        }
    }

    fun close() {
        transport.close()
        telemetry.close()
    }

    /** Three cells, empty at 9.9 V and full at 12.6 V. Linear is good enough here. */
    private fun batteryPercent(millivolts: Int): Int =
        (((millivolts - EMPTY_MV).toFloat() / (FULL_MV - EMPTY_MV)) * 100)
            .toInt()
            .coerceIn(0, 100)

    private companion object {
        const val EMPTY_MV = 9900
        const val FULL_MV = 12600
    }
}
