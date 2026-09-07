package mbds.smartrccar.controller.ui

import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mbds.smartrccar.controller.ports.CarEndpoint
import mbds.smartrccar.controller.ports.PairingApi
import mbds.smartrccar.controller.ports.PairingOutcome
import mbds.smartrccar.controller.ports.PairingRefusal
import mbds.smartrccar.controller.ui.pairing.PairingUiState
import mbds.smartrccar.controller.ui.pairing.PairingViewModel
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PairingViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private var answer: PairingOutcome =
        PairingOutcome.Paired("session-1", CarEndpoint("10.0.0.5", 9000, 9001))

    private val api = object : PairingApi {
        override suspend fun pair(code: String, driverId: String) = answer

        override suspend fun hangUp(sessionId: String) = Unit
    }

    private fun viewModel() = PairingViewModel(api, driverId = "phone", network = "RC-CAR-4F")

    @Before fun before() = Dispatchers.setMain(dispatcher)

    @After fun after() = Dispatchers.resetMain()

    @Test
    fun `six digits arm the confirm key`() = runTest(dispatcher) {
        val model = viewModel()

        "41920".forEach(model::digit)
        assertEquals(false, assertIs<PairingUiState.Entering>(model.state.value).complete)

        model.digit('7')
        assertEquals(true, assertIs<PairingUiState.Entering>(model.state.value).complete)
    }

    @Test
    fun `a seventh digit is ignored`() = runTest(dispatcher) {
        val model = viewModel()

        "4192078".forEach(model::digit)

        assertEquals("419207", assertIs<PairingUiState.Entering>(model.state.value).code)
    }

    @Test
    fun `a good code hands over the address of the car`() = runTest(dispatcher) {
        val model = viewModel()
        "419207".forEach(model::digit)

        model.confirm()
        testScheduler.advanceUntilIdle()

        assertEquals(CarEndpoint("10.0.0.5", 9000, 9001), model.car.value?.endpoint)
        assertEquals("session-1", model.car.value?.sessionId)
    }

    @Test
    fun `the code counts down and clears itself when it expires`() = runTest(dispatcher) {
        val model = viewModel()
        "419".forEach(model::digit)
        model.startCountdown()

        try {
            testScheduler.advanceTimeBy(1_100)
            assertEquals(59, assertIs<PairingUiState.Entering>(model.state.value).secondsLeft)
            assertEquals("419", assertIs<PairingUiState.Entering>(model.state.value).code)

            // 59 more ticks: the last one finds one second left and starts over.
            testScheduler.advanceTimeBy(59_000)
            val restarted = assertIs<PairingUiState.Entering>(model.state.value)
            assertEquals("", restarted.code, "a stale half typed code is worse than none")
            assertEquals(PairingUiState.CODE_LIFETIME_S, restarted.secondsLeft)
        } finally {
            model.stopCountdown()
        }
    }

    @Test
    fun `the countdown leaves the other screens alone`() = runTest(dispatcher) {
        answer = PairingOutcome.Refused(PairingRefusal.EXPIRED_CODE)
        val model = viewModel()
        "419207".forEach(model::digit)
        model.startCountdown()
        model.confirm()
        try {
            testScheduler.advanceTimeBy(5_000)
            assertIs<PairingUiState.Refused>(model.state.value)
        } finally {
            model.stopCountdown()
        }
    }

    @Test
    fun `a refused code and an unreachable car are two different screens`() = runTest(dispatcher) {
        answer = PairingOutcome.Refused(PairingRefusal.EXPIRED_CODE)
        val expired = viewModel()
        "419207".forEach(expired::digit)
        expired.confirm()
        testScheduler.advanceUntilIdle()
        assertIs<PairingUiState.Refused>(expired.state.value)

        answer = PairingOutcome.Refused(PairingRefusal.SERVER_UNREACHABLE)
        val offline = viewModel()
        "419207".forEach(offline::digit)
        offline.confirm()
        testScheduler.advanceUntilIdle()
        assertIs<PairingUiState.Offline>(offline.state.value)
        assertNull(offline.car.value)
    }
}
