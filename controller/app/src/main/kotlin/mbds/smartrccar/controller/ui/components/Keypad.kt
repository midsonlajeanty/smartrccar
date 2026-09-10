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
import mbds.smartrccar.controller.domain.KeypadCursor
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
 *
 * A gamepad walks the same grid: the ring marks where it is, and appears only
 * once a pad has actually been used.
 */
@Composable
fun Keypad(
    onDigit: (Char) -> Unit,
    onClear: () -> Unit,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean,
    modifier: Modifier = Modifier,
    cursor: KeypadCursor? = null,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf("123", "456", "789").forEachIndexed { row, digits ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                digits.forEachIndexed { column, digit ->
                    Key(
                        label = digit.toString(),
                        focused = cursor?.isAt(row, column) == true,
                    ) { onDigit(digit) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Key(
                label = stringResource(R.string.pairing_key_clear),
                focused = cursor?.isAt(LAST_ROW, 0) == true,
                onClick = onClear,
            )
            Key(label = "0", focused = cursor?.isAt(LAST_ROW, 1) == true) { onDigit('0') }
            Key(
                label = stringResource(R.string.pairing_key_confirm),
                filled = confirmEnabled,
                enabled = confirmEnabled,
                focused = cursor?.isAt(LAST_ROW, 2) == true,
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
    focused: Boolean = false,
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
            .then(
                if (focused) Modifier.border(2.dp, RcColor.Amber, RoundedCornerShape(4.dp))
                else Modifier
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, style = RcType.Key, color = tint)
    }
}

private const val LAST_ROW = KeypadCursor.ROWS - 1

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

@Preview(name = "Pavé — manette sur le 5", widthDp = 240, heightDp = 280)
@Composable
private fun KeypadWithCursorPreview() {
    PreviewFrame {
        Keypad(
            onDigit = {},
            onClear = {},
            onConfirm = {},
            confirmEnabled = false,
            cursor = KeypadCursor(row = 1, column = 1),
        )
    }
}

@Preview(name = "Pavé — manette sur OK", widthDp = 240, heightDp = 280)
@Composable
private fun KeypadCursorOnConfirmPreview() {
    PreviewFrame {
        Keypad(
            onDigit = {},
            onClear = {},
            onConfirm = {},
            confirmEnabled = true,
            cursor = KeypadCursor(row = LAST_ROW, column = 2),
        )
    }
}
