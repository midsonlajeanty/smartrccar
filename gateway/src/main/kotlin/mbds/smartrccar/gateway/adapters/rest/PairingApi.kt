package mbds.smartrccar.gateway.adapters.rest

import mbds.smartrccar.gateway.adapters.ws.SignalingHandler
import mbds.smartrccar.gateway.domain.CarAddress
import mbds.smartrccar.gateway.domain.CarId
import mbds.smartrccar.gateway.domain.DriverId
import mbds.smartrccar.gateway.domain.HangUpResult
import mbds.smartrccar.gateway.domain.Pairing
import mbds.smartrccar.gateway.domain.PairingCode
import mbds.smartrccar.gateway.domain.PairingResult
import mbds.smartrccar.gateway.domain.Session
import mbds.smartrccar.gateway.domain.SessionId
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

/** Section 7 of the contract, and nothing more. Every rule lives in Pairing. */
@RestController
@RequestMapping("/api/v1")
class PairingApi(private val pairing: Pairing) {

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
        )
    }

    @PostMapping("/cars/heartbeat")
    fun heartbeat(@RequestBody request: HeartbeatRequest): ResponseEntity<Any> {
        val car = pairing.heartbeat(CarId(request.carId))
            ?: return notFound("unknown car", "no car registered as '${request.carId}'")
        return ResponseEntity.ok(
            HeartbeatResponse(car.id.value, car.status.name, car.lastSeenAt)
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
            ?: return notFound("unknown session", "no session '$id'")
        return ResponseEntity.ok(session.toResponse())
    }

    @DeleteMapping("/sessions/{id}")
    fun hangUp(@PathVariable id: String): ResponseEntity<Any> {
        val sessionId = runCatching { SessionId(id) }.getOrNull()
            ?: return notFound("unknown session", "no session '$id'")
        return when (val result = pairing.hangUp(sessionId)) {
            is HangUpResult.Closed -> ResponseEntity.ok(result.session.toResponse())
            HangUpResult.UnknownSession -> notFound("unknown session", "no session '$id'")
        }
    }

    @ExceptionHandler(IllegalArgumentException::class)
    fun onInvalidInput(failure: IllegalArgumentException): ResponseEntity<Any> =
        status(HttpStatus.BAD_REQUEST, "bad request", failure.message ?: "invalid value")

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
}
