package mbds.smartrccar.controller.ui.driving

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mbds.smartrccar.controller.BuildConfig
import mbds.smartrccar.controller.adapters.video.MjpegVideo
import mbds.smartrccar.controller.adapters.video.SignalingClient
import mbds.smartrccar.controller.adapters.video.WebRtcClient
import mbds.smartrccar.controller.ports.CarEndpoint
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

/** Which path to try first. WebRTC gives up on its own after five seconds. */
enum class VideoPath { WEBRTC, MJPEG }

private const val WEBRTC_GRACE_MS = 5_000L
private const val TAG = "RcVideo"

fun configuredVideoPath(): VideoPath =
    if (BuildConfig.VIDEO_PATH.equals("mjpeg", ignoreCase = true)) VideoPath.MJPEG
    else VideoPath.WEBRTC

/**
 * The picture, whichever way it arrives.
 *
 * WebRTC is tried first and falls back to MJPEG on its own after five
 * seconds without a frame, without asking the driver anything: a late picture
 * beats no picture, and a dialog in the middle of a driving screen is worse
 * than both.
 */
@Composable
fun VideoPane(
    endpoint: CarEndpoint,
    sessionId: String,
    modifier: Modifier = Modifier,
    signalingUrl: String = "${BuildConfig.GATEWAY_URL.replaceFirst("http", "ws")}/ws/signaling",
    path: VideoPath = configuredVideoPath(),
) {
    if (path == VideoPath.MJPEG) {
        MjpegVideo(endpoint = endpoint, modifier = modifier)
        return
    }

    val context = LocalContext.current
    val signaling = remember(sessionId) { SignalingClient("$signalingUrl?session=$sessionId") }
    val client = remember(sessionId) { WebRtcClient(context, signaling) }
    val track by client.remoteTrack.collectAsState()
    var giveUp by remember(sessionId) { mutableStateOf(false) }

    LaunchedEffect(sessionId) {
        launch { signaling.messages.collect(client::accept) }
        signaling.open { client.connect() }
    }

    LaunchedEffect(sessionId) {
        delay(WEBRTC_GRACE_MS)
        giveUp = client.remoteTrack.value == null
        Log.i(TAG, if (giveUp) "no webrtc frame in 5 s, falling back to mjpeg" else "webrtc is up")
    }

    DisposableEffect(sessionId) {
        onDispose {
            signaling.close()
            client.close()
        }
    }

    val remote = track
    when {
        remote != null -> Box(modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    SurfaceViewRenderer(viewContext).apply {
                        init(client.egl.eglBaseContext, null)
                        setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                        setEnableHardwareScaler(true)
                        remote.addSink(this)
                    }
                },
            )
        }

        giveUp -> MjpegVideo(endpoint = endpoint, modifier = modifier)

        else -> VideoPlaceholder()
    }
}
