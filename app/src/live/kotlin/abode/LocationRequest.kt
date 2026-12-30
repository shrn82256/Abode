// Request one approximate location only after a separate user gesture and Android grant.
package abode

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat

internal fun requestHomeLocation(
    ctx: Context,
    signal: CancellationSignal,
    done: (Location?) -> Unit,
) {
    if (
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
    ) {
        done(null)
        return
    }
    try {
        val manager = ctx.getSystemService(LocationManager::class.java)
        val provider =
            listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).firstOrNull {
                manager.isProviderEnabled(it)
            }
        if (provider == null) {
            done(null)
            return
        }
        LocationManagerCompat.getCurrentLocation(
            manager,
            provider,
            signal,
            ContextCompat.getMainExecutor(ctx),
        ) {
            if (!signal.isCanceled) done(it)
        }
    } catch (e: SecurityException) {
        Log.w("Abode", "Could not request home location. Permission changed.")
        done(null)
    } catch (e: IllegalArgumentException) {
        Log.w("Abode", "Could not request home location. Provider unavailable.")
        done(null)
    }
}
