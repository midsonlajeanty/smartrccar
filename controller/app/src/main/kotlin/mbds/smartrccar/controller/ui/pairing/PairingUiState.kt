package mbds.smartrccar.controller.ui.pairing

/** The four states of pairing, in the order the driver meets them. */
sealed interface PairingUiState {
    /** Typing the six digits shown on the car. */
    data class Entering(
        val code: String = "",
        val secondsLeft: Int = CODE_LIFETIME_S,
    ) : PairingUiState {
        val complete: Boolean get() = code.length == CODE_LENGTH
    }

    /** Waiting, shown as named steps rather than a spinner. */
    data class Checking(
        val code: String,
        val attempt: Int = 1,
        val answered: Boolean = false,
    ) : PairingUiState

    /** The code expired or had already been spent. */
    data class Refused(
        val code: String,
        val at: String,
        val reason: String,
        val attemptsLeft: Int,
    ) : PairingUiState

    /** Nothing answered at all, which is a different problem entirely. */
    data class Offline(
        val network: String,
        val lastContact: String?,
    ) : PairingUiState

    companion object {
        const val CODE_LENGTH = 6

        /** The car shows a new code every minute, so the old one is stale. */
        const val CODE_LIFETIME_S = 60
    }
}
