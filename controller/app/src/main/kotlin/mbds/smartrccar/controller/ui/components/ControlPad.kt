package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import mbds.smartrccar.controller.R
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcDimen
import mbds.smartrccar.controller.ui.theme.RcType

/** Which way the thumb travels, and how far for full travel. */
enum class ControlAxis(val travel: Dp) {
    STEERING(RcDimen.SteeringTravel),
    THROTTLE(RcDimen.ThrottleTravel),
}

/** What the car is currently doing with what this thumb says. */
sealed interface ControlMode {
    data object Obeying : ControlMode

    /** The car stopped listening. Hatched and struck through. */
    data object Ignored : ControlMode

    /** A hard stop drawn on the thumb travel itself. */
    data class Limited(val ceiling: Float) : ControlMode

    /** Emergency stop: the thumb must be lifted and put back on zero. */
    data object Locked : ControlMode
}

/**
 * The control of variant 1b: the zero is born under the thumb.
 *
 * There is no target to find. Wherever the thumb lands becomes zero, and
 * everything after that is relative, which is what lets the driver keep
 * looking at the road. Nothing is drawn at rest: the image stays clear.
 */
@Composable
fun ControlPad(
    axis: ControlAxis,
    label: String,
    modifier: Modifier = Modifier,
    mode: ControlMode = ControlMode.Obeying,
    onValueChange: (Float) -> Unit = {},
) {
    val density = LocalDensity.current
    var origin by remember { mutableStateOf<Offset?>(null) }
    var thumb by remember { mutableStateOf(Offset.Zero) }
    var value by remember { mutableStateOf(0f) }

    val travelPx = with(density) { axis.travel.toPx() }
    val ceiling = (mode as? ControlMode.Limited)?.ceiling ?: 1f
    // Only the emergency stop actually gags the thumb. A control shown as
    // ignored keeps reporting: the uplink and the downlink fail separately,
    // and a car that hears us while we hear nothing is still worth steering.
    val interactive = mode != ControlMode.Locked

    fun report(raw: Float) {
        val clamped = raw.coerceIn(-ceiling, ceiling)
        value = clamped
        if (interactive) onValueChange(clamped)
    }

    Box(
        modifier = modifier
            .size(RcDimen.ControlZoneWidth, RcDimen.ControlZoneHeight)
            .pointerInput(axis, mode) {
                detectDragGestures(
                    onDragStart = { start ->
                        origin = start
                        thumb = start
                        report(0f)
                    },
                    onDragEnd = {
                        origin = null
                        report(0f)
                    },
                    onDragCancel = {
                        origin = null
                        report(0f)
                    },
                ) { change, _ ->
                    val start = origin ?: change.position
                    thumb = change.position
                    val travelled = when (axis) {
                        ControlAxis.STEERING -> change.position.x - start.x
                        // Up is forward: the screen y axis points the other way.
                        ControlAxis.THROTTLE -> start.y - change.position.y
                    }
                    report(travelled / travelPx)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (mode is ControlMode.Limited) {
            LimitMarker(axis = axis, ceiling = mode.ceiling)
        }

        origin?.let { anchor ->
            ControlHalo(
                anchor = anchor,
                thumb = thumb,
                mode = mode,
                density = density,
            )
        }

        ControlCaption(
            axis = axis,
            label = label,
            value = value,
            mode = mode,
            visible = origin != null || mode != ControlMode.Obeying,
        )
    }
}

@Composable
private fun BoxScope.ControlHalo(
    anchor: Offset,
    thumb: Offset,
    mode: ControlMode,
    density: androidx.compose.ui.unit.Density,
) {
    val tint = when (mode) {
        ControlMode.Ignored -> RcColor.Amber
        ControlMode.Locked -> RcColor.Red
        else -> RcColor.Paper
    }
    val anchorDp = with(density) { anchor.x.toDp() to anchor.y.toDp() }
    val thumbDp = with(density) { thumb.x.toDp() to thumb.y.toDp() }

    Box(
        Modifier
            .offset(x = anchorDp.first - 30.dp, y = anchorDp.second - 30.dp)
            .size(60.dp)
            .align(Alignment.TopStart)
            .clip(CircleShape)
            .then(if (mode == ControlMode.Ignored) Modifier.hatched(RcColor.Amber) else Modifier)
            .background(tint.copy(alpha = 0.10f), CircleShape),
    )
    Box(
        Modifier
            .offset(x = thumbDp.first - 13.dp, y = thumbDp.second - 13.dp)
            .size(26.dp)
            .align(Alignment.TopStart)
            .background(tint.copy(alpha = 0.9f), CircleShape),
    )
}

/** The hard stop, drawn where the thumb will meet it. */
@Composable
private fun LimitMarker(axis: ControlAxis, ceiling: Float) {
    Column(
        modifier = Modifier.size(RcDimen.ControlZoneWidth, RcDimen.ControlZoneHeight),
        verticalArrangement = Arrangement.Top,
    ) {
        val blockedShare = (1f - ceiling).coerceIn(0f, 1f)
        Box(
            Modifier
                .size(
                    width = RcDimen.ControlZoneWidth,
                    height = RcDimen.ControlZoneHeight * blockedShare,
                )
                .hatched(RcColor.Amber)
                .alpha(0.7f)
        )
        Box(Modifier.size(RcDimen.ControlZoneWidth, 3.dp).background(RcColor.Amber))
        if (axis == ControlAxis.THROTTLE) {
            Text(
                text = stringResource(R.string.low_battery_stop),
                style = RcType.Label,
                color = RcColor.Amber,
                modifier = Modifier.padding(top = 6.dp, start = 8.dp),
            )
        }
    }
}

@Composable
private fun BoxScope.ControlCaption(
    axis: ControlAxis,
    label: String,
    value: Float,
    mode: ControlMode,
    visible: Boolean,
) {
    if (!visible) return

    val reading = when (axis) {
        ControlAxis.STEERING -> "${(value * MAX_STEERING_DEGREES).roundToInt().let { abs(it) }}°"
        ControlAxis.THROTTLE -> "${(value * 100).roundToInt()} %"
    }
    val struck = mode == ControlMode.Ignored

    Column(
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = reading,
            style = RcType.Value,
            color = if (struck) RcColor.Amber else RcColor.Paper,
            textDecoration = if (struck) TextDecoration.LineThrough else null,
        )
        Text(
            text = label,
            style = RcType.Label,
            color = if (struck) RcColor.Amber else RcColor.Paper,
        )
    }
}

private const val MAX_STEERING_DEGREES = 30

@Preview(name = "Commande — au repos", widthDp = 320, heightDp = 280)
@Composable
private fun ControlPadRestPreview() {
    PreviewFrame {
        ControlPad(axis = ControlAxis.STEERING, label = stringResource(R.string.label_steering))
    }
}

@Preview(name = "Commande — ignorée", widthDp = 320, heightDp = 280)
@Composable
private fun ControlPadIgnoredPreview() {
    PreviewFrame {
        ControlPad(
            axis = ControlAxis.THROTTLE,
            label = stringResource(R.string.degraded_control),
            mode = ControlMode.Ignored,
        )
    }
}

@Preview(name = "Commande — bridée 30 %", widthDp = 320, heightDp = 280)
@Composable
private fun ControlPadLimitedPreview() {
    PreviewFrame {
        ControlPad(
            axis = ControlAxis.THROTTLE,
            label = stringResource(R.string.label_throttle),
            mode = ControlMode.Limited(ceiling = 0.30f),
        )
    }
}

@Preview(name = "Commande — verrouillée", widthDp = 320, heightDp = 280)
@Composable
private fun ControlPadLockedPreview() {
    PreviewFrame {
        ControlPad(
            axis = ControlAxis.THROTTLE,
            label = stringResource(R.string.estop_locked),
            mode = ControlMode.Locked,
        )
    }
}
