package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcType

/**
 * The central card. Only one is ever on screen, by the priority of the
 * handover: stop, then lost, then degraded, then battery.
 *
 * Every card carries a shape and a word beside its colour, so none of them
 * depends on being seen in colour.
 */
@Composable
fun Cartouche(
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    detail: String? = null,
    accent: Color = RcColor.Amber,
    symbol: String = "▲",
    content: @Composable () -> Unit = {},
) {
    Column(
        modifier = modifier
            .width(520.dp)
            .background(RcColor.Ink.copy(alpha = 0.94f), RoundedCornerShape(6.dp))
            .border(2.dp, accent, RoundedCornerShape(6.dp))
            .padding(horizontal = 22.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = symbol, style = RcType.StateTitle, color = accent)
            Text(text = title, style = RcType.StateTitle, color = accent, textAlign = TextAlign.Center)
        }
        body?.let {
            Text(
                text = it,
                style = RcType.Body,
                color = RcColor.Paper,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        content()
        detail?.let {
            Text(
                text = it,
                style = RcType.Telemetry,
                color = RcColor.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * The two step rearming sequence. Exactly one step is filled white at a time;
 * the next one stays an outline. There is no cancel button, on purpose.
 */
@Composable
fun RearmSteps(
    currentStep: Int,
    firstLabel: String,
    secondLabel: String,
    firstHint: String,
    secondHint: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RearmStep(1, firstLabel, firstHint, active = currentStep == 1)
        RearmStep(2, secondLabel, secondHint, active = currentStep == 2)
    }
}

@Composable
private fun RearmStep(number: Int, label: String, hint: String, active: Boolean) {
    val tint = if (active) RcColor.Paper else RcColor.Muted
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (active) Modifier.background(RcColor.Paper.copy(alpha = 0.10f), RoundedCornerShape(4.dp))
                else Modifier.border(1.dp, RcColor.Muted, RoundedCornerShape(4.dp))
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier.size(22.dp).background(tint, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "$number", style = RcType.Label, color = RcColor.Ink)
        }
        Text(text = label, style = RcType.Value, color = tint, modifier = Modifier.weight(1f))
        Text(text = hint, style = RcType.Label, color = tint)
    }
}

@Preview(name = "Cartouche — dégradé", widthDp = 600, heightDp = 200)
@Composable
private fun CartoucheDegradedPreview() {
    PreviewFrame {
        Cartouche(
            title = "LA VOITURE RALENTIT SEULE",
            body = "Elle ne reçoit plus tes ordres — ce n'est pas toi qui pilotes",
            accent = RcColor.Amber,
        )
    }
}

@Preview(name = "Cartouche — liaison perdue", widthDp = 600, heightDp = 220)
@Composable
private fun CartoucheLostPreview() {
    PreviewFrame {
        Cartouche(
            title = "IMAGE FIGÉE",
            body = "Ce que tu vois est périmé. La voiture roule peut-être encore.",
            detail = "dernière trame 12:04:31.804\n0 paquet reçu depuis 1 412 ms",
            accent = RcColor.Red,
            symbol = "⬢",
        )
    }
}

@Preview(name = "Cartouche — réarmement", widthDp = 600, heightDp = 280)
@Composable
private fun CartoucheRearmPreview() {
    PreviewFrame {
        Cartouche(
            title = "ARRÊT D'URGENCE ACTIF",
            detail = "déclenché par balayage bord · 12:05:02 · moteur coupé",
            accent = RcColor.Red,
            symbol = "⬢",
        ) {
            RearmSteps(
                currentStep = 1,
                firstLabel = "LÈVE LE POUCE DROIT",
                secondLabel = "REPOSE-LE SUR LE REPÈRE 0",
                firstHint = "À FAIRE",
                secondHint = "ENSUITE",
            )
        }
    }
}
