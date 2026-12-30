// Exercise Tuya timestamp precision and relay confirmation without contacting a device.
package abode

import org.junit.Assert.*
import org.junit.Test

class RelayReportTest {
    private val second = 1_800_000_000L
    private val sent = second * 1000 + 400
    private val initial = mapOf("1" to Reading(true, sent - 5000, "Cloud"))
    private val plug = Control("test", "Plug", Kind.PLUG, "1", emptyMap(), initial, true)
    private val off = Operation(mapOf("1" to false), sent)

    private fun confirms(report: Reading) =
        off.confirmed(plug.copy(reports = merge(initial, mapOf("1" to report))))

    @Test
    fun sameSecondOffEventAfterDispatchConfirms() {
        assertTrue(confirms(sdkReading(second, false, "Report", sent + 100)))
    }

    @Test
    fun snapshotOldEventAndWrongStateDoNotConfirm() {
        assertFalse(confirms(sdkReading(second, false, "Cloud", sent + 100)))
        assertFalse(confirms(sdkReading(second, false, "Report", sent - 100)))
        assertFalse(confirms(sdkReading(second - 1, false, "Report", sent + 100)))
        assertFalse(confirms(sdkReading(sent - 1, false, "Report", sent + 100)))
        assertFalse(confirms(sdkReading(second, true, "Report", sent + 100)))
        assertFalse(confirms(sdkReading(0L, false, "Cloud", sent + 100)))
        assertFalse(confirms(sdkReading(sent + 2000, false, "Report", sent - 100)))
        assertFalse(confirms(sdkReading(0L, false, "Report", sent + 100)))
    }

    @Test
    fun unchangedBaselineAndReorderedReportsDoNotConfirm() {
        val baseline = mapOf("1" to Reading(false, sent + 1000, "Cloud"))
        assertFalse(off.copy(baseline = baseline).confirmed(plug.copy(reports = baseline)))
        val latest = mapOf("1" to sdkReading(sent + 200, true, "Report", sent + 250))
        val old = sdkReading(second, false, "Report", sent + 300)
        assertEquals(latest, merge(latest, mapOf("1" to old)))
        assertTrue(confirms(sdkReading(sent + 100, false, "Cloud", sent + 200)))
    }
}
