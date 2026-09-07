package mbds.smartrccar.controller.adapters

import android.os.SystemClock as AndroidClock
import mbds.smartrccar.controller.ports.Clock

/**
 * The monotonic clock of the device. Wall clock time is not used on purpose:
 * it can jump backwards, and a session timeline that goes backwards makes the
 * car reject perfectly good commands.
 */
class SystemClock : Clock {
    override fun nowMs(): Long = AndroidClock.elapsedRealtime()
}
