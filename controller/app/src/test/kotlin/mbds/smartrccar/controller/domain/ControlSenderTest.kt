package mbds.smartrccar.controller.domain

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import mbds.smartrccar.controller.fakes.FakeClock
import mbds.smartrccar.controller.fakes.FakeTransport
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ControlSenderTest {
    private val transport = FakeTransport()
    private val clock = FakeClock()
    private val sender = ControlSender(transport, clock, sessionStartMs = 0)

    @Test
    fun `it keeps sending while nothing moves`() = runTest {
        sender.update(DriveInput(throttle = 40))

        repeat(10) { sender.sendOnce() }

        assertEquals(10, transport.sent.size)
        assertTrue(transport.commands.all { it.throttle == 40 }, "the last input keeps going out")
    }

    @Test
    fun `sequence numbers grow by one`() = runTest {
        repeat(3) { sender.sendOnce() }

        assertEquals(listOf(1, 2, 3), transport.commands.map { it.seq })
    }

    @Test
    fun `an emergency stop cuts the throttle before it leaves the phone`() = runTest {
        sender.update(DriveInput(throttle = 100, steering = 50))

        sender.emergencyStop()
        sender.sendOnce()

        val command = transport.commands.last()
        assertEquals(0, command.throttle)
        assertEquals(DriveInput.FLAG_ESTOP, command.flags and DriveInput.FLAG_ESTOP)
    }

    @Test
    fun `the timestamp follows the clock`() = runTest {
        clock.advance(1500)

        sender.sendOnce()

        assertEquals(1500, transport.commands.last().t_ms)
    }

    @Test
    fun `the loop sends thirty times a second on its own`() = runTest {
        val job = backgroundScope.launch { sender.run() }

        advanceTimeBy(1000)
        job.cancel()

        assertTrue(
            sender.packetsSent in 28..32,
            "expected about 30 packets in a second, got ${sender.packetsSent}",
        )
    }
}
