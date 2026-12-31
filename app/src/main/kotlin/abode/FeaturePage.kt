// Bind the native destination catalogue to the current home and stable control keys.
package abode

import abode.home.UiPart
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import java.time.ZoneId

@Composable
internal fun FeaturePage(page: String, id: String, c: Control?) {
    val m = vm
    val s = home
    val open = LocalOpen.current
    val back = LocalBack.current
    when (page) {
        "Settings" ->
            Screen(
                "settings",
                "Home settings",
                left = {
                    panel {
                        link(
                            "Device names, order & visibility",
                            "ListOrdered",
                            "Switches",
                            open,
                            tone = "lilac",
                        )
                        link("Groups & scenes", "Layers", "Groups", open, tone = "sky")
                        link("Automations", "CalendarClock", "Schedule", open, tone = "gold")
                        link("Energy & export", "Zap", "Energy", open)
                        link("Away check & alerts", "ShieldCheck", "Away", open, tone = "sky")
                        link("Appearance", "Palette", "Appearance", open, tone = "lilac")
                        link("Home screen widgets", "PanelsTopLeft", "Widgets", open, tone = "gold")
                    }
                },
                right = {
                    title("Home")
                    panel {
                        link(s.name, "House", "Manage", open, s.city)
                        link("Rooms", "DoorOpen", "Rooms", open, "${s.rooms.size} rooms", "gold")
                        link("Time zone", "Clock3", "Zone", open, m.zone.id)
                    }
                    title("Account")
                    panel {
                        link("Account & diagnostics", "UserRound", "Account", open, tone = "sky")
                        row(
                            "Refresh devices",
                            time(s.refresh, m.zone),
                            "RefreshCw",
                            enabled = !m.busy,
                        ) {
                            m.refresh()
                        }
                    }
                },
            )
        "Rooms" -> RoomPages(id)
        "Zone" -> {
            var zone by rememberSaveable { mutableStateOf(m.zone.id) }
            Screen(
                "timezone",
                "Time zone",
                left = {
                    panel {
                        listOf(
                                m.zone.id,
                                "Asia/Kolkata",
                                "Asia/Dubai",
                                "Europe/London",
                                "Asia/Singapore",
                            )
                            .distinct()
                            .forEach { choice(it, icon = "Globe", on = it == zone) { zone = it } }
                        field("IANA time zone", zone) { zone = it.trim() }
                    }
                },
                right = {
                    note("Review existing schedules after changing the home time zone.")
                    button("Save time zone", "Check", zone in ZoneId.getAvailableZoneIds()) {
                        m.set("zone", zone)
                        back()
                    }
                },
            )
        }
        "All",
        "Switches",
        "Channel" -> LayoutPages(page, id, c)
        "Device",
        "DeviceSettings",
        "Details",
        "Recovery" -> DevicePages(page, id, c)
        "Icon" -> IconPage(id)
        "Advanced" -> Screen("order", "Order & visibility", left = { native { EditControls() } })
        "Appearance",
        "Widgets" -> Personalise(page)
        "Away",
        "Choose",
        "Results",
        "Alerts",
        "Notifications",
        "Threshold" -> AwayPages(page, id)
        "Schedule" -> if (c == null && id.isNotEmpty() && id != "-") Unavailable() else RulePages(c)
        "Groups" -> GroupPages()
        "Lamp" -> if (c == null && id.isNotEmpty() && id != "-") Unavailable() else LampPages(c)
        "Energy" ->
            if (c == null && id.isNotEmpty() && id != "-" && id != "export") Unavailable()
            else EnergyPages(c, id == "export")
        else -> AccountPages(page)
    }
}

