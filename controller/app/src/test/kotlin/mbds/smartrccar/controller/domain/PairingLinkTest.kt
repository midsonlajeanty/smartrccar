package mbds.smartrccar.controller.domain

import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test

class PairingLinkTest {

    private val expected = PairingLink(gateway = "https://rc-api.example.com", code = "471908")

    @Test
    fun `the private scheme gives the gateway and the code`() {
        val link = "smartrccar://pair?gateway=https%3A%2F%2Frc-api.example.com&code=471908"
        assertEquals(expected, PairingLink.parse(link))
    }

    @Test
    fun `the https form gives the same thing`() {
        val link =
            "https://rc-api.example.com/pair?gateway=https%3A%2F%2Frc-api.example.com&code=471908"
        assertEquals(expected, PairingLink.parse(link))
    }

    @Test
    fun `a gateway on the local network keeps its port`() {
        val link = "smartrccar://pair?gateway=http%3A%2F%2F192.168.1.20%3A8080&code=471908"
        assertEquals("http://192.168.1.20:8080", PairingLink.parse(link)?.gateway)
    }

    @Test
    fun `a code that is not six digits is refused`() {
        listOf("47190", "4719080", "47190a", "").forEach { code ->
            assertNull(PairingLink.parse("smartrccar://pair?gateway=http%3A%2F%2Fhost&code=$code"))
        }
    }

    @Test
    fun `a gateway that is not a web address is refused`() {
        listOf("ftp%3A%2F%2Fhost", "host", "http%3A%2F%2F", "").forEach { gateway ->
            assertNull(PairingLink.parse("smartrccar://pair?gateway=$gateway&code=471908"))
        }
    }

    @Test
    fun `any other qr code is refused`() {
        listOf(
            "",
            "hello world",
            "https://example.com/",
            "smartrccar://drive?gateway=http%3A%2F%2Fhost&code=471908",
            "otpauth://pair?gateway=http%3A%2F%2Fhost&code=471908",
            "smartrccar://pair?gateway=%ZZ&code=471908",
        ).forEach { assertNull(PairingLink.parse(it), it) }
    }
}
