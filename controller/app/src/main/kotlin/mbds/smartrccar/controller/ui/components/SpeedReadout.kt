package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mbds.smartrccar.controller.R
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcType

/**
 * Speed, the one figure read at a glance.
 *
 * When the link is lost it becomes two dashes. A stale number shown as if it
 * were current is worse than no number at all: the driver would trust it.
 */
@Composable
fun SpeedReadout(
    speedKmh: Int?,
    modifier: Modifier = Modifier,
    slowingDown: Boolean = false,
    style: TextStyle = RcType.Speed,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = speedKmh?.toString() ?: stringResource(R.string.speed_unknown),
            style = style,
            color = RcColor.Paper,
        )
        Column(
            modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            if (slowingDown) {
                Text(text = "▾", style = RcType.Value, color = RcColor.Amber)
            }
            Text(
                text = stringResource(R.string.speed_unit),
                style = RcType.Label,
                color = RcColor.Paper,
            )
        }
    }
}

@Preview(name = "Vitesse", widthDp = 420, heightDp = 110)
@Composable
private fun SpeedReadoutPreview() {
    PreviewFrame {
        Row(
            Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            SpeedReadout(speedKmh = 24)
            SpeedReadout(speedKmh = 17, slowingDown = true)
            SpeedReadout(speedKmh = null)
        }
    }
}
