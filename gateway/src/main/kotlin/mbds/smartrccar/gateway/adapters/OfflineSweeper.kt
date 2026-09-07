package mbds.smartrccar.gateway.adapters

import mbds.smartrccar.gateway.domain.Pairing
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/**
 * Runs the sweep on a timer. The rule itself lives in Pairing, so it can be
 * tested by moving a fake clock instead of waiting fifteen seconds.
 */
@Component
class OfflineSweeper(private val pairing: Pairing) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(fixedDelayString = $$"${gateway.sweep-interval-ms:5000}")
    fun sweep() {
        pairing.sweepSilentCars().forEach { session ->
            log.info("closed session {}: its car went silent", session.id)
        }
    }
}
