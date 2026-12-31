// Theme and widget preferences, away checks, Android notification access and per-device results.
package abode

import abode.home.UiPart
import abode.home.usesSystemColours
import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

@Composable
internal fun Personalise(page: String) {
    val m = vm
    val leave = LocalBack.current
    val ctx = LocalContext.current
    if (page == "Appearance") {
        var accent by rememberSaveable { mutableStateOf(m.prefs["accent"] ?: "#007D70") }
        val dynamic = usesSystemColours(m.prefs, Build.VERSION.SDK_INT)
        Screen(
            "appearance",
            "Appearance",
            left = {
                meter(m, m.metered, Range.TODAY, "Preview · Energy today")
                title("Theme")
                panel {
                    listOf("Light", "Dark", "AMOLED", "System").forEachIndexed { i, t ->
                        choice(
                            t,
                            icon = listOf("Sun", "Moon", "Contrast", "Smartphone")[i],
                            on = (m.prefs["theme"] ?: "System") == t,
                        ) {
                            m.set("theme", t)
                        }
                    }
                }
            },
            right = {
                title("Accent colour")
                panel {
                    choice("Abode teal", icon = "Droplets", on = !dynamic && "accent" !in m.prefs) {
                        m.change(mapOf("dynamic" to "false", "accent" to null))
                    }
                    if (Build.VERSION.SDK_INT >= 31)
                        choice(
                            "Use system colour palette",
                            icon = "Palette",
                            tone = "sky",
                            on = dynamic,
                            kind = "toggle",
                        ) {
                            m.set("dynamic", (!dynamic).toString())
                        }
                    field("Custom accent · #RRGGBB", accent) { accent = it.take(7) }
                    soft("Use accent", "Pipette", hex(accent) != null) {
                        m.change(mapOf("dynamic" to "false", "accent" to accent))
                    }
                }
                note(
                    "System colours follow your phone’s palette. Accent contrast adapts to the theme."
                )
                button("Apply appearance", "Check", run = leave)
            },
        )
        return
    }
    val plugs = m.active.filter { it.kind == Kind.PLUG }
    var selected by rememberSaveable {
        mutableStateOf(m.prefs["widget"] ?: plugs.firstOrNull()?.key)
    }
    val c = plugs.find { it.key == selected }
    var size by rememberSaveable { mutableIntStateOf(if (m.prefs["widgetSize"] == "1") 1 else 0) }
    var place by rememberSaveable { mutableStateOf(false) }
    val back: () -> Unit = { if (place) place = false else leave() }
    val manager = AppWidgetManager.getInstance(ctx)
    val open = LocalOpen.current
    Screen(
        if (place) "widgetdone" else "widgets",
        if (place) "Widget placement" else "Home screen widget",
        back = back,
        left = {
            if (!place) title("Widget preview")
            if (c != null)
                part(
                    UiPart(
                        "widget",
                        c.title,
                        c.status(m.now) +
                            if (size == 1) " · " + watts(c.metric("cur_power", m.now)) else "",
                        m.prefs.look(c).icon,
                        click { open("Device", c.key) },
                        m.prefs.look(c).tone,
                        value = size.toString(),
                    )
                )
            else note("Choose a visible plug. The default widget shows your away check summary.")
            if (!place) options(listOf("Compact", "Detailed"), size) { size = it }
        },
        right = {
            if (place) {
                note(
                    "Android asks you to confirm placement. The widget opens Abode and never operates a relay. This selection applies to all Abode widgets."
                )
                button("Request placement", "Plus", manager.isRequestPinAppWidgetSupported) {
                    m.change(mapOf("widget" to selected, "widgetSize" to size.toString()))
                    if (
                        !manager.requestPinAppWidget(
                            ComponentName(ctx, HomeWidget::class.java),
                            null,
                            null,
                        )
                    )
                        m.message = "Use your launcher’s widget picker."
                    else leave()
                }
                soft("Done", run = leave)
            } else {
                title("Choose a plug")
                panel {
                    plugs.forEach { d ->
                        val look = m.prefs.look(d)
                        choice(d.title, d.room, look.icon, look.tone, on = d.key == selected) {
                            selected = d.key
                        }
                    }
                }
                button("Preview placement", "PanelsTopLeft") { place = true }
                soft("Use away summary") {
                    m.set("widget", null)
                    selected = null
                }
            }
        },
    )
}

