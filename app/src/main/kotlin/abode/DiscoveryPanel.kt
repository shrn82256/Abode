// Start discovery with the visible pairing screen. Selecting a candidate never starts activation.
package abode

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
internal fun DiscoveryPanel(
    scanner: NearbySearch,
    bluetooth: Boolean,
    enabled: Boolean,
    compact: Boolean = false,
    select: (NearbyDevice) -> Unit,
) {
    val state by scanner.results.collectAsStateWithLifecycle()
    var attempt by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(scanner, bluetooth, attempt) {
        scanner.start(bluetooth)
        onPauseOrDispose { scanner.stop() }
    }
    if (
        compact &&
            state.devices.isEmpty() &&
            state.bluetoothHint.isBlank() &&
            state.wifiHint.isBlank()
    )
        return
    Panel {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.searching) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Strong(
                when {
                    state.devices.isNotEmpty() -> "Found nearby"
                    state.searching -> "Looking for devices…"
                    else -> "No compatible devices found"
                }
            )
        }
        if (state.devices.isEmpty())
            Note(
                "Keep the device in pairing mode near your phone. Wi-Fi-only devices may need manual setup below."
            )
        state.devices.forEachIndexed { index, device ->
            key(device.key) {
                OutlinedCard(
                    onClick = { select(device) },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            if (device.hotspot) icons.Wifi else icons.Bluetooth,
                            contentDescription = null,
                        )
                        Column(Modifier.weight(1f)) {
                            Strong(device.label)
                            Note(
                                if (device.hotspot) "Possible setup hotspot · AP"
                                else "Bluetooth + Wi-Fi · ${index + 1}"
                            )
                        }
                        Text("Set up", color = colors.primary)
                    }
                }
            }
        }
        if (state.devices.any { it.hotspot })
            Note("Verify the hotspot belongs to your device before connecting.")
        if (state.bluetoothHint.isNotEmpty()) Note(state.bluetoothHint)
        if (state.wifiHint.isNotEmpty()) Note(state.wifiHint)
        if (!state.searching) Act("Scan again", enabled = enabled) { attempt++ }
    }
}
