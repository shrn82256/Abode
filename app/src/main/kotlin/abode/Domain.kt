// Device capabilities, report freshness, explicit commands and metering invariants.
package abode

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.*
import java.util.UUID
import kotlin.math.roundToInt

enum class Kind {
    PLUG,
    BOARD,
    LAMP,
    UNKNOWN,
}

enum class Range(val title: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    WEEK("7 days"),
    MONTH("30 days"),
    CALENDAR("This month"),
    PREVIOUS("Last month");

    fun days(today: LocalDate): List<LocalDate> {
        val end =
            when (this) {
                YESTERDAY -> today.minusDays(1)
                PREVIOUS -> today.withDayOfMonth(1).minusDays(1)
                else -> today
            }
        val count =
            when (this) {
                WEEK -> 7
                MONTH -> 30
                CALENDAR,
                PREVIOUS -> end.dayOfMonth
                else -> 1
            }
        return List(count) { end.minusDays((count - it - 1).toLong()) }
    }
}

data class Dp(
    val id: String,
    val code: String,
    val type: String,
    val mode: String,
    val min: Int = 0,
    val max: Int = 0,
    val step: Int = 1,
    val scale: Int = 0,
    val unit: String = "",
    val options: Set<String> = emptySet(),
) {
    val writable
        get() = mode.contains("w") && mode.contains("r")

    val numeric
        get() =
            type == "value" &&
                max > min &&
                max.toLong() - min <= Int.MAX_VALUE &&
                step > 0 &&
                scale in 0..9

    fun encode(percent: Int): Int {
        require(numeric && percent in 0..100)
        val steps = ((max.toDouble() - min) * percent / 100 / step).roundToInt()
        return min + minOf(steps, (max - min) / step) * step
    }

    fun percent(raw: Int) = ((raw - min) * 100.0 / (max - min)).roundToInt().coerceIn(0, 100)

    fun scaled(raw: Number) = raw.toString().toBigDecimal().movePointLeft(scale)
}

private const val METER_FRESH_MS = 300_000L
private const val METER_SETTLE_MS = 60_000L

data class Reading(
    val value: Any,
    val at: Long,
    val source: String,
    val receivedAt: Long? = null,
    val wholeSeconds: Boolean = false,
) {
    fun afterDispatch(sent: Long): Boolean {
        if (source == "Cache" || at <= 0 || (receivedAt != null && receivedAt <= sent)) return false
        if (at > sent) return true
        // A coarse timestamp alone cannot establish order. Only a new DP event can break the tie.
        return source == "Report" && wholeSeconds && receivedAt != null && at / 1000 == sent / 1000
    }

    fun supersedes(old: Reading?): Boolean {
        if (old == null || at != old.at) return at > (old?.at ?: -1L)
        // Two changes can share one coarse timestamp. Delivery order separates live events only.
        return at > 0 &&
            source == "Report" &&
            old.source == "Report" &&
            value != old.value &&
            receivedAt != null &&
            old.receivedAt != null &&
            receivedAt >= old.receivedAt
    }
}

fun merge(old: Map<String, Reading>, updates: Map<String, Reading>) =
    old + updates.filter { (key, value) -> value.supersedes(old[key]) }

