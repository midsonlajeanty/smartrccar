package mbds.smartrccar.controller.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import mbds.smartrccar.controller.R
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcDimen
import mbds.smartrccar.controller.ui.theme.RcType

/** Long enough that a palm on the glass never stops the car, short enough to
 *  be instant when it is meant. */
private const val HOLD_MS = 250L
private const val TICK_MS = 25L

/**
 * The emergency stop: red, round, always there.
 *
 * It replaces a flick along the edge, which asked for distance, speed and
 * direction all at once, and did nothing at all when a frightened thumb
 * simply pressed. Pressing is what people do, so pressing is what stops.
 */
@Composable
fun StopButton(modifier: Modifier = Modifier, onEmergencyStop: () -> Unit = {}) {
    var held by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    val stop by rememberUpdatedState(onEmergencyStop)
    val ring by animateFloatAsState(progress, label = "stop-ring")

    LaunchedEffect(held) {
        if (!held) {
            progress = 0f
            return@LaunchedEffect
        }
        val steps = (HOLD_MS / TICK_MS).toInt()
        repeat(steps) { step ->
            delay(TICK_MS)
            progress = (step + 1).toFloat() / steps
        }
        stop()
        held = false
    }

    Box(
        modifier = modifier
            .size(RcDimen.StopButtonSize)
            .background(RcColor.Red, CircleShape)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                        held = currentEvent.changes.any { it.pressed }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(RcDimen.StopButtonSize)) {
            val inset = 5.dp.toPx()
            drawArc(
                color = RcColor.Paper,
                startAngle = -90f,
                sweepAngle = 360f * ring,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - 2 * inset, size.height - 2 * inset),
                style = Stroke(width = 4.dp.toPx()),
            )
        }
        Text(
            text = stringResource(R.string.label_stop),
            style = RcType.Value,
            color = RcColor.Paper,
        )
    }
}

@Preview(name = "Arrêt — au repos", widthDp = 120, heightDp = 120)
@Composable
private fun StopButtonPreview() {
    PreviewFrame { StopButton() }
}
