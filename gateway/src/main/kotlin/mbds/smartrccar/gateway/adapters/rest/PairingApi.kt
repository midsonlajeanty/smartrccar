package mbds.smartrccar.gateway.adapters.rest

import mbds.smartrccar.gateway.adapters.ws.SignalingHandler
import mbds.smartrccar.gateway.domain.CarAddress
import mbds.smartrccar.gateway.domain.CarId
import mbds.smartrccar.gateway.domain.DriverId
import mbds.smartrccar.gateway.domain.HangUpResult
import mbds.smartrccar.gateway.domain.Pairing
import mbds.smartrccar.gateway.domain.PairingCode
import mbds.smartrccar.gateway.domain.PairingLink
import mbds.smartrccar.gateway.domain.PairingScheme
import mbds.smartrccar.gateway.domain.PairingResult
import mbds.smartrccar.gateway.domain.Session
import mbds.smartrccar.gateway.domain.SessionId
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.support.ServletUriComponentsBuilder

/** Section 7 of the contract, and nothing more. Every rule lives in Pairing. */
@RestController
@RequestMapping("/api/v1")
class PairingApi(
    private val pairing: Pairing,
    @Value("\${gateway.public-url:}") private val configuredPublicUrl: String,
    @Value("\${gateway.pairing-scheme}") rawScheme: String,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val scheme = PairingScheme.of(rawScheme)

    @PostMapping("/cars/register")
    fun register(@RequestBody request: RegisterRequest): RegisterResponse {
        val registration = pairing.register(
            CarId(request.carId),
            CarAddress(request.host, request.controlPort, request.telemetryPort),
        )
        return RegisterResponse(
            carId = registration.car.id.value,
            pairingCode = registration.code.value,
            expiresAt = registration.expiresAt,
            pairingUrl = PairingLink.forCode(publicUrl(), scheme, registration.code),
        )
    }

    private fun publicUrl(): String =
        configuredPublicUrl.ifBlank {
            ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString()
        }

    @PostMapping("/cars/heartbeat")
    fun heartbeat(@RequestBody request: HeartbeatRequest): ResponseEntity<Any> {
        val car = pairing.heartbeat(CarId(request.carId))
            ?: return notFound("unknown car", "this car is not registered")
        return ResponseEntity.ok(
            HeartbeatResponse(
                carId = car.id.value,
                status = car.status.name,
                lastSeenAt = car.lastSeenAt,
                sessionId = pairing.activeSessionOf(car.id)?.id?.value,
            )
        )
    }

    @PostMapping("/pair")
    fun pair(@RequestBody request: PairRequest): ResponseEntity<Any> {
        val code = runCatching { PairingCode(request.code) }.getOrNull()
            ?: return status(HttpStatus.BAD_REQUEST, "bad code", "a pairing code is six digits")

        return when (val result = pairing.pair(code, DriverId(request.driverId))) {
            is PairingResult.Paired -> ResponseEntity.ok(
                PairResponse(
                    sessionId = result.session.id.value,
                    carId = result.car.id.value,
                    host = result.car.address.host,
                    controlPort = result.car.address.controlPort,
                    telemetryPort = result.car.address.telemetryPort,
                    signalingPath = "${SignalingHandler.PATH}?" +
                        "${SignalingHandler.SESSION_PARAMETER}=${result.session.id.value}",
                )
            )

            PairingResult.UnknownCode ->
                notFound("unknown code", "no car is waiting with this code")

            PairingResult.ExpiredCode ->
                status(HttpStatus.GONE, "expired code", "this code is older than five minutes")

            PairingResult.CarOffline ->
                status(HttpStatus.CONFLICT, "car offline", "this car stopped sending heartbeats")
        }
    }

    @GetMapping("/sessions/{id}")
    fun session(@PathVariable id: String): ResponseEntity<Any> {
        val session = runCatching { SessionId(id) }.getOrNull()?.let(pairing::session)
            ?: return notFound("unknown session", NO_SUCH_SESSION)
        return ResponseEntity.ok(session.toResponse())
    }

    @DeleteMapping("/sessions/{id}")
    fun hangUp(@PathVariable id: String): ResponseEntity<Any> {
        val sessionId = runCatching { SessionId(id) }.getOrNull()
            ?: return notFound("unknown session", NO_SUCH_SESSION)
        return when (val result = pairing.hangUp(sessionId)) {
            is HangUpResult.Closed -> ResponseEntity.ok(result.session.toResponse())
            HangUpResult.UnknownSession -> notFound("unknown session", NO_SUCH_SESSION)
        }
    }

    /**
     * The message of a domain `require` quotes the offending value, which is
     * useful in the log and has no business traveling back to the caller.
     */
    @ExceptionHandler(IllegalArgumentException::class)
    fun onInvalidInput(failure: IllegalArgumentException): ResponseEntity<Any> {
        log.info("rejected a malformed request: {}", failure.message)
        return status(HttpStatus.BAD_REQUEST, "bad request", "one of the fields is not valid")
    }

    private fun Session.toResponse() = SessionResponse(
        sessionId = id.value,
        carId = carId.value,
        driverId = driverId.value,
        state = state.name,
        openedAt = openedAt,
        closedReason = closedReason?.name,
    )

    private fun notFound(error: String, detail: String) =
        status(HttpStatus.NOT_FOUND, error, detail)

    private fun status(code: HttpStatus, error: String, detail: String): ResponseEntity<Any> =
        ResponseEntity.status(code).body(ErrorResponse(error, detail))

    private companion object {
        // Error details never echo what the caller sent: it tells them nothing
        // they do not already know, and it keeps user input out of responses.
        const val NO_SUCH_SESSION = "no session with this id"
    }
}
