package mbds.smartrccar.controller.adapters.video

import android.util.Log
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

private const val TAG = "RcSignaling"
private const val NORMAL_CLOSURE = 1000
private const val BUFFER = 16

/**
 * The postman's window: SDP and ICE go through the pairing server, and only
 * those. No driving command and no image ever travels here.
 *
 * `open` takes what to do once the socket is up, because sending the offer a
 * moment too early drops it silently, and the picture then never arrives with
 * nothing in the logs to say why.
 */
class SignalingClient(private val url: String) {
    private val http = OkHttpClient()
    private var socket: WebSocket? = null

    private val incoming = MutableSharedFlow<JSONObject>(replay = 0, extraBufferCapacity = BUFFER)
    val messages: SharedFlow<JSONObject> = incoming.asSharedFlow()

    fun open(onReady: () -> Unit) {
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.i(TAG, "signalling open")
                onReady()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { JSONObject(text) }.getOrNull()?.let(incoming::tryEmit)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                // No throw: losing the negotiation must cost the picture, not
                // the driving screen.
                Log.w(TAG, "signalling lost", t)
            }
        }
        socket = http.newWebSocket(Request.Builder().url(url).build(), listener)
    }

    fun send(message: JSONObject) {
        val sent = socket?.send(message.toString()) ?: false
        if (!sent) Log.w(TAG, "could not send a ${message.optString("type")}")
    }

    fun close() {
        socket?.close(NORMAL_CLOSURE, null)
        socket = null
    }
}
