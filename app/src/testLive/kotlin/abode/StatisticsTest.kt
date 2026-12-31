// Exercise statistics parsing and rate-limit retries without contacting Tuya.
package abode

import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class StatisticsTest {
    private val limited = VendorError("Meter statistics", "FREQUENCY_LIMIT_ERROR")

    @Test
    fun retriesOnlyRateLimits() = runBlocking {
        var calls = 0
        assertEquals("ok", spaced(gap = 1, retrying = {}) { if (++calls < 3) throw limited else "ok" })
        assertEquals(3, calls)
        calls = 0
        val other = VendorError("Meter statistics", "PERMISSION_DENIED")
        val denied = runCatching {
            spaced(gap = 1, retrying = {}) {
                calls++
                throw other
            }
        }
        assertEquals(other, denied.exceptionOrNull())
        assertEquals(1, calls)
    }

    @Test
    fun stopsAfterRepeatedRateLimits() = runBlocking {
        var calls = 0
        val result = runCatching {
            spaced(gap = 1, retrying = {}) {
                calls++
                throw limited
            }
        }
        assertEquals(limited, result.exceptionOrNull())
        assertEquals(3, calls)
    }

    @Test
    fun scaledValuesKeepUnitAndGaps() {
        val today = LocalDate.of(2026, 12, 31)
        val rows =
            parseStatistics(
                """{"result":{"20261229":"#","20261230":"0.120","20261231":"1.250"},"min":"20261229"}""",
                "home",
                "plug/1",
                today.minusDays(2),
                today,
                ZoneId.of("Asia/Kolkata"),
                "kWh",
                0,
            )
        assertEquals(listOf(null, "0.120", "1.250"), rows.map { it.value })
        assertEquals(listOf("Missing", "Measured", "Measured"), rows.map { it.quality })
    }
}
