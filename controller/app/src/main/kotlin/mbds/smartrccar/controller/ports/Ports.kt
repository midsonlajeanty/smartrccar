package mbds.smartrccar.controller.ports

import kotlinx.coroutines.flow.Flow
import mbds.smartrccar.controller.domain.CarSnapshot
import mbds.smartrccar.controller.domain.DriveInput

/**
 * The five interfaces through which the app talks to the world. DT-002 closes
 * this list; adding one is a team decision, written down there.
 */

/** Where the car can be reached, once pairing has said so. */
data class CarEndpoint(
    val host: String,
    val controlPort: Int,
    val telemetryPort: Int,
)

interface ControlTransport {
    suspend fun send(packet: ByteArray)

    fun aimAt(endpoint: CarEndpoint)

    fun close()
}

interface TelemetrySource {
    /** Emits every telemetry packet that passed the envelope checks. */
    fun snapshots(): Flow<CarSnapshot>

    fun close()
}

sealed interface PairingOutcome {
    data class Paired(val sessionId: String, val endpoint: CarEndpoint) : PairingOutcome

    data class Refused(val reason: PairingRefusal) : PairingOutcome
}

enum class PairingRefusal { UNKNOWN_CODE, EXPIRED_CODE, CAR_OFFLINE, SERVER_UNREACHABLE }

interface PairingApi {
    suspend fun pair(code: String, driverId: String): PairingOutcome

    suspend fun hangUp(sessionId: String)
}

/** Where the driver's intent comes from: the screen, or a gamepad. */
interface InputSource {
    val name: String

    fun inputs(): Flow<DriveInput>
}

interface Clock {
    fun nowMs(): Long
}
