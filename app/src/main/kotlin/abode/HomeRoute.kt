// Map the active home snapshot into presentation-only controls and dispatch by stable keys.
package abode

import abode.app.R.drawable as D
import abode.home.*
import abode.home.Control as Tile
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun Control.route(scope: String) = "$scope/$key"

private fun String.lampKey() = "$this/group/flower/lights"

private fun roomIcon(name: String) =
    when {
        name.contains("kitchen", true) -> D.abode_ui_cooking_pot
        name.contains("bed", true) -> D.abode_ui_bed_double
        name.contains("living", true) -> D.abode_ui_sofa
        else -> D.abode_ui_house
    }

internal fun chartSamples(input: List<Float?>): List<Float?> {
    if (input.isEmpty()) return emptyList()
    val n = minOf(input.size, 41)
    val bars =
        List(n) { i ->
            val values = input.subList(i * input.size / n, (i + 1) * input.size / n)
            if (values.any { it == null || !it.isFinite() || it < 0f }) null
            else values.filterNotNull().average().toFloat()
        }
    val max = bars.filterNotNull().maxOrNull()?.takeIf { it > 0f } ?: return bars
    return bars.map { it?.div(max) }
}

internal fun mapHome(
    s: Session,
    controls: List<Control>,
    pending: Set<String>,
    lamps: List<Control>,
    prefs: Options,
    history: List<Bucket>,
    rules: List<Rule>,
    now: Long,
    today: LocalDate,
    demo: Boolean,
    demoBars: List<Float?>,
): HomeView {
    val filter = prefs["filter"].orEmpty()
    val all = controls.filter { filter.isEmpty() || it.room == filter }
    val shown = all.filterNot { it.hidden }
    val loads = shown.filter { it.heating }
    val keys = loads.map { it.key }
    fun relay(c: Control) =
        when {
            c.key in pending -> Relay.PENDING
            !c.online -> Relay.OFFLINE
            c.current(now) == true -> Relay.ON
            c.current(now) == false -> Relay.OFF
            else -> Relay.UNKNOWN
        }
    fun tile(c: Control, detail: String = "", icon: Int = D.abode_ui_plug) =
        Tile(
            c.route(s.scope),
            c.title,
            relay(c),
            detail,
            icon,
            c.schema[c.relay]?.writable == true,
            listOf(c.board, c.title).filter { it.isNotBlank() }.joinToString(" "),
        )
    val energy = history.coverage(keys, listOf(today))
    val power = total(loads.map { it.metric("cur_power", now) })
    val bars =
        if (demo && filter.isBlank() && loads.size == 3) demoBars
        else
            chartSamples(
                Range.MONTH.days(today).map { day ->
                    history.coverage(keys, listOf(day)).let {
                        if (it.complete) it.kWh?.toFloat() else null
                    }
                }
            )
    val grouped = lamps.filter { it in shown }
    val lampsView = buildList {
        if (grouped.isNotEmpty()) {
            val states = grouped.map { relay(it) }
            val state =
                when {
                    Relay.PENDING in states -> Relay.PENDING
                    Relay.ON in states -> Relay.ON
                    Relay.OFFLINE in states -> Relay.OFFLINE
                    Relay.UNKNOWN in states -> Relay.UNKNOWN
                    else -> Relay.OFF
                }
            val presets =
                if (grouped.size == 3 && grouped.size == lamps.size)
                    listOf(
                        Preset("Read", "Read", D.abode_ui_book_open),
                        Preset("Sunset", "Sunset", D.abode_ui_sunset),
                        Preset("Sleep", "Sleep", D.abode_ui_moon),
                    )
                else emptyList()
            val level = grouped.map { it.brightness }.distinct().singleOrNull()
            add(
                Lamp(
                    Tile(
                        s.scope.lampKey(),
                        "Flower Lamp",
                        state,
                        lampSummary(grouped, now),
                        writable = grouped.any { it.schema[it.relay]?.writable == true },
                    ),
                    level,
                    presets,
                )
            )
        }
        shown
            .filter { it.kind == Kind.LAMP && it !in grouped }
            .forEach { add(Lamp(tile(it, it.status(now)), it.brightness, emptyList())) }
    }
    val unknown = shown.count { it.current(now) == null }
    return HomeView(
        s.name,
        (if (demo) "Demo" else "Cloud") +
            " · " +
            shown.count { it.current(now) == true } +
            " controls on" +
            if (unknown == 0) "" else " · $unknown unknown",
        energy.kWh?.takeIf { energy.complete }?.display() ?: "—",
        if (!energy.complete) "Incomplete history"
        else if (power.complete) watts(power.kWh) + " now" else "Power unavailable",
        bars,
        loads.map { c ->
            val kwh = history.coverage(listOf(c.key), listOf(today)).kWh
            val line =
                if (c.discrepancy(now)) "Conflicting power report"
                else
                    watts(c.metric("cur_power", now)) +
                        " · " +
                        (kwh?.display()?.plus(" kWh") ?: "No history")
            tile(
                c,
                line,
                when {
                    c.title.contains("bath", true) -> D.abode_ui_shower_head
                    c.title.contains("heater", true) -> D.abode_ui_heater
                    else -> D.abode_ui_droplets
                },
            )
        },
        all.filter { it.kind == Kind.BOARD }
            .groupBy { it.device }
            .map { (id, channels) ->
                val name =
                    channels.first().board.ifBlank {
                        channels.first().room.ifBlank { "Switchboard" }
                    }
                Board(
                    "${s.scope}/$id",
                    name,
                    roomIcon(name),
                    channels.filterNot { it.hidden }.map { tile(it) },
                    name.contains("kitchen", true),
                )
            },
        all.count { it.hidden && it.kind == Kind.BOARD },
        shown
            .filter { it.kind in listOf(Kind.UNKNOWN, Kind.PLUG) && !it.heating && !it.balcony }
            .map { tile(it) },
        lampsView,
        shown
            .filter { it.balcony }
            .map { c ->
                fun routine(event: String): String {
                    val rule =
                        rules.find { it.key == c.key && it.event == event } ?: return "Set $event"
                    if (!rule.enabled) return "$event disabled"
                    return (if (rule.on) "On" else "Off") +
                        " at $event" +
                        if (rule.offset != 0) " (${rule.offset}m)" else ""
                }
                Balcony(
                    tile(
                        c,
                        c.status(now) +
                            if (rules.any { it.key == c.key && it.enabled }) " · Daily routine"
                            else "",
                    ),
                    routine("sunset"),
                    routine("sunrise"),
                )
            },
        prefs["view"] == "List",
    )
}

