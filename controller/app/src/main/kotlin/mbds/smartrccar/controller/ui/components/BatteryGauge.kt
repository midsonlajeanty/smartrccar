package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcType

private const val SEGMENTS = 5
private const val LOW_BATTERY_PERCENT = 15

/**
 * Battery as filled segments plus the figure.
 *
 * Empty segments say "low" on their own, so the amber is a second signal
 * rather than the only one.
 */
@Composable
fun BatteryGauge(percent: Int, modifier: Modifier = Modifier) {
    val filled = ((percent.coerceIn(0, 100) * SEGMENTS) + 99) / 100
    val tint = if (percent <= LOW_BATTERY_PERCENT) RcColor.Amber else RcColor.Paper

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(SEGMENTS) { index ->
                Box(
                    Modifier
                        .size(width = 7.dp, height = 14.dp)
                        .then(
                            if (index < filled) Modifier.background(tint)
                            else Modifier.border(1.dp, tint.copy(alpha = 0.5f))
                        )
                )
            }
        }
        Text(text = "$percent %", style = RcType.Value, color = tint)
    }
}

@Preview(name = "Jauge de batterie", widthDp = 380, heightDp = 60)
@Composable
private fun BatteryGaugePreview() {
    PreviewFrame {
        Row(
            Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            BatteryGauge(percent = 78)
            BatteryGauge(percent = 41)
            BatteryGauge(percent = 12)
        }
    }
}
