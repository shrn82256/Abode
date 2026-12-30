// Lifecycle-bound pairing steps with scoped access, inventory and activation recovery.
package abode

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay

@Composable
internal fun AddDevice(flow: PairSession) {
    val back = LocalBack.current
    val open = LocalOpen.current
    val m = vm
    val s = home
    val ctx = LocalContext.current
    var name by rememberSaveable { mutableStateOf("") }
    var room by rememberSaveable { mutableLongStateOf(0L) }
    val method = flow.method
    val wifi = flow.wifi
    val ready = flow.ready
    val selected = flow.selected
    val scanner = m.api.discovery
    val candidates = scanner?.results?.collectAsState()?.value?.devices.orEmpty()
    val wifiAccess = remember {
        buildList {
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
    }
    val bleAccess = remember {
        if (Build.VERSION.SDK_INT >= 31)
            listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        else emptyList()
    }
    fun allowed(grants: List<String>) =
        grants.all {
            ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED
        }
    var permissions by remember { mutableStateOf(allowed(wifiAccess)) }
    var bluetooth by remember { mutableStateOf(allowed(bleAccess)) }
    val validSelection =
        method != "Bluetooth" || bluetooth && candidates.any { it.key == selected?.key }
    var requested by rememberSaveable { mutableStateOf(false) }
    val ticket = flow.ticket
    val hotspotConfirmed = flow.hotspot
    var frequency by remember { mutableStateOf<Int?>(null) }
    fun updateAccess() {
        permissions = allowed(wifiAccess)
        bluetooth = allowed(bleAccess)
        frequency = if (!m.demo && permissions && method == "EZ") m.api.wifiFrequency() else null
    }
    val request =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            updateAccess()
        }
    fun ask() {
        requested = true
        request.launch((wifiAccess + bleAccess).toTypedArray())
    }
    LifecycleResumeEffect(method) {
        updateAccess()
        onPauseOrDispose { frequency = null }
    }
    LaunchedEffect(ticket) {
        val pending = ticket ?: return@LaunchedEffect
        while (pending.ready(SystemClock.elapsedRealtime())) delay(1000)
        if (ticket === pending) {
            flow.ticket = null
            flow.notice = "AP preparation expired. Return to home Wi-Fi and prepare again."
        }
    }
    var stage by rememberSaveable(flow.sessionId) { mutableStateOf("add") }
    var kind by rememberSaveable(flow.sessionId) { mutableStateOf("Smart plug") }
    var attempt by remember { mutableIntStateOf(0) }
    val access = m.demo || permissions && (method != "Bluetooth" || bluetooth)
    val result = scanner?.results?.collectAsState()?.value
    val showSearch =
        !m.demo &&
            permissions &&
            !flow.busy &&
            !flow.timeout &&
            !flow.checked &&
            !ready &&
            stage in listOf("add", "method", "discover")
    if (showSearch && scanner != null) {
        LifecycleResumeEffect(scanner, bluetooth, attempt) {
            scanner.start(bluetooth)
            onPauseOrDispose { scanner.stop() }
        }
    }
    val route =
        when {
            stage == "troubleshoot" -> stage
            flow.timeout && !flow.checked -> "timeout"
            flow.busy && (s.pairing || flow.activating) -> "connecting"
            flow.checked -> "inventory"
            flow.completed -> "paired"
            flow.restricted -> "restricted"
            !access && (ready || stage in listOf("access", "discover")) ->
                if (requested) "denied" else "access"
            ready && method == "AP" && ticket != null -> "hotspot"
            ready && (validSelection || m.demo) -> "wifi"
            stage == "discover" && candidates.isNotEmpty() -> "found"
            stage == "access" -> "method"
            else -> stage
        }
    fun change() {
        flow.choose(method)
        stage = "method"
    }
    fun checkHome() {
        stage = "method"
        flow.checkDevices()
    }
    fun begin() {
        if (!m.demo && (!allowed(wifiAccess) || method == "Bluetooth" && !allowed(bleAccess))) {
            updateAccess()
            flow.notice = "Access revoked. Grant access again."
        } else flow.activate()
    }
    fun Parts.methods() {
        panel {
            listOf("EZ", "AP", "Bluetooth").forEachIndexed { i, option ->
                choice(
                    listOf("Wi-Fi · EZ mode", "Wi-Fi · AP mode", "Bluetooth")[i],
                    listOf(
                        "Quick setup for compatible devices",
                        "Connect to the device’s hotspot",
                        "Find nearby compatible devices",
                    )[i],
                    listOf("Wifi", "Radio", "Bluetooth")[i],
                    listOf("mint", "gold", "sky")[i],
                    method == option,
                    !flow.busy,
                ) {
                    flow.choose(option)
                }
            }
        }
    }
    val choose: (NearbyDevice) -> Unit = { device ->
        flow.choose(if (device.hotspot) "AP" else "Bluetooth", device)
        stage = "method"
    }
    fun Parts.checkButton() =
        soft(
            if (flow.busy) "Checking devices…" else "Check devices",
            "RefreshCw",
            !flow.busy && !m.busy,
        ) {
            checkHome()
        }
    fun Parts.help() = soft("Troubleshooting", "", !flow.busy) { stage = "troubleshoot" }
    val store = remember(s.scope) { HomeWifi(ctx, s.scope) }
    val exit: () -> Unit = {
        when {
            stage == "troubleshoot" -> stage = "method"
            flow.completed && m.busy -> Unit
            flow.timeout || flow.busy || flow.checked || flow.completed || flow.restricted -> back()
            ready || stage == "discover" || stage == "access" -> change()
            stage == "method" -> stage = "add"
            else -> back()
        }
    }
    if (route == "access" || route == "denied") {
        NearbyPermissionPage(requested, flow.notice, exit, ::ask, back)
        return
    }
    if (route == "discover" || route == "found") {
        NearbyResultsPage(
            result,
            flow.notice,
            exit,
            { attempt++ },
            choose,
            { stage = "troubleshoot" },
        )
        return
    }
    val header =
        when (route) {
            "method" -> "Pairing method"
            "wifi" -> "Connect to Wi-Fi"
            "hotspot" -> "Device hotspot"
            "connecting" -> "Connecting"
            "inventory" -> "Check devices"
            "troubleshoot" -> "Pairing help"
            "restricted" -> "Unable to activate"
            "paired" -> "Device added"
            else -> "Add device"
        }
    val paired = s.controls.firstOrNull { it.device == flow.pairedDevice }
    if (stage == "newroom" && flow.completed) {
        CompositionLocalProvider(LocalBack provides { stage = "paired" }) { RoomPages("new") }
        return
    }
    val finishName = paired?.let { it.board.ifBlank { it.title } }.orEmpty()
    LaunchedEffect(flow.pairedDevice, paired?.device) {
        if (paired != null && name.isBlank()) name = finishName
    }
    Screen(
        route,
        header,
        back = exit,
        left = {
            if (!flow.checked && !flow.completed && flow.notice.isNotBlank()) note(flow.notice)
            when (route) {
                "add" -> {
                    hero("Add to ${s.name}", "Choose the device you want to connect.", "Plus")
                    title("Device type")
                    panel {
                        listOf("Smart plug", "Switchboard", "Smart bulb").forEachIndexed { i, t ->
                            row(
                                t,
                                listOf("6 A or 16 A", "Individual channels", "White or colour")[i],
                                listOf("Plug", "ToggleRight", "Lightbulb")[i],
                                listOf("mint", "lilac", "gold")[i],
                            ) {
                                kind = t
                                stage = "method"
                            }
                        }
                    }
                    if (showSearch) nearby(result, false, { attempt++ }, choose)
                }
                "method" -> {
                    title(kind, "1 of 4")
                    methods()
                    if (showSearch) nearby(result, false, { attempt++ }, choose)
                }
                "wifi" -> {
                    title(selected?.label ?: "Home network")
                    if (m.demo)
                        banner(
                            "Demo credentials",
                            "No Wi-Fi or device access needed.",
                            "ShieldCheck",
                            "mint",
                        )
                    else {
                        native { Panel { WifiEditor(store, wifi, flow.busy) } }
                        note(
                            if (method == "EZ") ezAdvice(frequency)
                            else "Use a compatible network. Many devices require 2.4 GHz."
                        )
                        soft("Wi-Fi settings", "Wifi") {
                            ctx.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                        }
                        if (method == "EZ")
                            soft("Recheck band") { frequency = m.api.wifiFrequency() }
                    }
                }
                "hotspot" -> {
                    banner(
                        "Connect to the device",
                        "Join the plug’s setup hotspot in Wi-Fi settings, then return here. Stay connected even if Android reports no internet.",
                        "Wifi",
                    )
                    choice(
                        selected?.label ?: "Device hotspot",
                        "I’m connected to the device hotspot",
                        "Wifi",
                        on = hotspotConfirmed,
                    ) {
                        flow.hotspot = !hotspotConfirmed
                    }
                }
                "connecting" -> {
                    hero("Connecting", kind, "Radio")
                    row(
                        "Adding to home",
                        s.pairingProgress.ifBlank { "Waiting for activation…" },
                        "House",
                        "gold",
                    )
                }
                "timeout" -> {
                    banner(
                        "Pairing timed out",
                        "The device may already be connected. Check your devices before trying again.",
                        "Clock3",
                        "gold",
                        if (flow.busy) "Checking devices…" else "Check devices",
                        !flow.busy,
                    ) {
                        checkHome()
                    }
                    help()
                }
                "inventory" -> {
                    banner(
                        if (flow.matches.isEmpty()) "No new device found" else "Select the device",
                        flow.notice,
                        "RefreshCw",
                        "sky",
                    )
                    panel {
                        flow.matches.forEach { c ->
                            row(
                                c.board.ifBlank { c.title },
                                "Review name and first report",
                                "Plug",
                            ) {
                                open("Device", c.key)
                            }
                        }
                    }
                    if (flow.matches.isEmpty())
                        row(
                            "Already in this home?",
                            "Check the current inventory again",
                            "RefreshCw",
                        ) {
                            checkHome()
                        }
                }
                "troubleshoot" -> {
                    banner(
                        "Check setup",
                        "Verify pairing mode and internet access. For a slow blink check the manual for AP mode. Keep Bluetooth and Location enabled.",
                        "CircleHelp",
                    )
                    checkButton()
                    soft("Choose a method") { stage = "method" }
                }
                "restricted" ->
                    banner(
                        "Activation restricted",
                        "This device requires its existing owner to release the binding. Check the account before trying again.",
                        "TriangleAlert",
                    )
                "paired" -> {
                    title("Finish setup", "4 of 4")
                    if (paired != null) {
                        panel {
                            field("Device name", name, enabled = !m.busy) { name = it.take(64) }
                        }
                        title("Room")
                        panel {
                            s.rooms.forEach { (id, t) ->
                                choice(t, icon = "House", on = room == id, enabled = !m.busy) {
                                    room = if (room == id) 0L else id
                                }
                            }
                        }
                    } else note("Waiting for the paired device to appear in the home inventory.")
                }
            }
        },
        right = {
            when (route) {
                "add" -> {
                    title("Already connected?")
                    row(
                        if (flow.busy) "Checking devices…" else "Check devices",
                        "Refresh the home inventory",
                        "RefreshCw",
                        "sky",
                        enabled = !flow.busy,
                    ) {
                        checkHome()
                    }
                    row("Pairing help", icon = "CircleHelp") { stage = "troubleshoot" }
                    if (!m.demo && (!permissions || !bluetooth))
                        soft("Nearby devices", "Bluetooth") {
                            flow.choose("Bluetooth")
                            stage = "access"
                        }
                }
                "method" -> {
                    banner(
                        "Prepare your device",
                        when (method) {
                            "EZ" ->
                                "Enable pairing mode on your smart device. Check for fast blinking."
                            "AP" ->
                                "Check for slow blinking. Prepare while online before joining the hotspot."
                            else -> "Keep your device nearby with Bluetooth enabled."
                        },
                        "Radio",
                    )
                    button("My device is ready", "Check", enabled = !flow.busy) {
                        if (method == "Bluetooth" && !m.demo) stage = "discover"
                        else flow.ready = true
                    }
                    checkButton()
                }
                "wifi" -> {
                    val enabled =
                        !flow.busy &&
                            (m.demo || (wifi.ssid.isNotBlank() && !wifi.writing && validSelection))
                    if (method == "AP" && !m.demo)
                        button("Prepare AP", "Wifi", enabled = enabled) { flow.prepare() }
                    else
                        button(
                            if (m.demo) "Add sample plug" else "Start pairing",
                            "Check",
                            enabled = enabled,
                        ) {
                            begin()
                        }
                    soft("Change method", enabled = !flow.busy) { change() }
                }
                "hotspot" -> {
                    soft("Wi-Fi settings", "Wifi") {
                        ctx.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                    }
                    button("Start pairing", "Check", enabled = hotspotConfirmed && !flow.busy) {
                        begin()
                    }
                    help()
                }
                "connecting" -> soft("Cancel") { back() }
                "timeout" -> {
                    title("Pairing method")
                    methods()
                    note("Use a method supported by your device.")
                }
                "inventory" -> {
                    if (flow.matches.isEmpty()) {
                        button("Try again", "RefreshCw") {
                            flow.retry()
                            change()
                        }
                        soft("Use AP mode") {
                            flow.retry()
                            flow.choose("AP")
                            stage = "method"
                        }
                    }
                    soft("View home") { back() }
                }
                "troubleshoot" -> {
                    if (flow.details.isNotEmpty()) {
                        title("Diagnostic")
                        row(flow.details, icon = "Activity")
                        note("The code alone does not identify the cause.")
                    }
                    soft("Close") { stage = "method" }
                }
                "restricted" -> {
                    button("View diagnostics") { open("Diagnostics", "") }
                    soft("Back to Home") { back() }
                }
                "paired" -> {
                    banner(
                        if (m.demo) "Sample plug added"
                        else if (paired != null) "Device added" else "Activation returned",
                        flow.notice,
                        "CircleCheck",
                        "mint",
                    )
                    button(
                        "Finish",
                        "Check",
                        !m.busy && !flow.busy && (paired == null || name.isNotBlank()),
                    ) {
                        if (paired == null) back()
                        else
                            m.run("Finish setup") {
                                if (name.trim() != finishName)
                                    m.api.renameDevice(paired, name.trim())
                                if (room != 0L && s.rooms[room] != paired.room)
                                    m.api.assign(paired, room)
                                if (m.pairing === flow) back()
                            }
                    }
                    soft("Create room", "Plus", !m.busy) { stage = "newroom" }
                    checkButton()
                }
            }
        },
    )
}

