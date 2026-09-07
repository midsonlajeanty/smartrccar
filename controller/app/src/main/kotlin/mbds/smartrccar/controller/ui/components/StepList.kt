package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcType

enum class StepStatus { DONE, RUNNING, PENDING }

data class ProgressStep(val label: String, val status: StepStatus, val detail: String? = null)

/**
 * Progress shown as named steps rather than a spinner.
 *
 * A spinner says "wait"; a step list says where it is stuck, which is the
 * only thing the driver can act on.
 */
@Composable
fun StepList(steps: List<ProgressStep>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        steps.forEach { step ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Marker(step.status)
                Text(
                    text = step.label,
                    style = RcType.Body,
                    color = if (step.status == StepStatus.PENDING) RcColor.Muted else RcColor.Paper,
                    modifier = Modifier.weight(1f),
                )
                step.detail?.let {
                    Text(text = it, style = RcType.Telemetry, color = RcColor.Muted)
                }
            }
            if (step.status == StepStatus.RUNNING) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(RcColor.Muted.copy(alpha = 0.4f))
                ) {
                    Box(Modifier.width(120.dp).height(2.dp).background(RcColor.Paper))
                }
            }
        }
    }
}

@Composable
private fun Marker(status: StepStatus) {
    when (status) {
        StepStatus.DONE -> Text(text = "✓", style = RcType.Value, color = RcColor.Green)
        StepStatus.RUNNING -> Box(Modifier.size(14.dp).background(RcColor.Paper, CircleShape))
        StepStatus.PENDING -> Box(
            Modifier
                .size(14.dp)
                .background(RcColor.Muted.copy(alpha = 0.35f), CircleShape)
        )
    }
}

@Preview(name = "Étapes d'appairage", widthDp = 420, heightDp = 160)
@Composable
private fun StepListPreview() {
    PreviewFrame {
        StepList(
            modifier = Modifier.padding(8.dp),
            steps = listOf(
                ProgressStep("Code envoyé", StepStatus.DONE, "0,2 s"),
                ProgressStep("Réponse de la voiture", StepStatus.RUNNING, "en cours"),
                ProgressStep("Ouverture du flux vidéo", StepStatus.PENDING),
            ),
        )
    }
}
