package mbds.smartrccar.gateway.domain

import java.time.Duration
import java.time.Instant
import mbds.smartrccar.gateway.ports.Clock

/**
 * A clock that only moves when a test says so. This is what lets the five
 * minute code lifetime and the fifteen second heartbeat be checked in
 * microseconds, without a single sleep.
 */
class FakeClock(private var instant: Instant = Instant.parse("2026-09-01T10:00:00Z")) : Clock {
    override fun now(): Instant = instant

    fun advance(duration: Duration) {
        instant = instant.plus(duration)
    }
}

/** Records what the server tried to tell the two parties. */
class RecordingSignaling : mbds.smartrccar.gateway.ports.SignalingChannel {
    val relayed = mutableListOf<Pair<SessionId, String>>()
    val closed = mutableListOf<Pair<SessionId, ClosedReason>>()

    override fun relay(sessionId: SessionId, from: SessionParty, payload: String) {
        relayed += sessionId to payload
    }

    override fun announceClosed(sessionId: SessionId, reason: ClosedReason) {
        closed += sessionId to reason
    }
}
