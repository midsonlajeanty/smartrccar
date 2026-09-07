package mbds.smartrccar.controller.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import mbds.smartrccar.controller.adapters.SystemClock
import mbds.smartrccar.controller.adapters.input.GamepadInputSource
import mbds.smartrccar.controller.adapters.input.TouchInputSource
import mbds.smartrccar.controller.adapters.net.UdpControlTransport
import mbds.smartrccar.controller.adapters.net.UdpTelemetrySource
import mbds.smartrccar.controller.adapters.pairing.HttpPairingApi
import mbds.smartrccar.controller.ui.driving.DrivingViewModel
import mbds.smartrccar.controller.ui.pairing.PairingViewModel

/**
 * The wiring, in one place, in plain sight.
 *
 * DT-002 rules out object factories and automatic discovery: with five ports
 * and two screens, a container you can read top to bottom beats a graph you
 * have to trust. Swapping an adapter is editing one line here.
 */
class AppContainer(
    private val gatewayUrl: String = DEFAULT_GATEWAY_URL,
    private val driverId: String = DEFAULT_DRIVER_ID,
    private val network: String = DEFAULT_NETWORK,
) {
    private val clock = SystemClock()
    private val touch = TouchInputSource()
    val gamepad = GamepadInputSource()

    val viewModelFactory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
            modelClass.isAssignableFrom(DrivingViewModel::class.java) -> DrivingViewModel(
                transport = UdpControlTransport(),
                telemetry = UdpTelemetrySource(),
                clock = clock,
                touch = touch,
                gamepad = gamepad,
            ) as T

            modelClass.isAssignableFrom(PairingViewModel::class.java) -> PairingViewModel(
                api = HttpPairingApi("$gatewayUrl/api/v1"),
                driverId = driverId,
                network = network,
            ) as T

            else -> error("nothing here builds ${modelClass.simpleName}")
        }
    }

    companion object {
        /** The emulator reaches the development machine at this address. */
        const val DEFAULT_GATEWAY_URL = "http://10.0.2.2:8080"
        const val DEFAULT_DRIVER_ID = "phone"
        const val DEFAULT_NETWORK = "RC-CAR-4F"
    }
}
