// Render the shared Android renderer with isolated design inputs, never a user's device state.
package abode

import abode.home.*
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class FullRenderTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun nativePages() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("catalogue") == "yes")
        val a = rule.activity
        val dir = File(a.filesDir, "full").apply { check(isDirectory || mkdirs()) }
        val production = args.getString("routes") == "yes"
        val model = ViewModelProvider(a)[HomeModel::class.java]
        rule.waitUntil(12000) {
            model.loaded &&
                model.heaters.isNotEmpty() &&
                model.rules.isNotEmpty() &&
                model.history.isNotEmpty()
        }
        val provider = model.api as Provider
        val count = provider.dispatchCount
        val plug = model.heaters.first()
        val board = model.active.first { it.kind == Kind.BOARD }
        val small = model.active.first { it.kind == Kind.PLUG && !it.heating && !it.balcony }
        val balcony = model.active.first { it.balcony }
        val room = model.session.value.rooms.entries.first { it.value == "Kitchen" }.key.toString()
        data class Destination(
            val route: String,
            val key: String = "",
            val taps: List<String> = emptyList(),
        )
        val extras = args.getString("extra") == "yes"
        if (extras) {
            rule.runOnIdle {
                model.change(
                    mapOf(
                        "group:Evening lights" to model.lamps.joinToString(",") { it.key },
                        "scene:Room reading" to
                            JSONObject()
                                .apply {
                                    model.lamps.forEach { put(it.key, sceneValue(it.snapshot())) }
                                }
                                .toString(),
                    )
                )
            }
            rule.waitUntil(5000) { "scene:Room reading" in model.prefs }
        }
        val additional =
            linkedMapOf(
                "welcome" to Destination("Consent"),
                "homes" to Destination("Homes"),
                "nohome" to Destination("Homes"),
                "createhome" to Destination("Homes", taps = listOf("Create home")),
                "signout" to Destination("SignOut"),
                "group" to Destination("Groups", taps = listOf("Evening lights")),
                "editgroup" to Destination("Groups", taps = listOf("Evening lights", "Edit group")),
                "delgroup" to
                    Destination(
                        "Groups",
                        taps = listOf("Evening lights", "Edit group", "Delete group"),
                    ),
                "editscene" to Destination("Groups", taps = listOf("Edit scenes", "Room reading")),
                "delscene" to
                    Destination(
                        "Groups",
                        taps = listOf("Edit scenes", "Room reading", "Delete scene"),
                    ),
                "failed" to Destination("Home"),
                "removed" to Destination("removed"),
                "mixed" to Destination("Lamp"),
                "result" to Destination("result"),
                "partial" to Destination("Results"),
                "hidden" to Destination("Home"),
                "unconfirmed" to Destination("Recovery"),
                "access" to Destination("Permission"),
                "denied" to Destination("Permission"),
                "discover" to Destination("Search"),
                "found" to Destination("Search"),
                "deleteaccount" to Destination("DeleteAccount"),
                "ruleerror" to Destination("RuleError"),
                "expired" to Destination("Secure"),
                "signin" to Destination("Secure"),
                "register" to Destination("Secure"),
                "forgot" to Destination("Secure"),
                "verify" to Destination("Secure"),
                "password" to Destination("Secure"),
                "loading" to Destination("Home"),
                "offline" to Destination("Recovery"),
                "stale" to Destination("Recovery"),
                "conflict" to Destination("Recovery"),
                "unsupported" to Destination("Recovery"),
                "pending" to Destination("Recovery"),
                "wifi" to Destination("Add"),
                "hotspot" to Destination("Add"),
                "restricted" to Destination("Add"),
                "connecting" to Destination("Add"),
                "paired" to Destination("Add"),
                "inventory" to Destination("Add"),
                "troubleshoot" to Destination("Add", taps = listOf("Pairing help")),
            )
        val cases =
            if (extras) additional
            else
                linkedMapOf(
                    "settings" to Destination("Settings"),
                    "rooms" to Destination("Rooms"),
                    "newroom" to Destination("Rooms", "new"),
                    "room" to Destination("Rooms", room),
                    "editroom" to Destination("Rooms", room, listOf("Edit room")),
                    "deleteroom" to Destination("Rooms", room, listOf("Edit room", "Remove room")),
                    "assign" to Destination("Rooms", room, listOf("Assign devices")),
                    "edit" to Destination("Switches"),
                    "channel" to Destination("Channel", board.key),
                    "allDevices" to Destination("All"),
                    "plug" to Destination("Device", plug.key),
                    "small" to Destination("Device", small.key),
                    "board" to Destination("Device", board.key),
                    "boardinfo" to Destination("Details", board.key),
                    "details" to Destination("Details", plug.key),
                    "deviceSettings" to Destination("DeviceSettings", plug.key),
                    "remove" to Destination("DeviceSettings", plug.key, listOf("Remove device")),
                    "confirm" to Destination("Confirm", small.key),
                    "timer" to Destination("Device", plug.key, listOf("Countdown")),
                    "autooff" to Destination("Device", plug.key, listOf("Automatic shut-off")),
                    "lamp" to Destination("Lamp"),
                    "colour" to Destination("Lamp", taps = listOf("Colour")),
                    "hex" to Destination("Lamp", taps = listOf("Colour", "Custom colour")),
                    "groups" to Destination("Groups"),
                    "newgroup" to Destination("Groups", taps = listOf("New group")),
                    "grouproom" to
                        Destination("Groups", taps = listOf("New group", "Use room members")),
                    "sceneList" to Destination("Groups", taps = listOf("Edit scenes")),
                    "newscene" to Destination("Groups", taps = listOf("New scene")),
                    "energy" to Destination("Energy"),
                    "perEnergy" to Destination("Energy", plug.key),
                    "compare" to Destination("Energy", taps = listOf("Compare periods")),
                    "tariff" to Destination("Energy", taps = listOf("Electricity tariff")),
                    "export" to Destination("Energy", taps = listOf("Export readings")),
                    "coverage" to Destination("Energy", small.key, listOf("View coverage")),
                    "gaps" to Destination("Energy", small.key),
                    "balcony" to Destination("Device", balcony.key),
                    "routines" to Destination("Schedule"),
                    "newrule" to Destination("Schedule", taps = listOf("New automation")),
                    "rule" to Destination("Schedule", taps = listOf("Sunset")),
                    "delrule" to
                        Destination("Schedule", taps = listOf("Sunset", "Delete schedule")),
                    "target" to
                        Destination("Schedule", plug.key, listOf("New automation", plug.title)),
                    "location" to Destination("Location"),
                    "timezone" to Destination("Zone"),
                    "away" to Destination("Away"),
                    "awayselect" to Destination("Choose"),
                    "quick" to
                        Destination(
                            "Away",
                            taps =
                                listOf(
                                    "Quick off · " +
                                        model.active.count {
                                            it.quick && it.current(model.now) == true
                                        }
                                ),
                        ),
                    "alerts" to Destination("Alerts"),
                    "notifications" to Destination("Notifications"),
                    "managehome" to Destination("Manage"),
                    "permission" to Destination("Manage", taps = listOf("Use location")),
                    "account" to Destination("Account"),
                    "privacy" to Destination("Privacy"),
                    "diagnostics" to Destination("Diagnostics"),
                    "about" to Destination("About"),
                    "appearance" to Destination("Appearance"),
                    "widgets" to Destination("Widgets"),
                    "widgetdone" to Destination("Widgets", taps = listOf("Preview placement")),
                )
        val ids =
            args.getString("ids")?.split(",")
                ?: if (production) cases.keys.toList() else designScreenIds
        val scale = args.getString("scale")?.toFloat() ?: 1f
        val widths =
            args.getString("widths")?.split(",")?.map { it.toInt() } ?: listOf(398, 319, 838)
        rule.runOnUiThread { a.setContent {} }
        rule.waitForIdle()
        val parent = a.findViewById<FrameLayout>(android.R.id.content)
        for (w in widths) for (dark in listOf(false, true)) {
            val theme = if (dark) "dark" else "light"
            val h = if (scale > 1.2f) 3200 else 2200
            for (id in ids) {
                val page = if (production) null else designScreen(id)
                val file = File(dir, "$w-$theme-$id.png")
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                var bottom = h
                val session = model.session.value
                val testSession =
                    when (id) {
                        "welcome" -> Session("Consent")
                        "nohome",
                        "createhome" -> Session("Homes")
                        "homes" -> Session("Homes", homes = mapOf(1L to session.name))
                        "failed",
                        "loading" ->
                            session.copy(
                                controls = emptyList(),
                                inventoryFailed = id == "failed",
                                refresh = 0,
                            )
                        else -> session
                    }
                val control =
                    when (id) {
                        "offline" -> plug.copy(online = false)
                        "stale" -> plug.copy(reports = emptyMap())
                        "conflict" ->
                            plug.copy(
                                reports =
                                    plug.reports + (plug.relay to Reading(false, model.now, "Demo"))
                            )
                        "unsupported" -> plug.copy(kind = Kind.UNKNOWN)
                        else -> plug
                    }
                val flow =
                    if (extras && cases.getValue(id).route == "Add")
                        rule.runOnIdle {
                            model.enterPairing().also { f ->
                                when (id) {
                                    "wifi" -> f.ready = true
                                    "hotspot" -> {
                                        f.choose("AP")
                                        f.ready = true
                                        f.ticket =
                                            ApTicket(1, "test", SystemClock.elapsedRealtime())
                                    }
                                    "restricted" -> f.restricted = true
                                    "connecting" ->
                                        f.submit { kotlinx.coroutines.awaitCancellation() }
                                    "paired" -> {
                                        f.ready = true
                                        f.activate()
                                    }
                                    "inventory" -> f.checkDevices()
                                }
                            }
                        }
                    else null
                val controls = model.controls
                if (extras)
                    rule.runOnIdle {
                        when (id) {
                            "hidden" -> model.controls = controls.map { it.copy(hidden = true) }
                            "mixed" -> {
                                val last = model.lamps.last()
                                model.controls =
                                    controls.map {
                                        if (it != last) it
                                        else it.copy(schema = it.schema - requireNotNull(it.rgb).id)
                                    }
                            }
                            "unconfirmed",
                            "result",
                            "partial" -> {
                                // Offline and absent members fail locally before transport
                                // dispatch.
                                val unavailable = model.heaters.map { it.copy(online = false) }
                                model.controls = unavailable.dropLast(1)
                                model.group(unavailable, IntentValue(false))
                                model.controls = controls
                                if (id != "unconfirmed") {
                                    model.outcomes[unavailable.last().key] = "Reported"
                                }
                            }
                        }
                    }
                if (extras && id == "pending")
                    rule.runOnIdle {
                        model.pending[plug.key] = Operation(mapOf(plug.relay to false), model.now)
                    }
                val view = rule.runOnUiThread { ComposeView(a) }
                try {
                    rule.runOnUiThread {
                        parent.addView(view, FrameLayout.LayoutParams(w, h))
                        view.setContent {
                            CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                                MaterialTheme(if (dark) darkColorScheme() else lightColorScheme()) {
                                    if (page != null)
                                        AbodePage(
                                            page,
                                            {},
                                            palette = abodePalette(dark),
                                            demo = true,
                                        )
                                    else
                                        CompositionLocalProvider(
                                            LocalModel provides model,
                                            LocalSession provides
                                                (if (flow == null) testSession
                                                else model.session.collectAsState().value),
                                            LocalDesign provides abodePalette(dark),
                                            LocalBack provides { error("Unexpected back") },
                                            LocalOpen provides
                                                { _, _ ->
                                                    error("Unexpected navigation")
                                                },
                                        ) {
                                            val dest = cases.getValue(id)
                                            when (dest.route) {
                                                "Consent",
                                                "Homes" -> Onboarding()
                                                "Home" -> Dashboard()
                                                "removed" -> DevicePages("removed", plug.key, null)
                                                "result" -> AwayPages("result", "")
                                                "RuleError" -> RuleErrorPage {}
                                                "DeleteAccount" -> DeleteAccountPage {}
                                                "Secure" -> AccountForm(id, {}, {})
                                                "Permission" ->
                                                    NearbyPermissionPage(
                                                        id == "denied",
                                                        "",
                                                        {},
                                                        {},
                                                        {},
                                                    )
                                                "Search" -> {
                                                    val devices =
                                                        if (id == "found")
                                                            listOf(
                                                                NearbyDevice(1, "Smart plug"),
                                                                NearbyDevice(
                                                                    2,
                                                                    "Setup hotspot",
                                                                    true,
                                                                ),
                                                            )
                                                        else emptyList()
                                                    NearbyResultsPage(
                                                        Discovery(true, devices),
                                                        "",
                                                        {},
                                                        {},
                                                        {},
                                                        {},
                                                    )
                                                }
                                                "Recovery" ->
                                                    DevicePages("Recovery", plug.key, control)
                                                "Add" -> AddDevice(requireNotNull(flow))
                                                else ->
                                                    FeaturePage(
                                                        dest.route,
                                                        dest.key,
                                                        model.controls.find { it.key == dest.key },
                                                    )
                                            }
                                        }
                                }
                            }
                        }
                        view.measure(
                            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
                        )
                        view.layout(0, 0, w, h)
                    }
                    if (production) {
                        val dest = cases.getValue(id)
                        for (text in dest.taps) rule
                            .onNode(hasText(text) and hasClickAction())
                            .performClick()
                        if (id == "mixed")
                            rule.onNodeWithContentDescription("#FF8277").performClick()
                        rule.onNodeWithTag("abode-" + id).assertExists()
                        if (dest.route == "Secure") {
                            val fields =
                                when (id) {
                                    "expired" -> 0
                                    "password",
                                    "signin" -> 2
                                    else -> 1
                                }
                            rule.onAllNodes(hasSetTextAction()).assertCountEquals(fields)
                            rule.runOnIdle {
                                check(
                                    a.window.attributes.flags and
                                        WindowManager.LayoutParams.FLAG_SECURE != 0
                                )
                            }
                            // Verify the actual form without drawing a protected window to a file.
                            bitmap.recycle()
                            continue
                        }
                        if (id == "paired")
                            rule.waitUntil(5000) {
                                rule
                                    .onAllNodes(hasSetTextAction())
                                    .fetchSemanticsNodes()
                                    .isNotEmpty()
                            }
                    }
                    rule.runOnUiThread {
                        view.measure(
                            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
                        )
                        view.layout(0, 0, w, h)
                        view.draw(Canvas(bitmap))
                    }
                } finally {
                    rule.runOnUiThread {
                        view.disposeComposition()
                        parent.removeView(view)
                        if (extras && id == "pending") model.pending.remove(plug.key)
                        if (extras && id in setOf("hidden", "mixed")) model.controls = controls
                        if (extras && id in setOf("unconfirmed", "result", "partial")) {
                            model.outcomes.clear()
                        }
                        if (flow != null) {
                            model.exitPairing()
                            if (id == "paired") model.session.value = session
                        }
                    }
                }
                val pixels = IntArray(w * h)
                bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
                val bg = pixels[0]
                val end = pixels.indexOfLast { it != bg }
                check(end > w * 40) { "Empty capture $id" }
                bottom = (end / w + 23).coerceAtMost(h)
                val image = Bitmap.createBitmap(bitmap, 0, 0, w, bottom)
                file.outputStream().use {
                    check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
                if (image !== bitmap) image.recycle()
                bitmap.recycle()
            }
        }
        check(provider.dispatchCount == count) { "Rendering sent a command" }
    }
}
