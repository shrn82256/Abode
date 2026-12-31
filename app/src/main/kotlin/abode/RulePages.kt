// Schedule list, native clock picker, scoped rule edits and provider-confirmed deletion.
package abode

import abode.home.UiPart
import android.app.TimePickerDialog
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import java.time.*
import java.time.format.DateTimeFormatter
import kotlin.math.abs

@Composable
internal fun RulePages(initial: Control?) {
    val m = vm
    val s = home
    val ctx = LocalContext.current
    val open = LocalOpen.current
    val leave = LocalBack.current
    val devices = m.active.filter { it.kind != Kind.UNKNOWN }
    val rules = m.rules.filter { initial == null || it.key == initial.key }
    val solar = listOf("sunset", "sunrise")
    var target by rememberSaveable {
        mutableStateOf((initial ?: devices.find { it.balcony } ?: devices.firstOrNull())?.key)
    }
    val c = devices.find { it.key == target }
    var page by rememberSaveable { mutableStateOf("routines") }
    var original by rememberSaveable { mutableStateOf("") }
    var event by rememberSaveable { mutableStateOf("sunset") }
    var on by rememberSaveable { mutableStateOf(false) }
    var before by rememberSaveable { mutableStateOf(false) }
    var delta by rememberSaveable { mutableIntStateOf(0) }
    var days by rememberSaveable { mutableStateOf("1111111") }
    var saving by rememberSaveable { mutableStateOf(false) }
    val editing = if (original.isEmpty()) "newrule" else "rule"
    val existing = rules.find { it.key == target && it.event == original }
    val canStart = c != null && !c.heating
    val back: () -> Unit = {
        when (page) {
            "routines" -> leave()
            "target",
            "delrule",
            "ruleerror" -> page = editing
            else -> page = "routines"
        }
    }
    fun edit(r: Rule?) {
        original = r?.event.orEmpty()
        target = r?.key ?: initial?.key ?: target
        event = r?.event ?: if (c?.heating == true) "18:00" else "sunset"
        on = r?.on ?: false
        before = (r?.offset ?: 0) < 0
        delta = abs(r?.offset ?: 0)
        days = r?.days ?: "1111111"
        page = if (r == null) "newrule" else "rule"
    }
    LaunchedEffect(saving, m.busy) {
        if (saving && !m.busy) {
            saving = false
            page = if (m.ruleSaveCompleted) "routines" else "ruleerror"
        }
    }
    when (page) {
        "routines" ->
            Screen(
                page,
                "Automations",
                initial?.title.orEmpty(),
                left = {
                    hero(
                        "${rules.count{it.enabled}} active",
                        if (m.demo) "Demo rules · No background execution"
                        else "Tuya cloud · ${m.zone.id}",
                        "CalendarClock",
                    )
                    title("Schedules", if (devices.isEmpty()) "" else "+ New") { edit(null) }
                    if (rules.isEmpty()) note("No schedules yet.")
                    panel {
                        rules
                            .sortedBy { if (it.event == "sunset") 0 else 1 }
                            .forEach { r ->
                                val device = m.controls.find { it.key == r.key }
                                val label = r.event.replaceFirstChar { it.uppercase() }
                                val desc =
                                    (device?.title ?: "Missing device") +
                                        " · " +
                                        (if (r.on) "On" else "Off") +
                                        if (r.event in solar) " · ${r.offset} min"
                                        else
                                            " · " +
                                                listOf(
                                                        "Sun",
                                                        "Mon",
                                                        "Tue",
                                                        "Wed",
                                                        "Thu",
                                                        "Fri",
                                                        "Sat",
                                                    )
                                                    .filterIndexed { i, _ -> r.days[i] == '1' }
                                                    .joinToString()
                                dual(
                                    "rule",
                                    label,
                                    desc,
                                    when (r.event) {
                                        "sunrise" -> "Sunrise"
                                        "sunset" -> "Sunset"
                                        else -> "Clock3"
                                    },
                                    r.enabled,
                                    { edit(r) },
                                ) {
                                    if (
                                        r.enabled ||
                                            device != null &&
                                                !device.hidden &&
                                                (!r.on || !device.heating)
                                    )
                                        m.saveRules(listOf(r.copy(enabled = !r.enabled)))
                                    else
                                        m.message =
                                            "Review device visibility and heating role before enabling."
                                }
                            }
                    }
                    devices
                        .filter {
                            it.balcony &&
                                !it.heating &&
                                (initial == null || it.key == initial.key)
                        }
                        .forEach { d ->
                            val missing =
                                solar.filter { event ->
                                    m.rules.none { it.key == d.key && it.event == event }
                                }
                            if (missing.isNotEmpty())
                                soft(
                                    if (missing.size == 2)
                                        "Add daily sunset ON and sunrise OFF · ${d.title}"
                                    else "Repair missing rule · ${d.title}",
                                    "Sunset",
                                    !m.busy,
                                ) {
                                    m.saveRules(missing.map { Rule(d.key, it, it == "sunset") })
                                }
                        }
                },
                right = {
                    title("Preferences")
                    panel {
                        link("Home location", "MapPin", "Location", open, s.city)
                        link("Time zone", "Clock3", "Zone", open, m.zone.id)
                    }
                    soft("New automation", "Plus", devices.isNotEmpty()) { edit(null) }
                    if (devices.isEmpty()) link("Add device", "Plus", "Add", open)
                },
            )
        "ruleerror" -> RuleErrorPage(back)
        "target" ->
            Screen(
                page,
                "Choose device",
                back = back,
                left = {
                    title("Lights & plugs")
                    panel {
                        devices.forEach { d ->
                            val look = m.prefs.look(d)
                            choice(d.title, d.room, look.icon, look.tone, on = d.key == target) {
                                target = d.key
                                if (d.heating) on = false
                                if (d.heating) event = "18:00"
                            }
                        }
                    }
                },
                right = { button("Done", "Check", c != null, back) },
            )
        "delrule" ->
            ConfirmPage(
                page,
                "Delete schedule?",
                "Remove $original for ${c?.title.orEmpty()}?",
                "Delete schedule",
                back,
            ) {
                existing?.let {
                    m.delete(it)
                    page = "routines"
                }
            }
        else -> {
            val fixed = event !in solar
            val previous = rules.firstOrNull { it.event == event && it.key == target }
            Screen(
                editing,
                if (existing == null) "New automation" else "Edit schedule",
                back = back,
                left = {
                    title("When")
                    if (original.isEmpty())
                        options(
                            listOf("Sunset", "Sunrise", "Fixed time"),
                            if (fixed) 2 else solar.indexOf(event),
                        ) {
                            event = solar.getOrNull(it) ?: "18:00"
                        }
                    hero(
                        event.replaceFirstChar { it.uppercase() },
                        s.city.ifBlank { m.zone.id },
                        if (fixed) "Clock3" else if (event == "sunrise") "Sunrise" else "Sunset",
                        if (fixed) "" else event,
                    )
                    if (fixed) {
                        if (original.isEmpty())
                            row("Choose time", event, "Clock3") {
                                val t = LocalTime.parse(event)
                                TimePickerDialog(
                                        ctx,
                                        { _, h, min ->
                                            event =
                                                LocalTime.of(h, min)
                                                    .format(DateTimeFormatter.ofPattern("HH:mm"))
                                        },
                                        t.hour,
                                        t.minute,
                                        true,
                                    )
                                    .show()
                            }
                        else note("Create a new schedule to change the trigger time.")
                        title("Repeat")
                        val indexes = listOf(1, 2, 3, 4, 5, 6, 0)
                        indexes.forEachIndexed { i, j ->
                            events["day:$i"] = {
                                days = days.replaceRange(j, j + 1, if (days[j] == '1') "0" else "1")
                            }
                        }
                        part(UiPart("days", value = indexes.map { days[it] }.joinToString("")))
                        val now = Instant.ofEpochMilli(m.now).atZone(m.zone)
                        (0..7)
                            .map {
                                now.toLocalDate()
                                    .plusDays(it.toLong())
                                    .atTime(LocalTime.parse(event))
                                    .atZone(m.zone)
                            }
                            .firstOrNull { it > now && days[it.dayOfWeek.value % 7] == '1' }
                            ?.let {
                                note(
                                    "Next planned · " +
                                        it.format(DateTimeFormatter.ofPattern("EEE, d MMM HH:mm"))
                                )
                            }
                    } else {
                        options(listOf("After", "Before"), if (before) 1 else 0) {
                            before = it == 1
                        }
                        panel { slider("Offset", delta, " min", "Clock3", "offset") { delta = it } }
                        title("Repeat")
                        note("Every day · Solar schedules use your home city.")
                    }
                },
                right = {
                    title("Device")
                    val look = c?.let(m.prefs::look)
                    row(
                        c?.title ?: "Choose a visible device",
                        c?.room.orEmpty(),
                        look?.icon ?: "Plug",
                        look?.tone.orEmpty(),
                        enabled = original.isEmpty(),
                    ) {
                        page = "target"
                    }
                    title("Action")
                    if (canStart)
                        options(listOf("Switch on", "Switch off"), if (on) 0 else 1) {
                            on = it == 0
                        }
                    else {
                        choice("Switch off", on = !on) { on = false }
                        note("Only OFF is available. Heating starts are excluded.")
                    }
                    note((if (m.demo) "Demo schedule" else "Cloud schedule") + " · " + m.zone.id)
                    if (previous != null && original.isEmpty())
                        note("This trigger already exists. Edit the saved rule instead.")
                    button(
                        "Save schedule",
                        "Check",
                        !m.busy &&
                            c != null &&
                            (fixed || !c.heating) &&
                            (!on || canStart) &&
                            (!fixed || '1' in days) &&
                            (if (original.isEmpty()) previous == null else existing != null),
                    ) {
                        val rule =
                            Rule(
                                requireNotNull(c).key,
                                event,
                                on,
                                if (fixed) 0 else if (before) -delta else delta,
                                existing?.enabled ?: true,
                                if (fixed) days else "1111111",
                                existing?.providerId.orEmpty(),
                            )
                        m.saveRules(listOf(rule))
                        saving = true
                    }
                    if (existing != null)
                        button("Delete schedule", "Trash2", "danger", !m.busy) { page = "delrule" }
                },
            )
        }
    }
}

@Composable
internal fun RuleErrorPage(back: () -> Unit) {
    Screen(
        "ruleerror",
        "Rule not saved",
        back = back,
        left = {
            banner(
                "Could not save schedule",
                "Review the device, home location and previously saved rules before retrying.",
                "CircleAlert",
                "rose",
            )
            button("Review schedule", run = back)
        },
    )
}
