// Map the active home snapshot into presentation-only controls and dispatch by stable keys.
package abode

import abode.app.R.drawable as D
import abode.home.*
import abode.home.Control as Tile
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import java.math.BigDecimal
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun Control.route(scope: String) = "$scope/$key"

private fun String.lampKey() = "$this/$FLOWER"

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
    zone: ZoneId,
    demo: Boolean,
    demoBars: List<Float?>,
): HomeView {
    val filter = prefs["filter"].orEmpty()
    val all = controls.filter { filter.isEmpty() || it.room == filter }
    val shown = all.filterNot { it.hidden }
    val loads = shown.filter { it.heating }
    val meters = shown.filter { it.metered }
    val keys = meters.map { it.key }
    fun relay(c: Control) =
        when {
            c.key in pending -> Relay.PENDING
            !c.online -> Relay.OFFLINE
            c.current == true -> Relay.ON
            c.current == false -> Relay.OFF
            else -> Relay.UNKNOWN
        }
    fun tile(c: Control, detail: String = "", warning: String = ""): Tile {
        val look = prefs.look(c)
        return Tile(
            c.route(s.scope),
            c.title,
            relay(c),
            detail,
            look.res,
            c.schema[c.relay]?.writable == true,
            listOf(c.board, c.title).filter { it.isNotBlank() }.joinToString(" "),
            c.current == true,
            look.tone,
            look.custom,
            warning,
        )
    }
    val midnight = today.atStartOfDay(zone).toInstant().toEpochMilli()
    fun used(c: Control) =
        history.coverage(listOf(c.key), listOf(today)).kWh
            ?: BigDecimal.ZERO.takeIf { c.unusedSince(midnight) }
    val energy = total(meters.map(::used))
    val bars =
        if (demo && filter.isBlank() && meters.size == 3) demoBars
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
            val look = prefs.groupLook(FLOWER)
            add(
                Lamp(
                    Tile(
                        s.scope.lampKey(),
                        "Flower Lamp",
                        state,
                        lampSummary(grouped, now),
                        look.res,
                        tone = look.tone,
                        writable = grouped.any { it.schema[it.relay]?.writable == true },
                        on = grouped.any { it.current == true },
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
    val unknown = shown.count { it.current == null }
    return HomeView(
        s.name,
        (if (demo) "Demo" else "Cloud") +
            " · " +
            shown.count { it.current == true } +
            " controls on" +
            if (unknown == 0) "" else " · $unknown unknown",
        energy.kWh?.display() ?: "—",
        powerLine(
            meters.map(::used),
            meters.map { it.metric("cur_power", now) },
        ),
        bars,
        loads.map { c ->
            tile(c, warning = if (c.discrepancy(now)) "Conflicting power report" else "")
        },
        all.filter { it.kind == Kind.BOARD }
            .groupBy { it.device }
            .map { (id, channels) ->
                val look = prefs.deviceLook(channels.first())
                val name =
                    channels.first().board.ifBlank {
                        channels.first().room.ifBlank { "Switchboard" }
                    }
                Board(
                    "${s.scope}/$id",
                    name,
                    look.res,
                    channels.filterNot { it.hidden }.map { tile(it) },
                    prefs["whole:$id"] == "true",
                    look.tone,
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
        meters.isNotEmpty(),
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
                    glyphId(m.prefs["roomIcon:$id"] ?: roomGlyph(name)),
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
            m.zone,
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
                is HomeAction.BoardPower ->
                    m.board(
                        visible.filter {
                            it.kind == Kind.BOARD && "${s.scope}/${it.device}" == action.id
                        },
                        action.desiredOn,
                    )
                HomeAction.Refresh -> m.refresh()
                HomeAction.Energy -> open("Energy", "")
                HomeAction.Add -> open("Add", "")
                is HomeAction.Open ->
                    if (action.id == s.scope.lampKey()) open("Lamp", "")
                    else
                        targets[action.id]?.let {
                            open(if (it.kind == Kind.LAMP) "Lamp" else "Device", it.key)
                        }
                is HomeAction.Icon -> targets[action.id]?.let { open("Icon", it.key) }
                is HomeAction.Schedule -> targets[action.id]?.let { open("Schedule", it.key) }
                is HomeAction.Power ->
                    if (action.id == s.scope.lampKey())
                        m.group(group, IntentValue(action.desiredOn))
                    else
                        targets[action.id]?.let { m.send(it, IntentValue(action.desiredOn)) }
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
