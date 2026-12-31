// Lifecycle owner for UI state, account isolation, persistence and report-confirmed commands.
package abode

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.*
import androidx.datastore.preferences.core.*
import androidx.lifecycle.*
import java.io.IOException
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

private const val ENERGY_REFRESH_MS = 10 * 60_000L
private const val ENERGY_MIN_GAP_MS = 2 * 60_000L
private const val DEVICE_CHECK_MS = 4 * 60_000L

class HomeModel(application: Application, private val saved: SavedStateHandle) :
    AndroidViewModel(application) {
    private val app = application as AbodeApp
    val api: Transport = app.provider
    val session = api.state
    private val db = app.db.archive()
    var prefs by mutableStateOf<Options>(emptyMap())
    var history by mutableStateOf<List<Bucket>>(emptyList())
    var rules by mutableStateOf<List<Rule>>(emptyList())
    var now by mutableLongStateOf(System.currentTimeMillis())
    var message by mutableStateOf("")
    var ruleSaveCompleted by mutableStateOf(false)
        private set

    var busy by mutableStateOf(false)
    private var energyAt = 0L
    private var energyReport = 0L
    private var checkedAt = 0L
    private var foreground = false
    private var check: Job? = null
    var historyError by mutableStateOf("")
    var loaded by mutableStateOf(false)
    var controls by mutableStateOf<List<Control>>(emptyList())
    var lastGroup by mutableStateOf<Set<String>>(emptySet())
        private set

    val pending = mutableStateMapOf<String, Operation>()
    val outcomes = mutableStateMapOf<String, String>()
    private val failures = mutableMapOf<String, IntentValue>()
    private val awaitingReport = mutableMapOf<String, Operation>()
    private var job: Job? = null
    private var sync: Job? = null
    private var owner = ""
    private var defaultRules = false
    var commandTimeoutMs = 10000L
    val zone
        get() = ZoneId.of(prefs["zone"] ?: "Asia/Kolkata")

    val today
        get() = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()

    val demo
        get() = api.demo

    val active
        get() = controls.filterNot { it.hidden }

    val lamps
        get() =
            active.filter { it.kind == Kind.LAMP && (prefs["lamp:" + it.key]?.toBoolean() ?: demo) }

    val heaters
        get() = active.filter { it.heating }

    val metered
        get() = active.filter { it.metered }

    val failed
        get() = outcomes.keys.filter { failures.containsKey(it) }

    private fun issue(action: String, e: Throwable): String {
        Log.w("Abode", "$action failed (${e.javaClass.simpleName})")
        return when (e) {
            is TimeoutCancellationException ->
                "$action timed out. Check the device and refresh before retrying."
            is SecurityException ->
                "Permission denied. Allow access in Android Settings, then retry."
            is IOException -> "$action failed. Check storage and network access."
            is LinkageError ->
                "SDK component unavailable. Check the security AAR, signer and package."
            else ->
                e.message?.takeIf { it.contains(" · Tuya ") }
                    ?: "$action failed. Check configuration, access and connectivity."
        }
    }

    private fun launchTask(action: String, block: suspend () -> Unit) =
        viewModelScope.launch {
            try {
                block()
            } catch (e: TimeoutCancellationException) {
                message = issue(action, e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = issue(action, e)
            } catch (e: LinkageError) {
                message = issue(action, e)
            }
        }

    private var serial = 0L
    internal var pairing by mutableStateOf<PairSession?>(null)
        private set

    init {
        launchTask("Load session") {
            session
                .map { it.scope }
                .distinctUntilChanged()
                .collectLatest { scope ->
                    val previous = owner
                    if (pairing?.home != null && pairing?.home != scope) exitPairing()
                    owner = scope
                    pending.clear()
                    outcomes.clear()
                    lastGroup = emptySet()
                    failures.clear()
                    awaitingReport.clear()
                    loaded = false
                    history = emptyList()
                    prefs = emptyMap()
                    controls = emptyList()
                    rules = emptyList()
                    historyError = ""
                    sync?.cancel()
                    if (previous.isNotEmpty() && !demo) {
                        scheduleSync(app, false)
                        db.evict(previous)
                    }
                    if (scope.isEmpty()) return@collectLatest
                    val interrupted = saved.get<Boolean>("interrupted") == true
                    saved["interrupted"] = false
                    if (interrupted)
                        message =
                            "An operation was interrupted. Check your devices and reports. Nothing was replayed."
                    coroutineScope {
                        launch {
                            db.history(scope).collect {
                                history = it.filter { b -> b.zone == zone.id }
                            }
                        }
                        launch { db.rules(scope).collect { rules = it.map(Owned::rule) } }
                        combine(session, app.settings.data) { s, settings ->
                                val values =
                                    settings
                                        .asMap()
                                        .filterKeys { it.name.startsWith("$scope:") }
                                        .mapKeys { it.key.name.removePrefix("$scope:") }
                                        .mapValues { it.value.toString() }
                                s to values
                            }
                            .collect { (s, values) ->
                                if (s.scope != scope) return@collect
                                val first = !loaded
                                val changed = values["zone"] != prefs["zone"]
                                prefs = values
                                controls = decorate(s.controls, prefs)
                                reconcileReports(session.value)
                                loaded = true
                                if (first && !demo) scheduleSync(app, true)
                                monitor(app, controls, prefs, now)
                                if (first && demo && !defaultRules && "seed" !in values) {
                                    defaultRules = true
                                    db.save(api.initialRules.map { it.record(scope) })
                                    set("seed", "true")
                                }
                                if (first || changed) {
                                    if (changed) history = emptyList()
                                    loadEnergy()
                                }
                            }
                    }
                }
        }
        if (demo) run("Load demo") { api.start() }
        else
            launchTask("Resume account") {
                if (
                    app.settings.data.first()[booleanPreferencesKey("tuyaConsentV1")] == true &&
                        session.value.stage == "Consent"
                ) {
                    run("Resume session") { api.start() }
                }
            }
        launchTask("Update time") {
            while (isActiveScope()) {
                delay(15000)
                val prior = today
                now = System.currentTimeMillis()
                if (foreground) checkDevices()
                if (loaded && (today != prior || energyDue())) loadEnergy()
                if (loaded) monitor(app, controls, prefs, now)
            }
        }
    }

    private suspend fun isActiveScope() = currentCoroutineContext().isActive

    fun run(label: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = ""
        job =
            launchTask(label) {
                try {
                    block()
                } finally {
                    busy = false
                }
            }
    }

    fun consent() =
        run("Initialise SmartLife") {
            app.settings.edit { it[booleanPreferencesKey("tuyaConsentV1")] = true }
            api.start()
        }

    internal fun enterPairing(): PairSession {
        exitPairing()
        return PairSession(api, viewModelScope, session.value.scope, ++serial).also { pairing = it }
    }

    override fun onCleared() {
        exitPairing()
        super.onCleared()
    }

    fun exitPairing() {
        pairing?.exit()
        pairing = null
    }

    fun refresh() {
        if (!loaded || busy || pairing != null) return
        run("Refresh") {
            api.refresh()
            now = System.currentTimeMillis()
            loadEnergy()
        }
    }

    fun foreground(active: Boolean) {
        foreground = active
        if (active) now = System.currentTimeMillis()
    }

    /** Reports can be missed while Abode stays open, so confirm states with the cloud. */
    private fun checkDevices() {
        if (demo || !loaded || busy || pairing != null || pending.isNotEmpty()) return
        val clock = SystemClock.elapsedRealtime()
        val recent =
            clock - checkedAt < DEVICE_CHECK_MS ||
                now - session.value.refresh in 0 until DEVICE_CHECK_MS
        if (recent || check?.isActive == true) return
        checkedAt = clock
        check =
            viewModelScope.launch {
                try {
                    api.refresh()
                    now = System.currentTimeMillis()
                } catch (e: Exception) {
                    if (e is CancellationException && e !is TimeoutCancellationException) throw e
                    // The provider marks the inventory as failed, which Home already explains.
                    issue("Check devices", e)
                }
            }
    }

    private fun latestEnergyReport() = metered.maxOfOrNull { it.energyReportedAt } ?: 0L

    private fun energyDue(): Boolean {
        if (demo || !foreground || metered.isEmpty()) return false
        val elapsed = SystemClock.elapsedRealtime() - energyAt
        return elapsed > ENERGY_REFRESH_MS ||
            elapsed > ENERGY_MIN_GAP_MS && latestEnergyReport() > energyReport
    }

    fun loadEnergy() {
        val scope = owner
        energyAt = SystemClock.elapsedRealtime()
        energyReport = latestEnergyReport()
        sync?.cancel()
        sync =
            launchTask("Energy") {
                historyError = ""
                try {
                    val rows = api.history(zone, today)
                    if (scope == owner && rows.isNotEmpty()) db.store(rows)
                    if (!demo && rows.none { it.value != null })
                        historyError =
                            "No daily readings yet. A plug must measure energy and have used some."
                } catch (e: Exception) {
                    if (e is CancellationException && e !is TimeoutCancellationException) throw e
                    historyError =
                        "Could not load energy history. Earlier readings may be out of date."
                    issue("Load statistics", e)
                }
            }
    }

    fun set(key: String, value: String?) = change(mapOf(key to value))

    fun change(entries: Map<String, String?>) {
        val scope = owner
        if (scope.isEmpty()) return
        launchTask("Save preferences") {
            app.settings.edit { values ->
                entries.forEach { (key, value) ->
                    val k = stringPreferencesKey("$scope:$key")
                    if (value == null) values.remove(k) else values[k] = value
                }
            }
        }
    }

    fun move(c: Control, by: Int) {
        val all = controls.toMutableList()
        val group =
            all.filter { it.kind == c.kind && (it.kind != Kind.BOARD || it.device == c.device) }
        val next = group.getOrNull(group.indexOf(c) + by) ?: return
        java.util.Collections.swap(all, all.indexOf(c), all.indexOf(next))
        change(all.mapIndexed { i, item -> "order:" + item.key to i.toString() }.toMap())
    }

    private fun reconcileReports(s: Session) {
        if (s.scope != owner || awaitingReport.isEmpty()) return
        val entries = awaitingReport.iterator()
        while (entries.hasNext()) {
            val (key, op) = entries.next()
            val control = s.controls.firstOrNull { it.key == key }
            if (
                key !in outcomes || control == null || System.currentTimeMillis() - op.sent > 60000L
            ) {
                entries.remove()
            } else if (op.confirmed(control)) {
                now = System.currentTimeMillis()
                failures.remove(key)
                outcomes[key] = "Reported"
                entries.remove()
            }
        }
    }

    // Timing only. Never log names, identifiers or commanded values.
    private fun logOutcome(op: Operation, c: Control?) {
        val elapsed = System.currentTimeMillis() - op.sent
        if (c != null && op.confirmed(c)) {
            Log.i("Abode", "Command confirmed by report in $elapsed ms")
            return
        }
        val evidence =
            op.target.map { (id, value) ->
                val r = c?.reports?.get(id)
                if (r == null) "no report"
                else
                    "${r.source}, matching ${r.value == value}, new ${r != op.baseline[id]}, " +
                        "stamped ${r.at - op.sent} ms from dispatch"
            }
        Log.w("Abode", "Command unconfirmed after $elapsed ms ($evidence)")
    }

    fun send(c: Control, value: IntentValue) = send(c, value) { api.publish(c, it) }

    private fun send(
        c: Control,
        value: IntentValue,
        publish: suspend (Map<String, Any>) -> Unit,
    ) {
        val scope = owner
        if (c.key in pending || c !in controls || scope.isBlank() || session.value.scope != scope)
            return
        val key = c.key
        awaitingReport.remove(key)
        fun reject(reason: String) {
            failures[key] = value
            outcomes[key] = reason
        }
        if (!c.online) return reject("Offline · unconfirmed")
        if (
            value.seconds != null &&
                value.seconds > 0 &&
                c.current != true
        )
            return reject("Countdown requires a recent ON report")
        val target =
            try {
                c.encode(value)
            } catch (e: IllegalArgumentException) {
                issue("Validate command", e)
                return reject("Unsupported setting")
            }
        failures.remove(key)
        outcomes.remove(key)
        val op =
            Operation(
                target,
                System.currentTimeMillis(),
                baseline = c.reports.filterKeys { it in target },
            )
        pending[key] = op
        saved["interrupted"] = true
        launchTask("Command") {
            fun current() =
                scope == owner && session.value.scope == scope && pending[key]?.id == op.id
            fun confirmed(s: Session) = s.controls.any { it.key == key && op.confirmed(it) }
            var error: String? = null
            try {
                withTimeoutOrNull(commandTimeoutMs) {
                    // A DP report can arrive before the publish callback, or without one.
                    val publisher =
                        launch(start = CoroutineStart.UNDISPATCHED) { publish(target) }
                    try {
                        session.first { s ->
                            s.scope != scope ||
                                s.controls.none { it.key == key && it.online } ||
                                confirmed(s)
                        }
                    } finally {
                        publisher.cancel()
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                if (current()) error = issue("Command", e)
            } finally {
                if (current()) {
                    logOutcome(op, session.value.controls.find { it.key == key })
                    if (confirmed(session.value)) outcomes[key] = "Reported"
                    else {
                        awaitingReport[key] = op
                        reject(error ?: "Unconfirmed · refresh and check")
                    }
                    pending.remove(key)
                    now = System.currentTimeMillis()
                    saved["interrupted"] = pending.isNotEmpty()
                }
            }
            // A slow home refresh must never extend the command deadline or resend the request.
            if (awaitingReport[key]?.id == op.id && owner == scope && session.value.scope == scope)
                refresh()
        }
    }

    /**
     * Switch one panel's channels with a single command. Channels already in the requested state are
     * left out, because an unchanged switch may not report again and would look unconfirmed.
     */
    fun board(channels: List<Control>, on: Boolean) {
        if (channels.any { it.key in pending }) return
        val value = IntentValue(on)
        val changing =
            channels.filter { it.current != on && it.schema[it.relay]?.writable == true }
        val first = changing.firstOrNull() ?: return
        require(changing.all { it.device == first.device })
        lastGroup = changing.map { it.key }.toSet()
        val combined = changing.flatMap { it.encode(value).toList() }.toMap()
        val request =
            viewModelScope.async(start = CoroutineStart.LAZY) { api.publish(first, combined) }
        changing.forEach { c -> send(c, value) { request.await() } }
    }

    fun group(list: List<Control>, value: IntentValue) {
        lastGroup = list.map { it.key }.toSet()
        list.forEach { send(it, value) }
    }

    fun retry(only: Set<String>? = null) {
        failed
            .filter { only == null || it in only }
            .forEach { k -> active.find { it.key == k }?.let { send(it, failures.getValue(k)) } }
    }

    fun scene(map: Map<String, IntentValue>) {
        lastGroup = map.keys.toSet()
        map.forEach { (key, v) ->
            val c = controls.find { it.key == key }
            if (c == null || c.hidden && c !in lamps || c.heating && v.power == true)
                outcomes[key] = "Unavailable or excluded"
            else send(c, v)
        }
    }

    fun saveRules(list: List<Rule>) =
        run("Save automation") {
            ruleSaveCompleted = false
            val scope = owner
            val completed = mutableListOf<Owned>()
            try {
                for (rule in list) {
                    check(scope == owner)
                    val c = controls.single { it.key == rule.key }
                    val saved = api.save(rule, c, zone)
                    completed += saved.record(scope)
                }
            } finally {
                if (completed.isNotEmpty()) db.save(completed)
                if (completed.size != list.size)
                    session.update {
                        it.copy(
                            message =
                                "Setup incomplete. Review cloud rules and repair missing items."
                        )
                    }
            }
            ruleSaveCompleted = true
            message =
                if (demo) "Demo schedule saved. No background execution."
                else "Cloud settings saved. Verify execution on the device."
        }

    fun delete(r: Rule) =
        run("Delete rule") {
            val record = r.record(owner)
            api.delete(r)
            db.delete(record)
        }

    fun export(uri: Uri, keys: List<String>? = null, days: List<String>? = null) {
        val content =
            csv(
                history.filter {
                    (keys == null || it.device in keys) && (days == null || it.day in days)
                },
                controls,
            )
        run("Export") {
            withContext(Dispatchers.IO) {
                requireNotNull(app.contentResolver.openOutputStream(uri, "wt"))
                    .bufferedWriter()
                    .use { it.write(content) }
            }
            message = "CSV saved"
        }
    }

    fun dismiss() {
        message = ""
        session.update { it.copy(message = "") }
    }
}
