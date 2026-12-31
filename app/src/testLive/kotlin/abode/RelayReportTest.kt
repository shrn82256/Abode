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
    fun wholeSecondSentAsMillisecondsConfirms() {
        // Rounded times can stamp a report before its command.
        for (lag in listOf(232L, 376L, 460L)) {
            val op = Operation(mapOf("1" to false), second * 1000 + lag, baseline = initial)
            fun reply(raw: Long, value: Boolean, origin: String, received: Long) =
                op.confirmed(
                    plug.copy(
                        reports =
                            merge(initial, mapOf("1" to sdkReading(raw, value, origin, received)))
                    )
                )
            assertTrue(reply(second * 1000, false, "Report", op.sent + 300))
            assertFalse(reply(second * 1000, true, "Report", op.sent + 300))
            assertFalse(reply(second * 1000, false, "Cloud", op.sent + 300))
            assertFalse(reply(second * 1000, false, "Report", op.sent - 1))
            assertFalse(reply(second * 1000 - 1000, false, "Report", op.sent + 300))
            assertFalse(reply(second * 1000 + 1, false, "Report", op.sent + 300))
        }
    }

    @Test
    fun rawReportKeepsDpIdsAndConfirms() {
        val times = mapOf("1" to second, "9" to second)
        val delta = sdkReports("""{"1":false,"9":0,"18":null}""", times, sent + 100)
        assertEquals(setOf("1", "9"), delta.keys)
        assertTrue(off.confirmed(plug.copy(reports = merge(initial, delta))))
        val undated = sdkReports("""{"1":false}""", emptyMap(), sent + 100)
        assertFalse(off.confirmed(plug.copy(reports = merge(initial, undated))))
        // The SDK's convenience listener used this key, which never reached the relay state.
        val coded = mapOf("switch_1" to sdkReading(second, false, "Report", sent + 100))
        assertFalse(off.confirmed(plug.copy(reports = merge(initial, coded))))
        assertThrows(org.json.JSONException::class.java) { sdkReports("", times, sent + 100) }
    }

    @Test
    fun secondChangeWithinOneSecondFollowsDeliveryOrder() {
        val on = mapOf("1" to sdkReading(second, true, "Report", sent + 100))
        val next = Operation(mapOf("1" to false), sent + 200, baseline = on)
        val reply = mapOf("1" to sdkReading(second, false, "Report", sent + 300))
        assertTrue(next.confirmed(plug.copy(reports = merge(on, reply))))
        val duplicate = mapOf("1" to sdkReading(second, true, "Report", sent + 300))
        assertEquals(on, merge(on, duplicate))
        val snapshot = mapOf("1" to sdkReading(second, false, "Cloud", sent + 300))
        assertEquals(on, merge(on, snapshot))
        val earlier = mapOf("1" to sdkReading(second, false, "Report", sent + 50))
        assertEquals(on, merge(on, earlier))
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