private fun Parts.nearby(
    result: Discovery?,
    showWifi: Boolean,
    rescan: () -> Unit,
    choose: (NearbyDevice) -> Unit,
) {
    val candidates = result?.devices.orEmpty()
    if (candidates.isNotEmpty()) {
        title("Found nearby", "${candidates.size} found")
        panel {
            candidates.forEach { device ->
                row(
                    device.label,
                    if (device.hotspot) "Possible setup hotspot · AP" else "Bluetooth + Wi-Fi",
                    if (device.hotspot) "Wifi" else "Bluetooth",
                    "mint",
                    "Set up",
                ) {
                    choose(device)
                }
            }
        }
        if (candidates.any { it.hotspot }) note("Verify that the hotspot belongs to your device.")
    }
    note(result?.bluetoothHint.orEmpty())
    if (showWifi) note(result?.wifiHint.orEmpty())
    if (result?.searching == false) soft("Scan again", "RefreshCw") { rescan() }
}

@Composable
internal fun NearbyPermissionPage(
    denied: Boolean,
    notice: String,
    back: () -> Unit,
    ask: () -> Unit,
    cancel: () -> Unit,
) {
    val ctx = LocalContext.current
    Screen(
        if (denied) "denied" else "access",
        if (denied) "Access needed" else "Nearby devices",
        back = back,
        left = {
            note(notice)
            banner(
                if (denied) "Discovery paused" else "Find nearby devices",
                "Allow nearby devices and precise location to discover Wi-Fi and Bluetooth devices.",
                "Bluetooth",
                "sky",
            )
        },
        right = {
            button(if (denied) "Review permission" else "Allow access", "Check", run = ask)
            if (denied)
                soft("App settings") {
                    ctx.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + ctx.packageName),
                        )
                    )
                }
            soft("Cancel setup", run = cancel)
        },
    )
}

@Composable
internal fun NearbyResultsPage(
    result: Discovery?,
    notice: String,
    back: () -> Unit,
    rescan: () -> Unit,
    choose: (NearbyDevice) -> Unit,
    help: () -> Unit,
) {
    val found = !result?.devices.isNullOrEmpty()
    Screen(
        if (found) "found" else "discover",
        if (found) "Select a device" else "Looking nearby",
        back = back,
        left = {
            note(notice)
            if (!found)
                hero(
                    if (result?.searching == false) "Search ended" else "Scanning",
                    if (result?.searching == false) "No devices found"
                    else "Searching for your device",
                    "Radio",
                )
            nearby(result, true, rescan, choose)
        },
        right = {
            note("Confirm this is the device you prepared.")
            soft("Device did not appear", run = help)
            soft("Change method", run = back)
        },
    )
}
