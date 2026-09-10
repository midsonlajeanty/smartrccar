package mbds.smartrccar.controller.adapters.video

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import org.webrtc.CandidatePairChangeEvent
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.VideoTrack

private const val TAG = "RcWebRtc"

/**
 * The driver's side of the video negotiation.
 *
 * The phone offers, because it is the one that knows when the driver is
 * looking at the driving screen. Everything here is torn down with the
 * screen: a peer connection that outlives its surface is a leak that shows up
 * as a black rectangle on the second run.
 */
class WebRtcClient(context: Context, private val signaling: SignalingClient) {

    val egl: EglBase = EglBase.create()

    private val factory: PeerConnectionFactory
    private var peer: PeerConnection? = null

    // The socket opens on OkHttp's thread and the screen closes on the main
    // one. Without this lock the two meet inside the native peer connection,
    // and calling into a disposed one is a segfault, not an exception.
    private val lock = Any()
    private var closed = false

    private val track = MutableStateFlow<VideoTrack?>(null)
    val remoteTrack: StateFlow<VideoTrack?> = track.asStateFlow()

    init {
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
                .createInitializationOptions()
        )
        factory = PeerConnectionFactory.builder()
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, true))
            .createPeerConnectionFactory()
    }

    fun connect() {
        synchronized(lock) {
            if (closed) {
                Log.i(TAG, "signalling opened after the screen went away, nothing to negotiate")
                return
            }
            negotiate()
        }
    }

    private fun negotiate() {
        // No STUN server: the car and the phone are on the same network, and a
        // demonstration that depends on the internet is a demonstration that
        // fails in a room without it.
        val configuration = PeerConnection.RTCConfiguration(emptyList()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }

        peer = factory.createPeerConnection(configuration, object : PeerObserver() {
            override fun onIceCandidate(candidate: IceCandidate) {
                signaling.send(
                    JSONObject()
                        .put("type", "ice")
                        .put("candidate", candidate.sdp)
                        .put("sdpMid", candidate.sdpMid)
                        .put("sdpMLineIndex", candidate.sdpMLineIndex)
                )
            }

            override fun onTrack(transceiver: RtpTransceiver) {
                val received = transceiver.receiver.track()
                if (received?.kind() == MediaStreamTrack.VIDEO_TRACK_KIND) {
                    track.value = received as VideoTrack
                }
            }
        })

        peer?.addTransceiver(
            MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO,
            RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.RECV_ONLY),
        )
        offer()
    }

    fun accept(message: JSONObject) = synchronized(lock) {
        if (closed) return
        when (message.optString("type")) {
            "answer" -> peer?.setRemoteDescription(
                LoggingSdpObserver("setRemote"),
                SessionDescription(SessionDescription.Type.ANSWER, message.getString("sdp")),
            )

            "ice" -> peer?.addIceCandidate(
                IceCandidate(
                    message.optString("sdpMid"),
                    message.optInt("sdpMLineIndex"),
                    message.getString("candidate"),
                )
            )
        }
    }

    private fun offer() {
        val connection = peer ?: return
        connection.createOffer(object : LoggingSdpObserver("createOffer") {
            // Back on a WebRTC thread, so the screen may have gone in between.
            override fun onCreateSuccess(description: SessionDescription) = synchronized(lock) {
                if (closed) return
                connection.setLocalDescription(LoggingSdpObserver("setLocal"), description)
                signaling.send(
                    JSONObject().put("type", "offer").put("sdp", description.description)
                )
            }
        }, MediaConstraints())
    }

    fun close() = synchronized(lock) {
        if (closed) return
        closed = true
        track.value = null
        peer?.dispose()
        peer = null
        factory.dispose()
        egl.release()
    }
}

/**
 * PeerConnection.Observer has fifteen methods and we care about two. This
 * fills in the rest so the interesting ones stay visible.
 */
private abstract class PeerObserver : PeerConnection.Observer {
    override fun onSignalingChange(state: PeerConnection.SignalingState) = Unit

    override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
        Log.i(TAG, "ice " + state.name)
    }

    override fun onStandardizedIceConnectionChange(state: PeerConnection.IceConnectionState) = Unit

    override fun onConnectionChange(state: PeerConnection.PeerConnectionState) = Unit

    override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit

    override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) = Unit

    override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) = Unit

    override fun onSelectedCandidatePairChanged(event: CandidatePairChangeEvent) = Unit

    override fun onAddStream(stream: MediaStream) = Unit

    override fun onRemoveStream(stream: MediaStream) = Unit

    override fun onDataChannel(channel: DataChannel) = Unit

    override fun onRenegotiationNeeded() = Unit

    override fun onAddTrack(receiver: RtpReceiver, streams: Array<out MediaStream>) = Unit

    override fun onRemoveTrack(receiver: RtpReceiver) = Unit
}

private open class LoggingSdpObserver(private val what: String) : SdpObserver {
    override fun onCreateSuccess(description: SessionDescription) = Unit

    override fun onSetSuccess() = Unit

    override fun onCreateFailure(reason: String) {
        Log.w(TAG, "$what failed: $reason")
    }

    override fun onSetFailure(reason: String) {
        Log.w(TAG, "$what failed: $reason")
    }
}
