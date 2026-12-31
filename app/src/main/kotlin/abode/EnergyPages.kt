// Meter summaries, comparisons, tariff estimates and document exports from scoped daily records.
package abode

import abode.home.UiPart
import android.app.DatePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.math.abs

internal fun Parts.meter(m: HomeModel, items: List<Control>, range: Range, label: String) {
    val keys = items.map { it.key }
    val days = range.days(m.today)
    val sum = m.history.coverage(keys, days)
    val bars =
        if (m.demo && range == Range.TODAY && items == m.metered && items.size == 3) m.api.demoBars
        else
            chartSamples(
                days.map { day ->
                    m.history.coverage(keys, listOf(day)).let {
                        if (it.complete) it.kWh?.toFloat() else null
                    }
                }
            )
    val power = total(items.map { it.metric("cur_power", m.now) })
    val detail =
        when {
            !sum.complete -> "Partial coverage"
            range != Range.TODAY -> "${days.size} days"
            !power.complete -> "Power unavailable"
            else -> watts(power.kWh) + " now"
        }
    part(
        UiPart(
            "meter",
            label,
            detail,
            "Zap",
            tone = bars.joinToString(",") { it?.times(64)?.toString().orEmpty() },
            value = sum.kWh?.display() ?: "—",
        )
    )
}