data class Control(
    val device: String,
    val title: String,
    val kind: Kind,
    val relay: String,
    val schema: Map<String, Dp>,
    val reports: Map<String, Reading>,
    val online: Boolean,
    val room: String = "",
    val board: String = "",
    val amps: Int? = null,
    val heating: Boolean = false,
    val hidden: Boolean = false,
    val balcony: Boolean = false,
    val quick: Boolean = false,
    val product: String = "",
) {
    val key
        get() = "$device/$relay"

    val last
        get() = reports[relay]

    /**
     * The last relay report stands while the device is online. Tuya reports a switch only when it
     * changes, so a report's age says nothing about whether it still holds.
     */
    val current
        get() =
            last?.takeIf { online && (it.at > 0 || it.source == "Demo") }?.value as? Boolean

    fun spec(code: String) = schema.values.singleOrNull { it.code == code }

    fun number(dp: Dp?) = dp?.let { (reports[it.id]?.value as? Number)?.toInt() }

    val dim
        get() =
            (spec("bright_value_v2") ?: spec("bright_value"))?.takeIf { it.numeric && it.writable }

    val white
        get() = (spec("temp_value_v2") ?: spec("temp_value"))?.takeIf { it.numeric && it.writable }

    val mode
        get() = spec("work_mode")?.takeIf { it.writable && it.type == "enum" }

    val rgb
        get() =
            spec("colour_data_v2")?.takeIf {
                it.writable && it.type == "string" && mode?.options?.contains("colour") == true
            }

    val hsv
        get() =
            rgb?.let { reports[it.id]?.value as? String }
                ?.takeIf { it.matches(Regex("[0-9a-fA-F]{12}")) }

    val colourMode
        get() = mode?.let { reports[it.id]?.value } == "colour"

    val brightness
        get() =
            if (colourMode) hsv?.takeLast(4)?.toInt(16)?.div(10)
            else dim?.let { dp -> number(dp)?.let(dp::percent) }

    val timer
        get() =
            spec(
                    if (kind == Kind.LAMP) "countdown"
                    else "countdown_" + schema[relay]?.code?.substringAfterLast('_')
                )
                ?.takeIf {
                    it.numeric &&
                        it.writable &&
                        it.scale == 0 &&
                        it.unit.lowercase() in listOf("s", "sec", "seconds")
                }

    /** The plug reports power or energy itself. Many plugs only switch. */
    val metered
        get() =
            kind == Kind.PLUG &&
                listOf("cur_power", "add_ele").any { code ->
                    spec(code)?.let { it.numeric && "r" in it.mode } == true
                }

    fun metric(code: String, now: Long): BigDecimal? {
        val dp = spec(code)?.takeIf { it.numeric && "r" in it.mode } ?: return null
        val r = reports[dp.id] ?: return null
        if (!online) return null
        if (r.source != "Demo") {
            val off = last?.takeIf { it.at > 0 && it.value == false }
            if (off != null && code in listOf("cur_power", "cur_current")) {
                // The meter reports up to a minute after the relay. An open relay draws nothing.
                if (r.at <= off.at) return BigDecimal.ZERO
            } else if (r.at <= 0 || now - r.at > METER_FRESH_MS) return null
        }
        val n = r.value as? Number ?: return null
        if (n.toDouble() !in dp.min.toDouble()..dp.max.toDouble()) return null
        val value = dp.scaled(n)
        return when (code to dp.unit) {
            "cur_power" to "W",
            "cur_current" to "A",
            "cur_voltage" to "V" -> value
            "cur_power" to "mW",
            "cur_current" to "mA",
            "cur_voltage" to "mV" -> value.movePointLeft(3)
            else -> null
        }
    }

    /** The plug still measures power well after reporting that it switched off. */
    fun discrepancy(now: Long): Boolean {
        if (current != false) return false
        val power = reports[spec("cur_power")?.id] ?: return false
        val settled = power.source == "Demo" || power.at - (last?.at ?: 0) > METER_SETTLE_MS
        return settled && (metric("cur_power", now) ?: BigDecimal.ZERO).signum() > 0
    }

    val energyReportedAt
        get() = reports[spec("add_ele")?.id]?.at ?: 0L

    /** An online plug whose latest energy report predates [start] has used nothing since. */
    fun unusedSince(start: Long) = online && energyReportedAt in 1 until start
}

data class IntentValue(
    val power: Boolean? = null,
    val brightness: Int? = null,
    val temperature: Int? = null,
    val hue: Int? = null,
    val saturation: Int = 100,
    val seconds: Int? = null,
)

