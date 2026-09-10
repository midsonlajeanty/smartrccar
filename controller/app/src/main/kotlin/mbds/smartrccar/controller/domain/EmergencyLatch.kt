package mbds.smartrccar.controller.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * One stop for the whole app, whoever trips it.
 *
 * The screen and the gamepad are separate sources with separate state. Without
 * a shared latch, connecting a pad after an emergency stop releases it: the
 * pad's own input says "not stopped", and it is the one that spoke last.
 */
class EmergencyLatch {
    private val state = MutableStateFlow(false)

    val stopped: StateFlow<Boolean> = state.asStateFlow()

    fun trip() {
        state.value = true
    }

    fun release() {
        state.value = false
    }
}
