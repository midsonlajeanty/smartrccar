package mbds.smartrccar.controller.ui

import kotlin.test.assertEquals
import kotlin.test.assertNull
import mbds.smartrccar.controller.domain.LinkQuality
import mbds.smartrccar.controller.ui.components.PillState
import mbds.smartrccar.controller.ui.driving.DrivingAlert
import mbds.smartrccar.controller.ui.driving.DrivingUiState
import org.junit.Test

/**
 * The priority between alerts is a rule of the design handover, so it is
 * tested here rather than trusted to the order of a layout.
 */
class DrivingUiStateTest {

    private val healthy = DrivingUiState(
        speedKmh = 24,
        batteryPercent = 78,
        latencyMs = 48,
        link = LinkQuality.HEALTHY,
    )

    @Test
    fun `a healthy link shows no card`() {
        assertEquals(DrivingAlert.NONE, healthy.alert)
        assertEquals(PillState.OK, healthy.pill)
    }

    @Test
    fun `the emergency stop beats everything else`() {
        val state = healthy.copy(
            emergencyStop = true,
            link = LinkQuality.LOST,
            batteryPercent = 8,
            throttleCeiling = 0.3f,
        )

        assertEquals(DrivingAlert.EMERGENCY_STOP, state.alert)
        assertEquals(PillState.STOPPED, state.pill)
    }

    @Test
    fun `a lost link beats a degraded one and a low battery`() {
        val state = healthy.copy(link = LinkQuality.LOST, batteryPercent = 8)

        assertEquals(DrivingAlert.LOST, state.alert)
    }

    @Test
    fun `a degraded link beats a low battery`() {
        val state = healthy.copy(link = LinkQuality.DEGRADED, batteryPercent = 8)

        assertEquals(DrivingAlert.DEGRADED, state.alert)
        assertEquals(PillState.AUTO, state.pill)
    }

    @Test
    fun `a low battery shows on its own`() {
        val state = healthy.copy(batteryPercent = 12, throttleCeiling = 0.3f)

        assertEquals(DrivingAlert.LOW_BATTERY, state.alert)
        assertEquals(PillState.LIMITED, state.pill)
    }

    @Test
    fun `a lost link never shows a stale speed`() {
        val state = healthy.copy(link = LinkQuality.LOST)

        assertNull(state.displayedSpeedKmh)
    }

    @Test
    fun `a gamepad only takes the badge while nothing is wrong`() {
        assertEquals(PillState.GAMEPAD, healthy.copy(gamepadName = "8BITDO").pill)
        assertEquals(
            PillState.LOST,
            healthy.copy(gamepadName = "8BITDO", link = LinkQuality.LOST).pill,
        )
    }
}
