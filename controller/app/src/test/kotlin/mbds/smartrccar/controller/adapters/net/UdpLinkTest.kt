package mbds.smartrccar.controller.adapters.net

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mbds.smartrccar.contract.ControlCommand
import mbds.smartrccar.contract.Telemetry
import mbds.smartrccar.controller.domain.Envelope
import mbds.smartrccar.controller.ports.CarEndpoint
import org.junit.Test

class UdpLinkTest {

    @Test
    fun telemetryArrivesOnThePortTheCommandsLeftFrom() = runBlocking {
        val car = DatagramSocket(0, InetAddress.getLoopbackAddress()).apply { soTimeout = 3_000 }
        val link = UdpLink(port = 0)
        val transport = UdpControlTransport(link)
        val source = UdpTelemetrySource(link)
        try {
            transport.aimAt(CarEndpoint("127.0.0.1", car.localPort, Envelope.TELEMETRY_PORT))
            val snapshot = async(Dispatchers.IO) { withTimeout(5_000) { source.snapshots().first() } }

            transport.send(Envelope.encodeControl(ControlCommand(seq = 1)))
            val command = DatagramPacket(ByteArray(600), 600)
            car.receive(command)
            val reply = Envelope.encodeTelemetry(Telemetry(seq = 7, battery_mv = 12_000))
            car.send(DatagramPacket(reply, reply.size, command.socketAddress))

            assertEquals(7, snapshot.await().seq)
        } finally {
            transport.close()
            source.close()
            car.close()
        }
    }
}
