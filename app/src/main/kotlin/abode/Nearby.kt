// Foreground-only discovery contracts and labels. Never put hardware identifiers in UI state.
package abode

import kotlinx.coroutines.flow.MutableStateFlow

internal sealed class NearbySetupFailure(val guidance: String) : IllegalStateException() {
    class IncompleteScan :
        NearbySetupFailure(
            "This device is no longer available for Bluetooth + Wi-Fi setup. Check that it’s in pairing mode."
        )

    class ExpiredSelection :
        NearbySetupFailure(
            "The previous search ended. Select your device again under Found nearby."
        )

    class Unavailable :
        NearbySetupFailure(
            "Bluetooth setup is unavailable. Check your device manual for Wi-Fi setup options."
        )
}

class NearbyDevice(val key: Int, val label: String, val hotspot: Boolean = false)

data class Discovery(
    val searching: Boolean = false,
    val devices: List<NearbyDevice> = emptyList(),
    val bluetoothHint: String = "",
    val wifiHint: String = "",
)

interface NearbySearch {
    val results: MutableStateFlow<Discovery>

    fun start(bluetooth: Boolean)

    fun stop()

    fun clear()
}

fun inventorySummary(before: Set<String>, after: Set<String>): String {
    val added = (after - before).size
    val count = if (after.size == 1) "1 device" else "${after.size} devices"
    return when (added) {
        0 -> "No new devices found."
        1 -> "1 new device found."
        else -> "$added new devices found."
    } + " $count in this home."
}
