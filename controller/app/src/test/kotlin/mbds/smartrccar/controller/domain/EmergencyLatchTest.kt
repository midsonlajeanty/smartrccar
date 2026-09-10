package mbds.smartrccar.controller.domain

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import mbds.smartrccar.controller.adapters.input.TouchInputSource

class EmergencyLatchTest {

    @Test
    fun `a source that arrives after the stop still reports it`() = runTest {
        val latch = EmergencyLatch()
        val screen = TouchInputSource(latch)
        screen.emergencyStop()

        val gamepadArrivesNow = TouchInputSource(latch)
        assertTrue(gamepadArrivesNow.inputs().first().emergencyStop)
    }

    @Test
    fun `stopping cuts the throttle it had been given`() = runTest {
        val latch = EmergencyLatch()
        val screen = TouchInputSource(latch)
        screen.accelerate(0.8f)
        screen.emergencyStop()

        val input = screen.inputs().first()
        assertTrue(input.emergencyStop)
        assertTrue(input.throttle == 0)
    }

    @Test
    fun `releasing the latch clears every source at once`() = runTest {
        val latch = EmergencyLatch()
        val one = TouchInputSource(latch)
        val other = TouchInputSource(latch)
        one.emergencyStop()
        latch.release()

        assertFalse(one.inputs().first().emergencyStop)
        assertFalse(other.inputs().first().emergencyStop)
    }
}
