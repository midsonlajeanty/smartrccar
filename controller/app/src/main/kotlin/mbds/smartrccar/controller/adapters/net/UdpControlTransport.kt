package mbds.smartrccar.controller.adapters.net

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mbds.smartrccar.controller.ports.CarEndpoint
import mbds.smartrccar.controller.ports.ControlTransport

/** Commands over UDP. A lost command is never resent: the next one is 33 ms away. */
class UdpControlTransport : ControlTransport {
    private val socket = DatagramSocket()

    @Volatile private var target: Pair<InetAddress, Int>? = null

    override fun aimAt(endpoint: CarEndpoint) {
        target = InetAddress.getByName(endpoint.host) to endpoint.controlPort
    }

    override suspend fun send(packet: ByteArray) {
        val destination = target ?: return
        withContext(Dispatchers.IO) {
            runCatching {
                socket.send(DatagramPacket(packet, packet.size, destination.first, destination.second))
            }
        }
    }

    override fun close() {
        socket.close()
    }
}