@Composable
internal fun RoomPages(id: String) {
    val m = vm
    val s = home
    val open = LocalOpen.current
    val leave = LocalBack.current
    val rid = id.toLongOrNull()
    val room = s.rooms[rid].orEmpty()
    val first =
        when {
            id == "new" -> "newroom"
            rid != null -> "room"
            else -> "rooms"
        }
    var step by rememberSaveable(id) { mutableStateOf(first) }
    val back: () -> Unit = {
        when (step) {
            "deleteroom" -> step = "editroom"
            first -> leave()
            else -> step = first
        }
    }
    var name by rememberSaveable(id) { mutableStateOf(room) }
    var icon by rememberSaveable(id) { mutableStateOf(m.prefs["roomIcon:$rid"] ?: "House") }
    val all = m.active.distinctBy { it.device }
    var showFilter by rememberSaveable(id) { mutableStateOf(false) }
    var moved by rememberSaveable(id) { mutableStateOf(listOf<String>()) }
    when (step) {
        "rooms" ->
            Screen(
                step,
                "Rooms",
                left = {
                    title(s.name)
                    panel {
                        s.rooms.forEach { (key, label) ->
                            row(label, icon = m.prefs["roomIcon:$key"] ?: "House", tone = "gold") {
                                open("Rooms", key.toString())
                            }
                        }
                    }
                    if (s.rooms.isEmpty()) note("Add a room to organise your devices.")
                },
                right = {
                    button("Add room", "Plus") { open("Rooms", "new") }
                    link("Manage home", "House", "Manage", open)
                    if (s.rooms.isNotEmpty()) {
                        row("Dashboard filter", m.prefs["filter"] ?: "All", "List") {
                            showFilter = !showFilter
                        }
                        if (showFilter)
                            panel {
                                (listOf("") + s.rooms.values).forEach { label ->
                                    choice(
                                        label.ifBlank { "All" },
                                        on = m.prefs["filter"].orEmpty() == label,
                                    ) {
                                        m.set("filter", label.ifEmpty { null })
                                    }
                                }
                            }
                    }
                },
            )
        "room" ->
            Screen(
                step,
                room.ifEmpty { "Room unavailable" },
                left = {
                    title("Devices", "Edit room") { step = "editroom" }
                    val items = m.active.filter { it.room == room }
                    if (items.isEmpty()) note("No visible devices in this room.")
                    panel {
                        items
                            .filter { it.kind != Kind.BOARD }
                            .forEach { c ->
                                power(c, m, c.status(m.now)) {
                                    open(if (c.kind == Kind.LAMP) "Lamp" else "Device", c.key)
                                }
                            }
                    }
                    items
                        .filter { it.kind == Kind.BOARD }
                        .groupBy { it.device }
                        .values
                        .forEach { board(it, m, open) }
                },
                right = {
                    row("Assign devices", icon = "ListPlus", enabled = room.isNotBlank()) {
                        step = "assign"
                    }
                    button("Add a device", "Plus") { open("Add", "") }
                },
            )
        "assign" ->
            Screen(
                step,
                "Assign devices",
                back = back,
                left = {
                    title(room)
                    panel {
                        all.forEach { c ->
                            val here = c.room == room
                            val look = m.prefs.deviceLook(c)
                            choice(
                                c.board.ifBlank { c.title },
                                c.room,
                                look.icon,
                                look.tone,
                                on = here || c.device in moved,
                                enabled = !here,
                            ) {
                                moved =
                                    if (c.device in moved) moved - c.device else moved + c.device
                            }
                        }
                    }
                },
                right = {
                    button("Done", "Check", !m.busy && rid != null) {
                        m.run("Assign devices") {
                            all.filter { it.device in moved && it.room != room }
                                .forEach { m.api.assign(it, requireNotNull(rid)) }
                            moved = emptyList()
                            back()
                        }
                    }
                    note("Moving a device keeps its schedules and scenes.")
                },
            )
        "deleteroom" ->
            ConfirmPage(
                step,
                "Remove room?",
                "Remove $room from this home. Review device assignments and schedules afterwards.",
                "Remove room",
                back,
            ) {
                m.run("Delete room") {
                    m.api.editRoom(requireNotNull(rid), null)
                    m.set("roomIcon:$rid", null)
                    if (m.prefs["filter"] == room) m.set("filter", null)
                    leave()
                }
            }
        else ->
            Screen(
                step,
                if (rid == null) "Add room" else "Edit room",
                back = back,
                left = {
                    panel { field("Room name", name) { name = it.take(64) } }
                    title("Room icon")
                    listOf(
                            "Kitchen" to "CookingPot",
                            "Living" to "Sofa",
                            "Bed" to "BedDouble",
                            "Bath" to "Bath",
                            "Study" to "BookOpen",
                            "Outside" to "Sun",
                        )
                        .chunked(3)
                        .forEach { line ->
                            group("split") {
                                line.forEach { (label, key) ->
                                    button(label, key, if (icon == key) "primary" else "soft") {
                                        icon = key
                                    }
                                }
                            }
                        }
                },
                right = {
                    val clean = name.trim()
                    button(
                        if (rid == null) "Create room" else "Save changes",
                        "Check",
                        !m.busy &&
                            clean.isNotEmpty() &&
                            s.rooms.none { it.key != rid && it.value == clean },
                    ) {
                        m.run("Save room") {
                            if (rid == null) m.api.room(clean)
                            else if (clean != room) m.api.editRoom(rid, clean)
                            val key =
                                rid
                                    ?: m.session.value.rooms.entries
                                        .singleOrNull { it.value == clean }
                                        ?.key
                            if (key != null) m.set("roomIcon:$key", icon)
                            if (rid != null && m.prefs["filter"] == room) m.set("filter", clean)
                            back()
                        }
                    }
                    if (rid != null)
                        button("Remove room", "Trash2", "danger") { step = "deleteroom" }
                },
            )
    }
}

@Composable
internal fun ConfirmPage(
    id: String,
    label: String,
    detail: String,
    action: String,
    back: () -> Unit,
    confirm: () -> Unit,
) {
    val m = vm
    Screen(
        id,
        label,
        back = back,
        left = {
            banner(label, detail, "TriangleAlert", "rose")
            button(
                action,
                "Trash2",
                "danger",
                !m.busy,
                confirm,
            )
            soft("Cancel", run = back)
        },
    )
}

