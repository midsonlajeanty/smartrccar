package mbds.smartrccar.gateway.domain

import java.time.Instant
import kotlin.random.Random
import mbds.smartrccar.gateway.ports.CarRegistry
import mbds.smartrccar.gateway.ports.Clock
import mbds.smartrccar.gateway.ports.SessionStore
import mbds.smartrccar.gateway.ports.SignalingChannel

/** What registering a car gives back. */
data class Registration(val car: Car, val code: PairingCode, val expiresAt: Instant)

sealed interface PairingResult {
    data class Paired(val session: Session, val car: Car, val replaced: Session?) :
        PairingResult

    data object UnknownCode : PairingResult

    data object ExpiredCode : PairingResult

    data object CarOffline : PairingResult
}

sealed interface HangUpResult {
    data class Closed(val session: Session) : HangUpResult

    data object UnknownSession : HangUpResult
}

/**
 * The session rules of section 7 of the contract, and nothing else. No Spring,
 * no HTTP, no storage: everything comes through the four ports, so the whole
 * of this file runs in a unit test with a fake clock.
 */
class Pairing(
    private val cars: CarRegistry,
    private val sessions: SessionStore,
    private val signaling: SignalingChannel,
    private val clock: Clock,
    private val random: Random = Random.Default,
) {
    fun register(id: CarId, address: CarAddress): Registration {
        val now = clock.now()
        val car = Car(
            id = id,
            address = address,
            code = PairingCode.random(random),
            codeIssuedAt = now,
            lastSeenAt = now,
        )
        cars.save(car)
        return Registration(car, checkNotNull(car.code), now.plus(Car.CODE_LIFETIME))
    }

    fun heartbeat(id: CarId): Car? {
        val car = cars.byId(id) ?: return null
        val seen = car.seenAt(clock.now())
        cars.save(seen)
        return seen
    }

    fun pair(code: PairingCode, driver: DriverId): PairingResult {
        val now = clock.now()
        val car = cars.byCode(code) ?: return PairingResult.UnknownCode
        if (!car.codeIsValidAt(now)) return PairingResult.ExpiredCode
        if (car.status == CarStatus.OFFLINE || car.isSilentAt(now)) return PairingResult.CarOffline

        val existing = sessions.activeForCar(car.id)

        // The same driver coming back gets the session they already have.
        // Without this, a phone that reconnects leaves ghost sessions behind.
        if (existing != null && existing.driverId == driver) {
            cars.save(car.withoutCode())
            return PairingResult.Paired(existing, car, replaced = null)
        }

        val replaced = existing?.let { previous ->
            val closed = previous.closed(ClosedReason.REPLACED)
            sessions.save(closed)
            signaling.announceClosed(closed.id, ClosedReason.REPLACED)
            closed
        }

        val session = Session(
            id = SessionId.random(random),
            carId = car.id,
            driverId = driver,
            openedAt = now,
        )
        sessions.save(session)
        cars.save(car.withoutCode())
        return PairingResult.Paired(session, car, replaced)
    }

    fun session(id: SessionId): Session? = sessions.byId(id)

    /** The one session currently open on a car, if a driver took it. */
    fun activeSessionOf(carId: CarId): Session? = sessions.activeForCar(carId)

    fun hangUp(id: SessionId): HangUpResult {
        val session = sessions.byId(id) ?: return HangUpResult.UnknownSession
        if (!session.isActive) return HangUpResult.Closed(session)
        val closed = session.closed(ClosedReason.HUNG_UP)
        sessions.save(closed)
        signaling.announceClosed(closed.id, ClosedReason.HUNG_UP)
        return HangUpResult.Closed(closed)
    }

    /** Marks silent cars offline and closes their sessions. Returns what it closed. */
    fun sweepSilentCars(): List<Session> {
        val now = clock.now()
        val gone = cars.all().filter { it.status == CarStatus.ONLINE && it.isSilentAt(now) }
        if (gone.isEmpty()) return emptyList()

        // The code is kept: a driver typing it deserves "this car is offline"
        // rather than "unknown code", and a car that comes back keeps it.
        gone.forEach { cars.save(it.copy(status = CarStatus.OFFLINE)) }
        return sessions.activeForCarIds(gone.map { it.id }.toSet()).map { session ->
            val closed = session.closed(ClosedReason.CAR_OFFLINE)
            sessions.save(closed)
            signaling.announceClosed(closed.id, ClosedReason.CAR_OFFLINE)
            closed
        }
    }
}
