package mbds.smartrccar.gateway.adapters

import java.time.Instant
import mbds.smartrccar.gateway.ports.Clock

class SystemClock : Clock {
    override fun now(): Instant = Instant.now()
}
