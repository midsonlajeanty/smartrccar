package mbds.smartrccar.gateway.adapters.memory

import java.util.concurrent.ConcurrentHashMap
import mbds.smartrccar.gateway.domain.Car
import mbds.smartrccar.gateway.domain.CarId
import mbds.smartrccar.gateway.domain.PairingCode
import mbds.smartrccar.gateway.domain.Session
import mbds.smartrccar.gateway.domain.SessionId
import mbds.smartrccar.gateway.ports.CarRegistry
import mbds.smartrccar.gateway.ports.SessionStore

/**
 * Memory storage, behind the ports, so a database can replace it later
 * without a single rule moving.
 */

class InMemoryCarRegistry : CarRegistry {
    private val cars = ConcurrentHashMap<CarId, Car>()

    override fun save(car: Car) {
        cars[car.id] = car
    }

    override fun byId(id: CarId): Car? = cars[id]

    override fun byCode(code: PairingCode): Car? = cars.values.firstOrNull { it.code == code }

    override fun all(): List<Car> = cars.values.toList()
}

class InMemorySessionStore : SessionStore {
    private val sessions = ConcurrentHashMap<SessionId, Session>()

    override fun save(session: Session) {
        sessions[session.id] = session
    }

    override fun byId(id: SessionId): Session? = sessions[id]

    override fun activeForCar(carId: CarId): Session? =
        sessions.values.firstOrNull { it.carId == carId && it.isActive }

    override fun activeForCarIds(carIds: Set<CarId>): List<Session> =
        sessions.values.filter { it.carId in carIds && it.isActive }
}
