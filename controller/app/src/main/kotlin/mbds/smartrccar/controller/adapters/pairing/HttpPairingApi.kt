package mbds.smartrccar.controller.adapters.pairing

import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mbds.smartrccar.controller.domain.GatewayAddress
import mbds.smartrccar.controller.ports.CarEndpoint
import mbds.smartrccar.controller.ports.PairingApi
import mbds.smartrccar.controller.ports.PairingOutcome
import mbds.smartrccar.controller.ports.PairingRefusal
import org.json.JSONObject

/**
 * Talks to the pairing server over plain HTTP.
 *
 * DT-002 named Ktor here, back when the app was meant to run on iOS too.
 * With DT-004 that reason is gone, and two endpoints do not justify four
 * artifacts and a compiler plugin: HttpURLConnection and org.json both ship
 * with Android.
 */
class HttpPairingApi(private val gateway: GatewayAddress) : PairingApi {

    private val baseUrl: String get() = "${gateway.url.value}/api/v1"

    override suspend fun pair(code: String, driverId: String): PairingOutcome =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("code", code).put("driverId", driverId)
            val (status, payload) = post("/pair", body.toString())
                ?: return@withContext PairingOutcome.Refused(PairingRefusal.SERVER_UNREACHABLE)

            when (status) {
                HttpURLConnection.HTTP_OK -> readEndpoint(payload)
                HttpURLConnection.HTTP_NOT_FOUND ->
                    PairingOutcome.Refused(PairingRefusal.UNKNOWN_CODE)

                HTTP_GONE -> PairingOutcome.Refused(PairingRefusal.EXPIRED_CODE)
                HttpURLConnection.HTTP_CONFLICT ->
                    PairingOutcome.Refused(PairingRefusal.CAR_OFFLINE)

                else -> PairingOutcome.Refused(PairingRefusal.SERVER_UNREACHABLE)
            }
        }

    override suspend fun hangUp(sessionId: String) {
        withContext(Dispatchers.IO) {
            runCatching {
                openConnection("/sessions/$sessionId").apply {
                    requestMethod = "DELETE"
                    responseCode
                    disconnect()
                }
            }
        }
    }

    private fun readEndpoint(payload: String): PairingOutcome =
        runCatching {
            val json = JSONObject(payload)
            PairingOutcome.Paired(
                sessionId = json.getString("sessionId"),
                endpoint = CarEndpoint(
                    host = json.getString("host"),
                    controlPort = json.getInt("controlPort"),
                    telemetryPort = json.getInt("telemetryPort"),
                ),
            )
        }.getOrElse { PairingOutcome.Refused(PairingRefusal.SERVER_UNREACHABLE) }

    private fun post(path: String, body: String): Pair<Int, String>? = try {
        val connection = openConnection(path).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        connection.outputStream.use { it.write(body.toByteArray()) }
        val status = connection.responseCode
        val stream = if (status < HttpURLConnection.HTTP_BAD_REQUEST) {
            connection.inputStream
        } else {
            connection.errorStream
        }
        val payload = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        connection.disconnect()
        status to payload
    } catch (failure: Exception) {
        // Swallowing this silently once cost an hour: the screen said the car
        // was offline while the real problem was the phone refusing cleartext.
        Log.w(TAG, "the pairing server at $baseUrl could not be reached", failure)
        null
    }

    private fun openConnection(path: String): HttpURLConnection =
        (URL("$baseUrl$path").openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
        }

    private companion object {
        const val TAG = "RcPairing"
        const val TIMEOUT_MS = 4000
        const val HTTP_GONE = 410
    }
}
