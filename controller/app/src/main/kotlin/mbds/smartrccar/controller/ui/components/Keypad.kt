package mbds.smartrccar.controller.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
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
import mbds.smartrccar.controller.ui.theme.RcDimen
import mbds.smartrccar.controller.ui.theme.RcType

/**
 * The pairing keypad. Six digits, no system text field and no soft keyboard:
 * the phone stays in landscape, in two hands, and nothing covers the screen.
 *
 * The confirm key stays visibly hollow and inert until the sixth digit, so
 * the driver never wonders whether it was pressed hard enough.
 */
@Composable
fun Keypad(
    onDigit: (Char) -> Unit,
    onClear: () -> Unit,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf("123", "456", "789").forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { digit -> Key(digit.toString()) { onDigit(digit) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Key(stringResource(R.string.pairing_key_clear), onClick = onClear)
            Key("0") { onDigit('0') }
            Key(
                label = stringResource(R.string.pairing_key_confirm),
                filled = confirmEnabled,
                enabled = confirmEnabled,
                onClick = onConfirm,
            )
        }
    }
}

@Composable
private fun Key(
    label: String,
    filled: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val tint = when {
        filled -> RcColor.Ink
        enabled -> RcColor.Paper
        else -> RcColor.Muted
    }
    Box(
        modifier = Modifier
            .size(RcDimen.KeyWidth, RcDimen.KeyHeight)
            .then(
                if (filled) Modifier.background(RcColor.Paper, RoundedCornerShape(4.dp))
                else Modifier.border(1.dp, tint.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, style = RcType.Key, color = tint)
    }
}

@Preview(name = "Pavé numérique", widthDp = 240, heightDp = 280)
@Composable
private fun KeypadPreview() {
    PreviewFrame {
        Keypad(onDigit = {}, onClear = {}, onConfirm = {}, confirmEnabled = false)
    }
}

@Preview(name = "Pavé — code complet", widthDp = 240, heightDp = 280)
@Composable
private fun KeypadReadyPreview() {
    PreviewFrame {
        Keypad(onDigit = {}, onClear = {}, onConfirm = {}, confirmEnabled = true)
    }
}
