package mbds.smartrccar.controller.adapters.input

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt
import mbds.smartrccar.controller.domain.DriveInput
import mbds.smartrccar.controller.ports.InputSource

/**
 * The screen. The two control pads report a fraction between -1 and 1; this
 * turns it into the contract's percentages and nothing else.
 */
class TouchInputSource : InputSource {
    private val current = MutableStateFlow(DriveInput.NEUTRAL)

    override val name: String = "touch"

    override fun inputs(): Flow<DriveInput> = current.asStateFlow()

    fun steer(fraction: Float) {
        current.value = current.value.steered((fraction * 100).roundToInt())
    }

    fun accelerate(fraction: Float) {
        current.value = current.value.throttled((fraction * 100).roundToInt())
    }

    fun emergencyStop() {
        current.value = current.value.copy(emergencyStop = true, throttle = 0)
    }

    fun releaseEmergencyStop() {
        current.value = current.value.copy(emergencyStop = false)
    }
}
