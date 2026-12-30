// Format live and demonstration reports without converting unknown values to zero.
package abode

import java.math.BigDecimal
import java.text.NumberFormat
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

fun watts(n: BigDecimal?) =
    if (n == null) "W unavailable" else NumberFormat.getNumberInstance(Locale.US).format(n) + " W"

fun time(at: Long, zone: ZoneId) =
    if (at <= 0) "Time unknown"
    else
        Instant.ofEpochMilli(at).atZone(zone).format(DateTimeFormatter.ofPattern("d MMM, HH:mm:ss"))

fun Control.status(now: Long) =
    when {
        !online -> "Offline · unknown"
        current(now) == true -> "On"
        current(now) == false -> "Off"
        last != null -> "Stale · unknown"
        else -> "Unknown"
    }
