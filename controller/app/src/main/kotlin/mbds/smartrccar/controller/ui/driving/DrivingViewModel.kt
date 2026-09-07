package mbds.smartrccar.controller.ui.driving

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import mbds.smartrccar.controller.adapters.input.GamepadInputSource
import mbds.smartrccar.controller.adapters.input.TouchInputSource
import mbds.smartrccar.controller.domain.ControlSender
import mbds.smartrccar.controller.domain.LinkHealth
import mbds.smartrccar.controller.ports.CarEndpoint
import mbds.smartrccar.controller.ports.Clock
import mbds.smartrccar.controller.ports.ControlTransport
import mbds.smartrccar.controller.ports.TelemetrySource

private const val CMS_PER_S_TO_KMH = 0.036

/**
 * The state holder of the driving screen.
 *
 * It is an adapter like any other: it depends on the five ports and knows
 * nothing of sockets. What it adds over a plain object is a lifetime that
 * survives a rotation and dies with the screen, which is exactly the bug a
 * driving app cannot afford.
 */
@HiltViewModel
class DrivingViewModel @Inject constructor(
    private val transport: ControlTransport,
    private val telemetry: TelemetrySource,
    private val clock: Clock,
    val touch: TouchInputSource,
    val gamepad: GamepadInputSource,
) : ViewModel() {

    private val sender = ControlSender(transport, clock, sessionStartMs = clock.nowMs())
    private var health = LinkHealth.NEVER

    private val screen = MutableStateFlow(DrivingUiState())
    val state: StateFlow<DrivingUiState> = screen.asStateFlow()

    fun drive(endpoint: CarEndpoint) {
        transport.aimAt(endpoint)
        viewModelScope.launch { sender.run() }
        viewModelScope.launch { followInputs() }
        viewModelScope.launch { followTelemetry() }
    }

    fun steer(fraction: Float) = touch.steer(fraction)

    fun accelerate(fraction: Float) = touch.accelerate(fraction)

    fun emergencyStop() = touch.emergencyStop()

    /** A connected gamepad takes over from the screen, and the banner says so. */
    private suspend fun followInputs() {
        merge(touch.inputs(), gamepad.inputs()).collect { input ->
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

    // The adapters outlive this screen: they are wired once for the whole
    // application, so closing them here would leave the next screen mute.

    /** Three cells, empty at 9.9 V and full at 12.6 V. Linear is good enough. */
    private fun batteryPercent(millivolts: Int): Int =
        (((millivolts - EMPTY_MV).toFloat() / (FULL_MV - EMPTY_MV)) * 100)
            .toInt()
            .coerceIn(0, 100)

    private companion object {
        const val EMPTY_MV = 9900
        const val FULL_MV = 12600
    }
}
