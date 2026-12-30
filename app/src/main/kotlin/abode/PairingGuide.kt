// Local pairing guidance and single-use AP preparation. Never persist or log a ticket.
package abode

class ApTicket(private val home: Long, token: String, private val issuedAt: Long) {
    private var value: String? = token.also { require(it.isNotBlank()) }

    // Allow time for commissioning before the ten-minute cloud deadline.
    fun ready(now: Long) = value != null && now - issuedAt in 0L until 480_000L

    fun take(homeId: Long, now: Long): String? {
        val result = if (homeId == home && ready(now)) value else null
        value = null
        return result
    }
}

fun wifiBand(mhz: Int?): String? =
    when (mhz ?: 0) {
        in 2400..2500 -> "2.4 GHz"
        in 4900..5924 -> "5 GHz"
        in 5925..7125 -> "6 GHz"
        else -> null
    }

fun ezAdvice(mhz: Int?): String =
    when (val band = wifiBand(mhz)) {
        "2.4 GHz" -> "Phone connected to 2.4 GHz. Check that the device is in EZ mode."
        null ->
            "Wi-Fi band unknown. For 2.4 GHz devices, connect your phone to 2.4 GHz before starting EZ."
        else ->
            "Phone connected to $band. For 2.4 GHz devices, switch to 2.4 GHz or use AP mode if supported."
    }
