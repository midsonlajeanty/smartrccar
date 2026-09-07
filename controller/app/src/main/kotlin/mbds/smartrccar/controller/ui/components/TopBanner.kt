package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcDimen

/**
 * The banner that is always there: speed on the left, battery, state and
 * telemetry on the right. At rest it is the only interface on screen.
 */
@Composable
fun TopBanner(
    speedKmh: Int?,
    batteryPercent: Int,
    state: PillState,
    latencyMs: Int?,
    lostPackets: Int,
    modifier: Modifier = Modifier,
    slowingDown: Boolean = false,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(RcDimen.ScreenPadding),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        SpeedReadout(speedKmh = speedKmh, slowingDown = slowingDown)
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BatteryGauge(percent = batteryPercent)
                StatePill(state = state)
            }
            TelemetryLine(
                latencyMs = latencyMs,
                lostPackets = lostPackets,
                emphasised = state != PillState.OK,
            )
        }
    }
}

@Preview(name = "Bandeau — nominal", widthDp = 880, heightDp = 120)
@Composable
private fun TopBannerPreview() {
    PreviewFrame {
        TopBanner(speedKmh = 24, batteryPercent = 78, state = PillState.OK, latencyMs = 48, lostPackets = 0)
    }
}

@Preview(name = "Bandeau — dégradé", widthDp = 880, heightDp = 120)
@Composable
private fun TopBannerDegradedPreview() {
    PreviewFrame {
        TopBanner(
            speedKmh = 17,
            batteryPercent = 76,
            state = PillState.AUTO,
            latencyMs = 412,
            lostPackets = 27,
            slowingDown = true,
        )
    }
}

@Preview(name = "Bandeau — perdu", widthDp = 880, heightDp = 120)
@Composable
private fun TopBannerLostPreview() {
    PreviewFrame {
        TopBanner(speedKmh = null, batteryPercent = 71, state = PillState.LOST, latencyMs = null, lostPackets = 0)
    }
}
