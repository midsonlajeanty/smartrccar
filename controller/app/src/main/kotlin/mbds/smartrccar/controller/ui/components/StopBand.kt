package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import mbds.smartrccar.controller.R
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcDimen
import mbds.smartrccar.controller.ui.theme.RcMotion
import mbds.smartrccar.controller.ui.theme.RcType

enum class BandEdge { LEFT, RIGHT }

/** Near black between the stripes: the band is opaque, the video stops there. */
private val BAND_GROUND = androidx.compose.ui.graphics.Color(0xFF0A0A0A)

/**
 * The hatched band down each outer edge. Crossing it with a flick stops the car.
 *
 * The gesture is deliberately hard to do by accident: it needs distance, it
 * needs speed, and it needs to end at the edge. A resting thumb, a long press
 * or a palm on the glass never trigger it. Either thumb works, because the
 * one holding the phone when things go wrong is the one that is free.
 */
@Composable
fun StopBand(
    edge: BandEdge,
    modifier: Modifier = Modifier,
    onEmergencyStop: () -> Unit = {},
) {
    val density = LocalDensity.current
    val startedAt = remember { mutableLongStateOf(0L) }
    val travelled = remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .width(RcDimen.StopBandWidth)
            .fillMaxHeight()
            .background(BAND_GROUND)
            .hatched(RcColor.Red, RcDimen.BandStripe, RcDimen.BandStripe)
            .pointerInput(edge) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        startedAt.longValue = System.currentTimeMillis()
                        travelled.floatValue = 0f
                    },
                    onDragEnd = {
                        val elapsedMs = System.currentTimeMillis() - startedAt.longValue
                        val distanceDp = with(density) { abs(travelled.floatValue).toDp().value }
                        val outward = when (edge) {
                            BandEdge.LEFT -> travelled.floatValue < 0
                            BandEdge.RIGHT -> travelled.floatValue > 0
                        }
                        val fastEnough = elapsedMs in 1..RcMotion.STOP_GESTURE_MAX_MS &&
                            distanceDp / (elapsedMs / 1000f) >= RcMotion.STOP_GESTURE_MIN_SPEED_DP_S
                        if (outward && distanceDp >= RcMotion.STOP_GESTURE_MIN_DP && fastEnough) {
                            onEmergencyStop()
                        }
                    },
                ) { _, delta ->
                    travelled.floatValue += delta
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.label_stop_band),
            style = RcType.Label.copy(fontSize = 11.sp, letterSpacing = 3.sp),
            color = RcColor.Paper,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .requiredWidth(320.dp)
                .graphicsLayer { rotationZ = if (edge == BandEdge.LEFT) -90f else 90f },
        )
    }
}

@Preview(name = "Bandes d'arrêt", widthDp = 120, heightDp = 400)
@Composable
private fun StopBandPreview() {
    PreviewFrame {
        androidx.compose.foundation.layout.Row(
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
            modifier = Modifier.width(120.dp).fillMaxHeight(),
        ) {
            StopBand(edge = BandEdge.LEFT)
            StopBand(edge = BandEdge.RIGHT)
        }
    }
}
