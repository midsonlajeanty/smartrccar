package mbds.smartrccar.gateway.adapters

import kotlin.test.assertTrue
import tools.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

/**
 * The HTTP surface of section 7. The rules themselves are covered by
 * PairingTest, which needs no server; this checks the wiring and the codes.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PairingApiTest {

    @Autowired private lateinit var mvc: MockMvc

    @Autowired private lateinit var json: ObjectMapper

    private fun register(carId: String): String {
        val body = """{"carId":"$carId","host":"10.0.0.5","controlPort":9000,"telemetryPort":9001}"""
        val response = mvc.perform(
            post("/api/v1/cars/register").contentType(MediaType.APPLICATION_JSON).content(body)
        ).andExpect(status().isOk).andReturn().response.contentAsString
        return json.readTree(response).get("pairingCode").asText()
    }

    private fun pair(code: String, driver: String) = mvc.perform(
        post("/api/v1/pair")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"code":"$code","driverId":"$driver"}""")
    )

    @Test
    fun `registering hands the car a link a phone can scan`() {
        val body =
            """{"carId":"car-link-1","host":"10.0.0.5","controlPort":9000,"telemetryPort":9001}"""
        val response = mvc.perform(
            post("/api/v1/cars/register").contentType(MediaType.APPLICATION_JSON).content(body)
        ).andExpect(status().isOk).andReturn().response.contentAsString

        val tree = json.readTree(response)
        val code = tree.get("pairingCode").asText()
        val link = tree.get("pairingUrl").asText()

        assertTrue(link.startsWith("smartrccar://pair?gateway="), "unexpected link: $link")
        assertTrue(link.endsWith("&code=$code"), "the link must carry the code it was issued with")
    }

    @Test
    fun `a full pairing gives the phone the address of the car`() {
        val code = register("car-rest-1")

        pair(code, "alice")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.carId").value("car-rest-1"))
            .andExpect(jsonPath("$.host").value("10.0.0.5"))
            .andExpect(jsonPath("$.controlPort").value(9000))
            .andExpect(jsonPath("$.telemetryPort").value(9001))
            .andExpect(jsonPath("$.signalingPath").exists())
    }

    @Test
    fun `a spent code is refused`() {
        val code = register("car-rest-2")
        pair(code, "alice").andExpect(status().isOk)

        pair(code, "bob").andExpect(status().isNotFound)
    }

    @Test
    fun `a malformed code never reaches the rules`() {
        pair("12", "alice").andExpect(status().isBadRequest)
    }

    @Test
    fun `a session can be read and hung up`() {
        val code = register("car-rest-3")
        val paired = pair(code, "alice").andReturn().response.contentAsString
        val sessionId = json.readTree(paired).get("sessionId").asText()

        mvc.perform(get("/api/v1/sessions/$sessionId"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.state").value("ACTIVE"))

        mvc.perform(delete("/api/v1/sessions/$sessionId"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.state").value("CLOSED"))
            .andExpect(jsonPath("$.closedReason").value("HUNG_UP"))
    }

    @Test
    fun `an unknown session is a 404`() {
        mvc.perform(get("/api/v1/sessions/nope")).andExpect(status().isNotFound)
    }

    @Test
    fun `a heartbeat from an unknown car is a 404`() {
        mvc.perform(
            post("/api/v1/cars/heartbeat")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"carId":"ghost"}""")
        ).andExpect(status().isNotFound)
    }

    @Test
    fun `the heartbeat tells the car which session to join`() {
        val code = register("car-rest-5")

        fun heartbeat() = mvc.perform(
            post("/api/v1/cars/heartbeat")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"carId":"car-rest-5"}""")
        )

        heartbeat().andExpect(status().isOk).andExpect(jsonPath("$.sessionId").doesNotExist())

        val paired = pair(code, "alice").andReturn().response.contentAsString
        val sessionId = json.readTree(paired).get("sessionId").asText()

        heartbeat().andExpect(jsonPath("$.sessionId").value(sessionId))
    }

    @Test
    fun `a heartbeat keeps a registered car online`() {
        register("car-rest-4")

        mvc.perform(
            post("/api/v1/cars/heartbeat")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"carId":"car-rest-4"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("ONLINE"))
    }
}
