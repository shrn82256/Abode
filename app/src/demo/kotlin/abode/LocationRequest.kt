// Offline demo never requests device location.
package abode

import android.content.Context
import android.location.Location
import android.os.CancellationSignal

internal fun requestHomeLocation(
    ctx: Context,
    signal: CancellationSignal,
    done: (Location?) -> Unit,
) {
    if (!signal.isCanceled) done(null)
}
