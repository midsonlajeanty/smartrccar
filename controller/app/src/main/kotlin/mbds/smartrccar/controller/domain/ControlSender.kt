package mbds.smartrccar.controller.domain

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.currentCoroutineContext
import mbds.smartrccar.controller.ports.Clock
import mbds.smartrccar.controller.ports.ControlTransport

/**
 * Sends the last known input thirty times a second, whatever the fingers are
 * doing.
 *
 * This loop is deliberately decoupled from the input events. A car that only
 * hears from the phone when something moves goes into failsafe the moment the
 * driver holds a steady throttle, which is exactly when they least expect it.
 */
class ControlSender(
    private val transport: ControlTransport,
    private val clock: Clock,
    sessionStartMs: Long,
) {
    private val stream = ControlStream(sessionStartMs)
    private val current = MutableStateFlow(DriveInput.NEUTRAL)
    private var sent = 0

    val input: StateFlow<DriveInput> = current.asStateFlow()
    val packetsSent: Int get() = sent

    fun update(input: DriveInput) {
        current.value = input
    }

    fun update(change: (DriveInput) -> DriveInput) {
        current.value = change(current.value)
    }

    fun emergencyStop() {
        current.value = current.value.copy(emergencyStop = true, throttle = 0)
    }

    fun releaseEmergencyStop() {
        current.value = current.value.copy(emergencyStop = false)
    }

    /** Runs until its coroutine is cancelled. */
    suspend fun run(periodMs: Long = PERIOD_MS) {
        while (currentCoroutineContext().isActive) {
            sendOnce()
            delay(periodMs)
        }
    }

    suspend fun sendOnce() {
        transport.send(Envelope.encodeControl(stream.next(current.value, clock.nowMs())))
        sent++
    }

    companion object {
        const val RATE_HZ = 30
        const val PERIOD_MS = 1000L / RATE_HZ
    }
}
