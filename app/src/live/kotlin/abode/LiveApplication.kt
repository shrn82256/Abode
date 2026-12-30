// Defer Tuya's activity callbacks until consent and successful SDK initialisation.
package abode

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.Looper
import com.thingclips.smart.optimus.sdk.OptimusLifecycle

class LiveApplication : AbodeApp() {
    private val pending = PendingActivities()
    private var attached = false

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(pending)
    }

    internal fun attachOptimus() {
        check(Looper.myLooper() == Looper.getMainLooper())
        if (attached) return
        val callbacks = OptimusLifecycle()
        unregisterActivityLifecycleCallbacks(pending)
        registerActivityLifecycleCallbacks(callbacks)
        attached = true
        pending.handoff(callbacks)
    }
}

// Optimus 7.11.0 counts create/destroy pairs. Include activities already open at
// consent so that a later fold, rotation or task close cannot unbalance its count.
internal class PendingActivities : Application.ActivityLifecycleCallbacks {
    private val open = linkedSetOf<Activity>()

    override fun onActivityCreated(activity: Activity, state: Bundle?) {
        open.add(activity)
    }

    override fun onActivityDestroyed(activity: Activity) {
        open.remove(activity)
    }

    fun handoff(callbacks: Application.ActivityLifecycleCallbacks) {
        val current = open.toList()
        open.clear()
        current.forEach { callbacks.onActivityCreated(it, null) }
    }

    override fun onActivityStarted(activity: Activity) = Unit

    override fun onActivityResumed(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
}
