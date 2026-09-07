package mbds.smartrccar.controller

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import mbds.smartrccar.controller.di.DrivingSession
import mbds.smartrccar.controller.ui.driving.DrivingActions
import mbds.smartrccar.controller.ui.driving.DrivingScreen
import mbds.smartrccar.controller.ui.theme.ControllerTheme

/**
 * Landscape locked, screen kept awake, system bars out of the way. A driving
 * screen that rotates, dims or grows a navigation bar mid corner is a driving
 * screen that causes a crash.
 */
class MainActivity : ComponentActivity() {
    private lateinit var session: DrivingSession

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        goImmersive()

        session = DrivingSession(lifecycleScope)

        setContent {
            val state by session.state.collectAsState()
            ControllerTheme {
                DrivingScreen(
                    state = state,
                    actions = DrivingActions(
                        onSteering = session.touch::steer,
                        onThrottle = session.touch::accelerate,
                        onEmergencyStop = session.touch::emergencyStop,
                    ),
                )
            }
        }
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean =
        session.gamepad.onMotionEvent(event) || super.onGenericMotionEvent(event)

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        session.gamepad.onKeyEvent(event) || super.dispatchKeyEvent(event)

    override fun onDestroy() {
        session.close()
        super.onDestroy()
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
