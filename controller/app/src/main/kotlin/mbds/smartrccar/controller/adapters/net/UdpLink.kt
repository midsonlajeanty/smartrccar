package mbds.smartrccar.controller.adapters.net

import android.util.Log
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.SocketException
import mbds.smartrccar.controller.domain.Envelope

private const val TAG = "RcLink"

/**
 * The one socket between the phone and the car: commands leave from it and
 * telemetry comes back to it, because a router only lets an answer in on the
 * port the question left from. It takes the telemetry port when it can, so a
 * car that still answers on the fixed port is heard as well.
 */
class UdpLink(private val port: Int = Envelope.TELEMETRY_PORT) {

    private val lock = Any()

    @Volatile private var socket: DatagramSocket? = null

    fun open(): DatagramSocket = synchronized(lock) {
        socket?.takeIf { !it.isClosed } ?: bind().also { socket = it }
    }

    fun close() = synchronized(lock) {
        socket?.close()
        socket = null
    }

    private fun bind(): DatagramSocket {
        val unbound = DatagramSocket(null)
        unbound.reuseAddress = true
        return try {
            unbound.bind(InetSocketAddress(port))
            unbound
        } catch (failure: SocketException) {
            unbound.close()
            Log.w(TAG, "port $port is taken, a car that answers only there will not be heard", failure)
            DatagramSocket()
        }
    }
}
