// Device, board and relay safety surfaces using only current provider reports.
package abode

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

@Composable
internal fun DevicePages(page: String, id: String, c: Control?) {
    val m = vm
    val s = home
    val open = LocalOpen.current
    val leave = LocalBack.current
    var step by rememberSaveable(id, page) { mutableStateOf(page) }
    val back: () -> Unit = {
        when (step) {
            page -> leave()
            "remove" -> step = "DeviceSettings"
            "removed" -> open("Home", "")
            else -> step = page
        }
    }
    if (step == "removed") {
        Screen(
            step,
            "Device removed",
            back = back,
            left = {
                banner(
                    "Device removed",
                    "Review schedules and groups that used this device.",
                    "CircleCheck",
                    "mint",
                )
            },
            right = { button("Back to Home", "House", run = back) },
        )
        return
    }
    if (c == null) {
        Unavailable()
        return
    }
    val status = c.status(m.now)
    val on = c.current
    val pending = id in m.pending
    val stamp = time(c.last?.at ?: 0, m.zone)
    val channels = m.active.filter { it.device == c.device }
    val board = c.kind == Kind.BOARD
    val available = c.schema[c.relay]?.writable == true && on != null && !pending
    val meter = c.spec("cur_power") != null || m.history.any { it.device == id }
    val label = c.board.ifBlank { c.title }
    val look = m.prefs.deviceLook(c)
    val problem =
        when {
            c.kind == Kind.UNKNOWN -> "unsupported"
            pending -> "pending"
            id in m.failed -> "unconfirmed"
            !c.online -> "offline"
            on == null -> "stale"
            c.discrepancy(m.now) -> "conflict"
            else -> null
        }
    var name by rememberSaveable(id) { mutableStateOf(c.title) }
    var rid by
        rememberSaveable(id) { mutableStateOf(s.rooms.entries.find { it.value == c.room }?.key) }
    var minutes by rememberSaveable(id) { mutableIntStateOf(30) }
    when {
        step == "remove" ->
            ConfirmPage(
                step,
                "Remove device?",
                "Remove $label and all its channels from this home. Pairing again may be required.",
                "Remove device",
                back,
            ) {
                m.run("Remove device") {
                    m.api.removeDevice(c)
                    step = "removed"
                }
            }
        step == "Recovery" -> {
            val state = problem ?: "current"
            val (heading, lead, detail) =
                when (state) {
                    "offline" ->
                        Triple(
                            "Offline",
                            "Connection lost",
                            "Check power and Wi-Fi. The last report may be out of date.",
                        )
                    "stale" ->
                        Triple(
                            "Stale report",
                            "Current state unknown",
                            "The device has not reported its switch state.",
                        )
                    "pending" ->
                        Triple(
                            "Command pending",
                            "Waiting for device",
                            "Abode is waiting for a relay report. Do not repeat the command.",
                        )
                    "unconfirmed" ->
                        Triple(
                            "Unconfirmed switch",
                            "No confirmation",
                            m.outcomes[id] ?: "Check the appliance before retrying.",
                        )
                    "conflict" ->
                        Triple(
                            "Conflicting readings",
                            "Check appliance",
                            "The relay report and power reading disagree. Check the appliance directly.",
                        )
                    "unsupported" ->
                        Triple(
                            "Unsupported device",
                            "Controls unavailable",
                            "This device has no supported switch in its schema.",
                        )
                    else -> Triple("Device report", "Report received", status)
                }
            Screen(
                state,
                heading,
                back = back,
                left = {
                    banner(lead, detail, if (state == "offline") "WifiOff" else "CircleAlert")
                    row(label, "$status · $stamp", look.icon, look.tone)
                    if (state in listOf("conflict", "unsupported"))
                        link("View diagnostics", "Activity", "Diagnostics", open)
                    else if (!pending)
                        button("Refresh report", "RefreshCw", !m.busy) { m.refresh() }
                    soft("Back", run = back)
                },
            )
        }
        step == "DeviceSettings" ->
            Screen(
                "deviceSettings",
                "Device settings",
                label,
                back = back,
                left = {
                    panel { field("Device name", name) { name = it.take(64) } }
                    title(if (board) "Icons" else "Appearance")
                    panel {
                        if (board) {
                            iconRow("Switchboard icon", look, c.device, open)
                            channels.forEach { iconRow(it.title, m.prefs.look(it), it.key, open) }
                        } else iconRow("Device icon", look, id, open)
                    }
                    title("Room")
                    panel {
                        s.rooms.forEach { (key, room) ->
                            choice(
                                room,
                                icon = m.prefs["roomIcon:$key"] ?: "House",
                                on = key == rid,
                            ) {
                                rid = key
                            }
                        }
                    }
                    if (s.rooms.isEmpty()) link("Add room", "Plus", "Rooms", open, id = "new")
                },
                right = {
                    button("Save changes", "Check", name.isNotBlank() && !m.busy) {
                        val selected = rid
                        m.run("Save device") {
                            if (selected != null && s.rooms[selected] != c.room)
                                m.api.assign(c, selected)
                            m.set("name:$id", name.trim())
                            back()
                        }
                    }
                    link(
                        "Connection details",
                        "Wifi",
                        "Details",
                        open,
                        if (c.online) "Online" else "Offline",
                        id = id,
                    )
                    button("Remove device", "Unplug", "danger", !m.busy && !pending) {
                        step = "remove"
                    }
                    title("Preferences")
                    panel {
                        fun preference(text: String, key: String, value: Boolean) =
                            choice(text, on = value, kind = "toggle") {
                                m.set("$key:$id", (!value).toString())
                            }
                        if (c.kind == Kind.LAMP)
                            preference("Include in Flower Lamp", "lamp", c in m.lamps)
                        if (c.kind == Kind.PLUG) {
                            choice("Include in heating summary", on = c.heating, kind = "toggle") {
                                m.change(
                                    mapOf(
                                        "heat:$id" to (!c.heating).toString(),
                                        "solar:$id" to "false",
                                    )
                                )
                            }
                            if (!c.heating) preference("Balcony lighting", "solar", c.balcony)
                        }
                        if (c.kind != Kind.UNKNOWN)
                            preference("Include in quick OFF", "quick", c.quick)
                    }
                },
            )
        step == "Details" ->
            Screen(
                if (board) "boardinfo" else "details",
                if (board) "Switchboard details" else "Connection details",
                label,
                left = {
                    val connection = if (c.online) "Online" else "Offline"
                    hero(
                        if (board) label else connection,
                        c.room,
                        "Wifi",
                        if (!c.online) "muted" else "",
                    )
                    panel {
                        row(
                            if (board) "Connection" else "Network",
                            if (m.demo) "Offline demo" else "Tuya · $connection",
                            "Network",
                        )
                        row("Last report", stamp, "Clock3")
                        if (c.product.isNotBlank()) row("Model", c.product, "Plug")
                        c.amps?.let { row("Rating", "$it A", "Zap") }
                    }
                },
                right = {
                    if (board) link("Manage channels", "ListOrdered", "Switches", open, id = id)
                    title("Support")
                    link("Connection help", "CircleHelp", "Help", open)
                    link("View diagnostics", "Activity", "Diagnostics", open)
                    soft("Refresh", "RefreshCw") { m.refresh() }
                },
            )
        step == "timer" || step == "autooff" -> {
            val dp = c.timer
            val auto = step == "autooff"
            val supported = dp != null && on == true && !pending
            val max = (dp?.max ?: 0) / 60
            Screen(
                step,
                if (auto) "Automatic shut-off" else "Countdown",
                label,
                back = back,
                left = {
                    if (auto)
                        banner(
                            "Limit run time",
                            "This plug can only use a one-time countdown when supported. A recurring shut-off is unavailable.",
                            "TimerOff",
                        )
                    else hero("$minutes min", label, "Timer")
                    panel {
                        slider(
                            if (auto) "After" else "Duration",
                            minutes,
                            " min",
                            "Timer",
                            "duration",
                            dp != null,
                        ) {
                            minutes = it
                        }
                    }
                    if (max > 120)
                        field(
                            "Minutes · up to $max",
                            if (minutes == 0) "" else minutes.toString(),
                            "number",
                        ) { v ->
                            minutes = v.filter(Char::isDigit).take(8).toIntOrNull() ?: 0
                        }
                    group("split") {
                        listOf(15, 30, 60).forEach { n ->
                            soft("$n min", enabled = n <= max) { minutes = n }
                        }
                    }
                    dp?.let { timer -> c.number(timer)?.let { note("Last timer report · $it s") } }
                },
                right = {
                    note(
                        when {
                            dp == null -> "No compatible seconds countdown reported."
                            on != true -> "A recent ON report is required."
                            else ->
                                "Device timer · A countdown may change the relay at expiry. Verify behaviour after power loss."
                        }
                    )
                    button(
                        "Start countdown",
                        "Timer",
                        supported &&
                            minutes in 1..max &&
                            dp != null &&
                            minutes * 60 >= dp.min &&
                            (minutes * 60 - dp.min) % dp.step == 0,
                    ) {
                        m.send(c, IntentValue(seconds = minutes * 60))
                    }
                    if (dp?.min == 0)
                        soft("Cancel countdown", enabled = !pending) {
                            m.send(c, IntentValue(seconds = 0))
                        }
                },
            )
        }
        board ->
            Screen(
                "board",
                label,
                c.room,
                left = {
                    title("Switches")
                    if (channels.isNotEmpty()) board(channels, m, open)
                    group("split") {
                        listOf(true, false).forEach { v ->
                            soft(
                                if (v) "All on" else "All off",
                                "Power",
                                channels.isNotEmpty() && channels.none { it.key in m.pending },
                            ) {
                                m.board(channels, v)
                            }
                        }
                    }
                    note("Only visible channels are included.")
                },
                right = {
                    title("Manage")
                    panel {
                        val whole = m.prefs["whole:" + c.device] == "true"
                        choice(
                            "Control as one switch",
                            "Show one on/off button on Home",
                            "Power",
                            on = whole,
                            kind = "toggle",
                        ) {
                            m.set("whole:" + c.device, (!whole).toString())
                        }
                        link("Names & visibility", "ListOrdered", "Switches", open, id = id)
                        link(
                            "Schedules",
                            "CalendarClock",
                            "Schedule",
                            open,
                            "Time, sunrise or sunset",
                            "lilac",
                            id,
                        )
                        link(
                            "Connection details",
                            "Wifi",
                            "Details",
                            open,
                            if (c.online) "Online" else "Offline",
                            id = id,
                        )
                        link(
                            "Device settings",
                            "Settings2",
                            "DeviceSettings",
                            open,
                            c.room,
                            "sky",
                            id,
                        )
                    }
                },
            )
        else ->
            Screen(
                if (c.balcony) "balcony" else if (meter) "plug" else "small",
                label,
                c.room,
                left = {
                    hero(
                        status,
                        c.room,
                        look.icon,
                        if (on != true) "muted" else "",
                        available,
                        pending,
                    ) {
                        if (on != null) m.send(c, IntentValue(!on))
                    }
                    if (problem != null && !pending)
                        link(
                            "Check status",
                            "CircleAlert",
                            "Recovery",
                            open,
                            problem.replaceFirstChar { it.uppercase() },
                            "gold",
                            id,
                        )
                    if (meter)
                        group("split") {
                            stat(watts(c.metric("cur_power", m.now)), "Power now", "Zap", "gold")
                            stat(
                                (m.history.coverage(listOf(id), listOf(m.today)).kWh?.display()
                                    ?: "—") + " kWh",
                                "Today",
                                "ChartColumn",
                            )
                        }
                    note("Relay · $status · $stamp · ${c.last?.source?:"No report"}")
                    if (c.balcony) {
                        title("Daily schedule")
                        panel {
                            m.rules
                                .filter { it.key == id }
                                .forEach { r ->
                                    dual(
                                        "rule",
                                        r.event,
                                        if (r.on) "On" else "Off",
                                        "Sunset",
                                        r.enabled,
                                        { open("Schedule", id) },
                                    ) {
                                        m.saveRules(listOf(r.copy(enabled = !r.enabled)))
                                    }
                                }
                        }
                    }
                    if (meter) link("Energy history", "ChartSpline", "Energy", open, id = id)
                },
                right = {
                    title("Controls")
                    panel {
                        row(
                            "Countdown",
                            if (c.timer != null) "Set a switch-off timer" else "Unavailable",
                            "Timer",
                        ) {
                            step = "timer"
                        }
                        link(
                            "Schedules",
                            "CalendarClock",
                            "Schedule",
                            open,
                            "Time, sunrise or sunset",
                            "lilac",
                            id,
                        )
                        row("Automatic shut-off", "One-time timer only", "TimerOff", "gold") {
                            step = "autooff"
                        }
                        if (c.balcony) link("Home location", "MapPin", "Location", open)
                    }
                    title("Device")
                    panel {
                        link(
                            "Device settings",
                            "Settings2",
                            "DeviceSettings",
                            open,
                            c.room,
                            "sky",
                            id,
                        )
                        link(
                            "Connection details",
                            "Wifi",
                            "Details",
                            open,
                            if (c.online) "Online" else "Offline",
                            id = id,
                        )
                    }
                    note(
                        "A relay report cannot confirm physical isolation. Power draw can vary independently."
                    )
                },
            )
    }
}
