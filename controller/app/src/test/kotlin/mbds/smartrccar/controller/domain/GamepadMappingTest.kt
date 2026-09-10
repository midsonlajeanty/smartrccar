package mbds.smartrccar.controller.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThrottleAxesTest {

    @Test
    fun `real triggers win over every alias`() {
        val axes = ThrottleAxes.of(
            setOf(
                GamepadAxis.LeftTrigger,
                GamepadAxis.RightTrigger,
                GamepadAxis.Brake,
                GamepadAxis.Gas,
                GamepadAxis.RX,
                GamepadAxis.RY,
            )
        )
        assertEquals(GamepadAxis.RightTrigger, axes.forward)
        assertEquals(GamepadAxis.LeftTrigger, axes.reverse)
    }

    @Test
    fun `pedals are taken when the pad has no trigger axes`() {
        val axes = ThrottleAxes.of(setOf(GamepadAxis.Brake, GamepadAxis.Gas))
        assertEquals(GamepadAxis.Gas, axes.forward)
        assertEquals(GamepadAxis.Brake, axes.reverse)
    }

    @Test
    fun `a dualsense in plain hid falls back to rx and ry`() {
        val axes = ThrottleAxes.of(
            setOf(GamepadAxis.LeftStickX, GamepadAxis.LeftStickY, GamepadAxis.RX, GamepadAxis.RY)
        )
        assertEquals(GamepadAxis.RY, axes.forward)
        assertEquals(GamepadAxis.RX, axes.reverse)
    }

    @Test
    fun `the right stick accelerates whenever the pad has one`() {
        val axes = ThrottleAxes.of(
            setOf(
                GamepadAxis.LeftStickX,
                GamepadAxis.RightStickY,
                GamepadAxis.LeftTrigger,
                GamepadAxis.RightTrigger,
            )
        )
        assertEquals(GamepadAxis.RightStickY, axes.stick)
    }

    @Test
    fun `without a right stick the left one has to do both`() {
        val axes = ThrottleAxes.of(setOf(GamepadAxis.LeftStickX, GamepadAxis.LeftStickY))
        assertEquals(GamepadAxis.LeftStickY, axes.stick)
    }

    @Test
    fun `half a pair is not a pair`() {
        val axes = ThrottleAxes.of(setOf(GamepadAxis.RightTrigger, GamepadAxis.LeftStickY))
        assertTrue(axes.forward == axes.reverse, "no trigger pair means no trigger term")
    }
}

class GamepadMappingTest {

    private val triggers = GamepadMapping(ThrottleAxes.of(TRIGGER_PAD), deadZone = 0.1f)

    @Test
    fun `a stick at rest asks for nothing`() {
        assertEquals(0, triggers.steering(0.04f))
        assertEquals(0, triggers.throttle(forward = 0.03f, reverse = 0.02f, stickY = 0.04f))
    }

    @Test
    fun `full lock reads as full lock`() {
        assertEquals(100, triggers.steering(1f))
        assertEquals(-100, triggers.steering(-1f))
    }

    @Test
    fun `a value past the stops is held at the stops`() {
        assertEquals(100, triggers.steering(1.4f))
        assertEquals(-100, triggers.steering(-2f))
    }

    @Test
    fun `both triggers held cancel each other out`() {
        assertEquals(0, triggers.throttle(forward = 0.8f, reverse = 0.8f, stickY = 0f))
    }

    @Test
    fun `the left trigger reverses`() {
        assertEquals(-70, triggers.throttle(forward = 0f, reverse = 0.7f, stickY = 0f))
    }

    @Test
    fun `a stick pushed forward accelerates although android reads it negative`() {
        assertEquals(100, triggers.throttle(forward = 0f, reverse = 0f, stickY = -1f))
        assertEquals(-100, triggers.throttle(forward = 0f, reverse = 0f, stickY = 1f))
    }

    @Test
    fun `a pad without triggers drives on its stick alone`() {
        val axes = ThrottleAxes.of(setOf(GamepadAxis.LeftStickX, GamepadAxis.LeftStickY))
        val stick = GamepadMapping(axes, deadZone = 0.1f)
        assertEquals(100, stick.throttle(forward = -1f, reverse = -1f, stickY = -1f))
        assertEquals(-60, stick.throttle(forward = 0.6f, reverse = 0.6f, stickY = 0.6f))
    }

    @Test
    fun `the control pushed further is the one that is obeyed`() {
        assertEquals(80, triggers.throttle(forward = 0.8f, reverse = 0f, stickY = -0.3f))
        assertEquals(90, triggers.throttle(forward = 0.3f, reverse = 0f, stickY = -0.9f))
    }

    @Test
    fun `a thumb resting on the stick does not fight the trigger`() {
        assertEquals(70, triggers.throttle(forward = 0.7f, reverse = 0f, stickY = 0.05f))
    }

    @Test
    fun `a pad claiming no slack still gets a dead zone`() {
        val twitchy = GamepadMapping(ThrottleAxes.of(TRIGGER_PAD), deadZone = 0f)
        assertEquals(0, twitchy.steering(0.04f))
    }

    @Test
    fun `an absurd dead zone is capped rather than trusted`() {
        val numb = GamepadMapping(ThrottleAxes.of(TRIGGER_PAD), deadZone = 0.9f)
        assertEquals(50, numb.steering(0.5f))
    }

    private companion object {
        val TRIGGER_PAD = setOf(
            GamepadAxis.LeftStickX,
            GamepadAxis.LeftStickY,
            GamepadAxis.LeftTrigger,
            GamepadAxis.RightTrigger,
        )
    }
}
