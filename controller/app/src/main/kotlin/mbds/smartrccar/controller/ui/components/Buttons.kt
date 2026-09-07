package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcDimen
import mbds.smartrccar.controller.ui.theme.RcType

/**
 * There is one filled surface per screen and it is the main action. Every
 * other button is an outline, so the eye finds the way out without reading.
 */
@Composable
fun PrimaryButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = RcDimen.SecondaryButtonHeight)
            .background(RcColor.Paper, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, style = RcType.Label, color = RcColor.Ink)
    }
}

@Composable
fun SecondaryButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = RcDimen.SecondaryButtonHeight)
            .border(1.dp, RcColor.Paper.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, style = RcType.Label, color = RcColor.Paper)
    }
}

/** A checklist line: the tick is a shape, never a colour alone. */
@Composable
fun CheckLine(label: String, done: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = if (done) "✓" else "□",
            style = RcType.Value,
            color = if (done) RcColor.Green else RcColor.Muted,
        )
        Text(text = label, style = RcType.Body, color = RcColor.Paper)
    }
}

@Preview(name = "Boutons", widthDp = 520, heightDp = 90)
@Composable
private fun ButtonsPreview() {
    PreviewFrame {
        Row(
            Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PrimaryButton(label = "NOUVEAU CODE")
            SecondaryButton(label = "CORRIGER LA SAISIE")
        }
    }
}

@Preview(name = "Liste de vérifications", widthDp = 420, heightDp = 120)
@Composable
private fun CheckLinePreview() {
    PreviewFrame {
        androidx.compose.foundation.layout.Column(
            Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CheckLine(label = "Interrupteur de la voiture sur MARCHE", done = false)
            CheckLine(label = "Écran de la voiture allumé, code affiché", done = false)
            CheckLine(label = "Téléphone sur le réseau RC-CAR-4F", done = true)
        }
    }
}
