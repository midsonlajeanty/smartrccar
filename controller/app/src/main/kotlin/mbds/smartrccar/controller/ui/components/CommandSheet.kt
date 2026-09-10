package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mbds.smartrccar.controller.R
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcType

/** One line of the sheet: the control, and what it does. */
data class Command(val control: String, val meaning: String)

/**
 * The question mark. Small, quiet, and out of the way.
 *
 * A driver who knows the controls should not have to read them on every run,
 * and a driver who does not should not have to ask someone.
 */
@Composable
fun HelpButton(open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val tint = if (open) RcColor.Amber else RcColor.Muted
    Box(
        modifier = modifier
            .size(28.dp)
            .border(1.dp, tint, CircleShape)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = "?", style = RcType.Value, color = tint)
    }
}

/** The command sheet, shown over a veil that dims whatever is behind it. */
@Composable
fun CommandSheet(
    commands: List<Command>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(RcColor.Ink.copy(alpha = 0.82f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(520.dp)
                .background(RcColor.Ink, RoundedCornerShape(6.dp))
                .border(1.dp, RcColor.Muted, RoundedCornerShape(6.dp))
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.commands_title),
                style = RcType.StateTitle,
                color = RcColor.Paper,
            )
            commands.forEach { command ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        modifier = Modifier.width(150.dp),
                        text = command.control,
                        style = RcType.Telemetry,
                        color = RcColor.Amber,
                    )
                    Text(
                        text = command.meaning,
                        style = RcType.Body,
                        color = RcColor.Paper,
                    )
                }
            }
            Text(
                text = stringResource(R.string.commands_dismiss),
                style = RcType.Telemetry,
                color = RcColor.Muted,
            )
        }
    }
}

@Preview(name = "Aide — bouton fermé", widthDp = 80, heightDp = 60)
@Composable
private fun HelpButtonClosedPreview() {
    PreviewFrame {
        HelpButton(open = false, onToggle = {}, modifier = Modifier.padding(8.dp))
    }
}

@Preview(name = "Aide — bouton ouvert", widthDp = 80, heightDp = 60)
@Composable
private fun HelpButtonOpenPreview() {
    PreviewFrame {
        HelpButton(open = true, onToggle = {}, modifier = Modifier.padding(8.dp))
    }
}

@Preview(name = "Aide — fiche des commandes", widthDp = 880, heightDp = 400)
@Composable
private fun CommandSheetPreview() {
    PreviewFrame {
        CommandSheet(
            commands = listOf(
                Command("R2 · L2", "Accélérer, reculer"),
                Command("STICK GAUCHE", "Diriger"),
                Command("STICK DROIT", "Accélérer, reculer"),
                Command("CARRÉ", "Klaxon"),
                Command("TRIANGLE", "Phares"),
                Command("L1 + R1", "Arrêt d'urgence"),
                Command("OPTIONS", "Réarmer après un arrêt"),
            ),
            onDismiss = {},
        )
    }
}