internal fun Parts.board(items: List<Control>, m: HomeModel, open: (String, String) -> Unit) {
    val c = items.first()
    val look = m.prefs.deviceLook(c)
    val switches = Parts(events)
    items.forEach { item ->
        val on = item.current
        val busy = item.key in m.pending
        val own = m.prefs.look(item).takeIf { it.custom }
        switches.choice(
            item.title,
            if (on == null) item.status(m.now) else "",
            own?.icon.orEmpty(),
            own?.tone.orEmpty(),
            on = on == true,
            enabled = !busy && on != null && item.schema[item.relay]?.writable == true,
            kind = "switch",
            busy = busy,
        ) {
            m.send(item, IntentValue(on != true))
        }
    }
    part(
        UiPart(
            "board",
            c.board,
            "${items.count{it.current==true}} on",
            look.icon,
            click { open("Details", c.key) },
            look.tone,
            children = switches.items,
        )
    )
}

@Composable
private fun LayoutPages(page: String, id: String, c: Control?) {
    val m = vm
    val open = LocalOpen.current
    val back = LocalBack.current
    val groups = m.controls.filter { it.kind == Kind.BOARD }.groupBy { it.device }
    var board by rememberSaveable { mutableStateOf(c?.device ?: groups.keys.firstOrNull()) }
    val names = groups.values.map { it.first().board }
    val items = groups[board].orEmpty()
    val views = listOf("Grid", "List")
    when (page) {
        "All" ->
            Screen(
                "allDevices",
                "All devices",
                left = {
                    title("Plugs")
                    panel {
                        m.controls
                            .filter { it.kind == Kind.PLUG || it.kind == Kind.UNKNOWN }
                            .forEach { d ->
                                val look = m.prefs.look(d)
                                link(
                                    d.title,
                                    look.icon,
                                    "Device",
                                    open,
                                    if (d.hidden) "Hidden" else d.room,
                                    look.tone,
                                    d.key,
                                )
                            }
                    }
                },
                right = {
                    title("Lighting & switches")
                    panel {
                        m.controls
                            .filter { it.kind == Kind.LAMP || it.kind == Kind.BOARD }
                            .distinctBy { it.device }
                            .forEach { d ->
                                val look = m.prefs.deviceLook(d)
                                link(
                                    d.board.ifBlank { d.title },
                                    look.icon,
                                    if (d.kind == Kind.LAMP) "Lamp" else "Device",
                                    open,
                                    d.room,
                                    look.tone,
                                    d.key,
                                )
                            }
                    }
                    button("Add device", "Plus") { open("Add", "") }
                },
            )
        "Channel" ->
            if (c != null) {
                var name by rememberSaveable(id) { mutableStateOf(c.title) }
                var visible by rememberSaveable(id) { mutableStateOf(!c.hidden) }
                Screen(
                    "channel",
                    "Edit switch",
                    left = {
                        title(c.board)
                        panel {
                            field("Switch name", name) { name = it.take(64) }
                            choice("Show on Home", on = visible, kind = "toggle") {
                                visible = !visible
                            }
                        }
                        panel { iconRow("Switch icon", m.prefs.look(c), c.key, open) }
                        title("Position")
                        group("split") {
                            soft("Move up", "ArrowUp", items.indexOf(c) > 0) { m.move(c, -1) }
                            soft("Move down", "ArrowDown", items.indexOf(c) < items.lastIndex) {
                                m.move(c, 1)
                            }
                        }
                    },
                    right = {
                        note(
                            "Hiding a switch excludes it from new group actions. Review existing rules separately."
                        )
                        button("Save switch", "Check", name.isNotBlank()) {
                            m.change(
                                mapOf(
                                    "name:$id" to name.trim(),
                                    "hide:$id" to (!visible).toString(),
                                )
                            )
                            back()
                        }
                    },
                )
            } else Unavailable()
        else ->
            Screen(
                "edit",
                "Edit dashboard",
                left = {
                    title("Switchboards")
                    if (names.isNotEmpty())
                        options(names, groups.keys.indexOf(board)) {
                            board = groups.keys.elementAt(it)
                        }
                    panel {
                        items.forEach { d ->
                            dual(
                                "visibility",
                                d.title,
                                "",
                                if (d.hidden) "EyeOff" else "Eye",
                                !d.hidden,
                                { open("Channel", d.key) },
                            ) {
                                m.set("hide:" + d.key, (!d.hidden).toString())
                            }
                        }
                    }
                    note("Tap a name to rename or move it. Hidden switches still work on the wall.")
                    link("Order & visibility", "ListOrdered", "Advanced", open)
                },
                right = {
                    title("Home layout")
                    options(views, views.indexOf(m.prefs["view"] ?: "Grid")) {
                        m.set("view", views[it])
                    }
                    link("Device names & rooms", "House", "All", open)
                    link("Appearance", "Palette", "Appearance", open)
                    button("Done", "Check", run = back)
                },
            )
    }
}

@Composable
internal fun Unavailable() {
    val m = vm
    Screen(
        "unsupported",
        "Device unavailable",
        left = {
            banner("Controls unavailable", "Refresh this home to check inventory.")
            button("Refresh", "RefreshCw") { m.refresh() }
        },
    )
}
