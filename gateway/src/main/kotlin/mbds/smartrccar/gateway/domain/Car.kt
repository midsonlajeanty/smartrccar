package mbds.smartrccar.gateway.domain

import java.time.Duration
import java.time.Instant

/** Where a car can be reached, once the phone has been given its address. */
data class CarAddress(
    val host: String,
    val controlPort: Int,
    val telemetryPort: Int,
) {
    init {
        require(host.isNotBlank()) { "a car address needs a host" }
        require(controlPort in PORT_RANGE) { "control port out of range: $controlPort" }
        require(telemetryPort in PORT_RANGE) { "telemetry port out of range: $telemetryPort" }
    }

    private companion object {
        val PORT_RANGE = 1..65535
    }
}

enum class CarStatus { ONLINE, OFFLINE }

/**
 * A car that announced itself. It carries at most one unspent pairing code:
 * pairing drops the code instead of flagging it, so single use is a property
 * of the type rather than a check someone must remember to write.
 */
data class Car(
    val id: CarId,
    val address: CarAddress,
    val code: PairingCode?,
    val codeIssuedAt: Instant,
    val lastSeenAt: Instant,
    val status: CarStatus = CarStatus.ONLINE,
) {
    fun codeIsValidAt(now: Instant): Boolean =
        code != null && Duration.between(codeIssuedAt, now) < CODE_LIFETIME

    fun withoutCode(): Car = copy(code = null)

    fun seenAt(now: Instant): Car = copy(lastSeenAt = now, status = CarStatus.ONLINE)

    fun isSilentAt(now: Instant): Boolean =
        Duration.between(lastSeenAt, now) >= HEARTBEAT_TIMEOUT

    companion object {
        /** Section 7 of the contract: a code lives five minutes. */
        val CODE_LIFETIME: Duration = Duration.ofMinutes(5)

        /** And a car silent for fifteen seconds is considered gone. */
        val HEARTBEAT_TIMEOUT: Duration = Duration.ofSeconds(15)
    }
}
