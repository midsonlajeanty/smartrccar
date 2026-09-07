package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcDimen

/**
 * The two veils that make text readable over the video.
 *
 * They darken, never lighten, and the middle of the image carries none: the
 * driver needs to see the road there, not our interface.
 */
@Composable
fun BoxScope.TopVeil() {
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(RcDimen.TopVeil)
            .background(
                Brush.verticalGradient(
                    listOf(RcColor.Ink.copy(alpha = 0.86f), RcColor.Ink.copy(alpha = 0f))
                )
            )
    )
}

@Composable
fun BoxScope.BottomVeil() {
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(RcDimen.BottomVeil)
            .background(
                Brush.verticalGradient(
                    listOf(RcColor.Ink.copy(alpha = 0f), RcColor.Ink.copy(alpha = 0.72f))
                )
            )
    )
}

@Preview(name = "Voiles", widthDp = 440, heightDp = 260)
@Composable
private fun VeilPreview() {
    PreviewFrame {
        Box(Modifier.fillMaxWidth().height(260.dp).background(RcColor.Muted)) {
            TopVeil()
            BottomVeil()
        }
    }
}
