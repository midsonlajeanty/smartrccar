package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mbds.smartrccar.controller.R
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcDimen
import mbds.smartrccar.controller.ui.theme.RcType

/**
 * Latency and lost packets, the quiet line.
 *
 * It is the only place the mid grey is allowed, and only on an opaque black
 * pill. When the link degrades it turns bold and white: the quiet line is
 * exactly what the driver should start reading.
 */
@Composable
fun TelemetryLine(
    latencyMs: Int?,
    lostPackets: Int,
    modifier: Modifier = Modifier,
    emphasised: Boolean = false,
) {
    val text = latencyMs?.let { stringResource(R.string.telemetry_line, it, lostPackets) }
        ?: stringResource(R.string.telemetry_none)

    Text(
        text = text,
        style = if (emphasised) RcType.Telemetry.copy(fontWeight = FontWeight.Bold) else RcType.Telemetry,
        color = if (emphasised) RcColor.Paper else RcColor.Muted,
        modifier = modifier
            .background(RcColor.Ink, RoundedCornerShape(RcDimen.PillCorner))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Preview(name = "Ligne de télémétrie", widthDp = 420, heightDp = 90)
@Composable
private fun TelemetryLinePreview() {
    PreviewFrame {
        androidx.compose.foundation.layout.Column(
            Modifier.padding(8.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
        ) {
            TelemetryLine(latencyMs = 48, lostPackets = 0)
            TelemetryLine(latencyMs = 412, lostPackets = 27, emphasised = true)
            TelemetryLine(latencyMs = null, lostPackets = 0, emphasised = true)
        }
    }
}
