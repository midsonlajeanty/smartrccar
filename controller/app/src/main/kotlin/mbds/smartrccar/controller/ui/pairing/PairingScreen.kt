package mbds.smartrccar.controller.ui.pairing

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mbds.smartrccar.controller.R
import mbds.smartrccar.controller.ui.components.CheckLine
import mbds.smartrccar.controller.ui.components.CodeDisplay
import mbds.smartrccar.controller.ui.components.Keypad
import mbds.smartrccar.controller.ui.components.PrimaryButton
import mbds.smartrccar.controller.ui.components.ProgressStep
import mbds.smartrccar.controller.ui.components.SecondaryButton
import mbds.smartrccar.controller.ui.components.StepList
import mbds.smartrccar.controller.ui.components.StepStatus
import mbds.smartrccar.controller.ui.theme.PreviewFrame
import mbds.smartrccar.controller.ui.theme.RcColor
import mbds.smartrccar.controller.ui.theme.RcDimen
import mbds.smartrccar.controller.ui.theme.RcType

/** What the pairing screen sends back up. */
data class PairingActions(
    val onDigit: (Char) -> Unit = {},
    val onClear: () -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onSearch: () -> Unit = {},
    val onScan: () -> Unit = {},
    val onGateway: (String) -> Boolean = { true },
)

/**
 * Pairing, still in landscape and still in two hands: the keypad sits under
 * the right thumb, the state of the car under the left one. No system text
 * field and no soft keyboard, which would cover half the screen.
 */
@Composable
fun PairingScreen(
    state: PairingUiState,
    modifier: Modifier = Modifier,
    gatewayUrl: String = "",
    actions: PairingActions = PairingActions(),
) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .background(RcColor.Ink)
            .padding(RcDimen.ScreenPadding * 2),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.width(460.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state) {
                is PairingUiState.Entering -> EnteringPanel(state, gatewayUrl, actions)
                is PairingUiState.Checking -> CheckingPanel(state, actions)
                is PairingUiState.Refused -> RefusedPanel(state, actions)
                is PairingUiState.Offline -> OfflinePanel(state, actions)
            }
        }

        if (state is PairingUiState.Entering) {
            Keypad(
                onDigit = actions.onDigit,
                onClear = actions.onClear,
                onConfirm = actions.onConfirm,
                confirmEnabled = state.complete,
                cursor = state.cursor,
            )
        }
    }
}

@Composable
private fun EnteringPanel(
    state: PairingUiState.Entering,
    gatewayUrl: String,
    actions: PairingActions,
) {
    var editing by remember { mutableStateOf(false) }
    Text(stringResource(R.string.pairing_step), style = RcType.Label, color = RcColor.Muted)
    Text(stringResource(R.string.pairing_title), style = RcType.StateTitle, color = RcColor.Paper)
    Text(stringResource(R.string.pairing_subtitle), style = RcType.Body, color = RcColor.Muted)
    CodeDisplay(code = state.code, secondsLeft = state.secondsLeft)
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PrimaryButton(stringResource(R.string.pairing_scan), onClick = actions.onScan)
        Text(
            text = stringResource(R.string.pairing_gateway, gatewayUrl),
            style = RcType.Telemetry,
            color = RcColor.Muted,
            modifier = Modifier.clickable { editing = true }.padding(vertical = 14.dp),
        )
    }
    if (editing) {
        GatewayDialog(gatewayUrl, onSave = actions.onGateway, onClose = { editing = false })
    }
}

@Composable
private fun GatewayDialog(current: String, onSave: (String) -> Boolean, onClose: () -> Unit) {
    var typed by remember { mutableStateOf(current) }
    var refused by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.pairing_gateway_title)) },
        text = {
            OutlinedTextField(
                value = typed,
                onValueChange = {
                    typed = it
                    refused = false
                },
                singleLine = true,
                isError = refused,
                supportingText = { Text(stringResource(R.string.pairing_gateway_hint)) },
            )
        },
        confirmButton = {
            TextButton(onClick = { if (onSave(typed)) onClose() else refused = true }) {
                Text(stringResource(R.string.pairing_gateway_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onClose) { Text(stringResource(R.string.pairing_cancel)) }
        },
    )
}

