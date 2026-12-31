// Foreground groups, room selection and editable snapshots keyed by stable control identities.
package abode

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import org.json.JSONObject

private fun targets(raw: String): Map<String, IntentValue> {
    val json = JSONObject(raw)
    return json.keys().asSequence().associateWith { json.getJSONObject(it).intent() }
}

@Composable
internal fun GroupPages() {
    val m = vm
    val s = home
    val open = LocalOpen.current
    val leave = LocalBack.current
    val available = m.active.filter { it.kind != Kind.UNKNOWN }
    val groups = m.prefs.filterKeys { it.startsWith("group:") }
    val scenes = m.prefs.filterKeys { it.startsWith("scene:") }
    val rooms = available.filter { it.room.isNotEmpty() }.groupBy { it.room }
    val empty = m.controls.isEmpty() && groups.isEmpty() && scenes.isEmpty()
    var showRooms by rememberSaveable { mutableStateOf(false) }
    var step by rememberSaveable { mutableStateOf("groups") }
    var name by rememberSaveable { mutableStateOf("") }
    var original by rememberSaveable { mutableStateOf("") }
    var ids by rememberSaveable { mutableStateOf(listOf<String>()) }
    var off by rememberSaveable { mutableStateOf(listOf<String>()) }
    var room by rememberSaveable { mutableStateOf("") }
    val editing = if (original.isBlank()) "newgroup" else "editgroup"
    val back: () -> Unit = {
        step =
            when (step) {
                "groups" -> {
                    leave()
                    "groups"
                }
                "delgroup" -> "editgroup"
                "delscene" -> "editscene"
                "grouproom" -> editing
                "newscene",
                "editscene" -> "sceneList"
                else -> "groups"
            }
    }
    val members = available.filter { it.key in ids }
    val presets = if (m.lamps.size == 3) listOf("Read", "Sunset", "Sleep") else emptyList()
    fun start(scene: Boolean, key: String = "") {
        original = key
        name = key.substringAfter(':')
        val saved = scenes[key]?.let(::targets).orEmpty()
        ids = if (scene) saved.keys.toList() else groups[key]?.split(",").orEmpty()
        off =
            available
                .filter { (saved[it.key]?.power ?: it.current) != true || it.heating }
                .map { it.key }
        step = (if (key.isEmpty()) "new" else "edit") + (if (scene) "scene" else "group")
    }
    fun Parts.membership() {
        title(if (step.endsWith("scene")) "Include in scene" else "Members")
        panel {
            available.forEach { d ->
                val look = m.prefs.look(d)
                choice(
                    d.title,
                    d.board.ifBlank { d.room },
                    look.icon,
                    look.tone,
                    on = d.key in ids,
                ) {
                    ids = if (d.key in ids) ids - d.key else ids + d.key
                }
            }
        }
        if (ids.size != members.size)
            note("Some members are hidden or missing. Saving excludes them.")
    }
    fun Parts.groupPower(
        label: String,
        target: String,
        items: List<Control>,
        visit: () -> Unit,
    ) {
        val look = m.prefs.groupLook(target)
        val on = items.any { it.current == true }
        if (
            items.isEmpty() ||
                items.any { it.key in m.pending || it.current == null } ||
                items.any { it.kind == Kind.PLUG }
        )
            row(label, "${items.size} visible members", look.icon, look.tone, run = visit)
        else
            dual(
                "power",
                label,
                if (items == m.lamps) lampSummary(items, m.now) else "${items.size} members",
                look.icon,
                on,
                visit,
                tone = look.tone,
            ) {
                m.group(items, IntentValue(!on))
            }
    }
    when (step) {
        "groups" ->
            if (empty)
                Screen(
                    "nogroups",
                    "Groups & scenes",
                    left = {
                        banner(
                            "Control lights together",
                            "Add lights to control them as a group and save your favourite settings as scenes.",
                            "Layers",
                            "sky",
                        )
                        button("Add device", "Plus") { open("Add", "") }
                    },
                    right = {
                        title("How it works")
                        panel {
                            row("Groups", "Control several lights at once", "LampFloor", "gold") {
                                step = "groupguide"
                            }
                            row(
                                "Scenes",
                                "Recall saved colours and brightness",
                                "Sunset",
                                "lilac",
                            ) {
                                step = "sceneguide"
                            }
                        }
                    },
                )
            else
                Screen(
                    step,
                    "Groups & scenes",
                    left = {
                        title("Groups", "New group") { start(false) }
                        panel {
                            if (m.lamps.isNotEmpty())
                                groupPower("Flower Lamp", FLOWER, m.lamps) { open("Lamp", "") }
                            groups.forEach { (key, value) ->
                                groupPower(
                                    key.substringAfter(':'),
                                    key,
                                    available.filter { it.key in value.split(",") },
                                ) {
                                    start(false, key)
                                    step = "group"
                                }
                            }
                        }
                        if (m.lamps.isNotEmpty())
                            link("Manage Flower Lamp", "SlidersHorizontal", "Lamp", open)
                        if (rooms.isNotEmpty()) {
                            title("Rooms", if (showRooms) "Hide" else "Show") {
                                showRooms = !showRooms
                            }
                            if (showRooms)
                                panel {
                                    rooms.forEach { (label, list) ->
                                        row(label, "${list.size} members", "House") {
                                            original = ""
                                            name = label
                                            ids = list.map { it.key }
                                            step = "group"
                                        }
                                    }
                                }
                        }
                    },
                    right = {
                        title("Scenes", "New scene") { start(true) }
                        panel {
                            presets.forEachIndexed { i, t ->
                                row(
                                    t,
                                    icon = listOf("BookOpen", "Sunset", "Moon")[i],
                                    value = "Play",
                                ) {
                                    m.scene(m.lampPreset(t))
                                }
                            }
                            scenes.forEach { (key, value) ->
                                row(
                                    key.substringAfter(':'),
                                    "${targets(value).size} devices",
                                    "Sparkles",
                                    value = "Play",
                                ) {
                                    m.scene(targets(value))
                                }
                            }
                        }
                        note("Tap a scene to apply it. Scenes run while Abode is open.")
                        row("Edit scenes", icon = "Pencil") { step = "sceneList" }
                        if (m.lastGroup.any { it in m.failed })
                            link("Group result", "Activity", "Results", open)
                    },
                )
        "groupguide",
        "sceneguide" -> {
            val group = step == "groupguide"
            Screen(
                step,
                if (group) "Groups" else "Scenes",
                back = back,
                left = {
                    hero(
                        if (group) "One tap" else "Set the mood",
                        if (group) "Control lights together"
                        else "Recall saved colours and brightness",
                        if (group) "Layers" else "Sunset",
                    )
                },
                right = {
                    note(
                        if (group)
                            "A device may belong to several groups. Each member reports its own status."
                        else
                            "App scenes run while Abode is open. Unattended routines need compatible cloud actions."
                    )
                    button("Add device", "Plus") { open("Add", "") }
                },
            )
        }
        "group" ->
            Screen(
                step,
                name,
                back = back,
                left = {
                    hero(
                        "${members.size} members",
                        "${members.count{it.current==true}} on",
                        if (original.isBlank()) "Layers" else m.prefs.groupLook(original).icon,
                    )
                    group("split") {
                        soft(
                            "All on",
                            "Power",
                            members.isNotEmpty() &&
                                members.none { it.heating || it.key in m.pending },
                        ) {
                            m.group(members, IntentValue(true))
                        }
                        soft(
                            "All off",
                            "PowerOff",
                            members.isNotEmpty() && members.none { it.key in m.pending },
                        ) {
                            m.group(members, IntentValue(false))
                        }
                    }
                    if (original.isNotBlank()) soft("Edit group", "Pencil") { step = "editgroup" }
                },
                right = {
                    title("Members")
                    panel {
                        members.forEach { c ->
                            power(c, m, c.status(m.now)) {
                                open("Device", c.key)
                            }
                        }
                    }
                    if (m.lastGroup.any { it in m.failed })
                        link("Group result", "Activity", "Results", open)
                },
            )
        "grouproom" ->
            Screen(
                step,
                "Choose a room",
                back = back,
                left = {
                    panel {
                        s.rooms.values.forEach { label ->
                            choice(label, icon = "House", on = room == label) { room = label }
                        }
                    }
                },
                right = {
                    button("Use this room", "Check", room in rooms) {
                        ids = rooms[room].orEmpty().map { it.key }
                        back()
                    }
                },
            )
        "sceneList" ->
            Screen(
                step,
                "Manage scenes",
                back = back,
                left = {
                    panel {
                        presets.forEach { label ->
                            row(label, "Built-in · save a copy", "Sparkles") {
                                start(true)
                                ids = m.lamps.map { it.key }
                                name = "$label copy"
                                off =
                                    m.lampPreset(label)
                                        .filterValues { it.power == false }
                                        .keys
                                        .toList()
                            }
                        }
                        scenes.forEach { (key, raw) ->
                            row(key.substringAfter(':'), "${targets(raw).size} devices", "Pencil") {
                                start(true, key)
                            }
                        }
                    }
                },
                right = { button("New scene", "Plus") { start(true) } },
            )
        "delgroup",
        "delscene" -> {
            val type = step.removePrefix("del")
            ConfirmPage(
                step,
                "Delete $type?",
                "Remove $name from this home. Devices stay connected.",
                "Delete $type",
                back,
            ) {
                m.change(mapOf(original to null) + m.prefs.moveIcon(original, null))
                step = if (type == "scene") "sceneList" else "groups"
            }
        }
        else -> {
            val scene = step.endsWith("scene")
            val type = if (scene) "scene" else "group"
            val key = type + ":" + name.trim()
            val valid =
                name.isNotBlank() &&
                    members.isNotEmpty() &&
                    (key == original || key !in m.prefs) &&
                    (!scene ||
                        members.all { it.current != null && (!it.heating || it.key in off) })
            Screen(
                step,
                (if (original.isEmpty()) "New " else "Edit ") + type,
                back = back,
                left = {
                    panel {
                        field(if (scene) "Scene name" else "Group name", name) {
                            name = it.take(50)
                        }
                    }
                    if (!scene && original.isNotBlank())
                        panel {
                            iconRow("Group icon", m.prefs.groupLook(original), original, open)
                        }
                    membership()
                },
                right = {
                    if (scene) {
                        title("Target states")
                        panel {
                            members.forEach { d ->
                                val look = m.prefs.look(d)
                                choice(
                                    d.title,
                                    if (d.heating) "OFF only" else d.status(m.now),
                                    look.icon,
                                    look.tone,
                                    on = d.key !in off,
                                    enabled = !d.heating,
                                    kind = "toggle",
                                ) {
                                    off = if (d.key in off) off - d.key else off + d.key
                                }
                            }
                        }
                        note(
                            "Bulb colours and brightness are saved from current reports. Runs in Abode."
                        )
                    } else {
                        title("Grouping")
                        row("Use room members", room, "House") { step = "grouproom" }
                        note("A device can belong to more than one group.")
                    }
                    if (key != original && key in m.prefs) note("Choose another name.")
                    button("Save $type", "Check", valid) {
                        val value =
                            if (scene)
                                JSONObject()
                                    .apply {
                                        members.forEach {
                                            put(
                                                it.key,
                                                sceneValue(
                                                    it.snapshot().copy(power = it.key !in off)
                                                ),
                                            )
                                        }
                                    }
                                    .toString()
                            else members.joinToString(",") { it.key }
                        val entries = mutableMapOf<String, String?>(key to value)
                        if (original.isNotBlank() && original != key) {
                            entries[original] = null
                            if (!scene) entries += m.prefs.moveIcon(original, key)
                        }
                        m.change(entries)
                        back()
                    }
                    if (original.isNotBlank())
                        button("Delete $type", "Trash2", "danger") { step = "del$type" }
                },
            )
        }
    }
}
