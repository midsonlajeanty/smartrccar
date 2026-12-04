package mbds.smartrccar.controller.ui.pairing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import mbds.smartrccar.controller.domain.GatewayAddress
import mbds.smartrccar.controller.domain.KeypadCursor
import mbds.smartrccar.controller.domain.KeypadKey
import mbds.smartrccar.controller.domain.PadKey
import mbds.smartrccar.controller.domain.PairingLink
import mbds.smartrccar.controller.ports.CarEndpoint
import mbds.smartrccar.controller.ports.PairingApi
import mbds.smartrccar.controller.ports.PairingOutcome
import mbds.smartrccar.controller.ports.PairingRefusal

private const val MAX_ATTEMPTS = 3

/** What pairing hands over: where the car is, and which session it opened. */
data class PairedCar(val sessionId: String, val endpoint: CarEndpoint)

/**
 * The pairing state machine.
 *
 * A refused code and an unreachable car are two different screens, because
 * they are two different problems: one asks for a new code, the other asks
 * the driver to go and look at the car.
 */
@HiltViewModel
class PairingViewModel @Inject constructor(
    private val api: PairingApi,
    private val gateway: GatewayAddress,
    @Named("driverId") private val driverId: String,
    @Named("network") private val network: String,
) : ViewModel() {

    private val screen = MutableStateFlow<PairingUiState>(PairingUiState.Entering())
    val state: StateFlow<PairingUiState> = screen.asStateFlow()

    private val paired = MutableStateFlow<PairedCar?>(null)
    val car: StateFlow<PairedCar?> = paired.asStateFlow()

    val gatewayUrl: StateFlow<String> = gateway.url
    val signalingUrl: String get() = gateway.signalingUrl

    private var attempt = 1
    private var countdown: Job? = null

    /**
     * Counts the code down to zero, then clears what was typed.
     *
     * Keeping half a stale code on screen would be worse than an empty field:
     * the driver would send it, be refused, and blame themselves. It is
     * started by the screen rather than by the constructor, so nothing ticks
     * while nobody is looking.
     */
    fun startCountdown() {
        if (countdown?.isActive == true) return
        countdown = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                val entering = screen.value as? PairingUiState.Entering ?: continue
                screen.value = if (entering.secondsLeft <= 1) {
                    PairingUiState.Entering(cursor = entering.cursor)
                } else {
                    entering.copy(secondsLeft = entering.secondsLeft - 1)
                }
            }
        }
    }

    fun stopCountdown() {
        countdown?.cancel()
        countdown = null
    }

    fun digit(digit: Char) {
        val entering = screen.value as? PairingUiState.Entering ?: return
        if (entering.code.length >= PairingUiState.CODE_LENGTH) return
        screen.value = entering.copy(code = entering.code + digit)
    }

    fun clear() {
        val cursor = (screen.value as? PairingUiState.Entering)?.cursor
        screen.value = PairingUiState.Entering(cursor = cursor)
        startCountdown()
    }

    /**
     * The pad walks the same keypad the thumb taps. The first press only
     * lights the ring: a driver who nudged a stick has not chosen a key.
     */
    fun press(key: PadKey) {
        when (val current = screen.value) {
            is PairingUiState.Entering -> pressWhileEntering(current, key)
            is PairingUiState.Refused -> if (key == PadKey.Confirm) retry()
            is PairingUiState.Offline -> if (key == PadKey.Confirm) retry()
            is PairingUiState.Checking -> Unit
        }
    }

    private fun pressWhileEntering(state: PairingUiState.Entering, key: PadKey) {
        val cursor = state.cursor
        if (cursor == null) {
            screen.value = state.copy(cursor = KeypadCursor())
            return
        }
        when (key) {
            PadKey.Confirm -> activate(cursor.key)
            PadKey.Cancel -> clear()
            else -> screen.value = state.copy(cursor = cursor.moved(key))
        }
    }

    private fun activate(key: KeypadKey) {
        when (key) {
            is KeypadKey.Digit -> digit(key.value)
            KeypadKey.Clear -> clear()
            KeypadKey.Confirm -> confirm()
        }
    }

    fun confirm() {
        val entering = screen.value as? PairingUiState.Entering ?: return
        if (!entering.complete) return
        submit(entering.code)
    }

    fun useGateway(address: String): Boolean = gateway.moveTo(address)

    fun scanned(text: String) {
        val link = PairingLink.parse(text) ?: return
        if (paired.value != null || screen.value is PairingUiState.Checking) return
        gateway.moveTo(link.gateway)
        submit(link.code)
    }

    fun retry() {
        attempt = 1
        clear()
    }

    private fun submit(code: String) {
        screen.value = PairingUiState.Checking(code = code, attempt = attempt)
        viewModelScope.launch {
            when (val outcome = api.pair(code, driverId)) {
                is PairingOutcome.Paired ->
                    paired.value = PairedCar(outcome.sessionId, outcome.endpoint)

                is PairingOutcome.Refused -> screen.value = when (outcome.reason) {
                    PairingRefusal.SERVER_UNREACHABLE, PairingRefusal.CAR_OFFLINE ->
                        PairingUiState.Offline(network = network, lastContact = null)

                    else -> PairingUiState.Refused(
                        code = code,
                        at = "",
                        reason = outcome.reason.name,
                        attemptsLeft = (MAX_ATTEMPTS - attempt).coerceAtLeast(0),
                    ).also { attempt++ }
                }
            }
        }
    }
}
