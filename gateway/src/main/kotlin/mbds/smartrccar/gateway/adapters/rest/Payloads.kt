package mbds.smartrccar.gateway.adapters.rest

import java.time.Instant

/**
 * What travels over HTTP. These are separated from the domain types on
 * purpose: the wire shape of the pairing API may change without the session
 * rules noticing.
 */

data class RegisterRequest(
    val carId: String,
    val host: String,
    val controlPort: Int,
    val telemetryPort: Int,
)

data class RegisterResponse(
    val carId: String,
    val pairingCode: String,
    val expiresAt: Instant,
    val pairingUrl: String,
)

data class HeartbeatRequest(val carId: String)

data class HeartbeatResponse(
    val carId: String,
    val status: String,
    val lastSeenAt: Instant,
    /** The session a driver opened on this car, so the car can join the video
     *  negotiation. Null while nobody is paired with it. */
    val sessionId: String?,
)

data class PairRequest(val code: String, val driverId: String)

data class PairResponse(
    val sessionId: String,
    val carId: String,
    val host: String,
    val controlPort: Int,
    val telemetryPort: Int,
    val signalingPath: String,
)

data class SessionResponse(
    val sessionId: String,
    val carId: String,
    val driverId: String,
    val state: String,
    val openedAt: Instant,
    val closedReason: String?,
)

data class ErrorResponse(val error: String, val detail: String)
