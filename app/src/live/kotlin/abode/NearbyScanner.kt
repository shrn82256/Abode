// Discover unbound Tuya Wi-Fi combo devices and probable setup hotspots while Add device is
// visible.
package abode

import android.Manifest
import android.app.Application
import android.bluetooth.BluetoothManager
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.SystemClock
import android.util.Log
import androidx.core.location.LocationManagerCompat
import com.thingclips.smart.android.ble.api.*
import com.thingclips.smart.home.sdk.ThingHomeSdk as SDK
import com.thingclips.smart.home.sdk.bean.ConfigProductInfoBean
import com.thingclips.smart.sdk.api.IThingDataCallback
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

internal fun isWifiCombo(bound: Boolean, type: Int, config: String?) =
    !bound &&
        (config == "config_type_wifi" ||
            config.isNullOrBlank() && type in setOf(301, 304, 401, 404))

// SmartLife identifies combo devices by UUID. Most scans omit the separate MAC field.
internal fun ScanDeviceBean.canPairOverWifi() =
    !uuid.isNullOrBlank() && isWifiCombo(isbind, deviceType, configType)

private val setupName =
    Regex(
        """(?:Smart[-_ ]?Life|Tuya(?:Smart)?|Wipro(?:[-_ ]?(?:Next|Smart))?|HomeMate|SL)[-_ ][a-z0-9]{4,12}""",
        RegexOption.IGNORE_CASE,
    )

// A name is only a hint. Never join a network or send credentials based on scan results.
internal fun setupHotspot(name: String?, capabilities: String?, ageUs: Long): Boolean =
    ageUs in 0..45_000_000 &&
        name != null &&
        setupName.matches(name) &&
        capabilities != null &&
        capabilities.contains("[ESS]") &&
        !Regex("WEP|WPA|RSN|PSK|SAE|EAP|OWE|WAPI", RegexOption.IGNORE_CASE)
            .containsMatchIn(capabilities)

internal class ComboTargets {
    private class Entry(val uuid: String, val scan: ScanDeviceBean)

    private val entries = mutableMapOf<Int, Entry>()

    operator fun get(key: Int): ScanDeviceBean? {
        val entry = entries[key] ?: return null
        return entry.scan.takeIf { it.uuid == entry.uuid }
    }

    fun target(key: Int) = get(key) ?: throw NearbySetupFailure.ExpiredSelection()

    fun clear() = entries.clear()

    fun add(key: Int, bean: ScanDeviceBean): Boolean {
        if (
            !bean.canPairOverWifi() || key in entries || entries.values.any { it.uuid == bean.uuid }
        )
            return false
        entries[key] = Entry(bean.uuid, bean)
        return true
    }
}

internal class NearbyScanner(private val app: Application) : NearbySearch {
    override val results = MutableStateFlow(Discovery())
    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timer: Job? = null
    private var generation = 0
    private var nextKey = 0
    private var listening = false
    private val targets = ComboTargets()
    private val hotspots = mutableMapOf<String, NearbyDevice>()

    fun target(key: Int) = targets.target(key)

    override fun start(bluetooth: Boolean) {
        clear()
        val run = generation
        results.value = Discovery(searching = true)
        if (bluetooth) startBluetooth(run)
        else
            results.update {
                it.copy(bluetoothHint = "Allow nearby devices to find Bluetooth plugs.")
            }
        timer =
            main.launch {
                try {
                    repeat(12) { tick ->
                        if (run != generation) return@launch
                        pollWifi(request = tick % 6 == 0)
                        delay(5000)
                    }
                } finally {
                    if (run == generation) stop()
                }
            }
    }

    private fun startBluetooth(run: Int) {
        try {
            if (app.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled != true) {
                results.update {
                    it.copy(bluetoothHint = "Turn on Bluetooth to find Wi-Fi combo devices.")
                }
                return
            }
            val settings =
                LeScanSetting.Builder()
                    .addScanType(ScanType.SINGLE)
                    .setNeedBoundResult(false)
                    .setTimeout(60000)
                    .build()
            listening = true
            SDK.getBleOperator()
                .startLeScan(
                    settings,
                    BleScanResponse { bean ->
                        main.launch {
                            if (generation != run || !listening || bean == null) return@launch
                            val key = ++nextKey
                            if (!targets.add(key, bean)) return@launch
                            val label = bean.name?.takeIf { it.isNotBlank() } ?: "Wi-Fi device"
                            addOrUpdate(key, label)
                            if (!bean.productId.isNullOrBlank()) lookupName(bean, key, run)
                        }
                    },
                )
        } catch (e: Exception) {
            unavailable(e)
        } catch (e: LinkageError) {
            unavailable(e)
        }
    }

