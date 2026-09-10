package mbds.smartrccar.controller.ui.driving

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mbds.smartrccar.controller.R
import mbds.smartrccar.controller.domain.LinkQuality
import mbds.smartrccar.controller.ui.components.BottomVeil
import mbds.smartrccar.controller.ui.components.Cartouche
import mbds.smartrccar.controller.ui.components.Joystick
import mbds.smartrccar.controller.ui.components.PedalStack
import mbds.smartrccar.controller.ui.components.StopButton
import mbds.smartrccar.controller.ui.components.RearmSteps
import mbds.smartrccar.controller.ui.components.TopBanner
import mbds.smartrccar.controller.ui.components.TopVeil
import mbds.smartrccar.controller.ui.components.hatched
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcDimen

/** What the driving screen sends back up. */
data class DrivingActions(
    val onSteering: (Float) -> Unit = {},
    val onAccelerate: (Float) -> Unit = {},
    val onReverse: (Float) -> Unit = {},
    val onEmergencyStop: () -> Unit = {},
)

/**
 * The driving screen: video behind, interface only where it must be.
 *
 * The middle stays clear, the controls exist only under a thumb, and a single
 * card can appear at a time. A gamepad turns the whole thing into a dashboard,
 * because there is nothing left to touch.
 */
@Composable
fun DrivingScreen(
    state: DrivingUiState,
    modifier: Modifier = Modifier,
    actions: DrivingActions = DrivingActions(),
    video: @Composable () -> Unit = { VideoPlaceholder() },
) {
    // The picture keeps its identity when a pad arrives and the layout changes
    // underneath it. Rebuilding it would renegotiate WebRTC and blank the image
    // at the very moment the driver just took the controls.
    val picture = remember(video) { movableContentOf { video() } }

    if (state.gamepadName != null) {
        GamepadDashboard(state = state, modifier = modifier, video = picture)
        return
    }

    Box(modifier = modifier.fillMaxSize().background(RcColor.Ink)) {
        picture()

        // Losing the link removes light, never adds it: the doubt is shown by
        // darkening the image, and by a hatched frame that reads in grey scale.
        if (state.alert == DrivingAlert.LOST) {
            Box(Modifier.fillMaxSize().background(RcColor.Ink.copy(alpha = 0.55f)))
            Box(Modifier.fillMaxSize().border(6.dp, RcColor.Red))
        }

        TopVeil()
        BottomVeil()

        TopBanner(
            modifier = Modifier,
            speedKmh = state.displayedSpeedKmh,
            batteryPercent = state.batteryPercent,
            state = state.pill,
            latencyMs = state.latencyMs,
            lostPackets = state.lostPackets,
            slowingDown = state.slowingDown,
        )

        Joystick(
            value = state.steeringPercent / 100f,
            enabled = state.alert != DrivingAlert.EMERGENCY_STOP,
            onValueChange = actions.onSteering,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 28.dp, bottom = 24.dp),
        )

        PedalStack(
            accelerate = state.acceleratorFraction,
            reverse = state.reverseFraction,
            enabled = state.alert != DrivingAlert.EMERGENCY_STOP,
            onAccelerate = actions.onAccelerate,
            onReverse = actions.onReverse,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 28.dp, bottom = 24.dp),
        )

        // Between the two thumbs, reachable by either, and never where one of
        // them already rests.
        StopButton(
            onEmergencyStop = actions.onEmergencyStop,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp),
        )

        Alert(state = state, modifier = Modifier.align(Alignment.Center))
    }
}

@Composable
private fun Alert(state: DrivingUiState, modifier: Modifier = Modifier) {
    when (state.alert) {
        DrivingAlert.NONE -> Unit

        DrivingAlert.DEGRADED -> Cartouche(
            modifier = modifier,
            title = stringResource(R.string.degraded_title),
            body = stringResource(R.string.degraded_body),
            accent = RcColor.Amber,
        )

        DrivingAlert.LOST -> Cartouche(
            modifier = modifier,
            title = stringResource(R.string.lost_title),
            body = stringResource(R.string.lost_body),
            detail = stringResource(
                R.string.lost_detail,
                state.lastFrameAt,
                state.lastFrameAgeMs,
            ),
            accent = RcColor.Red,
            symbol = "⬢",
        )

        DrivingAlert.LOW_BATTERY -> Cartouche(
            modifier = modifier,
            title = stringResource(R.string.low_battery_title),
            body = stringResource(R.string.low_battery_body, state.batteryPercent),
            accent = RcColor.Amber,
        )

        DrivingAlert.EMERGENCY_STOP -> Cartouche(
            modifier = modifier,
            title = stringResource(R.string.estop_title),
            detail = stringResource(R.string.estop_detail, state.triggeredAt),
            accent = RcColor.Red,
            symbol = "⬢",
        ) {
            RearmSteps(
                currentStep = state.rearmStep,
                firstLabel = stringResource(R.string.estop_step_one),
                secondLabel = stringResource(R.string.estop_step_two),
                firstHint = stringResource(R.string.estop_step_todo),
                secondHint = stringResource(R.string.estop_step_next),
            )
        }
    }
}

/** The video is a grey rectangle until lot 4 brings a real stream. */
@Composable
fun VideoPlaceholder() {
    Box(Modifier.fillMaxSize().background(RcColor.Muted.copy(alpha = 0.22f)))
}

private val NOMINAL = DrivingUiState(
    speedKmh = 24,
    batteryPercent = 78,
    latencyMs = 48,
    lostPackets = 0,
    link = LinkQuality.HEALTHY,
)

@Preview(name = "Pilotage 1 — nominal", widthDp = 880, heightDp = 400)
@Composable
private fun DrivingNominalPreview() {
    PreviewFrame { DrivingScreen(state = NOMINAL) }
}

@Preview(name = "Pilotage 2 — liaison dégradée", widthDp = 880, heightDp = 400)
@Composable
private fun DrivingDegradedPreview() {
    PreviewFrame {
        DrivingScreen(
            state = NOMINAL.copy(
                speedKmh = 17,
                batteryPercent = 76,
                latencyMs = 412,
                lostPackets = 27,
                link = LinkQuality.DEGRADED,
            )
        )
    }
}

@Preview(name = "Pilotage 3 — liaison perdue", widthDp = 880, heightDp = 400)
@Composable
private fun DrivingLostPreview() {
    PreviewFrame {
        DrivingScreen(
            state = NOMINAL.copy(
                batteryPercent = 71,
                latencyMs = null,
                link = LinkQuality.LOST,
                lastFrameAgeMs = 1412,
                lastFrameAt = "12:04:31.804",
            )
        )
    }
}

@Preview(name = "Pilotage 4 — batterie faible", widthDp = 880, heightDp = 400)
@Composable
private fun DrivingLowBatteryPreview() {
    PreviewFrame {
        DrivingScreen(
            state = NOMINAL.copy(
                speedKmh = 9,
                batteryPercent = 12,
                latencyMs = 54,
                throttleCeiling = 0.30f,
            )
        )
    }
}

@Preview(name = "Pilotage 5 — arrêt d'urgence", widthDp = 880, heightDp = 400)
@Composable
private fun DrivingEmergencyStopPreview() {
    PreviewFrame {
        DrivingScreen(
            state = NOMINAL.copy(
                speedKmh = 0,
                batteryPercent = 71,
                emergencyStop = true,
                triggeredAt = "12:05:02",
            )
        )
    }
}
