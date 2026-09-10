package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import mbds.smartrccar.controller.R
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcDimen
import mbds.smartrccar.controller.ui.theme.RcType

/**
 * The steering joystick. Visible at rest, because a control you cannot see is
 * a control you press without effect.
 *
 * Left and right only: a car steers on one axis, and letting the knob wander
 * up and down would suggest it does something. Releasing returns it to the
 * centre, like the wheel of a car that is rolling.
 */
@Composable
fun Joystick(
    value: Float,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit = {},
) {
    val density = LocalDensity.current
    var offsetPx by remember { mutableFloatStateOf(0f) }
    val travelPx = with(density) { (RcDimen.JoystickSize - RcDimen.JoystickKnob).toPx() / 2 }

    // While a thumb is down the knob follows it; once released it follows the
    // value, so the caller stays the single source of truth.
    var dragging by remember { mutableStateOf(false) }
    val shown = if (dragging) offsetPx else value * travelPx

    fun report(raw: Float) {
        offsetPx = raw.coerceIn(-travelPx, travelPx)
        onValueChange(offsetPx / travelPx)
    }

    Box(
        modifier = modifier
            .size(RcDimen.JoystickSize)
            .background(RcColor.Ink.copy(alpha = 0.55f), CircleShape)
            .border(2.dp, if (enabled) RcColor.Paper else RcColor.Muted, CircleShape)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = {
                        dragging = true
                        report(0f)
                    },
                    onDragEnd = {
                        dragging = false
                        report(0f)
                    },
                    onDragCancel = {
                        dragging = false
                        report(0f)
                    },
                ) { change, drag ->
                    change.consume()
                    report(offsetPx + drag.x)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.label_steering),
            style = RcType.Telemetry,
            color = RcColor.Muted,
            modifier = Modifier.align(Alignment.TopCenter).offset(y = 12.dp),
        )
        Box(
            modifier = Modifier
                .offset { IntOffset(shown.roundToInt(), 0) }
                .size(RcDimen.JoystickKnob)
                .background(if (enabled) RcColor.Paper else RcColor.Muted, CircleShape)
        )
    }
}

@Preview(name = "Joystick — au repos", widthDp = 220, heightDp = 220)
@Composable
private fun JoystickRestPreview() {
    PreviewFrame { Joystick(value = 0f) }
}

@Preview(name = "Joystick — braqué à droite", widthDp = 220, heightDp = 220)
@Composable
private fun JoystickRightPreview() {
    PreviewFrame { Joystick(value = 0.8f) }
}

@Preview(name = "Joystick — sans effet", widthDp = 220, heightDp = 220)
@Composable
private fun JoystickDisabledPreview() {
    PreviewFrame { Joystick(value = 0f, enabled = false) }
}
