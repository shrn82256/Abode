// Deterministic safety, device mapping, aggregation, and window policy regression tests.
package abode

import java.math.BigDecimal
import java.time.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class DomainTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val day = LocalDate.of(2026, 12, 31)
    private val relay = Dp("7", "switch_3", "bool", "rw")
    private val meter = Dp("18", "cur_power", "value", "ro", 0, 50000, 1, 1, "W")
    private val reports =
        mapOf("7" to Reading(true, 100, "Report"), "18" to Reading(19840, 100, "Report"))
    private val plug =
        Control(
            "plug",
            "Test",
            Kind.PLUG,
            "7",
            listOf(relay, meter).associateBy { it.id },
            reports,
            true,
        )

    private fun fixture(name: String) =
        JSONObject(
            requireNotNull(javaClass.getResourceAsStream("/$name.json")).bufferedReader().use {
                it.readText()
            }
        )

    @Test
    fun household() {
        val f = fixture("home")
        val h = f.getJSONArray("heating")
        assertEquals(
            "4.82",
            (0 until h.length())
                .sumOf { h.getJSONObject(it).get("todayKWh").toString().toBigDecimal() }
                .display(),
        )
        assertEquals(1984, (0 until h.length()).sumOf { h.getJSONObject(it).getInt("watts") })
        assertTrue(f.getBoolean("demoOnly"))
    }

    @Test
    fun channelIsolation() {
        val other = plug.copy(device = "second")
        val decorated =
            decorate(
                listOf(plug, other),
                mapOf("hide:plug/7" to "true", "name:second/7" to "Other", "order:plug/7" to "2"),
            )
        assertEquals("Other", decorated.first().title)
        assertFalse(decorated.first().hidden)
        assertTrue(decorated.last().hidden)
        assertEquals(mapOf("7" to false), other.encode(IntentValue(false)))
    }

    @Test
    fun noSpeculativeWrite() {
        listOf(relay.copy(mode = "ro"), relay.copy(type = "string"), relay.copy(code = "unknown"))
            .forEach {
                assertThrows(IllegalArgumentException::class.java) {
                    plug.copy(schema = mapOf("7" to it)).encode(IntentValue(true))
                }
            }
    }

    @Test
    fun freshness() {
        val op = Operation(mapOf("7" to true), 100)
        assertFalse(op.confirmed(plug))
        assertFalse(
            op.confirmed(plug.copy(reports = reports + ("7" to Reading("true", 101, "Report"))))
        )
        assertFalse(
            op.confirmed(plug.copy(reports = reports + ("18" to Reading(200, 101, "Report"))))
        )
        assertFalse(
            op.confirmed(plug.copy(reports = reports + ("7" to Reading(true, 101, "Cache"))))
        )
        val fresh = merge(reports, mapOf("7" to Reading(true, 105, "Report")))
        assertTrue(op.confirmed(plug.copy(reports = fresh)))
        assertEquals(fresh, merge(fresh, mapOf("7" to Reading(false, 103, "Report"))))
        assertFalse(op.confirmed(plug.copy(reports = fresh, online = false)))
        assertNull(plug.current(400000))
    }

    @Test
    fun powerIsNotRelay() {
        val idle = plug.copy(reports = reports + ("18" to Reading(0, 101, "Report")))
        assertEquals(true, idle.current(101))
        assertEquals(BigDecimal("0.0"), idle.metric("cur_power", 101))
        assertNull(plug.copy(online = false).current(101))
        assertTrue(
            plug.copy(reports = reports + ("7" to Reading(false, 101, "Report"))).discrepancy(101)
        )
        assertNull(plug.metric("cur_voltage", 101))
    }

    @Test
    fun unitsAndTariff() {
        val cases = fixture("energy-cases").getJSONArray("cases")
        assertEquals("1984", meter.scaled(cases.getJSONObject(1).getInt("raw")).clean())
        assertEquals("1.25", meter.copy(scale = 3).scaled(1250).clean())
        assertEquals("38.56", (BigDecimal("4.82") * BigDecimal(8)).display())
        assertEquals(
            day,
            Instant.parse(cases.getJSONObject(3).getString("eventUTC")).atZone(zone).toLocalDate(),
        )
        assertEquals(LocalDate.of(2026, 12, 1), Range.CALENDAR.days(day).first())
        assertEquals(LocalDate.of(2026, 12, 2), Range.MONTH.days(day).first())
        assertEquals(30, Range.PREVIOUS.days(day).size)
    }

    @Test
    fun identityAndReset() {
        assertEquals("0.2", increments(listOf("a", "a", "b").map { it to BigDecimal(100) }).clean())
        val segment = counter(listOf("9.8", "10", "0.05", "0.12").map(::BigDecimal))
        assertFalse(segment.complete)
        assertEquals("0.27", segment.kWh?.display())
        assertFalse(total(listOf(null, BigDecimal.ZERO)).complete)
        assertNull(total(emptyList()).kWh)
    }

    @Test
    fun rejectImputationAndOverlap() {
        val rows =
            parseStatistics(
                """{"result":{"result":{"20261229":"0","20261230":"#","20261231":"1500"}}}""",
                "a",
                plug.key,
                day.minusDays(2),
                day,
                zone,
                "Wh",
                0,
            )
        assertEquals("0", rows.first().value?.toBigDecimal()?.clean())
        val sum = (rows + rows).coverage(listOf(plug.key), rows.map { LocalDate.parse(it.day) })
        assertFalse(sum.complete)
        assertEquals("1.50", sum.kWh?.display())
        assertEquals(86400000, rows.first().endUtc - rows.first().startUtc)
    }

    @Test
    fun colourAndSteps() {
        val dp = Dp("3", "bright_value_v2", "value", "rw", 10, 1000, 5)
        assertEquals(10, dp.encode(0))
        assertEquals(1000, dp.encode(100))
        assertEquals(0, dp.percent(10))
        assertEquals(100, dp.percent(1000))
        val lamp = plug.copy(kind = Kind.LAMP, schema = mapOf("3" to dp))
        assertThrows(IllegalArgumentException::class.java) { lamp.encode(IntentValue(hue = 310)) }
        assertEquals(mapOf("3" to 505), lamp.encode(IntentValue(brightness = 50)))
    }

    @Test
    fun solarOffsets() {
        val r = Rule("balcony", "sunset", true, -10)
        val a = day.atTime(18, 20).atZone(zone)
        val b = a.plusDays(1).plusMinutes(1)
        assertEquals(10, r.occurrence(a)?.minute)
        assertEquals(11, r.occurrence(b)?.minute)
        assertNull(r.copy(enabled = false).occurrence(a))
        assertEquals(zone, r.copy(offset = 10).occurrence(a)?.zone)
    }

    @Test
    fun widths() {
        assertEquals(
            listOf(1, 1, 1, 1, 2, 2, 2),
            listOf(320, 360, 390, 600, 680, 840, 1024).map { columns(it, 1f) },
        )
        assertEquals(1, columns(840, 2f))
    }

    @Test
    fun dateEffectiveRate() {
        val one = bucket("a", plug.key, day.minusDays(1), zone, "Tuya", BigDecimal("1.2"), 100)
        val two = one.copy(day = day.toString())
        assertNull(cost(listOf(one, two), mapOf(day to BigDecimal.TEN)))
        assertEquals(
            "21.60",
            cost(listOf(one, two), mapOf(day.minusDays(5) to BigDecimal(8), day to BigDecimal.TEN))
                ?.display(),
        )
    }

    @Test
    fun export() {
        assertEquals(1, csv(emptyList(), emptyList()).trim().lines().size)
        val rows = listOf(bucket("a", plug.key, day, zone, "Tuya", null, 100))
        assertTrue(csv(rows, listOf(plug.copy(title = "=formula"))).contains("'=formula"))
        assertTrue(csv(rows, listOf(plug)).contains("Missing"))
    }
}
