package mbds.smartrccar.controller.ui.driving

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mbds.smartrccar.controller.R
import mbds.smartrccar.controller.domain.LinkQuality
import mbds.smartrccar.controller.ui.components.BottomVeil
import mbds.smartrccar.controller.ui.components.Command
import mbds.smartrccar.controller.ui.components.CommandSheet
import mbds.smartrccar.controller.ui.components.HelpButton
import mbds.smartrccar.controller.ui.components.SpeedReadout
import mbds.smartrccar.controller.ui.components.StatePill
import mbds.smartrccar.controller.ui.components.TopVeil
import mbds.smartrccar.controller.ui.components.BatteryGauge
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcDimen
import mbds.smartrccar.controller.ui.theme.RcType

private fun rearmHint(state: DrivingUiState): Int =
    if (state.rearmReady) R.string.gamepad_rearm_press else R.string.gamepad_rearm_release

/**
 * With a gamepad there is nothing left to touch, so the screen stops being a
 * control surface and becomes a dashboard: the speed grows, the telemetry
 * comes out of hiding, and the stop shortcut is spelled out because it moved
 * off the glass.
 */
@Composable
fun GamepadDashboard(
    state: DrivingUiState,
    modifier: Modifier = Modifier,
    video: @Composable () -> Unit = { VideoPlaceholder() },
) {
    var showCommands by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize().background(RcColor.Ink)) {
        video()
        TopVeil()
        BottomVeil()

        Row(
            modifier = Modifier.fillMaxWidth().padding(RcDimen.ScreenPadding),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.gamepad_name, state.gamepadName.orEmpty()),
                    style = RcType.Label,
                    color = RcColor.Paper,
                )
                // The stop shortcut is only worth screen space once it has been
                // used: until then it lives behind the question mark.
                if (state.emergencyStop) {
                    Text(
                        text = stringResource(rearmHint(state)),
                        style = RcType.Value,
                        color = RcColor.Red,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HelpButton(open = showCommands, onToggle = { showCommands = !showCommands })
                BatteryGauge(percent = state.batteryPercent)
                StatePill(state = state.pill)
            }
        }


        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(RcDimen.ScreenPadding)
                .width(360.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Slider(
                label = stringResource(R.string.gamepad_steering, state.steeringDegrees),
                fraction = state.steeringFraction,
            )
            Slider(
                label = stringResource(R.string.gamepad_throttle, state.throttlePercent),
                fraction = state.throttleFraction,
            )
        }

        Column(
            modifier = Modifier.align(Alignment.BottomEnd).padding(RcDimen.ScreenPadding),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // Big, but off the road: the middle of the image is what the driver
            // steers by, and a number sitting on it cannot be steered around.
            SpeedReadout(
                speedKmh = state.displayedSpeedKmh,
                style = RcType.SpeedLarge,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            Text(
                text = stringResource(R.string.gamepad_latency, state.latencyMs ?: 0),
                style = RcType.Telemetry,
                color = RcColor.Paper,
            )
            Text(
                // Frames dropped out of the frames that arrived: the banner's
                // wider count mixes in commands the car refused, which is not
                // the same thing and reads as more lost than received.
                text = stringResource(
                    R.string.gamepad_lost,
                    state.droppedFrames,
                    state.receivedPackets,
                ),
                style = RcType.Telemetry,
                color = RcColor.Paper,
            )
        }

        if (showCommands) {
            CommandSheet(commands = padCommands(), onDismiss = { showCommands = false })
        }
    }
}

@Composable
private fun Slider(label: String, fraction: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = RcType.Label, color = RcColor.Paper)
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(RcColor.Ink, RoundedCornerShape(3.dp))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(6.dp)
                    .background(RcColor.Paper, RoundedCornerShape(3.dp))
            )
        }
    }
}

@Preview(name = "Pilotage 6 — manette Bluetooth", widthDp = 880, heightDp = 400)
@Composable
private fun GamepadDashboardPreview() {
    PreviewFrame {
        GamepadDashboard(
            state = DrivingUiState(
                speedKmh = 31,
                batteryPercent = 64,
                latencyMs = 42,
                lostPackets = 0,
                link = LinkQuality.HEALTHY,
                gamepadName = "8BITDO",
                steeringPercent = -73,
                throttlePercent = 74,
            ),
        )
    }
}

/** What the pad does, in the order a driver needs it. */
@Composable
private fun padCommands(): List<Command> = listOf(
    Command(stringResource(R.string.command_triggers), stringResource(R.string.command_triggers_meaning)),
    Command(stringResource(R.string.command_left_stick), stringResource(R.string.command_left_stick_meaning)),
    Command(stringResource(R.string.command_right_stick), stringResource(R.string.command_right_stick_meaning)),
    Command(stringResource(R.string.command_square), stringResource(R.string.command_square_meaning)),
    Command(stringResource(R.string.command_triangle), stringResource(R.string.command_triangle_meaning)),
    Command(stringResource(R.string.command_shoulders), stringResource(R.string.command_shoulders_meaning)),
    Command(stringResource(R.string.command_options), stringResource(R.string.command_options_meaning)),
    Command(stringResource(R.string.command_touch), stringResource(R.string.command_touch_meaning)),
)
