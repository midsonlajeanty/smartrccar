package mbds.smartrccar.controller.adapters.net

import java.net.DatagramPacket
import java.net.InetAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mbds.smartrccar.controller.ports.CarEndpoint
import mbds.smartrccar.controller.ports.ControlTransport

/**
 * Commands over UDP. A lost command is never resent: the next one is 33 ms
 * away, and a command that is 200 ms old is worse than no command at all.
 *
 * The link reopens on the next send if it was closed, so a screen that comes
 * and goes never leaves the driver with a mute transport.
 */
class UdpControlTransport(private val link: UdpLink) : ControlTransport {

    @Volatile private var target: Pair<InetAddress, Int>? = null

    override fun aimAt(endpoint: CarEndpoint) {
        target = InetAddress.getByName(endpoint.host) to endpoint.controlPort
    }

    override suspend fun send(packet: ByteArray) {
        val destination = target ?: return
        withContext(Dispatchers.IO) {
            runCatching {
                link.open().send(
                    DatagramPacket(packet, packet.size, destination.first, destination.second)
                )
            }
        }
    }

    override fun close() = link.close()
}
