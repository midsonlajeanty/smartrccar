package mbds.smartrccar.controller.di

import android.content.Context
import android.hardware.input.InputManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton
import mbds.smartrccar.controller.BuildConfig
import mbds.smartrccar.controller.adapters.SystemClock
import mbds.smartrccar.controller.adapters.input.GamepadInputSource
import mbds.smartrccar.controller.adapters.input.TouchInputSource
import mbds.smartrccar.controller.adapters.net.UdpControlTransport
import mbds.smartrccar.controller.adapters.net.UdpLink
import mbds.smartrccar.controller.adapters.net.UdpTelemetrySource
import mbds.smartrccar.controller.adapters.pairing.HttpPairingApi
import mbds.smartrccar.controller.domain.EmergencyLatch
import mbds.smartrccar.controller.domain.GatewayAddress
import mbds.smartrccar.controller.ports.Clock
import mbds.smartrccar.controller.ports.ControlTransport
import mbds.smartrccar.controller.ports.PairingApi
import mbds.smartrccar.controller.ports.TelemetrySource

/**
 * The one place a port is bound to an adapter.
 *
 * DT-002 asks for wiring you can read in one place rather than discover.
 * This module keeps that promise while letting Hilt carry it to the screens:
 * each binding is a line, and swapping UDP for something else is editing that
 * line and nothing else.
 */
@Module
@InstallIn(SingletonComponent::class)
object AdapterModule {

    private const val GATEWAY_PREFERENCES = "gateway"
    private const val GATEWAY_URL_KEY = "url"
    private const val DRIVER_ID = "phone"
    private const val NETWORK = "RC-CAR-4F"

    @Provides @Singleton
    fun clock(): Clock = SystemClock()

    @Provides @Singleton
    fun udpLink(): UdpLink = UdpLink()

    @Provides @Singleton
    fun controlTransport(link: UdpLink): ControlTransport = UdpControlTransport(link)

    @Provides @Singleton
    fun telemetrySource(link: UdpLink): TelemetrySource = UdpTelemetrySource(link)

    @Provides @Singleton
    fun gatewayAddress(@ApplicationContext context: Context): GatewayAddress {
        val preferences = context.getSharedPreferences(GATEWAY_PREFERENCES, Context.MODE_PRIVATE)
        val initial = preferences.getString(GATEWAY_URL_KEY, null) ?: BuildConfig.GATEWAY_URL
        return GatewayAddress(initial) { preferences.edit().putString(GATEWAY_URL_KEY, it).apply() }
    }

    @Provides @Singleton
    fun pairingApi(gateway: GatewayAddress): PairingApi = HttpPairingApi(gateway)

    @Provides @Singleton
    fun emergencyLatch(): EmergencyLatch = EmergencyLatch()

    /** The screen and the gamepad are both InputSource, and both are needed. */
    @Provides @Singleton
    fun touch(latch: EmergencyLatch): TouchInputSource = TouchInputSource(latch)

    @Provides @Singleton
    fun gamepad(
        @ApplicationContext context: Context,
        latch: EmergencyLatch,
    ): GamepadInputSource =
        GamepadInputSource(context.getSystemService(InputManager::class.java), latch)

    @Provides @Named("driverId")
    fun driverId(): String = DRIVER_ID

    @Provides @Named("network")
    fun network(): String = NETWORK
}
