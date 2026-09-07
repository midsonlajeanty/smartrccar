package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mbds.smartrccar.controller.R
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcDimen
import mbds.smartrccar.controller.ui.theme.RcType

/**
 * The state badge of the top banner.
 *
 * A filled disc plus a word: the colour is never the only carrier, so the
 * state survives a black and white screenshot and a colour blind driver.
 */
enum class PillState(val labelRes: Int, val tint: Color) {
    OK(R.string.pill_ok, RcColor.Paper),
    AUTO(R.string.pill_auto, RcColor.Amber),
    LOST(R.string.pill_lost, RcColor.Red),
    LIMITED(R.string.pill_limited, RcColor.Amber),
    STOPPED(R.string.pill_stopped, RcColor.Red),
    GAMEPAD(R.string.pill_gamepad, RcColor.Paper),
}

@Composable
fun StatePill(state: PillState, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(RcColor.Ink, RoundedCornerShape(RcDimen.PillCorner))
            .padding(
                horizontal = RcDimen.PillPaddingHorizontal,
                vertical = RcDimen.PillPaddingVertical,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(9.dp).background(state.tint, CircleShape))
        Text(
            text = stringResource(state.labelRes),
            style = RcType.Label,
            color = state.tint,
        )
    }
}

@Preview(name = "Pastilles d'état", widthDp = 460, heightDp = 60)
@Composable
private fun StatePillPreview() {
    PreviewFrame {
        Row(
            Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillState.entries.forEach { StatePill(it) }
        }
    }
}
