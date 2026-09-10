package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcDimen
import mbds.smartrccar.controller.ui.theme.RcType
import mbds.smartrccar.controller.ui.theme.PreviewFrame

/** How long a pedal held down takes to reach the floor, and to come back up. */
private const val PRESS_MS = 900
private const val RELEASE_MS = 350
private const val TICK_MS = 33L

private const val CORNER = 8

/**
 * A pedal. Press and hold to go faster, let go and it comes back up.
 *
 * A screen cannot feel how hard a thumb pushes: `MotionEvent.getPressure` is
 * a guess on most phones and a constant on some. Time is the honest stand-in,
 * and it is also what a real pedal does: the longer you keep it down, the
 * more you get.
 */
@Composable
fun Pedal(
    label: String,
    fraction: Float,
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = RcDimen.PedalHeight,
    accent: Color = RcColor.Paper,
    enabled: Boolean = true,
    onFractionChange: (Float) -> Unit = {},
) {
    var held by remember { mutableStateOf(false) }
    val report by rememberUpdatedState(onFractionChange)
    val level by rememberUpdatedState(fraction)

    LaunchedEffect(held, enabled) {
        if (!enabled) {
            report(0f)
            return@LaunchedEffect
        }
        val step = TICK_MS.toFloat() / if (held) PRESS_MS else RELEASE_MS
        while (if (held) level < 1f else level > 0f) {
            delay(TICK_MS)
            report((level + if (held) step else -step).coerceIn(0f, 1f))
        }
    }

    Box(
        modifier = modifier
            .width(RcDimen.PedalWidth)
            .height(height)
            .clip(RoundedCornerShape(CORNER.dp))
            .background(RcColor.Ink.copy(alpha = 0.55f))
            .border(2.dp, if (enabled) accent else RcColor.Muted, RoundedCornerShape(CORNER.dp))
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                        held = currentEvent.changes.any { it.pressed }
                    }
                }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        // The fill rises from the floor, the way a needle does.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(fraction.coerceIn(0f, 1f))
                .background(if (enabled) accent else RcColor.Muted)
        )
        Text(
            text = label,
            style = RcType.Label,
            color = if (fraction > 0.5f) RcColor.Ink else RcColor.Paper,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

/** Accelerator above, reverse below: the bigger one is the one used most. */
@Composable
fun PedalStack(
    accelerate: Float,
    reverse: Float,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onAccelerate: (Float) -> Unit = {},
    onReverse: (Float) -> Unit = {},
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Pedal(
            label = stringResource(mbds.smartrccar.controller.R.string.label_accelerate),
            fraction = accelerate,
            enabled = enabled,
            onFractionChange = onAccelerate,
        )
        Box(Modifier.size(8.dp))
        Pedal(
            label = stringResource(mbds.smartrccar.controller.R.string.label_reverse),
            fraction = reverse,
            height = RcDimen.ReversePedalHeight,
            accent = RcColor.Amber,
            enabled = enabled,
            onFractionChange = onReverse,
        )
    }
}

@Preview(name = "Pédales — au repos", widthDp = 160, heightDp = 300)
@Composable
private fun PedalsRestPreview() {
    PreviewFrame { PedalStack(accelerate = 0f, reverse = 0f, modifier = Modifier.padding(8.dp)) }
}

@Preview(name = "Pédales — gaz aux trois quarts", widthDp = 160, heightDp = 300)
@Composable
private fun PedalsPressedPreview() {
    PreviewFrame { PedalStack(accelerate = 0.75f, reverse = 0f, modifier = Modifier.padding(8.dp)) }
}

@Preview(name = "Pédales — sans effet", widthDp = 160, heightDp = 300)
@Composable
private fun PedalsDisabledPreview() {
    PreviewFrame {
        PedalStack(accelerate = 0f, reverse = 0f, enabled = false, modifier = Modifier.padding(8.dp))
    }
}
