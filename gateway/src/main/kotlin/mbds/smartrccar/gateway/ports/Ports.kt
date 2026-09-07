package mbds.smartrccar.gateway.ports

import java.time.Instant
import mbds.smartrccar.gateway.domain.Car
import mbds.smartrccar.gateway.domain.CarId
import mbds.smartrccar.gateway.domain.ClosedReason
import mbds.smartrccar.gateway.domain.PairingCode
import mbds.smartrccar.gateway.domain.Session
import mbds.smartrccar.gateway.domain.SessionId
import mbds.smartrccar.gateway.domain.SessionParty

/**
 * The four interfaces through which the core talks to the world. DT-002
 * closes this list; adding one is a team decision, written down there.
 */

interface CarRegistry {
    fun save(car: Car)

    fun byId(id: CarId): Car?

    fun byCode(code: PairingCode): Car?

    fun all(): List<Car>
}

interface SessionStore {
    fun save(session: Session)

    fun byId(id: SessionId): Session?

    /** The one active session of a car, if it has one. */
    fun activeForCar(carId: CarId): Session?

    fun activeForCarIds(carIds: Set<CarId>): List<Session>
}

/** Carries signaling messages between the two members of a session. */
interface SignalingChannel {
    fun relay(sessionId: SessionId, from: SessionParty, payload: String)

    fun announceClosed(sessionId: SessionId, reason: ClosedReason)
}

interface Clock {
    fun now(): Instant
}