    private fun unavailable(e: Throwable) {
        Log.w("Abode", "Bluetooth discovery unavailable (${e.javaClass.simpleName})")
        results.update {
            it.copy(bluetoothHint = "Bluetooth scan unavailable. Check permissions or use AP.")
        }
        stopBluetooth()
    }

    private fun addOrUpdate(key: Int, title: String) {
        val label = title.filterNot { it.isISOControl() }.take(48).ifBlank { "Wi-Fi device" }
        val item = NearbyDevice(key, label)
        results.update { state ->
            val previous = state.devices
            state.copy(
                devices =
                    if (previous.any { it.key == key })
                        previous.map { if (it.key == key) item else it }
                    else previous + item
            )
        }
    }

    private fun lookupName(bean: ScanDeviceBean, key: Int, run: Int) {
        try {
            SDK.getActivatorInstance()
                .getActivatorDeviceInfo(
                    bean.productId,
                    bean.uuid,
                    bean.mac,
                    object : IThingDataCallback<ConfigProductInfoBean> {
                        override fun onSuccess(info: ConfigProductInfoBean?) {
                            main.launch {
                                val name = info?.name
                                if (run == generation && !name.isNullOrBlank())
                                    addOrUpdate(key, name)
                            }
                        }

                        override fun onError(code: String?, message: String?) {
                            Log.w("Abode", "Product name unavailable during discovery")
                        }
                    },
                )
        } catch (e: Exception) {
            Log.w("Abode", "Product name lookup failed (${e.javaClass.simpleName})")
        }
    }

    @Suppress("DEPRECATION")
    private fun pollWifi(request: Boolean) {
        try {
            if (
                app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) !=
                    PackageManager.PERMISSION_GRANTED
            ) {
                results.update {
                    it.copy(
                        wifiHint = "Allow precise location for hotspot discovery.",
                        devices = it.devices.filterNot { item -> item.hotspot },
                    )
                }
                return
            }
            val wifi = app.getSystemService(WifiManager::class.java)
            val location = app.getSystemService(LocationManager::class.java)
            if (
                wifi?.isWifiEnabled != true ||
                    location == null ||
                    !LocationManagerCompat.isLocationEnabled(location)
            ) {
                results.update {
                    it.copy(
                        wifiHint = "Turn on Wi-Fi and Location for hotspot discovery.",
                        devices = it.devices.filterNot { d -> d.hotspot },
                    )
                }
                return
            }
            val throttled = request && !wifi.startScan()
            val now = SystemClock.elapsedRealtimeNanos() / 1000
            val current =
                wifi.scanResults
                    .orEmpty()
                    .mapNotNull { result ->
                        val name = result.SSID ?: return@mapNotNull null
                        if (!setupHotspot(name, result.capabilities, now - result.timestamp))
                            return@mapNotNull null
                        hotspots.getOrPut(name) { NearbyDevice(++nextKey, name, true) }
                    }
                    .distinctBy { it.key }
            results.update { state ->
                state.copy(
                    devices = state.devices.filterNot { it.hotspot } + current,
                    wifiHint =
                        when {
                            throttled -> "Android delayed a Wi-Fi scan. Showing recent hotspots."
                            request -> ""
                            else -> state.wifiHint
                        },
                )
            }
        } catch (e: RuntimeException) {
            Log.w("Abode", "Hotspot scan failed (${e.javaClass.simpleName})")
            results.update {
                it.copy(
                    wifiHint =
                        "Hotspot scan unavailable. Check location access or choose AP manually.",
                    devices = it.devices.filterNot { item -> item.hotspot },
                )
            }
        }
    }

    private fun stopBluetooth() {
        if (!listening) return
        listening = false
        try {
            SDK.getBleOperator().stopLeScan()
        } catch (e: Exception) {
            Log.w("Abode", "Stopping Bluetooth discovery failed (${e.javaClass.simpleName})")
        } catch (e: LinkageError) {
            Log.w("Abode", "Stopping Bluetooth discovery unavailable (${e.javaClass.simpleName})")
        }
    }

    override fun stop() {
        generation++
        timer?.cancel()
        timer = null
        stopBluetooth()
        results.update { it.copy(searching = false) }
    }

    override fun clear() {
        stop()
        targets.clear()
        hotspots.clear()
        results.value = Discovery()
    }
}
