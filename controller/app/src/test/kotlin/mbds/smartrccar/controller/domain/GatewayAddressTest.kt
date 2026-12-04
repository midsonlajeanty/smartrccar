package mbds.smartrccar.controller.domain

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

class GatewayAddressTest {

    private val saved = mutableListOf<String>()
    private val address = GatewayAddress("http://10.0.2.2:8080", saved::add)

    @Test
    fun `a new address is used and remembered`() {
        assertTrue(address.moveTo("https://rc-api.example.com"))

        assertEquals("https://rc-api.example.com", address.url.value)
        assertEquals(listOf("https://rc-api.example.com"), saved)
    }

    @Test
    fun `spaces and trailing slashes typed by a thumb are dropped`() {
        address.moveTo(" http://192.168.1.20:8080/ ")
        assertEquals("http://192.168.1.20:8080", address.url.value)
    }

    @Test
    fun `an address that is not one changes nothing`() {
        assertFalse(address.moveTo("not an address"))

        assertEquals("http://10.0.2.2:8080", address.url.value)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun `signalling follows the gateway and its encryption`() {
        assertEquals("ws://10.0.2.2:8080/ws/signaling", address.signalingUrl)

        address.moveTo("https://rc-api.example.com")
        assertEquals("wss://rc-api.example.com/ws/signaling", address.signalingUrl)
    }
}
