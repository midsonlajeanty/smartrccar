"""WebRTC video from the car, negotiated through the pairing server.

The server is only the postman: it copies SDP and ICE between the two peers
and never sees an image. Once the peers know each other, the video goes
straight from the car to the phone.

This runs in its own thread with its own event loop. The driving loop stays
where it is, blocking and simple, because the thing that must never stutter
is the fifty times a second that keep the car alive, not the picture.
"""

from __future__ import annotations

import asyncio
import contextlib
import fractions
import json
import logging
import threading
import time
from io import BytesIO

import av
import websockets
from aiortc import RTCIceCandidate, RTCPeerConnection, RTCSessionDescription
from aiortc.mediastreams import MediaStreamTrack
from aiortc.sdp import candidate_from_sdp, candidate_to_sdp
from PIL import Image

from daemon.ports import VideoSource

logger = logging.getLogger("rc.webrtc")

CLOCK_RATE = 90000
IDLE_SLEEP_S = 0.01


class SourceTrack(MediaStreamTrack):
    """Turns the JPEG frames of a VideoSource into a WebRTC video track.

    Decoding a JPEG only to re-encode it as VP8 is wasteful, and it is the
    price of having one video source feeding both paths. On the day the camera
    hands us raw frames instead, this is the only place to change.
    """

    kind = "video"

    def __init__(self, video: VideoSource, fps: int) -> None:
        super().__init__()
        self._video = video
        self._fps = fps
        self._period_s = 1 / fps
        self._index = 0
        self._next_at = time.monotonic()

    async def recv(self) -> av.VideoFrame:
        payload = None
        while payload is None:
            payload = self._video.frame()
            if payload is None:
                await asyncio.sleep(IDLE_SLEEP_S)

        self._next_at += self._period_s
        delay = self._next_at - time.monotonic()
        if delay > 0:
            await asyncio.sleep(delay)
        else:
            # We fell behind; catching up would send a burst nobody wants.
            self._next_at = time.monotonic()

        frame: av.VideoFrame = av.VideoFrame.from_image(_decode(payload))  # type: ignore[no-untyped-call]
        frame.pts = self._index * (CLOCK_RATE // self._fps)
        frame.time_base = fractions.Fraction(1, CLOCK_RATE)
        self._index += 1
        return frame


def _decode(payload: bytes) -> Image.Image:
    return Image.open(BytesIO(payload)).convert("RGB")


class WebRtcPublisher:
    """Joins the signalling room of a session and answers the phone's offer."""

    def __init__(self, signaling_url: str, video: VideoSource, fps: int) -> None:
        self._url = signaling_url
        self._video = video
        self._fps = fps
        self._thread: threading.Thread | None = None
        self._loop: asyncio.AbstractEventLoop | None = None
        self._session: str | None = None

    def join(self, session_id: str) -> None:
        """Called from the heartbeat thread when a driver appears."""
        if session_id == self._session:
            return
        self._session = session_id
        self.stop()
        self._thread = threading.Thread(
            target=self._run, args=(session_id,), name="rc-webrtc", daemon=True
        )
        self._thread.start()

    def stop(self) -> None:
        loop = self._loop
        self._loop = None
        if loop is None or loop.is_closed():
            return
        # The serving thread closes the loop when it ends on its own, so this
        # can arrive after the fact. Racing it must not raise.
        with contextlib.suppress(RuntimeError):
            loop.call_soon_threadsafe(loop.stop)

    def _run(self, session_id: str) -> None:
        loop = asyncio.new_event_loop()
        self._loop = loop
        asyncio.set_event_loop(loop)
        try:
            loop.run_until_complete(self._serve(session_id))
        except (OSError, websockets.exceptions.WebSocketException) as failure:
            logger.warning("video negotiation gave up: %s", failure)
        finally:
            loop.close()

    async def _serve(self, session_id: str) -> None:
        url = f"{self._url}?session={session_id}"
        logger.info("waiting for the driver on %s", url)

        async with websockets.connect(url) as socket:
            peer: RTCPeerConnection | None = None
            try:
                async for raw in socket:
                    message: dict[str, object] = json.loads(raw)
                    # A driver whose application restarted keeps the same session
                    # and offers again. The previous connection is dead by then,
                    # and a closed one refuses every offer that follows it.
                    if message.get("type") == "offer":
                        if peer is not None:
                            await peer.close()
                        peer = self._new_peer(socket)
                    if peer is not None:
                        await self._handle(peer, socket, message)
            finally:
                if peer is not None:
                    await peer.close()

    def _new_peer(self, socket: websockets.ClientConnection) -> RTCPeerConnection:
        peer = RTCPeerConnection()
        peer.addTrack(SourceTrack(self._video, self._fps))

        @peer.on("icecandidate")
        async def on_candidate(candidate: RTCIceCandidate | None) -> None:
            if candidate is None:
                return
            await socket.send(
                json.dumps(
                    {
                        "type": "ice",
                        "candidate": candidate_to_sdp(candidate),
                        "sdpMid": candidate.sdpMid,
                        "sdpMLineIndex": candidate.sdpMLineIndex,
                    }
                )
            )

        return peer

    async def _handle(
        self,
        peer: RTCPeerConnection,
        socket: websockets.ClientConnection,
        message: dict[str, object],
    ) -> None:
        kind = message.get("type")
        if kind == "offer":
            await peer.setRemoteDescription(
                RTCSessionDescription(sdp=str(message["sdp"]), type="offer")
            )
            answer = await peer.createAnswer()
            await peer.setLocalDescription(answer)
            await socket.send(json.dumps({"type": "answer", "sdp": peer.localDescription.sdp}))
            logger.info("answered the driver, video is on its way")
        elif kind == "ice" and message.get("candidate"):
            candidate = candidate_from_sdp(str(message["candidate"]))
            candidate.sdpMid = message.get("sdpMid")  # type: ignore[assignment]
            candidate.sdpMLineIndex = message.get("sdpMLineIndex")  # type: ignore[assignment]
            await peer.addIceCandidate(candidate)
