// User-started EZ, AP and BLE-assisted Wi-Fi activation. Credentials stay in memory.
package abode

import android.net.ConnectivityManager
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.thingclips.smart.android.ble.api.ScanDeviceBean
import com.thingclips.smart.home.sdk.ThingHomeSdk as SDK
import com.thingclips.smart.home.sdk.builder.ActivatorBuilder
import com.thingclips.smart.sdk.api.*
import com.thingclips.smart.sdk.bean.DeviceBean
import com.thingclips.smart.sdk.bean.MultiModeActivatorBean
import com.thingclips.smart.sdk.enums.ActivatorAPStepCode
import com.thingclips.smart.sdk.enums.ActivatorEZStepCode
import com.thingclips.smart.sdk.enums.ActivatorModelEnum
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

// Only retain the documented milestones. Raw callback data may identify a device.
enum class WifiStep(val progress: String) {
    WAITING("Waiting for device discovery…"),
    FOUND("Tuya reported discovery. Waiting for binding…"),
    BOUND("Tuya reported binding. Waiting for activation to finish…");

    fun advance(step: String?): WifiStep =
        when {
            this == BOUND ||
                step == ActivatorAPStepCode.DEVICE_BIND_SUCCESS ||
                step == ActivatorEZStepCode.DEVICE_BIND_SUCCESS -> BOUND
            step == ActivatorAPStepCode.DEVICE_FIND || step == ActivatorEZStepCode.DEVICE_FIND ->
                FOUND
            else -> this
        }
}

// In 7.11.0 the constructor retains the scan bean but does not populate the activator fields.
internal fun comboConfiguration(
    target: ScanDeviceBean,
    home: Long,
    ssid: String,
    password: String,
    token: String,
): MultiModeActivatorBean {
    if (!target.canPairOverWifi()) throw NearbySetupFailure.IncompleteScan()
    return MultiModeActivatorBean(target).apply {
        uuid = target.uuid
        address = target.address
        mac = target.mac
        deviceType = target.deviceType
        flag = target.flag
        productId = target.productId
        homeId = home
        this.ssid = ssid
        pwd = password
        this.token = token
        timeout = 100000L
    }
}

class Pairing(private val app: AbodeApp, private val session: MutableStateFlow<Session>) {
    private var wifi: IThingActivator? = null
    private var combo: IMultiModeActivator? = null
    private var selected: String? = null
    internal val discovery = NearbyScanner(app)
    @Volatile private var sequence = 0

    @Suppress("DEPRECATION")
    fun wifiFrequency(): Int? =
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                val manager = app.getSystemService(ConnectivityManager::class.java)
                val network = manager?.activeNetwork
                val info = network?.let { manager.getNetworkCapabilities(it)?.transportInfo }
                (info as? WifiInfo)?.frequency
            } else app.getSystemService(WifiManager::class.java)?.connectionInfo?.frequency
        } catch (e: SecurityException) {
            Log.w("Abode", "Cannot read Wi-Fi band (${e.javaClass.simpleName})")
            null
        }

    private suspend fun requestToken(home: Long) =
        call<String>("Activation token") {
            SDK.getActivatorInstance()
                .getActivatorToken(
                    home,
                    object : IThingActivatorGetToken {
                        override fun onSuccess(token: String) = ok(token)

                        override fun onFailure(code: String?, message: String?) = fail(code)
                    },
                )
        }

    suspend fun prepareAp(home: Long): ApTicket {
        val generation = sequence
        val started = SystemClock.elapsedRealtime()
        val token = requestToken(home)
        check(generation == sequence)
        return ApTicket(home, token, started)
    }

    fun cancel() {
        sequence++
        wifi?.stop()
        wifi?.onDestroy()
        wifi = null
        try {
            selected?.let { combo?.stopActivator(it) }
        } catch (e: RuntimeException) {
            Log.w("Abode", "Stopping Bluetooth pairing failed (${e.javaClass.simpleName})")
        }
        selected = null
        combo = null
        discovery.clear()
        session.update { it.copy(pairing = false, pairingProgress = "") }
    }

    suspend fun activate(
        home: Long,
        method: String,
        ssid: String,
        password: String,
        index: Int,
        ticket: ApTicket?,
    ): DeviceBean {
        check(!session.value.pairing && ssid.isNotBlank())
        discovery.stop()
        if (method == "Bluetooth") discovery.target(index)
        val run = ++sequence
        session.update { it.copy(pairing = true, pairingProgress = "Preparing device activation…") }
        try {
            val token =
                if (method == "AP")
                    ticket?.take(home, SystemClock.elapsedRealtime())
                        ?: throw VendorError("Prepare AP again on your home network", "AP_EXPIRED")
                else requestToken(home)
            check(run == sequence)
            session.update { it.copy(pairingProgress = "Waiting for device activation…") }
            return call("Activation", 115000) {
                if (method == "Bluetooth") {
                    // Recheck the original selection after the asynchronous token request.
                    val target = discovery.target(index)
                    val config = comboConfiguration(target, home, ssid, password, token)
                    val activator =
                        SDK.getActivator()?.newMultiModeActivator()
                            ?: throw NearbySetupFailure.Unavailable()
                    selected = config.uuid
                    combo = activator
                    activator.startActivator(
                        config,
                        object : IMultiModeActivatorListener {
                            override fun onSuccess(bean: DeviceBean?) {
                                if (run != sequence) return
                                if (bean == null || bean.devId.isNullOrBlank()) fail("NO_DEVICE")
                                else ok(bean)
                            }

                            override fun onFailure(code: Int, message: String?, data: Any?) {
                                if (run == sequence) fail(code.toString())
                            }
                        },
                    )
                } else {
                    val milestone = MutableStateFlow(WifiStep.WAITING)
                    session.update { it.copy(pairingProgress = milestone.value.progress) }
                    val builder =
                        ActivatorBuilder()
                            .setContext(app)
                            .setToken(token)
                            .setSsid(ssid)
                            .setPassword(password)
                            .setTimeOut(100)
                            .setActivatorModel(
                                if (method == "AP") ActivatorModelEnum.THING_AP
                                else ActivatorModelEnum.THING_EZ
                            )
                            .setListener(
                                object : IThingSmartActivatorListener {
                                    override fun onActiveSuccess(bean: DeviceBean) = ok(bean)

                                    override fun onError(code: String?, message: String?) {
                                        if (run == sequence) fail(code, milestone.value)
                                    }

                                    override fun onStep(step: String?, data: Any?) {
                                        if (run != sequence) return
                                        milestone.update { it.advance(step) }
                                        session.update {
                                            if (run != sequence || !it.pairing) it
                                            else it.copy(pairingProgress = milestone.value.progress)
                                        }
                                    }
                                }
                            )
                    wifi = SDK.getActivatorInstance().newActivator(builder)
                    wifi!!.start()
                }
            }
        } finally {
            if (run == sequence) {
                cancel()
                session.update { it.copy(pairingProgress = "") }
            }
        }
    }
}
