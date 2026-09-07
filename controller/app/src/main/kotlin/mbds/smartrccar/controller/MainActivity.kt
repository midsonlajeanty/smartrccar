package mbds.smartrccar.controller

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import mbds.smartrccar.controller.di.AppContainer
import mbds.smartrccar.controller.ui.driving.DrivingActions
import mbds.smartrccar.controller.ui.driving.DrivingScreen
import mbds.smartrccar.controller.ui.driving.DrivingViewModel
import mbds.smartrccar.controller.ui.pairing.PairingActions
import mbds.smartrccar.controller.ui.pairing.PairingScreen
import mbds.smartrccar.controller.ui.pairing.PairingViewModel
import mbds.smartrccar.controller.ui.theme.ControllerTheme

/**
 * Landscape locked, screen kept awake, system bars out of the way. A driving
 * screen that rotates, dims or grows a navigation bar mid corner is a driving
 * screen that causes a crash.
 */
class MainActivity : ComponentActivity() {
    private val container = AppContainer()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        goImmersive()

        setContent {
            ControllerTheme { ControllerApp(container) }
        }
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean =
        container.gamepad.onMotionEvent(event) || super.onGenericMotionEvent(event)

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        container.gamepad.onKeyEvent(event) || super.dispatchKeyEvent(event)

    private fun goImmersive() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}

/**
 * Pairing, then driving. There is no way back on purpose: hanging up is a
 * deliberate act, not a stray back gesture with the car still rolling.
 */
@Composable
private fun ControllerApp(container: AppContainer) {
    val pairing: PairingViewModel = viewModel(factory = container.viewModelFactory)
    val endpoint by pairing.endpoint.collectAsState()

    val target = endpoint
    if (target == null) {
        val state by pairing.state.collectAsState()
        PairingScreen(
            state = state,
            actions = PairingActions(
                onDigit = pairing::digit,
                onClear = pairing::clear,
                onConfirm = pairing::confirm,
                onCancel = pairing::clear,
                onRetry = pairing::retry,
                onSearch = pairing::retry,
            ),
        )
        return
    }

    val driving: DrivingViewModel = viewModel(factory = container.viewModelFactory)
    LaunchedEffect(target) { driving.drive(target) }
    val state by driving.state.collectAsState()

    DrivingScreen(
        state = state,
        actions = DrivingActions(
            onSteering = driving::steer,
            onThrottle = driving::accelerate,
            onEmergencyStop = driving::emergencyStop,
        ),
    )
}
