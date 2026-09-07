package mbds.smartrccar.controller.adapters.net

import android.util.Log
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import mbds.smartrccar.controller.domain.CarSnapshot
import mbds.smartrccar.controller.domain.Envelope
import mbds.smartrccar.controller.domain.PacketException
import mbds.smartrccar.controller.ports.TelemetrySource

private const val RECEIVE_SIZE = Envelope.MAX_PAYLOAD + 64
private const val TAG = "RcTelemetry"

/**
 * Telemetry over UDP. A malformed packet is dropped, never answered.
 *
 * The socket opens when someone starts listening and closes when they stop.
 * Two failures are handled rather than thrown: the port may be taken, and the
 * receive loop blocks, so it runs in its own coroutine and is unblocked by
 * closing the socket from awaitClose.
 */
class UdpTelemetrySource(private val port: Int = Envelope.TELEMETRY_PORT) : TelemetrySource {

    @Volatile private var socket: DatagramSocket? = null

    override fun snapshots(): Flow<CarSnapshot> = callbackFlow {
        // Not inside an `apply`: DatagramSocket has a `port` of its own, and it
        // would quietly shadow ours.
        val address = InetSocketAddress(port)
        val bound = try {
            val unbound = DatagramSocket(null)
            unbound.reuseAddress = true
            unbound.bind(address)
            unbound
        } catch (failure: Exception) {
            // No throw: the driver then sees the link reported as lost, which
            // is true, instead of the application dying under them.
            Log.w(TAG, "port $port could not be opened, no telemetry will arrive", failure)
            null
        }
        socket = bound

        if (bound != null) {
            launch(Dispatchers.IO) {
                val buffer = ByteArray(RECEIVE_SIZE)
                while (!bound.isClosed) {
                    val datagram = DatagramPacket(buffer, buffer.size)
                    if (!runCatching { bound.receive(datagram); true }.getOrDefault(false)) break
                    try {
                        trySend(
                            CarSnapshot.of(
                                Envelope.decodeTelemetry(
                                    datagram.data.copyOfRange(0, datagram.length)
                                )
                            )
                        )
                    } catch (_: PacketException) {
                        // Dropped on purpose: a corrupted packet tells us nothing.
                    }
                }
            }
        }

        awaitClose {
            bound?.close()
            socket = null
        }
    }

    override fun close() {
        socket?.close()
        socket = null
    }
}
