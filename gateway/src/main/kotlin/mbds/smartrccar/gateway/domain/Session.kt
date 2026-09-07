package mbds.smartrccar.gateway.domain

import java.time.Instant

enum class SessionState { ACTIVE, CLOSED }

enum class SessionParty { CAR, DRIVER }

/** Why a session ended, so the party that did not hang up learns about it. */
enum class ClosedReason { HUNG_UP, REPLACED, CAR_OFFLINE }

data class Session(
    val id: SessionId,
    val carId: CarId,
    val driverId: DriverId,
    val openedAt: Instant,
    val state: SessionState = SessionState.ACTIVE,
    val closedReason: ClosedReason? = null,
) {
    val isActive: Boolean get() = state == SessionState.ACTIVE

    fun closed(reason: ClosedReason): Session =
        copy(state = SessionState.CLOSED, closedReason = reason)
}
