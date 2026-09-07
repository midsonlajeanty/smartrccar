package mbds.smartrccar.controller.domain

/**
 * Is the driver still driving something?
 *
 * A silent link is the failure that matters: the phone keeps sending, the
 * screen keeps showing the last known speed, and nothing on the road matches
 * it any more. So silence has to be loud on screen.
 */
data class LinkHealth(
    val lastPacketAtMs: Long?,
    val lastSeq: Int,
    val receivedPackets: Int,
    val droppedOutOfOrder: Int,
) {
    fun ageMs(nowMs: Long): Long? = lastPacketAtMs?.let { nowMs - it }

    fun quality(nowMs: Long): LinkQuality {
        val age = ageMs(nowMs) ?: return LinkQuality.NEVER_CONNECTED
        return when {
            age <= HEALTHY_MS -> LinkQuality.HEALTHY
            age <= LOST_MS -> LinkQuality.DEGRADED
            else -> LinkQuality.LOST
        }
    }

    /** Accepts a telemetry packet, or says why it was dropped. */
    fun received(seq: Int, nowMs: Long): LinkHealth = when {
        lastPacketAtMs != null && !Envelope.isNewerSeq(seq, lastSeq) ->
            copy(droppedOutOfOrder = droppedOutOfOrder + 1)

        else -> copy(
            lastPacketAtMs = nowMs,
            lastSeq = seq,
            receivedPackets = receivedPackets + 1,
        )
    }

    companion object {
        /** Telemetry arrives ten times a second, so this is three missed packets. */
        const val HEALTHY_MS = 300L

        /** Past this the driver is flying blind, and the screen must say so. */
        const val LOST_MS = 1000L

        val NEVER = LinkHealth(
            lastPacketAtMs = null,
            lastSeq = 0,
            receivedPackets = 0,
            droppedOutOfOrder = 0,
        )
    }
}

enum class LinkQuality { NEVER_CONNECTED, HEALTHY, DEGRADED, LOST }
