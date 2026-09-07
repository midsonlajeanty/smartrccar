package mbds.smartrccar.controller.domain

import mbds.smartrccar.contract.ControlCommand
import mbds.smartrccar.contract.Telemetry
import okio.IOException

/**
 * The framing envelope of the contract, around the classes Wire generates
 * from rc.proto. Nothing here encodes a message by hand.
 *
 *     [version:1][type:1][length:2][protobuf payload][crc16:2]
 */
object Envelope {
    const val VERSION = 1
    const val HEADER_SIZE = 4
    const val CRC_SIZE = 2
    const val MAX_PAYLOAD = 512

    const val STEERING_MIN = -100
    const val STEERING_MAX = 100
    const val THROTTLE_MIN = -100
    const val THROTTLE_MAX = 100
    const val SEQ_MODULO = 0x10000

    const val CONTROL_PORT = 9000
    const val TELEMETRY_PORT = 9001

    /** Section 8 of the contract: the MJPEG fallback lives here. */
    const val VIDEO_PORT = 8081
    const val VIDEO_PATH = "/stream"

    fun frame(type: MessageType, payload: ByteArray): ByteArray {
        require(payload.size <= MAX_PAYLOAD) { "payload too large: ${payload.size}" }
        val body = ByteArray(HEADER_SIZE + payload.size)
        body[0] = VERSION.toByte()
        body[1] = type.code.toByte()
        body[2] = (payload.size ushr 8).toByte()
        body[3] = payload.size.toByte()
        payload.copyInto(body, HEADER_SIZE)

        val crc = crc16(body)
        return body + byteArrayOf((crc ushr 8).toByte(), crc.toByte())
    }

    fun unframe(packet: ByteArray): Pair<MessageType, ByteArray> {
        if (packet.size < HEADER_SIZE + CRC_SIZE) {
            throw PacketException("packet too short: ${packet.size}")
        }
        val version = packet[0].toInt() and 0xFF
        if (version != VERSION) throw PacketException("unsupported version $version")

        val length = ((packet[2].toInt() and 0xFF) shl 8) or (packet[3].toInt() and 0xFF)
        if (length > MAX_PAYLOAD) throw PacketException("declared length too large: $length")
        if (packet.size != HEADER_SIZE + length + CRC_SIZE) {
            throw PacketException("length mismatch: declared $length, packet is ${packet.size}")
        }

        val body = packet.copyOfRange(0, packet.size - CRC_SIZE)
        val carried = ((packet[packet.size - 2].toInt() and 0xFF) shl 8) or
            (packet[packet.size - 1].toInt() and 0xFF)
        if (crc16(body) != carried) throw PacketException("bad CRC")

        val type = MessageType.of(packet[1].toInt() and 0xFF)
            ?: throw PacketException("unknown message type ${packet[1].toInt() and 0xFF}")
        return type to packet.copyOfRange(HEADER_SIZE, HEADER_SIZE + length)
    }

    /** CRC-16/CCITT-FALSE: poly 0x1021, init 0xFFFF, no reflection, no final xor. */
    fun crc16(data: ByteArray): Int {
        var crc = 0xFFFF
        for (byte in data) {
            crc = crc xor ((byte.toInt() and 0xFF) shl 8)
            repeat(8) {
                crc = if (crc and 0x8000 != 0) ((crc shl 1) xor 0x1021) and 0xFFFF
                else (crc shl 1) and 0xFFFF
            }
        }
        return crc
    }

    fun encodeControl(command: ControlCommand): ByteArray {
        require(command.seq in 0..0xFFFF) { "seq out of range: ${command.seq}" }
        require(command.steering in STEERING_MIN..STEERING_MAX) {
            "steering out of range: ${command.steering}"
        }
        require(command.throttle in THROTTLE_MIN..THROTTLE_MAX) {
            "throttle out of range: ${command.throttle}"
        }
        return frame(MessageType.CONTROL, command.encode())
    }

    /** Out of range values are clamped, never rejected: see the contract. */
    fun decodeControl(packet: ByteArray): ControlCommand {
        val (type, payload) = unframe(packet)
        if (type != MessageType.CONTROL) throw PacketException("expected control, got $type")
        val command = decode(payload) { ControlCommand.ADAPTER.decode(it) }
        return command.copy(
            steering = command.steering.coerceIn(STEERING_MIN, STEERING_MAX),
            throttle = command.throttle.coerceIn(THROTTLE_MIN, THROTTLE_MAX),
        )
    }

    fun encodeTelemetry(telemetry: Telemetry): ByteArray =
        frame(MessageType.TELEMETRY, telemetry.encode())

    fun decodeTelemetry(packet: ByteArray): Telemetry {
        val (type, payload) = unframe(packet)
        if (type != MessageType.TELEMETRY) throw PacketException("expected telemetry, got $type")
        return decode(payload) { Telemetry.ADAPTER.decode(it) }
    }

    /** Compares 16 bit sequence numbers, handling the wrap past 65535. */
    fun isNewerSeq(incoming: Int, lastSeen: Int): Boolean {
        val distance = Math.floorMod(incoming - lastSeen, SEQ_MODULO)
        return distance < SEQ_MODULO / 2 && incoming != lastSeen
    }

    private inline fun <T> decode(payload: ByteArray, read: (ByteArray) -> T): T =
        try {
            read(payload)
        } catch (failure: IOException) {
            throw PacketException("malformed payload: ${failure.message}")
        }
}

enum class MessageType(val code: Int) {
    CONTROL(0x01),
    TELEMETRY(0x02),
    ;

    companion object {
        fun of(code: Int): MessageType? = entries.firstOrNull { it.code == code }
    }
}

/** Raised on any malformed packet. Callers drop the packet, they never reply. */
class PacketException(message: String) : Exception(message)
