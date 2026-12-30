// Privacy-preserving widget and best-effort, read-only device checks while signed in.
package abode

import abode.app.R
import android.Manifest
import android.app.*
import android.appwidget.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.*
import androidx.work.*
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

private const val CHANNEL = "monitor"
private const val NOTIFICATION = 231

private fun launchHome(ctx: Context) =
    PendingIntent.getActivity(
        ctx,
        0,
        Intent(ctx, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

class HomeWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, manager: AppWidgetManager, ids: IntArray) {
        show(ctx, ctx.getString(R.string.abode_name) + " · Open to refresh")
    }

    companion object {
        fun show(ctx: Context, label: String) {
            val view = RemoteViews(ctx.packageName, R.layout.home_widget)
            view.setTextViewText(R.id.summary, label)
            view.setOnClickPendingIntent(R.id.summary, launchHome(ctx))
            AppWidgetManager.getInstance(ctx)
                .updateAppWidget(ComponentName(ctx, HomeWidget::class.java), view)
        }
    }
}

fun monitor(app: AbodeApp, items: List<Control>, prefs: Options, now: Long) {
    val chosen = items.filter { it.quick && !it.hidden }
    val active = chosen.count { it.current(now) == true }
    val unknown = chosen.count { it.current(now) == null }
    val title = app.getString(R.string.abode_name)
    val snapshot =
        if (chosen.isEmpty()) "Open home"
        else "$active on · $unknown unknown\nChecked " + time(now, java.time.ZoneId.systemDefault())
    val widget = items.firstOrNull { !it.hidden && it.key == prefs["widget"] }
    val summaryText =
        if (widget == null) snapshot
        else
            widget.title +
                " · " +
                widget.status(now) +
                if (prefs["widgetSize"] == "1")
                    "\n" +
                        watts(widget.metric("cur_power", now)) +
                        " · " +
                        time(widget.last?.at ?: 0, java.time.ZoneId.systemDefault())
                else ""
    HomeWidget.show(app, "$title · $summaryText")
    val nm = app.getSystemService(NotificationManager::class.java)
    val alerted = app.getSharedPreferences("monitor", Context.MODE_PRIVATE)
    val minutes = prefs["minutes"]?.toIntOrNull() ?: 60
    val reasons =
        chosen.mapNotNull { c ->
            val name = "since:" + c.key
            if (c.current(now) != true) {
                if (alerted.contains(name)) alerted.edit().remove(name).apply()
                if (!c.online && prefs["offlineAlerts"] != "false") "Offline" else null
            } else {
                val since = alerted.getLong(name, now)
                if (!alerted.contains(name)) alerted.edit().putLong(name, now).apply()
                if (prefs["longAlerts"] != "false" && now - since >= minutes * 60000L)
                    "Long-running"
                else null
            }
        }
    if (prefs["alerts"] != "true" || reasons.isEmpty()) {
        nm.cancel(NOTIFICATION)
        alerted.edit().remove("last").apply()
        return
    }
    if (
        Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
    )
        return
    val summary = reasons.sorted().joinToString()
    if (alerted.getString("last", null) == summary) return
    nm.createNotificationChannel(
        NotificationChannel(CHANNEL, "Appliance checks", NotificationManager.IMPORTANCE_DEFAULT)
    )
    val notification =
        NotificationCompat.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.abode_notification)
            .setContentTitle("$title · Review selected appliances")
            .setContentText(reasons.distinct().joinToString())
            .setContentIntent(launchHome(app))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
    nm.notify(NOTIFICATION, notification)
    alerted.edit().putString("last", summary).apply()
}

fun scheduleSync(app: AbodeApp, enabled: Boolean) {
    val work = WorkManager.getInstance(app)
    if (enabled) {
        val request =
            PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .build()
        work.enqueueUniquePeriodicWork("inventory", ExistingPeriodicWorkPolicy.KEEP, request)
    } else {
        work.cancelUniqueWork("inventory")
        app.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION)
        app.getSharedPreferences("monitor", Context.MODE_PRIVATE).edit().clear().apply()
        HomeWidget.show(app, app.getString(R.string.abode_name) + " · Open home")
    }
}

class RefreshWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as AbodeApp
        val api = app.provider
        val scope = api.state.value.scope
        if (scope.isBlank() || api.demo || api.state.value.pairing) return Result.success()
        return try {
            withContext(Dispatchers.Main) { api.refresh() }
            if (scope != api.state.value.scope) return Result.success()
            val prefs =
                app.settings.data
                    .first()
                    .asMap()
                    .filterKeys { it.name.startsWith("$scope:") }
                    .mapKeys { it.key.name.removePrefix("$scope:") }
                    .mapValues { it.value.toString() }
            val zone = java.time.ZoneId.of(prefs["zone"] ?: "Asia/Kolkata")
            val s = api.state.value
            if (s.scope != scope) return Result.success()
            monitor(app, decorate(s.controls, prefs), prefs, System.currentTimeMillis())
            val rows = api.history(zone, java.time.LocalDate.now(zone))
            if (rows.isNotEmpty() && scope == api.state.value.scope) app.db.archive().store(rows)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Abode", "Background refresh unavailable (${e.javaClass.simpleName})")
            if (e is java.io.IOException && runAttemptCount < 2) Result.retry()
            else Result.failure()
        }
    }
}
