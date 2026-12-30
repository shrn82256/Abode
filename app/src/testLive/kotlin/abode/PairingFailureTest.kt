// Exercise the Smart Life activation callback without a network or a device.
package abode

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingFailureTest {
    @Test
    fun bindingRestrictionIsSeparateFromTimeout() {
        assertTrue(VendorError("Activation", "DEVICE_ALREADY_BIND").activationRestricted)
        assertTrue(VendorError("Activation", "GUEST_NOT_SUPPORT_STRONG_BIND").activationRestricted)
        assertFalse(VendorError("Activation", "1006").activationRestricted)
        assertFalse(VendorError("Sign in", "DEVICE_ALREADY_BIND").activationRestricted)
    }

    @Test
    fun frequencyGuidanceSeparatesPhoneBandFromDeviceSupport() {
        assertTrue(ezAdvice(5180).contains("switch to 2.4 GHz"))
        assertTrue(ezAdvice(5955).contains("6 GHz"))
        assertTrue(ezAdvice(2437).contains("connected to 2.4 GHz"))
        assertTrue(ezAdvice(null).contains("unknown"))
        assertNull(wifiBand(-1))
    }

    @Test
    fun apPreparationIsHomeBoundShortLivedAndConsumedOnce() {
        val ticket = ApTicket(7L, "example", 10L)
        assertFalse(ticket.toString().contains("example"))
        assertTrue(ticket.ready(480009L))
        assertEquals("example", ticket.take(7L, 1000L))
        assertNull(ticket.take(7L, 1001L))
        assertNull(ApTicket(7L, "example", 10L).take(9L, 20L))
        assertNull(ApTicket(7L, "example", 10L).take(7L, 480010L))
    }

    @Test
    fun anotherOperationCannotReportAnActivationTimeout() {
        assertFalse(VendorError("Sign in", "1006").message.orEmpty().contains("Pairing"))
        assertFalse(VendorError("Activation", "1007").message.orEmpty().contains("timed out"))
    }

    @Test
    fun timeoutPointsSlowBlinkToApWithoutChangingRouter() {
        val notice = VendorError("Activation", "1006").message.orEmpty()
        assertTrue(notice.contains("slow blink", ignoreCase = true))
        assertTrue(notice.contains("AP"))
    }

    @Test
    fun wifiStepsSurviveTimeoutWithoutClaimingSuccess() {
        val first = WifiStep.WAITING
        assertEquals(first, first.advance("unknown"))
        val found = first.advance("device_find")
        assertEquals(WifiStep.FOUND, found)
        val bound = found.advance("device_bind_success")
        assertEquals(WifiStep.BOUND, bound.advance("device_find"))
        assertEquals(bound, first.advance("device_bind_success"))
        assertTrue(VendorError("Activation", "1006", first).message!!.contains("No discovery"))
        assertTrue(
            VendorError("Activation", "1006", found).message!!.contains("did not confirm binding")
        )
        val error =
            runCatching { runBlocking { call<Unit>("Activation") { fail("1006", bound) } } }
                .exceptionOrNull()
        assertTrue(error is VendorError)
        assertTrue(error!!.message!!.contains("reported binding"))
        assertTrue(error.message!!.contains("Check devices"))
        assertFalse(error.message!!.contains("slow blink"))
    }

    @Test
    fun activationTimeoutExplainsRecovery() {
        val error =
            runCatching { runBlocking { call<Unit>("Activation") { fail("1006") } } }
                .exceptionOrNull()
        assertTrue(error is VendorError)
        val notice = error?.message.orEmpty()
        assertTrue(notice.contains("timed out"))
        assertTrue(notice.contains("Check devices"))
        assertTrue(notice.contains("1006"))
    }
}
