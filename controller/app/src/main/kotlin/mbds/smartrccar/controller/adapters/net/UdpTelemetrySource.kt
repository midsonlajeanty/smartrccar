package mbds.smartrccar.controller.adapters.net

import java.net.DatagramPacket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import mbds.smartrccar.controller.domain.CarSnapshot
import mbds.smartrccar.controller.domain.Envelope
import mbds.smartrccar.controller.domain.PacketException
import mbds.smartrccar.controller.ports.TelemetrySource

private const val RECEIVE_SIZE = Envelope.MAX_PAYLOAD + 64

/**
 * Telemetry over UDP, read from the socket the commands leave from. A
 * malformed packet is dropped, never answered.
 *
 * The receive loop blocks, so it runs in its own coroutine and is unblocked
 * by closing the link from awaitClose. If the link is closed while someone
 * still listens, the loop opens it again.
 */
class UdpTelemetrySource(private val link: UdpLink) : TelemetrySource {

    override fun snapshots(): Flow<CarSnapshot> = callbackFlow {
        launch(Dispatchers.IO) {
            val buffer = ByteArray(RECEIVE_SIZE)
            while (isActive) {
                val datagram = DatagramPacket(buffer, buffer.size)
                if (!runCatching { link.open().receive(datagram) }.isSuccess) continue
                try {
                    trySend(
                        CarSnapshot.of(
                            Envelope.decodeTelemetry(datagram.data.copyOfRange(0, datagram.length))
                        )
                    )
                } catch (_: PacketException) {
                    // Dropped on purpose: a corrupted packet tells us nothing.
                }
            }
        }
        awaitClose { link.close() }
    }

    override fun close() = link.close()
}
