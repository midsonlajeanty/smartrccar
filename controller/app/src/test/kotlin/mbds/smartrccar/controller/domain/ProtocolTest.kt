package mbds.smartrccar.controller.domain

import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import mbds.smartrccar.contract.ControlCommand
import org.json.JSONObject
import org.junit.Test

/**
 * The binding check of section 9 of the contract: decode every vector of
 * contract/vectors.json and compare to its fields.
 *
 * Byte equality with the reference hex is reported but never fails the test:
 * protobuf does not promise that two libraries emit the same bytes for the
 * same message.
 */
class ProtocolTest {

    private val vectors: JSONObject by lazy {
        val path = System.getProperty("contract.vectors")
            ?: error("the build must point contract.vectors at contract/vectors.json")
        JSONObject(File(path).readText())
    }

    private fun hexToBytes(hex: String): ByteArray =
        ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    @Test
    fun `the crc matches the reference value of the contract`() {
        assertEquals(0x29B1, Envelope.crc16("123456789".toByteArray()))
    }

    @Test
    fun `every control vector decodes to its fields`() {
        val cases = vectors.getJSONArray("control")
        assertTrue(cases.length() > 0, "vectors.json holds no control vector")

        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val name = case.getString("name")
            val fields = case.getJSONObject("fields")

            val decoded = Envelope.decodeControl(hexToBytes(case.getString("hex")))

            assertEquals(fields.getInt("seq"), decoded.seq, "$name: seq")
            assertEquals(fields.getInt("t_ms"), decoded.t_ms, "$name: t_ms")
            assertEquals(fields.getInt("steering"), decoded.steering, "$name: steering")
            assertEquals(fields.getInt("throttle"), decoded.throttle, "$name: throttle")
            assertEquals(fields.getInt("flags"), decoded.flags, "$name: flags")
        }
    }

    @Test
    fun `every telemetry vector decodes to its fields`() {
        val cases = vectors.getJSONArray("telemetry")
        assertTrue(cases.length() > 0, "vectors.json holds no telemetry vector")

        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val name = case.getString("name")
            val fields = case.getJSONObject("fields")

            val decoded = Envelope.decodeTelemetry(hexToBytes(case.getString("hex")))
            val snapshot = CarSnapshot.of(decoded)

            assertEquals(fields.getInt("seq"), snapshot.seq, "$name: seq")
            assertEquals(fields.getInt("speed_cms"), snapshot.speedCms, "$name: speed")
            assertEquals(fields.getInt("battery_mv"), snapshot.batteryMv, "$name: battery")
            assertEquals(fields.getInt("rssi_dbm"), snapshot.rssiDbm, "$name: rssi")
            assertEquals(fields.getInt("temp_c"), snapshot.temperatureC, "$name: temperature")
            assertEquals(fields.getInt("state"), snapshot.state.ordinal, "$name: state")
            assertEquals(
                fields.getInt("rejected_packets"),
                snapshot.rejectedPackets,
                "$name: rejected",
            )
        }
    }

    @Test
    fun `every vector survives a round trip`() {
        val cases = vectors.getJSONArray("control")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val decoded = Envelope.decodeControl(hexToBytes(case.getString("hex")))

            val again = Envelope.decodeControl(Envelope.encodeControl(decoded))

            assertEquals(decoded, again, case.getString("name"))
        }
    }

    @Test
    fun `a corrupted byte is refused`() {
        val packet = Envelope.encodeControl(ControlCommand(seq = 1, throttle = 50))
        packet[5] = (packet[5].toInt() xor 0xFF).toByte()

        assertFailsWith<PacketException> { Envelope.decodeControl(packet) }
    }

    @Test
    fun `a truncated packet is refused`() {
        val packet = Envelope.encodeControl(ControlCommand(seq = 1, throttle = 50))

        assertFailsWith<PacketException> {
            Envelope.decodeControl(packet.copyOfRange(0, packet.size - 1))
        }
    }

    @Test
    fun `a telemetry packet is not read as a command`() {
        val packet = Envelope.frame(MessageType.TELEMETRY, ByteArray(0))

        assertFailsWith<PacketException> { Envelope.decodeControl(packet) }
    }

    @Test
    fun `a neutral command is six bytes and decodes back to neutral`() {
        val packet = Envelope.encodeControl(ControlCommand())

        assertEquals(Envelope.HEADER_SIZE + Envelope.CRC_SIZE, packet.size)
        val decoded = Envelope.decodeControl(packet)
        assertEquals(0, decoded.throttle)
        assertEquals(0, decoded.steering)
    }

    @Test
    fun `sequence numbers wrap past 65535`() {
        assertTrue(Envelope.isNewerSeq(0, 65535))
        assertTrue(!Envelope.isNewerSeq(65535, 0))
    }
}
