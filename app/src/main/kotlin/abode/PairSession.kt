// One foreground pairing destination. Never persist credentials, callbacks or activation tokens.
package abode

import android.util.Log
import androidx.compose.runtime.*
import kotlinx.coroutines.*

interface ActivationFailure {
    val activationTimedOut: Boolean
    val activationRestricted: Boolean
        get() = false
}

internal class PairSession(
    private val api: Transport,
    private val scope: CoroutineScope,
    val home: String,
    val sessionId: Long,
) {
    val wifi = WifiDraft()
    var method by mutableStateOf("EZ")
    var ready by mutableStateOf(false)
    var activating by mutableStateOf(false)
    var completed by mutableStateOf(false)
    var restricted by mutableStateOf(false)
    var selected by mutableStateOf<NearbyDevice?>(null)
    var ticket by mutableStateOf<ApTicket?>(null)
    var hotspot by mutableStateOf(false)
    var busy by mutableStateOf(false)
        private set

    var timeout by mutableStateOf(false)
        private set

    var failedMethod by mutableStateOf("")
        private set

    var details by mutableStateOf("")
    var notice by mutableStateOf("")
    var checked by mutableStateOf(false)
        private set

    var matches by mutableStateOf<List<Control>>(emptyList())
        private set

    private var baseline = ids()
    private var attempt = 0L
    private var active = true
    private var job: Job? = null

    private fun ids() = api.state.value.controls.map { it.device }.toSet()

    private fun valid(id: Long) = active && attempt == id && api.state.value.scope == home

    fun exit() {
        if (!active) return
        active = false
        attempt++
        job?.cancel()
        api.cancel()
        ticket = null
        wifi.password = ""
        wifi.ssid = ""
    }

    fun choose(next: String, device: NearbyDevice? = null) {
        if (!active || busy) return
        method = next
        completed = false
        pairedDevice = null
        restricted = false
        selected = device
        ticket = null
        hotspot = false
        ready = !timeout && device != null
        if (!timeout) {
            notice = ""
            checked = false
            matches = emptyList()
        }
    }

    fun retry() {
        if (!checked || matches.isNotEmpty() || busy) return
        timeout = false
        choose(method)
    }

    private fun task(activation: Boolean, block: suspend (Long) -> Unit) {
        if (!valid(attempt) || busy) return
        busy = true
        activating = activation
        notice = ""
        checked = false
        matches = emptyList()
        val id = ++attempt
        job =
            scope.launch {
                try {
                    block(id)
                } catch (e: Throwable) {
                    if (e is CancellationException && e !is TimeoutCancellationException) throw e
                    if (e !is Exception && e !is LinkageError) throw e
                    if (!valid(id)) return@launch
                    val step = if (activation) method else if (timeout) "inventory" else "setup"
                    Log.w("Abode", "Pairing step failed (${e.javaClass.simpleName}, $step)")
                    // Activation releases the scanner's opaque keys. Never keep a stale choice on
                    // screen.
                    restricted = activation && e is ActivationFailure && e.activationRestricted
                    val comboAttempt = activation && method == "Bluetooth"
                    if (comboAttempt) {
                        selected = null
                        ready = false
                    }
                    val safe =
                        e.message?.takeIf { e is ActivationFailure && it.contains(" · Tuya ") }
                    if (
                        activation &&
                            (e is TimeoutCancellationException ||
                                (e as? ActivationFailure)?.activationTimedOut == true)
                    ) {
                        timeout = true
                        failedMethod = method
                        ready = false
                        selected = null
                        details = "$method · " + (safe ?: "No activation confirmation received.")
                    } else
                        notice =
                            if (timeout)
                                "Couldn’t check devices. Reconnect to the internet and check again."
                            else if (e is NearbySetupFailure) e.guidance
                            else if (comboAttempt && e is SecurityException)
                                "Bluetooth access changed. Allow Nearby devices and select your device again."
                            else if (comboAttempt)
                                (safe ?: "Bluetooth setup didn’t finish.") +
                                    " Check devices before selecting the plug again."
                            else
                                safe
                                    ?: "Couldn’t complete this step. Check connectivity and access, then try again."
                } finally {
                    if (valid(id)) {
                        busy = false
                        activating = false
                    }
                }
            }
    }

    fun prepare() {
        if (timeout) return
        task(false) { id ->
            val fresh = api.prepareAp()
            if (valid(id)) {
                ticket = fresh
                hotspot = false
            }
        }
    }

    var pairedDevice by mutableStateOf<String?>(null)
        private set

    fun activate() {
        if (timeout || busy || !ready) return
        val pending = ticket
        ticket = null
        submit {
            pairedDevice = api.pair(method, wifi.ssid, wifi.password, selected?.key ?: -1, pending)
        }
    }

    internal fun submit(bind: suspend () -> Unit) {
        if (timeout || busy) return
        baseline = ids()
        task(true) { id ->
            bind()
            if (valid(id)) {
                completed = true
                wifi.password = ""
                ready = false
                selected = null
                notice =
                    if (api.demo) "Sample plug added for this session"
                    else "Activation returned. Check devices and verify the first report."
            }
        }
    }

    fun checkDevices() {
        task(false) { id ->
            api.refresh()
            if (!valid(id)) return@task
            val fresh = api.state.value
            check(fresh.stage == "Home" && !fresh.inventoryFailed && fresh.refresh > 0)
            val newIds = ids() - baseline
            matches = fresh.controls.filter { it.device in newIds }.distinctBy { it.device }
            checked = true
            notice = inventorySummary(baseline, ids())
        }
    }
}
