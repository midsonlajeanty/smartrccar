package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcDimen

/**
 * Forty five degree hatching. It always means one thing: this control is not
 * obeying you.
 *
 * It is the redundancy that carries the message without colour, so the screen
 * still reads in black and white, or to a driver who cannot tell amber from
 * red.
 *
 * Clipped on purpose: the lines are drawn well past the edges to cover the
 * corners, and without this they spill over the whole screen.
 */
fun Modifier.hatched(
    color: Color,
    strokeWidth: androidx.compose.ui.unit.Dp = RcDimen.HatchStroke,
    gap: androidx.compose.ui.unit.Dp = RcDimen.HatchGap,
): Modifier = clipToBounds().drawBehind {
    val step = (strokeWidth + gap).toPx()
    val stroke = strokeWidth.toPx()
    var x = -size.height
    while (x < size.width + size.height) {
        drawLine(
            color = color,
            start = Offset(x, size.height),
            end = Offset(x + size.height, 0f),
            strokeWidth = stroke,
        )
        x += step
    }
}

@Preview(name = "Hachures", widthDp = 320, heightDp = 120, showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun HatchingPreview() {
    PreviewFrame {
        Row {
            Box(Modifier.size(140.dp, 90.dp).hatched(RcColor.Amber))
            Box(Modifier.size(20.dp, 1.dp))
            Box(Modifier.size(140.dp, 90.dp).hatched(RcColor.Red))
        }
    }
}