@Composable
internal fun AwayPages(page: String, id: String) {
    val m = vm
    val open = LocalOpen.current
    val leave = LocalBack.current
    val ctx = LocalContext.current
    val eligible = m.active.filter { it.kind == Kind.PLUG || (it.quick && it.kind != Kind.UNKNOWN) }
    val chosen = eligible.filter { it.quick }
    val on = chosen.filter { it.current == true }
    var selection by rememberSaveable { mutableStateOf(chosen.map { it.key }) }
    var step by rememberSaveable { mutableStateOf(page) }
    val back: () -> Unit = { if (step == page) leave() else step = page }
    val manager = NotificationManagerCompat.from(ctx)
    var allowed by remember { mutableStateOf(manager.areNotificationsEnabled()) }
    LifecycleResumeEffect(Unit) {
        allowed = manager.areNotificationsEnabled()
        onPauseOrDispose {}
    }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            allowed = it
            if (!it) m.message = "Notification access denied. Check Android settings."
        }
    fun permissions() {
        if (!allowed && Build.VERSION.SDK_INT >= 33)
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else
            ctx.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            )
    }
    val enabled = m.prefs["alerts"] == "true"
    val alert = if (!enabled) "Off" else if (!allowed) "Blocked by Android" else "On"
    var long by rememberSaveable { mutableStateOf(enabled && m.prefs["longAlerts"] != "false") }
    var offline by rememberSaveable {
        mutableStateOf(enabled && m.prefs["offlineAlerts"] != "false")
    }
    var minutes by rememberSaveable { mutableStateOf(m.prefs["minutes"] ?: "60") }
    when (step) {
        "Notifications" ->
            Screen(
                "notifications",
                "Notifications",
                left = {
                    banner(
                        "Stay informed",
                        "Allow Android notifications for the alerts you select.",
                        "BellRing",
                        "gold",
                    )
                    panel {
                        choice("Allow notifications", on = allowed, kind = "toggle") {
                            permissions()
                        }
                    }
                    row("Android settings", icon = "Settings2") {
                        ctx.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                        )
                    }
                },
                right = { button("Done", "Check", run = back) },
            )
        "Threshold",
        "Alerts" ->
            Screen(
                "alerts",
                "Device alerts",
                left = {
                    panel {
                        choice("Long-running plugs", icon = "Timer", on = long, kind = "toggle") {
                            long = !long
                        }
                        slider(
                            "Alert after",
                            minutes.toIntOrNull() ?: 60,
                            " min",
                            "Clock3",
                            "duration",
                        ) {
                            minutes = it.toString()
                        }
                        field("Minutes · 1–1440", minutes, "number") {
                            minutes = it.filter(Char::isDigit).take(4)
                        }
                        choice("Offline devices", icon = "WifiOff", on = offline, kind = "toggle") {
                            offline = !offline
                        }
                    }
                    link("Monitored appliances", "Plug", "Choose", open, "${chosen.size} selected")
                },
                right = {
                    link(
                        "Notification access",
                        "Bell",
                        "Notifications",
                        open,
                        if (allowed) "Allowed" else "Blocked",
                    )
                    note("Phone alerts may be delayed. They cannot shut down a device.")
                    button("Save alerts", "Check", minutes.toIntOrNull() in 1..1440) {
                        m.change(
                            mapOf(
                                "alerts" to (long || offline).toString(),
                                "longAlerts" to long.toString(),
                                "offlineAlerts" to offline.toString(),
                                "minutes" to minutes,
                            )
                        )
                        if ((long || offline) && !allowed) permissions() else leave()
                    }
                },
            )
        "Choose" ->
            Screen(
                "awayselect",
                "Choose appliances",
                left = {
                    panel {
                        eligible.forEach { d ->
                            val look = m.prefs.look(d)
                            choice(
                                d.title,
                                d.room,
                                look.icon,
                                look.tone,
                                on = d.key in selection,
                            ) {
                                selection =
                                    if (d.key in selection) selection - d.key else selection + d.key
                            }
                        }
                    }
                },
                right = {
                    note("Quick off will request OFF only for selected appliances reporting on.")
                    button("Save selection", "Check") {
                        m.change(
                            eligible.associate {
                                "quick:" + it.key to (it.key in selection).toString()
                            }
                        )
                        back()
                    }
                },
            )
        "quick" -> {
            val targets = on.filter { it.key in selection }
            Screen(
                "quick",
                "Switch off?",
                back = back,
                left = {
                    banner(
                        "Review devices",
                        "Check every appliance before sending the switch-off request.",
                        "PowerOff",
                    )
                    panel {
                        targets.forEach {
                            val look = m.prefs.look(it)
                            row(it.title, it.room, look.icon, look.tone)
                        }
                    }
                },
                right = {
                    button(
                        "Switch off selected",
                        "PowerOff",
                        targets.isNotEmpty() && targets.none { it.key in m.pending },
                    ) {
                        selection = targets.map { it.key }
                        m.group(targets, IntentValue(false))
                        step = "result"
                    }
                    soft("Cancel", run = back)
                },
            )
        }
        "result",
        "Results" -> {
            val partial = step == "Results"
            val keys = if (partial) m.lastGroup.toList() else selection
            val reports = keys.count { m.outcomes[it] == "Reported" && it !in m.pending }
            Screen(
                if (partial) "partial" else "result",
                if (partial) "Group result" else "Quick off results",
                back = back,
                left = {
                    banner(
                        "$reports of ${keys.size} updated",
                        "Only device reports confirm a request.",
                        "Activity",
                        if (reports == keys.size) "mint" else "gold",
                    )
                    panel {
                        keys.forEach { k ->
                            val d = m.controls.find { it.key == k }
                            val look = d?.let(m.prefs::look)
                            row(
                                d?.title ?: "Missing device",
                                if (k in m.pending) "Pending" else m.outcomes[k] ?: "Unconfirmed",
                                look?.icon ?: "CircleAlert",
                                look?.tone.orEmpty(),
                            )
                        }
                    }
                },
                right = {
                    note("Relay state does not verify physical isolation.")
                    if (keys.any { it in m.failed })
                        soft("Retry failed", "RefreshCw") { m.retry(keys.toSet()) }
                    button("Done", "Check", run = back)
                },
            )
        }
        else ->
            Screen(
                if (eligible.isEmpty()) "noaway" else "away",
                "Away check",
                left = {
                    if (eligible.isEmpty()) {
                        banner(
                            "No appliances to check",
                            "Connect a plug to review its last reported state and request a switch-off when you’re away.",
                            "ShieldCheck",
                            "mint",
                        )
                        button("Add device", "Plus") { open("Add", "") }
                    } else {
                        hero(
                            "${on.size} of ${chosen.size} on",
                            "${chosen.count{it.current==null}} unknown",
                            "ShieldCheck",
                        )
                        title("Appliances", "Choose") { open("Choose", "") }
                        panel {
                            chosen.forEach { d ->
                                power(
                                    d,
                                    m,
                                    d.status(m.now) + " · " + time(d.last?.at ?: 0, m.zone),
                                ) {
                                    open("Device", d.key)
                                }
                            }
                        }
                        button("Quick off · ${on.size}", "PowerOff", on.isNotEmpty()) {
                            selection = on.map { it.key }
                            step = "quick"
                        }
                    }
                },
                right = {
                    if (eligible.isNotEmpty()) title("Preferences")
                    link("Device alerts", "Bell", "Alerts", open, alert, "gold")
                    note(
                        "Alerts may be delayed and cannot turn off a device. Relay reports cannot verify physical isolation. No location tracking."
                    )
                },
            )
    }
}
