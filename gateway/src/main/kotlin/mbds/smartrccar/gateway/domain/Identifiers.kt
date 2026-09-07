package mbds.smartrccar.gateway.domain

import kotlin.random.Random

@JvmInline
value class CarId(val value: String) {
    init {
        require(value.isNotBlank()) { "a car id cannot be blank" }
    }

    override fun toString(): String = value
}

@JvmInline
value class DriverId(val value: String) {
    init {
        require(value.isNotBlank()) { "a driver id cannot be blank" }
    }

    override fun toString(): String = value
}

@JvmInline
value class SessionId(val value: String) {
    init {
        require(value.isNotBlank()) { "a session id cannot be blank" }
    }

    override fun toString(): String = value

    companion object {
        private const val SIZE = 16
        private const val ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"

        fun random(random: Random): SessionId =
            SessionId((1..SIZE).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString(""))
    }
}

/** Six digits, checked here, so a code that exists is a well formed one. */
@JvmInline
value class PairingCode(val value: String) {
    init {
        require(value.length == LENGTH && value.all { it.isDigit() }) {
            "a pairing code is exactly $LENGTH digits, got '$value'"
        }
    }

    override fun toString(): String = value

    companion object {
        const val LENGTH: Int = 6

        fun random(random: Random): PairingCode =
            PairingCode((1..LENGTH).map { random.nextInt(10) }.joinToString(""))
    }
}
