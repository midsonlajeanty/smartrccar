package mbds.smartrccar.controller

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import mbds.smartrccar.controller.adapters.input.GamepadInputSource
import mbds.smartrccar.controller.ui.driving.DrivingActions
import mbds.smartrccar.controller.ui.driving.DrivingScreen
import mbds.smartrccar.controller.ui.driving.DrivingViewModel
import mbds.smartrccar.controller.ui.driving.VideoPane
import mbds.smartrccar.controller.ui.pairing.PairingActions
import mbds.smartrccar.controller.ui.pairing.PairingScreen
import mbds.smartrccar.controller.ui.pairing.PairingViewModel
import mbds.smartrccar.controller.ui.theme.ControllerTheme

/**
 * Landscape locked, screen kept awake, system bars out of the way. A driving
 * screen that rotates, dims or grows a navigation bar mid corner is a driving
 * screen that causes a crash.
 *
 * Gamepad events arrive here rather than in a composable: Android delivers
 * them to the window, and only the activity sees that window.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var gamepad: GamepadInputSource

    private val pairing: PairingViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        goImmersive()

        setContent {
            ControllerTheme { ControllerApp(gamepad, pairing) }
        }
        if (savedInstanceState == null) openLink(intent)
        askForLocalNetwork()
    }

    // From Android 17 on, the car's UDP ports and video are unreachable on the
    // local network without this permission, while the internet keeps working.
    private fun askForLocalNetwork() {
        if (Build.VERSION.SDK_INT < LOCAL_NETWORK_SDK) return
        if (ContextCompat.checkSelfPermission(this, LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED) return
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}.launch(LOCAL_NETWORK)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openLink(intent)
    }

    private fun openLink(intent: Intent) {
        intent.dataString?.let(pairing::scanned)
    }

    override fun onStart() {
        super.onStart()
        gamepad.watch()
    }

    override fun onStop() {
        gamepad.stopWatching()
        super.onStop()
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean =
        gamepad.onMotionEvent(event) || super.onGenericMotionEvent(event)

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        gamepad.onKeyEvent(event) || super.dispatchKeyEvent(event)

    private companion object {
        const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
        const val LOCAL_NETWORK_SDK = 37
    }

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
private fun ControllerApp(gamepad: GamepadInputSource, pairing: PairingViewModel) {
    val paired by pairing.car.collectAsState()

    val target = paired
    if (target == null) {
        val state by pairing.state.collectAsState()
        val gatewayUrl by pairing.gatewayUrl.collectAsState()
        val prompt = stringResource(R.string.pairing_scan_prompt)
        val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
            result.contents?.let(pairing::scanned)
        }
        LaunchedEffect(Unit) { pairing.startCountdown() }
        LaunchedEffect(Unit) { gamepad.keys.collect(pairing::press) }
        PairingScreen(
            state = state,
            gatewayUrl = gatewayUrl,
            actions = PairingActions(
                onDigit = pairing::digit,
                onClear = pairing::clear,
                onConfirm = pairing::confirm,
                onCancel = pairing::clear,
                onRetry = pairing::retry,
                onSearch = pairing::retry,
                onScan = {
                    scanner.launch(
                        ScanOptions()
                            .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                            .setBeepEnabled(false)
                            .setPrompt(prompt)
                    )
                },
                onGateway = pairing::useGateway,
            ),
        )
        return
    }

    val driving: DrivingViewModel = hiltViewModel()
    LaunchedEffect(target) { driving.drive(target.endpoint) }
    val state by driving.state.collectAsState()

    DrivingScreen(
        state = state,
        video = {
            VideoPane(
                endpoint = target.endpoint,
                sessionId = target.sessionId,
                signalingUrl = pairing.signalingUrl,
                modifier = Modifier.fillMaxSize(),
            )
        },
        actions = DrivingActions(
            onSteering = driving::steer,
            onAccelerate = driving::accelerate,
            onReverse = driving::reverse,
            onEmergencyStop = driving::emergencyStop,
        ),
    )
}
