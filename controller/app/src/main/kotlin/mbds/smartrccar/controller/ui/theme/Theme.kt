package mbds.smartrccar.controller.ui.theme

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * There is one theme and it is black. A driving screen that follows the
 * system into light mode would put a white background behind a camera feed,
 * which the handover forbids outright.
 */
@Composable
fun ControllerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = RcColor.Paper,
            background = RcColor.Ink,
            surface = RcColor.Ink,
            onPrimary = RcColor.Ink,
            onBackground = RcColor.Paper,
            onSurface = RcColor.Paper,
            error = RcColor.Red,
        ),
        content = content,
    )
}

/** The frame every preview sits in, so a component is judged on black. */
@Composable
fun PreviewFrame(content: @Composable () -> Unit) {
    ControllerTheme {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier.background(RcColor.Ink),
            content = { content() },
        )
    }
}
