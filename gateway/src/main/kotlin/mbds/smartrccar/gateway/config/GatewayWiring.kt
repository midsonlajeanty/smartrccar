package mbds.smartrccar.gateway.config

import mbds.smartrccar.gateway.adapters.SystemClock
import mbds.smartrccar.gateway.adapters.memory.InMemoryCarRegistry
import mbds.smartrccar.gateway.adapters.memory.InMemorySessionStore
import mbds.smartrccar.gateway.adapters.ws.SignalingHandler
import mbds.smartrccar.gateway.domain.Pairing
import mbds.smartrccar.gateway.ports.CarRegistry
import mbds.smartrccar.gateway.ports.Clock
import mbds.smartrccar.gateway.ports.SessionStore
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.socket.config.annotation.EnableWebSocket
import org.springframework.web.socket.config.annotation.WebSocketConfigurer
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry

/** The wiring, in one place, in plain sight. */
@Configuration
@EnableWebSocket
class GatewayWiring : WebSocketConfigurer {

    @Bean
    fun clock(): Clock = SystemClock()

    @Bean
    fun carRegistry(): CarRegistry = InMemoryCarRegistry()

    @Bean
    fun sessionStore(): SessionStore = InMemorySessionStore()

    @Bean
    fun signalingHandler(): SignalingHandler = SignalingHandler()

    @Bean
    fun pairing(
        cars: CarRegistry,
        sessions: SessionStore,
        signaling: SignalingHandler,
        clock: Clock,
    ): Pairing = Pairing(cars, sessions, signaling, clock)

    override fun registerWebSocketHandlers(registry: WebSocketHandlerRegistry) {
        registry.addHandler(signalingHandler(), SignalingHandler.PATH).setAllowedOrigins("*")
    }
}