@Composable
fun Dashboard() {
    val m = vm
    val s = home
    val open = LocalOpen.current
    val p = LocalDesign.current
    val filter = m.prefs["filter"].orEmpty()
    val visible = m.active.filter { filter.isEmpty() || it.room == filter }
    val stale = s.refresh <= 0 || m.now - s.refresh > 300000
    val checked =
        if (s.refresh > 0)
            "Devices checked at " +
                Instant.ofEpochMilli(s.refresh)
                    .atZone(m.zone)
                    .format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))
                    .lowercase(Locale.ENGLISH)
        else ""
    val notices: @Composable () -> Unit = {
        Notices()
        if (filter.isNotEmpty()) Act("Clear room · $filter") { m.set("filter", null) }
        if (s.inventoryFailed || stale)
            Panel {
                Strong(
                    if (s.inventoryFailed) "Couldn’t refresh devices"
                    else "Device list needs a refresh"
                )
                if (checked.isNotEmpty()) Note(time(s.refresh, m.zone))
                Act("Refresh", enabled = !m.busy) { m.refresh() }
            }
    }
    if (s.controls.isEmpty() && (s.inventoryFailed || stale)) {
        Screen(
            if (s.inventoryFailed) "failed" else "loading",
            if (s.inventoryFailed) "Inventory error" else "Syncing home",
            back = { open("Settings", "") },
            left = {
                banner(
                    if (s.inventoryFailed) "Couldn’t refresh devices"
                    else if (m.busy) "Checking devices" else "Device list needs a refresh",
                    checked.ifBlank { "Device inventory has not been confirmed." },
                    "CloudOff",
                )
                button("Try again", "RefreshCw", !m.busy) { m.refresh() }
                link("Home settings", "Settings2", "Settings", open)
            },
        )
        return
    }
    if (
        s.controls.isNotEmpty() && visible.isEmpty() && filter.isBlank() && m.controls.isNotEmpty()
    ) {
        Screen(
            "hidden",
            "No visible devices",
            back = { open("Settings", "") },
            left = {
                banner(
                    "All devices hidden",
                    "Review visibility to put devices back on Home.",
                    "EyeOff",
                )
                button("Review visibility", "Eye") { open("Switches", "") }
            },
        )
        return
    }
    if (s.controls.isEmpty() && !s.inventoryFailed && !stale) {
        val rooms =
            s.rooms.map { (id, name) ->
                SetupRoom(
                    id.toString(),
                    name,
                    m.prefs["roomIcon:$id"]?.let(::glyphId) ?: roomIcon(name),
                )
            }
        AbodeFirstRun(
            SetupHome(s.name, rooms, checked + if (m.demo) " · Demo" else " · Tuya Cloud", m.busy),
            { a ->
                when (a) {
                    SetupAction.Add -> open("Add", "")
                    SetupAction.Settings -> open("Settings", "")
                    SetupAction.Refresh -> m.refresh()
                    SetupAction.CreateRoom -> open("Rooms", "new")
                    is SetupAction.Room -> open("Rooms", a.id)
                    SetupAction.Groups -> open("Groups", "")
                    SetupAction.Away -> open("Away", "")
                }
            },
            p = p,
            notices = notices,
        )
        return
    }
    val state =
        mapHome(
            s,
            m.controls,
            m.pending.keys,
            m.lamps,
            m.prefs,
            m.history,
            m.rules,
            m.now,
            m.today,
            m.demo,
            m.api.demoBars,
        )
    val targets = visible.associateBy { it.route(s.scope) }
    val group = m.lamps.filter { it in visible }
    AbodeHome(
        state,
        send = { action ->
            when (action) {
                HomeAction.Edit -> open("Settings", "")
                HomeAction.Away -> open("Away", "")
                HomeAction.Layout -> open("Switches", "")
                is HomeAction.BoardDetails ->
                    visible
                        .firstOrNull { "${s.scope}/${it.device}" == action.id }
                        ?.let { open("Device", it.key) }
                HomeAction.Refresh -> m.refresh()
                HomeAction.Energy -> open("Energy", "")
                HomeAction.Add -> open("Add", "")
                is HomeAction.Open ->
                    if (action.id == s.scope.lampKey()) open("Lamp", "")
                    else
                        targets[action.id]?.let {
                            open(if (it.kind == Kind.LAMP) "Lamp" else "Device", it.key)
                        }
                is HomeAction.Schedule -> targets[action.id]?.let { open("Schedule", it.key) }
                is HomeAction.Power ->
                    if (action.id == s.scope.lampKey())
                        m.group(group, IntentValue(action.desiredOn))
                    else
                        targets[action.id]?.let {
                            if (action.desiredOn && it.kind == Kind.PLUG) open("Confirm", it.key)
                            else m.send(it, IntentValue(action.desiredOn))
                        }
                is HomeAction.Level ->
                    if (action.id == s.scope.lampKey())
                        m.group(
                            group.filter { it.dim != null },
                            IntentValue(brightness = action.percent),
                        )
                    else
                        targets[action.id]?.let {
                            m.send(it, IntentValue(brightness = action.percent))
                        }
                is HomeAction.Scene ->
                    if (action.id == s.scope.lampKey())
                        m.scene(
                            m.lampPreset(action.presetId).filterKeys { id ->
                                group.any { it.key == id }
                            }
                        )
            }
        },
        palette = p,
    ) {
        notices()
        if (visible.isEmpty() && s.controls.isNotEmpty())
            Panel {
                Strong(
                    if (filter.isBlank()) "All devices hidden"
                    else "No visible devices in this room"
                )
                Act("Show devices") { open("Switches", "") }
            }
    }
}
