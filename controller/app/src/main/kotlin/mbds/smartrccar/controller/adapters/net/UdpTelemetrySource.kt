package mbds.smartrccar.controller.adapters.net

import java.net.DatagramPacket
import java.net.DatagramSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import mbds.smartrccar.controller.domain.CarSnapshot
import mbds.smartrccar.controller.domain.Envelope
import mbds.smartrccar.controller.domain.PacketException
import mbds.smartrccar.controller.ports.TelemetrySource

private const val RECEIVE_SIZE = Envelope.MAX_PAYLOAD + 64

/** Telemetry over UDP. A malformed packet is dropped, never answered. */
class UdpTelemetrySource(port: Int = Envelope.TELEMETRY_PORT) : TelemetrySource {
    private val socket = DatagramSocket(port)

    override fun snapshots(): Flow<CarSnapshot> = callbackFlow {
        val buffer = ByteArray(RECEIVE_SIZE)
        while (isActive && !socket.isClosed) {
            val datagram = DatagramPacket(buffer, buffer.size)
            val received = runCatching { socket.receive(datagram); true }.getOrDefault(false)
            if (!received) break
            try {
                val telemetry = Envelope.decodeTelemetry(
                    datagram.data.copyOfRange(0, datagram.length)
                )
                trySend(CarSnapshot.of(telemetry))
            } catch (_: PacketException) {
                // Dropped on purpose: a corrupted packet tells us nothing.
            }
        }
        awaitClose { socket.close() }
    }.flowOn(Dispatchers.IO)

    override fun close() {
        socket.close()
    }
}