fun Control.encode(intent: IntentValue): Map<String, Any> = buildMap {
    intent.power?.let {
        require(
            schema[relay]?.let { d ->
                d.writable && d.type == "bool" && d.code.matches(Regex("switch(_[1-4]|_led)?"))
            } == true
        )
        put(relay, it)
    }
    intent.seconds?.let {
        val dp = requireNotNull(timer)
        require(it in dp.min..dp.max && (it - dp.min) % dp.step == 0)
        put(dp.id, it)
    }
    if (
        intent.hue != null ||
            (colourMode && intent.temperature == null && intent.brightness != null)
    ) {
        val color = requireNotNull(rgb)
        val h = intent.hue ?: requireNotNull(hsv).take(4).toInt(16)
        val s =
            if (intent.hue == null) requireNotNull(hsv).substring(4, 8).toInt(16)
            else intent.saturation * 10
        val v = (intent.brightness ?: brightness ?: 50) * 10
        require(h in 0..360 && s in 0..1000 && v in 10..1000)
        put(requireNotNull(mode).id, "colour")
        put(color.id, "%04x%04x%04x".format(h, s, v))
    } else {
        intent.temperature?.let {
            val dp = requireNotNull(white)
            if (spec("work_mode") != null)
                put(requireNotNull(mode?.takeIf { "white" in it.options }).id, "white")
            put(dp.id, dp.encode(it))
        }
        intent.brightness?.let {
            val dp = requireNotNull(dim)
            put(dp.id, dp.encode(it))
        }
    }
    require(isNotEmpty())
}

data class Operation(
    val target: Map<String, Any>,
    val sent: Long,
    val id: String = UUID.randomUUID().toString(),
    val baseline: Map<String, Reading> = emptyMap(),
) {
    fun confirmed(c: Control) =
        c.online &&
            target.all { (key, value) ->
                val r = c.reports[key]
                r != null &&
                    r != baseline[key] &&
                    r.afterDispatch(sent) &&
                    when (value) {
                        is Boolean -> r.value is Boolean && r.value == value
                        is Number ->
                            r.value is Number &&
                                r.value
                                    .toString()
                                    .toBigDecimalOrNull()
                                    ?.compareTo(value.toString().toBigDecimal()) == 0
                        is String -> r.value is String && r.value.equals(value, true)
                        else -> false
                    }
            }
}

data class Coverage(val kWh: BigDecimal?, val complete: Boolean)

fun total(values: List<BigDecimal?>) =
    Coverage(
        values.filterNotNull().reduceOrNull(BigDecimal::add),
        values.isNotEmpty() && null !in values,
    )

/** Live power beside today's energy, naming how many plugs each partial figure covers. */
fun powerLine(energy: List<BigDecimal?>, power: List<BigDecimal?>): String {
    val all = energy.size
    val live = power.count { it != null }
    val daily = energy.count { it != null }
    return listOfNotNull(
            when (live) {
                0 -> "Power unavailable"
                all -> watts(total(power).kWh) + " now"
                else -> watts(total(power).kWh) + " now from $live of $all plugs"
            },
            when (daily) {
                all -> null
                0 -> "No kWh reading today"
                else -> "kWh from $daily of $all plugs"
            },
        )
        .joinToString(" · ")
}

fun increments(events: List<Pair<String, BigDecimal>>) =
    events.distinctBy { it.first }.sumOf { it.second }.movePointLeft(3)

fun counter(values: List<BigDecimal>) =
    total(values.zipWithNext { a, b -> (b - a).takeIf { it.signum() >= 0 } })

fun BigDecimal.display() = setScale(2, RoundingMode.HALF_UP).toPlainString()

fun BigDecimal.clean() = stripTrailingZeros().toPlainString()

fun cost(rows: List<Bucket>, rates: Map<LocalDate, BigDecimal>): BigDecimal? {
    if (rows.isEmpty() || rates.isEmpty()) return null
    val priced =
        rows
            .filter { it.quality == "Measured" }
            .distinctBy { it.day to it.device }
            .map { b ->
                val date = LocalDate.parse(b.day)
                val rate =
                    rates.keys.filter { it <= date }.maxOrNull()?.let { rates[it] } ?: return null
                val usage = b.value?.toBigDecimalOrNull() ?: return null
                usage * rate
            }
    return priced.reduceOrNull(BigDecimal::add)
}

fun columns(dp: Int, scale: Float) = if (dp >= 680 && dp / scale >= 550) 2 else 1

data class Rule(
    val key: String,
    val event: String,
    val on: Boolean,
    val offset: Int = 0,
    val enabled: Boolean = true,
    val days: String = "1111111",
    val providerId: String = "",
) {
    fun occurrence(solar: ZonedDateTime) =
        solar.plusMinutes(offset.toLong()).takeIf {
            enabled && days[solar.dayOfWeek.value % 7] == '1'
        }
}
