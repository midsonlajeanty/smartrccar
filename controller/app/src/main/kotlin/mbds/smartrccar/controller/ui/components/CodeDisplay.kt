package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mbds.smartrccar.controller.R
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcType

private const val CODE_LENGTH = 6

/**
 * The six digit boxes, the progress bar and the count.
 *
 * The count doubles the bar on purpose: three of six is a number the driver
 * can check without measuring a bar with their eye.
 */
@Composable
fun CodeDisplay(
    code: String,
    modifier: Modifier = Modifier,
    struck: Boolean = false,
    secondsLeft: Int? = null,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(CODE_LENGTH) { index ->
                val digit = code.getOrNull(index)
                Box(
                    modifier = Modifier
                        .size(52.dp, 62.dp)
                        .border(
                            width = if (digit == null) 1.dp else 2.dp,
                            color = when {
                                struck -> RcColor.Muted
                                digit == null -> RcColor.Muted.copy(alpha = 0.6f)
                                else -> RcColor.Paper
                            },
                            shape = RoundedCornerShape(4.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = digit?.toString().orEmpty(),
                        style = RcType.StateTitle,
                        color = if (struck) RcColor.Muted else RcColor.Paper,
                        textDecoration = if (struck) TextDecoration.LineThrough else null,
                    )
                }
            }
        }

        if (!struck) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(RcColor.Muted.copy(alpha = 0.4f))
            ) {
                Box(
                    Modifier
                        .width(360.dp * (code.length / CODE_LENGTH.toFloat()))
                        .height(3.dp)
                        .background(RcColor.Paper)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.pairing_progress, code.length),
                    style = RcType.Label,
                    color = RcColor.Paper,
                )
                secondsLeft?.let {
                    Text(
                        text = stringResource(R.string.pairing_expires, it),
                        style = RcType.Telemetry,
                        color = RcColor.Muted,
                    )
                }
            }
        }
    }
}

@Preview(name = "Code — 3 sur 6", widthDp = 400, heightDp = 140)
@Composable
private fun CodeDisplayPartialPreview() {
    PreviewFrame { CodeDisplay(code = "419", secondsLeft = 41) }
}

@Preview(name = "Code — complet", widthDp = 400, heightDp = 140)
@Composable
private fun CodeDisplayFullPreview() {
    PreviewFrame { CodeDisplay(code = "419207", secondsLeft = 12) }
}

@Preview(name = "Code — refusé", widthDp = 400, heightDp = 110)
@Composable
private fun CodeDisplayStruckPreview() {
    PreviewFrame { CodeDisplay(code = "419207", struck = true) }
}
