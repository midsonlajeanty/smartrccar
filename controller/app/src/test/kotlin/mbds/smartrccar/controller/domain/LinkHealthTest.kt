package mbds.smartrccar.controller.domain

import kotlin.test.assertEquals
import org.junit.Test

class LinkHealthTest {

    @Test
    fun `a link that never spoke is not healthy`() {
        assertEquals(LinkQuality.NEVER_CONNECTED, LinkHealth.NEVER.quality(0))
    }

    @Test
    fun `a fresh packet makes the link healthy`() {
        val health = LinkHealth.NEVER.received(seq = 1, nowMs = 1000)

        assertEquals(LinkQuality.HEALTHY, health.quality(1100))
        assertEquals(1, health.receivedPackets)
    }

    @Test
    fun `silence degrades then loses the link`() {
        val health = LinkHealth.NEVER.received(seq = 1, nowMs = 1000)

        assertEquals(LinkQuality.DEGRADED, health.quality(1000 + LinkHealth.HEALTHY_MS + 1))
        assertEquals(LinkQuality.LOST, health.quality(1000 + LinkHealth.LOST_MS + 1))
    }

    @Test
    fun `an out of order packet is counted, not applied`() {
        val health = LinkHealth.NEVER
            .received(seq = 10, nowMs = 1000)
            .received(seq = 9, nowMs = 1100)

        assertEquals(1, health.droppedOutOfOrder)
        assertEquals(10, health.lastSeq)
        assertEquals(1000, health.lastPacketAtMs)
    }

    @Test
    fun `the wrap past 65535 is not mistaken for an old packet`() {
        val health = LinkHealth.NEVER
            .received(seq = 65535, nowMs = 1000)
            .received(seq = 0, nowMs = 1100)

        assertEquals(0, health.droppedOutOfOrder)
        assertEquals(0, health.lastSeq)
    }
}