@Composable
private fun CheckingPanel(state: PairingUiState.Checking, actions: PairingActions) {
    Text(stringResource(R.string.pairing_checking), style = RcType.StateTitle, color = RcColor.Paper)
    CodeDisplay(code = state.code)
    StepList(
        steps = listOf(
            ProgressStep(stringResource(R.string.pairing_step_sent), StepStatus.DONE, "0,2 s"),
            ProgressStep(
                stringResource(R.string.pairing_step_answer),
                if (state.answered) StepStatus.DONE else StepStatus.RUNNING,
                stringResource(R.string.pairing_step_pending),
            ),
            ProgressStep(stringResource(R.string.pairing_step_video), StepStatus.PENDING),
        )
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        SecondaryButton(stringResource(R.string.pairing_cancel), onClick = actions.onCancel)
        Text(
            text = stringResource(R.string.pairing_attempt, state.attempt),
            style = RcType.Telemetry,
            color = RcColor.Muted,
        )
    }
}

@Composable
private fun RefusedPanel(state: PairingUiState.Refused, actions: PairingActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("▲", style = RcType.StateTitle, color = RcColor.Paper)
        Text(
            stringResource(R.string.pairing_refused_title),
            style = RcType.StateTitle,
            color = RcColor.Paper,
        )
    }
    Text(stringResource(R.string.pairing_refused_body), style = RcType.Body, color = RcColor.Paper)
    Text(stringResource(R.string.pairing_refused_hint), style = RcType.Body, color = RcColor.Muted)
    CodeDisplay(code = state.code, struck = true)
    Text(
        text = stringResource(R.string.pairing_refused_detail, state.at, state.reason),
        style = RcType.Telemetry,
        color = RcColor.Muted,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PrimaryButton(stringResource(R.string.pairing_new_code), onClick = actions.onRetry)
        SecondaryButton(stringResource(R.string.pairing_fix_entry), onClick = actions.onClear)
    }
    Text(
        text = stringResource(R.string.pairing_attempts_left, state.attemptsLeft),
        style = RcType.Telemetry,
        color = RcColor.Muted,
    )
}

@Composable
private fun OfflinePanel(state: PairingUiState.Offline, actions: PairingActions) {
    Text(stringResource(R.string.pairing_offline_title), style = RcType.StateTitle, color = RcColor.Paper)
    Text(stringResource(R.string.pairing_offline_body), style = RcType.Body, color = RcColor.Paper)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CheckLine(stringResource(R.string.pairing_offline_check_power), done = false)
        CheckLine(stringResource(R.string.pairing_offline_check_screen), done = false)
        CheckLine(stringResource(R.string.pairing_offline_check_wifi, state.network), done = true)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        PrimaryButton(stringResource(R.string.pairing_search), onClick = actions.onSearch)
        Text(
            text = stringResource(
                R.string.pairing_last_contact,
                state.lastContact ?: stringResource(R.string.pairing_never),
            ),
            style = RcType.Telemetry,
            color = RcColor.Muted,
        )
    }
}

@Preview(name = "Appairage 3a — saisie", widthDp = 880, heightDp = 400)
@Composable
private fun PairingEnteringPreview() {
    PreviewFrame { PairingScreen(state = PairingUiState.Entering(code = "419", secondsLeft = 41)) }
}

@Preview(name = "Appairage 3b — vérification", widthDp = 880, heightDp = 400)
@Composable
private fun PairingCheckingPreview() {
    PreviewFrame { PairingScreen(state = PairingUiState.Checking(code = "419207")) }
}

@Preview(name = "Appairage 3c — code refusé", widthDp = 880, heightDp = 400)
@Composable
private fun PairingRefusedPreview() {
    PreviewFrame {
        PairingScreen(
            state = PairingUiState.Refused(
                code = "419207",
                at = "12:04:12",
                reason = "EXPIRED",
                attemptsLeft = 2,
            )
        )
    }
}

@Preview(name = "Appairage 3d — voiture hors ligne", widthDp = 880, heightDp = 400)
@Composable
private fun PairingOfflinePreview() {
    PreviewFrame {
        PairingScreen(state = PairingUiState.Offline(network = "RC-CAR-4F", lastContact = null))
    }
}
