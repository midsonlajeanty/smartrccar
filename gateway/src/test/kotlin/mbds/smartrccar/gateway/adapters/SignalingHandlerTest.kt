package mbds.smartrccar.gateway.adapters

import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.web.socket.CloseStatus
import org.springframework.web.socket.TextMessage
import org.springframework.web.socket.WebSocketHttpHeaders
import org.springframework.web.socket.WebSocketSession
import org.springframework.web.socket.client.standard.StandardWebSocketClient
import org.springframework.web.socket.handler.TextWebSocketHandler

/**
 * The server must carry signaling messages without reading them, so this test
 * sends something that is not valid SDP on purpose.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SignalingHandlerTest {

    @LocalServerPort private var port: Int = 0

    @Autowired private lateinit var handler: mbds.smartrccar.gateway.adapters.ws.SignalingHandler

    private class Collector : TextWebSocketHandler() {
        val received = ArrayBlockingQueue<String>(8)
        val closes = ArrayBlockingQueue<CloseStatus>(4)

        override fun handleTextMessage(session: WebSocketSession, message: TextMessage) {
            received.offer(message.payload)
        }

        override fun afterConnectionClosed(session: WebSocketSession, status: CloseStatus) {
            closes.offer(status)
        }

        fun nextAfter(action: () -> Unit): String? =
            (1..50).firstNotNullOfOrNull {
                action()
                received.poll(100, TimeUnit.MILLISECONDS)
            }
    }

    private fun connect(session: String, collector: Collector): WebSocketSession =
        StandardWebSocketClient()
            .execute(
                collector,
                WebSocketHttpHeaders(),
                java.net.URI("ws://localhost:$port/ws/signaling?session=$session"),
            )
            .get(5, TimeUnit.SECONDS)

    @Test
    fun `a message reaches the other member of the session and nobody else`() {
        val car = Collector()
        val driver = Collector()
        val stranger = Collector()
        val carSocket = connect("session-relay", car)
        val driverSocket = connect("session-relay", driver)
        val strangerSocket = connect("another-session", stranger)

        val relayed = car.nextAfter { driverSocket.sendMessage(TextMessage("not-really-sdp")) }

        assertEquals("not-really-sdp", relayed)
        assertEquals(null, stranger.received.poll(200, TimeUnit.MILLISECONDS))

        carSocket.close()
        driverSocket.close()
        strangerSocket.close()
    }

    @Test
    fun `closing a session tells whoever is still connected`() {
        val driver = Collector()
        val socket = connect("session-closing", driver)

        val message = driver.nextAfter {
            handler.announceClosed(
                mbds.smartrccar.gateway.domain.SessionId("session-closing"),
                mbds.smartrccar.gateway.domain.ClosedReason.REPLACED,
            )
        }
        assertNotNull(message)
        assertEquals(true, message.contains("REPLACED"))
        assertNotNull(driver.closes.poll(5, TimeUnit.SECONDS))
        if (socket.isOpen) socket.close()
    }
}
