package mbds.smartrccar.gateway.domain

import java.time.Duration
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import mbds.smartrccar.gateway.adapters.memory.InMemoryCarRegistry
import mbds.smartrccar.gateway.adapters.memory.InMemorySessionStore
import org.junit.jupiter.api.Test

/**
 * The session rules of section 7 of the contract. No Spring here on purpose:
 * these tests must stay fast enough to run on every save.
 */
class PairingTest {
    private val clock = FakeClock()
    private val signaling = RecordingSignaling()
    private val cars = InMemoryCarRegistry()
    private val sessions = InMemorySessionStore()
    private val pairing = Pairing(cars, sessions, signaling, clock, Random(1))

    private val address = CarAddress("192.168.1.42", 9000, 9001)
    private val car = CarId("car-1")
    private val alice = DriverId("alice")
    private val bob = DriverId("bob")

    private fun registerCar(): PairingCode = pairing.register(car, address).code

    @Test
    fun `a driver pairs with a fresh code`() {
        val code = registerCar()

        val result = pairing.pair(code, alice)

        val paired = assertIs<PairingResult.Paired>(result)
        assertEquals(car, paired.session.carId)
        assertEquals(alice, paired.session.driverId)
        assertEquals(address, paired.car.address)
        assertNull(paired.replaced)
    }

    @Test
    fun `a code works only once`() {
        val code = registerCar()
        pairing.pair(code, alice)

        assertEquals(PairingResult.UnknownCode, pairing.pair(code, bob))
    }

    @Test
    fun `a code dies after five minutes`() {
        val code = registerCar()

        clock.advance(Car.CODE_LIFETIME)

        assertEquals(PairingResult.ExpiredCode, pairing.pair(code, alice))
    }

    @Test
    fun `a code is still good just before it expires`() {
        val code = registerCar()

        // The car keeps talking meanwhile, otherwise it would go offline long
        // before its code expires, and this would test the wrong rule.
        repeat(29) {
            clock.advance(Duration.ofSeconds(10))
            pairing.heartbeat(car)
        }
        clock.advance(Duration.ofSeconds(9))

        assertIs<PairingResult.Paired>(pairing.pair(code, alice))
    }

    @Test
    fun `a second driver takes the car and the first one is told`() {
        val first = assertIs<PairingResult.Paired>(pairing.pair(registerCar(), alice))

        val second = assertIs<PairingResult.Paired>(pairing.pair(registerCar(), bob))

        assertNotEquals(first.session.id, second.session.id)
        assertEquals(first.session.id, second.replaced?.id)
        assertEquals(listOf(first.session.id to ClosedReason.REPLACED), signaling.closed)
        assertEquals(SessionState.CLOSED, pairing.session(first.session.id)?.state)
    }

    @Test
    fun `the same driver coming back gets the same session`() {
        val first = assertIs<PairingResult.Paired>(pairing.pair(registerCar(), alice))

        val again = assertIs<PairingResult.Paired>(pairing.pair(registerCar(), alice))

        assertEquals(first.session.id, again.session.id)
        assertNull(again.replaced)
        assertTrue(signaling.closed.isEmpty(), "nobody had to be kicked out")
    }

    @Test
    fun `a car that stopped talking cannot be paired with`() {
        val code = registerCar()

        clock.advance(Car.HEARTBEAT_TIMEOUT)

        assertEquals(PairingResult.CarOffline, pairing.pair(code, alice))
    }

    @Test
    fun `a heartbeat keeps the car reachable`() {
        val code = registerCar()

        clock.advance(Duration.ofSeconds(10))
        pairing.heartbeat(car)
        clock.advance(Duration.ofSeconds(10))

        assertIs<PairingResult.Paired>(pairing.pair(code, alice))
    }

    @Test
    fun `a heartbeat from an unknown car is refused`() {
        assertNull(pairing.heartbeat(CarId("ghost")))
    }

    @Test
    fun `the sweep closes the sessions of a silent car`() {
        val paired = assertIs<PairingResult.Paired>(pairing.pair(registerCar(), alice))

        clock.advance(Car.HEARTBEAT_TIMEOUT)
        val closed = pairing.sweepSilentCars()

        assertEquals(listOf(paired.session.id), closed.map { it.id })
        assertEquals(ClosedReason.CAR_OFFLINE, pairing.session(paired.session.id)?.closedReason)
        assertEquals(CarStatus.OFFLINE, cars.byId(car)?.status)
    }

    @Test
    fun `after the sweep the code says the car is offline, not unknown`() {
        val code = registerCar()

        clock.advance(Car.HEARTBEAT_TIMEOUT)
        pairing.sweepSilentCars()

        assertEquals(PairingResult.CarOffline, pairing.pair(code, alice))
    }

    @Test
    fun `a car that comes back can still be paired with its code`() {
        val code = registerCar()

        clock.advance(Car.HEARTBEAT_TIMEOUT)
        pairing.sweepSilentCars()
        pairing.heartbeat(car)

        assertIs<PairingResult.Paired>(pairing.pair(code, alice))
    }

    @Test
    fun `the sweep does nothing while the car talks`() {
        pairing.pair(registerCar(), alice)

        clock.advance(Car.HEARTBEAT_TIMEOUT.minusSeconds(1))

        assertTrue(pairing.sweepSilentCars().isEmpty())
    }

    @Test
    fun `hanging up closes the session once and tells the other side`() {
        val paired = assertIs<PairingResult.Paired>(pairing.pair(registerCar(), alice))

        val closed = assertIs<HangUpResult.Closed>(pairing.hangUp(paired.session.id))

        assertEquals(ClosedReason.HUNG_UP, closed.session.closedReason)
        assertEquals(listOf(paired.session.id to ClosedReason.HUNG_UP), signaling.closed)

        pairing.hangUp(paired.session.id)
        assertEquals(1, signaling.closed.size, "a second hang up must not notify again")
    }

    @Test
    fun `an unknown session is not found`() {
        assertEquals(HangUpResult.UnknownSession, pairing.hangUp(SessionId("nope")))
        assertNull(pairing.session(SessionId("nope")))
    }

    @Test
    fun `an unknown code is refused`() {
        assertEquals(PairingResult.UnknownCode, pairing.pair(PairingCode("000000"), alice))
    }
}
