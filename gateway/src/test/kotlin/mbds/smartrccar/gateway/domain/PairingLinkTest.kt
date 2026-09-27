package mbds.smartrccar.gateway.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PairingLinkTest {

    private val code = PairingCode("471908")

    @Test
    fun `the private scheme carries the gateway and the code`() {
        val link = PairingLink.forCode("https://rc-api.example.com", PairingScheme.SMARTRCCAR, code)
        assertEquals(
            "smartrccar://pair?gateway=https%3A%2F%2Frc-api.example.com&code=471908",
            link,
        )
    }

    @Test
    fun `the https scheme hangs the link off the gateway itself`() {
        val link = PairingLink.forCode("https://rc-api.example.com", PairingScheme.HTTPS, code)
        assertEquals(
            "https://rc-api.example.com/pair?gateway=https%3A%2F%2Frc-api.example.com&code=471908",
            link,
        )
    }

    @Test
    fun `a trailing slash never becomes a double slash`() {
        val link = PairingLink.forCode("https://rc-api.example.com/", PairingScheme.HTTPS, code)
        assertEquals(
            "https://rc-api.example.com/pair?gateway=https%3A%2F%2Frc-api.example.com&code=471908",
            link,
        )
    }

    @Test
    fun `an address with its own query is encoded rather than truncated`() {
        val link = PairingLink.forCode("https://host/api?a=1&b=2", PairingScheme.SMARTRCCAR, code)
        assertEquals(
            "smartrccar://pair?gateway=https%3A%2F%2Fhost%2Fapi%3Fa%3D1%26b%3D2&code=471908",
            link,
        )
    }

    @Test
    fun `an unknown scheme is refused by name`() {
        val failure = assertFailsWith<IllegalArgumentException> { PairingScheme.of("ftp") }
        assertEquals("unknown pairing scheme: ftp", failure.message)
    }

    @Test
    fun `the scheme is read whatever its case`() {
        assertEquals(PairingScheme.HTTPS, PairingScheme.of("HTTPS"))
    }
}
