// Lamp controls and colour drafts with per-member capability checks.
package abode

import abode.home.UiPart
import android.graphics.Color
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.toArgb
import kotlin.math.roundToInt

private fun hsv(hex: String): FloatArray? =
    hex(hex)?.let { color -> FloatArray(3).also { Color.colorToHSV(color.toArgb(), it) } }

private fun rgb(h: Int, s: Int) =
    "#%06X".format(Color.HSVToColor(floatArrayOf(h.toFloat(), s / 100f, 1f)) and 0xffffff)

/** The reported brightness for the preview. A bulb that is not on gives no light. */
private fun Control.glow() =
    if (current != true) "@0" else brightness?.let { "@$it" }.orEmpty()

private fun Control.lightColour() =
    when {
        current != true -> "#526063"
        colourMode && hsv != null ->
            rgb(hsv!!.take(4).toInt(16), hsv!!.substring(4, 8).toInt(16) / 10)
        else ->
            when (white?.let { d -> number(d)?.let { d.percent(it) } } ?: 50) {
                in 0..33 -> "#FFCE85"
                in 34..65 -> "#FFF0CE"
                else -> "#B9E6FF"
            }
    }

@Composable
internal fun LampPages(single: Control?) {
    val m = vm
    val open = LocalOpen.current
    val leave = LocalBack.current
    val lamps = single?.let { listOf(it) } ?: m.lamps
    var key by rememberSaveable { mutableStateOf("") }
    val items = lamps.filter { key.isEmpty() || it.key == key }
    if (items.isEmpty()) {
        Unavailable()
        return
    }
    val colours = items.filter { it.rgb != null }
    val white = items.filter { it.white != null }
    val dim = items.filter { it.dim != null || it.colourMode && it.rgb != null }
    val busy = items.any { it.key in m.pending }
    val powered = items.any { it.current == true }
    var page by
        rememberSaveable(key) {
            mutableStateOf(if (items.all { it.colourMode }) "colour" else "lamp")
        }
    val back: () -> Unit = {
        when (page) {
            "mixed",
            "hex" -> page = "colour"
            else -> leave()
        }
    }
    val report = colours.firstOrNull()?.hsv
    var hue by rememberSaveable(key) { mutableIntStateOf(report?.take(4)?.toInt(16) ?: 32) }
    var saturation by
        rememberSaveable(key) {
            mutableIntStateOf(report?.substring(4, 8)?.toInt(16)?.div(10) ?: 80)
        }
    var custom by rememberSaveable(key) { mutableStateOf("") }
    var selected by rememberSaveable(key) { mutableStateOf(colours.map { it.key }) }
    val favorites = m.prefs["favorites"].orEmpty().split(",").filter { hex(it) != null }
    fun apply(h: Int, s: Int) {
        hue = h
        saturation = s
        if (colours.size != items.size) page = "mixed"
        else m.group(colours, IntentValue(hue = h, saturation = s))
    }
    fun choose(v: String) {
        hsv(v)?.let { apply(it[0].roundToInt(), (it[1] * 100).roundToInt()) }
    }
    fun Parts.swatches(values: List<String>, temperature: Boolean) {
        val action = if (temperature) "white" else "colour"
        values.forEachIndexed { i, code ->
            events["$action:$code"] = {
                if (temperature)
                    m.group(white, IntentValue(temperature = i * 100 / (values.size - 1)))
                else choose(code)
            }
        }
        part(
            UiPart(
                "swatches",
                tone = values.joinToString(","),
                action = action,
                value = rgb(hue, saturation),
                enabled = !busy,
            )
        )
    }
    when (page) {
        "mixed" ->
            Screen(
                page,
                "Apply colour",
                back = back,
                left = {
                    banner(
                        "${colours.size} of ${items.size} support colour",
                        "Choose compatible bulbs. Other bulbs will stay unchanged.",
                        "Palette",
                        "gold",
                    )
                    panel {
                        items.forEach { d ->
                            val look = m.prefs.look(d)
                            if (d in colours)
                                choice(
                                    d.title,
                                    icon = look.icon,
                                    tone = look.tone,
                                    on = d.key in selected,
                                ) {
                                    selected =
                                        if (d.key in selected) selected - d.key
                                        else selected + d.key
                                }
                            else row(d.title, "Colour unavailable", look.icon, look.tone)
                        }
                    }
                },
                right = {
                    val targets = colours.filter { it.key in selected }
                    button(
                        "Apply to ${targets.size} bulbs",
                        "Check",
                        !busy && targets.isNotEmpty(),
                    ) {
                        m.group(targets, IntentValue(hue = hue, saturation = saturation))
                        page = "colour"
                    }
                    soft("Cancel", run = back)
                },
            )
        "hex" ->
            Screen(
                page,
                "Custom colour",
                back = back,
                left = {
                    spectrum(if (hex(custom) == null) rgb(hue, saturation) else custom) {
                        custom = it
                    }
                    panel { field("HEX value", custom) { custom = it.take(7) } }
                },
                right = {
                    button("Apply colour", "Check", hex(custom) != null && !busy) {
                        page = "colour"
                        choose(custom)
                    }
                    soft("Save to favourites", "Heart", hex(custom) != null) {
                        m.set(
                            "favorites",
                            (favorites + custom.removePrefix("#"))
                                .distinct()
                                .takeLast(12)
                                .joinToString(","),
                        )
                        page = "colour"
                    }
                },
            )
        else ->
            Screen(
                page,
                single?.title ?: "Flower Lamp",
                "${lamps.size} bulbs",
                left = {
                    if (single == null)
                        options(
                            listOf("All") + lamps.map { it.title.removePrefix("Flower Lamp ") },
                            lamps.indexOfFirst { it.key == key } + 1,
                        ) {
                            key = lamps.getOrNull(it - 1)?.key.orEmpty()
                        }
                    part(
                        UiPart(
                            "lamp",
                            items.singleOrNull()?.title ?: "All bulbs",
                            lampSummary(items, m.now),
                            action = click { m.group(items, IntentValue(!powered)) },
                            tone = items.joinToString(",") { it.lightColour() + it.glow() },
                            value = if (powered) "1" else "0",
                            enabled = !busy && items.all { it.current != null },
                            busy = busy,
                        )
                    )
                    if (dim.isNotEmpty())
                        panel {
                            val value = dim.map { it.brightness }.distinct().singleOrNull()
                            slider(
                                if (value == null) "Brightness · mixed or unknown"
                                else "Brightness",
                                value ?: 1,
                                "%",
                                "Sun",
                                "brightness",
                                !busy,
                            ) {
                                m.group(dim, IntentValue(brightness = it))
                            }
                        }
                    if (colours.isNotEmpty())
                        options(listOf("White", "Colour"), if (page == "lamp") 0 else 1) {
                            page = if (it == 0) "lamp" else "colour"
                        }
                    if (page == "lamp" && white.isNotEmpty())
                        panel {
                            val level =
                                white
                                    .map { c ->
                                        c.white?.let { d -> c.number(d)?.let { d.percent(it) } }
                                    }
                                    .distinct()
                                    .singleOrNull()
                            slider(
                                if (level == null) "Warm to cool · mixed or unknown"
                                else "Warm to cool",
                                level ?: 0,
                                "%",
                                "Thermometer",
                                "white",
                                enabled = !busy,
                            ) {
                                m.group(white, IntentValue(temperature = it))
                            }
                            swatches(
                                listOf("#FFAE53", "#FFCE85", "#FFF0CE", "#E7F5FF", "#B9E6FF"),
                                true,
                            )
                        }
                    if (page == "colour" && colours.isNotEmpty())
                        panel {
                            spectrum(rgb(hue, saturation)) { if (!busy) choose(it) }
                            slider("Saturation", saturation, "%", "Droplets", enabled = !busy) {
                                apply(hue, it)
                            }
                            row("Custom colour", rgb(hue, saturation), "Pipette") { page = "hex" }
                        }
                },
                right = {
                    if (colours.isNotEmpty()) {
                        title("Favourites", "+ Save") { page = "hex" }
                        panel {
                            swatches(
                                (listOf(
                                        "FFCE85",
                                        "FFF0CE",
                                        "B9E6FF",
                                        "FF8277",
                                        "FF87CB",
                                        "B398FF",
                                    ) + favorites)
                                    .distinct()
                                    .map { "#$it" },
                                false,
                            )
                        }
                    }
                    if (single == null && m.lamps.size == 3) {
                        title("Whole lamp scenes")
                        group("split") {
                            listOf("Read", "Sunset", "Sleep").forEachIndexed { i, label ->
                                soft(label, listOf("BookOpen", "Sunset", "Moon")[i], !busy) {
                                    m.scene(m.lampPreset(label))
                                }
                            }
                        }
                    }
                    title("Bulbs", "Manage") { open("All", "") }
                    panel {
                        lamps.forEach { d ->
                            val look = m.prefs.look(d)
                            choice(
                                d.title.removePrefix("Flower Lamp "),
                                d.status(m.now),
                                look.icon,
                                look.tone,
                                d.current == true,
                                d.current != null && d.key !in m.pending,
                                "toggle",
                                d.key in m.pending,
                            ) {
                                m.send(d, IntentValue(d.current != true))
                            }
                        }
                    }
                    link(
                        "Schedules & routines",
                        "CalendarClock",
                        "Schedule",
                        open,
                        id = items.singleOrNull()?.key.orEmpty(),
                    )
                    if (single == null) iconRow("Group icon", m.prefs.groupLook(FLOWER), FLOWER, open)
                    else
                        link(
                            "Device settings",
                            "Settings2",
                            "DeviceSettings",
                            open,
                            id = single.key,
                        )
                    if (m.lastGroup.any { it in m.failed })
                        link("Group result", "CircleAlert", "Results", open)
                },
            )
    }
}
