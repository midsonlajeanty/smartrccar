package mbds.smartrccar.gateway.adapters.ws

import java.util.concurrent.ConcurrentHashMap
import mbds.smartrccar.gateway.domain.ClosedReason
import mbds.smartrccar.gateway.domain.SessionId
import mbds.smartrccar.gateway.domain.SessionParty
import mbds.smartrccar.gateway.ports.SignalingChannel
import org.springframework.web.socket.CloseStatus
import org.springframework.web.socket.TextMessage
import org.springframework.web.socket.WebSocketSession
import org.springframework.web.socket.handler.TextWebSocketHandler

/**
 * Relays signaling messages between the two members of a session without
 * reading them. The server is a postman for the video negotiation: it must
 * never learn what SDP or ICE mean.
 */
class SignalingHandler : TextWebSocketHandler(), SignalingChannel {
    private val rooms = ConcurrentHashMap<SessionId, MutableSet<WebSocketSession>>()

    override fun afterConnectionEstablished(session: WebSocketSession) {
        val id = sessionIdOf(session)
        if (id == null) {
            session.close(CloseStatus.BAD_DATA.withReason("missing session parameter"))
            return
        }
        rooms.computeIfAbsent(id) { ConcurrentHashMap.newKeySet() }.add(session)
    }

    override fun handleTextMessage(session: WebSocketSession, message: TextMessage) {
        val id = sessionIdOf(session) ?: return
        rooms[id].orEmpty().filter { it.id != session.id && it.isOpen }.forEach {
            it.sendMessage(TextMessage(message.payload))
        }
    }

    override fun afterConnectionClosed(session: WebSocketSession, status: CloseStatus) {
        val id = sessionIdOf(session) ?: return
        rooms[id]?.remove(session)
        rooms.remove(id, emptySet<WebSocketSession>())
    }

    override fun relay(sessionId: SessionId, from: SessionParty, payload: String) {
        rooms[sessionId].orEmpty().filter { it.isOpen }.forEach { it.sendMessage(TextMessage(payload)) }
    }

    override fun announceClosed(sessionId: SessionId, reason: ClosedReason) {
        val peers = rooms.remove(sessionId).orEmpty()
        peers.filter { it.isOpen }.forEach { peer ->
            peer.sendMessage(TextMessage("""{"type":"session-closed","reason":"$reason"}"""))
            peer.close(CloseStatus.NORMAL.withReason(reason.name))
        }
    }

    private fun sessionIdOf(session: WebSocketSession): SessionId? {
        val raw = session.uri?.query
            ?.split("&")
            ?.firstOrNull { it.startsWith("$SESSION_PARAMETER=") }
            ?.substringAfter('=')
            ?: return null
        return runCatching { SessionId(raw) }.getOrNull()
    }

    companion object {
        const val SESSION_PARAMETER: String = "session"
        const val PATH: String = "/ws/signaling"
    }
}
