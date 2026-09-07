package mbds.smartrccar.controller.fakes

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import mbds.smartrccar.controller.domain.CarSnapshot
import mbds.smartrccar.controller.domain.DriveInput
import mbds.smartrccar.controller.domain.Envelope
import mbds.smartrccar.controller.ports.CarEndpoint
import mbds.smartrccar.controller.ports.Clock
import mbds.smartrccar.controller.ports.ControlTransport
import mbds.smartrccar.controller.ports.InputSource
import mbds.smartrccar.controller.ports.TelemetrySource

/** Doubles for the five ports, so the whole app logic runs without a device. */

class FakeClock(private var now: Long = 0) : Clock {
    override fun nowMs(): Long = now

    fun advance(millis: Long) {
        now += millis
    }
}

class FakeTransport : ControlTransport {
    val sent = mutableListOf<ByteArray>()
    var endpoint: CarEndpoint? = null

    val commands get() = sent.map { Envelope.decodeControl(it) }

    override suspend fun send(packet: ByteArray) {
        sent += packet
    }

    override fun aimAt(endpoint: CarEndpoint) {
        this.endpoint = endpoint
    }

    override fun close() = Unit
}

class FakeTelemetrySource : TelemetrySource {
    private val flow = MutableSharedFlow<CarSnapshot>(extraBufferCapacity = 64)

    override fun snapshots(): Flow<CarSnapshot> = flow

    suspend fun emit(snapshot: CarSnapshot) = flow.emit(snapshot)

    override fun close() = Unit
}

class FakeInputSource(override val name: String = "fake") : InputSource {
    private val flow = MutableSharedFlow<DriveInput>(extraBufferCapacity = 64)

    override fun inputs(): Flow<DriveInput> = flow

    suspend fun emit(input: DriveInput) = flow.emit(input)
}