@Composable
internal fun EnergyPages(c: Control?, exportFirst: Boolean) {
    val m = vm
    val open = LocalOpen.current
    val leave = LocalBack.current
    val ctx = LocalContext.current
    val base = if (c == null) "energy" else "perEnergy"
    var page by rememberSaveable { mutableStateOf(if (exportFirst) "export" else base) }
    val back: () -> Unit = { if (page == base || exportFirst) leave() else page = base }
    val items = if (c == null) m.metered else listOf(c)
    val plugs = m.controls.filter { it.kind == Kind.PLUG }
    val keys = items.map { it.key }
    var range by rememberSaveable { mutableStateOf(Range.TODAY) }
    var month by rememberSaveable { mutableStateOf(false) }
    val days = range.days(m.today)
    val sum = m.history.coverage(keys, days)
    val rates =
        m.prefs
            .filterKeys { it.startsWith("rate:") }
            .mapKeys { LocalDate.parse(it.key.removePrefix("rate:")) }
            .mapValues { it.value.toBigDecimal() }
    val activeRate = rates.keys.filter { it <= m.today }.maxOrNull()?.let { rates[it] }
    var rate by rememberSaveable { mutableStateOf(activeRate?.clean().orEmpty()) }
    var date by rememberSaveable { mutableStateOf(m.today.toString()) }
    var enabled by rememberSaveable { mutableStateOf(m.prefs["estimate"] != "false") }
    fun charge(period: List<LocalDate>) =
        if (m.prefs["estimate"] == "false") null
        else
            cost(m.history.filter { it.device in keys && LocalDate.parse(it.day) in period }, rates)
    fun price(n: BigDecimal?) = n?.let { "₹" + it.display() } ?: "—"
    var selected by rememberSaveable { mutableStateOf(keys) }
    var exportRange by rememberSaveable { mutableStateOf(Range.TODAY) }
    var all by rememberSaveable { mutableStateOf(false) }
    val save =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri
            ->
            if (uri != null) {
                if (all) m.export(uri)
                else m.export(uri, selected, exportRange.days(m.today).map { it.toString() })
            }
        }
    fun Parts.byAppliance() {
        title("By appliance")
        panel {
            val amounts = items.associateWith { m.history.coverage(listOf(it.key), days) }
            items.sortedByDescending { amounts.getValue(it).kWh ?: -BigDecimal.ONE }.forEach { d ->
                val amount = amounts.getValue(d)
                val look = m.prefs.look(d)
                row(
                    d.title,
                    if (amount.complete) d.status(m.now) else "Missing intervals",
                    look.icon,
                    look.tone,
                    (amount.kWh?.display() ?: "—") + " kWh",
                ) {
                    open("Energy", d.key)
                }
            }
        }
    }
    when (page) {
        "export" ->
            Screen(
                page,
                "Export readings",
                back = back,
                left = {
                    title("Period")
                    val options = listOf(Range.TODAY, Range.WEEK, Range.MONTH)
                    options(options.map { it.title }, options.indexOf(exportRange)) {
                        exportRange = options[it]
                    }
                    title("Appliances")
                    panel {
                        plugs.forEach { d ->
                            val look = m.prefs.look(d)
                            choice(d.title, d.room, look.icon, look.tone, on = d.key in selected) {
                                selected =
                                    if (d.key in selected) selected - d.key else selected + d.key
                            }
                        }
                    }
                },
                right = {
                    banner(
                        "CSV file",
                        "Daily meter records with source, coverage and time zone. Choose where to save them.",
                        "FileSpreadsheet",
                        "mint",
                    )
                    button(
                        "Export readings",
                        "Download",
                        selected.isNotEmpty() &&
                            m.history.any {
                                it.device in selected &&
                                    LocalDate.parse(it.day) in exportRange.days(m.today)
                            },
                    ) {
                        all = false
                        save.launch("abode-${m.today}.csv")
                    }
                    soft("Export all CSV", "FileDown", m.history.isNotEmpty()) {
                        all = true
                        save.launch("abode-all-${m.today}.csv")
                    }
                },
            )
        "tariff" ->
            Screen(
                page,
                "Electricity tariff",
                back = back,
                left = {
                    val parsed =
                        rate
                            .takeIf { it.matches(Regex("[0-9]{1,5}([.][0-9]{1,4})?")) }
                            ?.toBigDecimalOrNull()
                    panel {
                        choice("Estimate cost", on = enabled, kind = "toggle") {
                            enabled = !enabled
                        }
                        field("Rate per kWh (₹)", rate, "number", enabled) { rate = it.take(10) }
                        row("Effective from", date, "CalendarClock") {
                            val day = LocalDate.parse(date)
                            DatePickerDialog(
                                    ctx,
                                    { _, y, mo, d -> date = LocalDate.of(y, mo + 1, d).toString() },
                                    day.year,
                                    day.monthValue - 1,
                                    day.dayOfMonth,
                                )
                                .apply {
                                    datePicker.maxDate = m.now
                                    show()
                                }
                        }
                    }
                    val today = m.history.coverage(keys, listOf(m.today))
                    if (parsed != null && enabled && today.complete)
                        banner(
                            price(today.kWh?.times(parsed)) + " today",
                            "Preview at this rate",
                            "IndianRupee",
                            "mint",
                        )
                    rates.toSortedMap().forEach { (day, value) ->
                        note("From $day · ₹${value.clean()} per kWh")
                    }
                },
                right = {
                    note("Flat-rate estimate. Slabs, fixed fees and taxes are excluded.")
                    button(
                        "Save tariff",
                        "Check",
                        !enabled || rate.matches(Regex("[0-9]{1,5}([.][0-9]{1,4})?")),
                    ) {
                        m.change(
                            if (enabled) mapOf("estimate" to "true", "rate:$date" to rate)
                            else mapOf("estimate" to "false")
                        )
                        back()
                    }
                    if (rates.isNotEmpty())
                        soft("Clear rates") {
                            m.change(rates.keys.associate { "rate:$it" to null })
                            rate = ""
                        }
                },
            )
        "compare" -> {
            val periods =
                if (month) listOf(Range.CALENDAR, Range.PREVIOUS)
                else listOf(Range.TODAY, Range.YESTERDAY)
            val amounts = periods.map { m.history.coverage(keys, it.days(m.today)) }
            val a = amounts[0].kWh
            val b = amounts[1].kWh
            val diff = if (amounts.all { it.complete } && a != null && b != null) a - b else null
            val percent =
                if (diff != null && b != null && b.signum() > 0)
                    diff.toDouble() / b.toDouble() * 100
                else null
            val charges = periods.map { charge(it.days(m.today)) }
            Screen(
                page,
                "Compare energy",
                back = back,
                left = {
                    options(listOf("Day", "Month"), if (month) 1 else 0) { month = it == 1 }
                    hero(
                        if (percent == null) "No comparison"
                        else
                            "%.1f%% ".format(abs(percent)) +
                                when {
                                    percent > 0 -> "higher"
                                    percent < 0 -> "lower"
                                    else -> "change"
                                },
                        "Current vs previous period",
                        "TrendingUp",
                    )
                    panel {
                        periods.forEachIndexed { i, r ->
                            val amount = amounts[i].kWh
                            val max = listOfNotNull(a, b).maxOrNull()?.toDouble() ?: 0.0
                            part(
                                UiPart(
                                    "progress",
                                    r.title,
                                    (amount?.display() ?: "—") + " kWh",
                                    tone = if (i == 0) "mint" else "sky",
                                    value =
                                        if (max > 0 && amount != null)
                                            (100 * amount.toDouble() / max).toString()
                                        else "0",
                                )
                            )
                        }
                    }
                },
                right = {
                    title("Difference")
                    group("split") {
                        stat((diff?.display() ?: "—") + " kWh", "Consumption", "Zap")
                        stat(
                            price(
                                if (diff != null && charges.all { it != null })
                                    charges[0]!! - charges[1]!!
                                else null
                            ),
                            "Estimated cost",
                            "IndianRupee",
                        )
                    }
                    note("The current period is incomplete. Dates use ${m.zone.id}.")
                    button("Export readings", "FileDown") { page = "export" }
                },
            )
        }
        "coverage" ->
            Screen(
                page,
                "Energy history",
                back = back,
                left = {
                    banner(
                        if (sum.kWh == null) "No history available" else "Partial coverage",
                        m.historyError.ifBlank {
                            "Missing intervals are excluded. Live power is separate from consumption."
                        },
                        "CircleAlert",
                    )
                    panel {
                        row(
                            "Live meter",
                            watts(total(items.map { it.metric("cur_power", m.now) }).kWh),
                            "Zap",
                        )
                        row(
                            "Energy history",
                            if (sum.complete) "Complete" else "Incomplete",
                            "Database",
                        )
                    }
                },
                right = {
                    button("Check again", "RefreshCw") { m.loadEnergy() }
                    link("Diagnostics", "Activity", "Diagnostics", open)
                },
            )
        else ->
            Screen(
                if (!sum.complete) "gaps" else base,
                c?.title ?: "Energy",
                m.zone.id,
                back = back,
                left = {
                    options(
                        listOf("Today", "Yesterday", "7 days", "30 days", "Month"),
                        range.ordinal,
                        "range",
                    ) {
                        range = Range.entries[it]
                    }
                    if (!sum.complete)
                        banner(
                            "Partial coverage",
                            m.historyError.ifBlank {
                                if (items.isEmpty()) "None of your plugs measure energy."
                                else
                                    "Some readings are missing. Totals cover available intervals only."
                            },
                        )
                    meter(m, items, range, range.title)
                    if (!sum.complete) row("View coverage", icon = "Info") { page = "coverage" }
                    group("split") {
                        stat(price(charge(days)), "Estimated cost", "IndianRupee")
                        stat(price(activeRate), "Rate per kWh", "Zap", "gold")
                    }
                    if (c != null)
                        group("split") {
                            stat(
                                (c.metric("cur_voltage", m.now)?.clean() ?: "—") + " V",
                                "Voltage",
                                "Activity",
                            )
                            stat(
                                (c.metric("cur_current", m.now)?.clean() ?: "—") + " A",
                                "Current",
                                "Cable",
                            )
                        }
                    note(
                        (if (m.demo) "Demo readings" else "Daily readings") +
                            " · " +
                            time(m.history.maxOfOrNull { it.fetched } ?: 0, m.zone) +
                            " · " +
                            m.zone.id
                    )
                },
                right = {
                    if (c == null) byAppliance()
                    title("Insights")
                    panel {
                        row("Compare periods", icon = "ChartColumn", tone = "sky") {
                            page = "compare"
                        }
                        row("Electricity tariff", icon = "IndianRupee", tone = "gold") {
                            page = "tariff"
                        }
                        row("Export readings", icon = "FileDown") { page = "export" }
                    }
                    if (c != null) button("Open device", "Plug") { open("Device", c.key) }
                    soft("Refresh", "RefreshCw") { m.refresh() }
                    if (range == Range.CALENDAR || range == Range.PREVIOUS)
                        soft("Last month") { range = Range.PREVIOUS }
                    if (days.size > 1) {
                        title("Daily breakdown", (sum.kWh?.display() ?: "—") + " kWh")
                        panel {
                            days.reversed().forEach { day ->
                                val value = m.history.coverage(keys, listOf(day))
                                row(
                                    day.toString(),
                                    if (!value.complete) "Incomplete" else "",
                                    value = value.kWh?.display()?.plus(" kWh") ?: "No data",
                                )
                            }
                        }
                    }
                },
            )
    }
}
