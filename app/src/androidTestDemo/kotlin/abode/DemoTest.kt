// Emulator-only navigation, command isolation, continuity and migration tests.
package abode

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DemoTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun waitText(text: String) {
        ui.waitUntil(15000) {
            ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun checkInventoryKeepsPairingOpenAndCountsDevices() {
        val provider = (ui.activity.application as AbodeApp).provider
        waitText("4.82")
        val snapshot = provider.state.value
        waitText("4.82")
        ui.onNodeWithContentDescription("Add device").performClick()
        waitText("Check devices")
        ui.onNodeWithText("Check devices").performScrollTo().performClick()
        waitText("No new devices")
        ui.onNodeWithText("Try again").performScrollTo().performClick()
        ui.onNodeWithText("My device is ready").performScrollTo().performClick()
        ui.onNodeWithText("Add sample plug").performScrollTo().performClick()
        waitText("Sample plug added")
        ui.onNodeWithText("Check devices").performScrollTo().performClick()
        waitText("1 new device")
        ui.onNodeWithText("View home").performScrollTo().performClick()
        ui.runOnIdle { provider.state.value = snapshot }
        waitText("Energy today")
    }

    @Test
    fun homeAndReportIsolation() {
        waitText("4.82")
        val app = ui.activity.application as AbodeApp
        assertTrue(app.provider.demo)
        assertEquals(2, app.provider.state.value.controls.count { it.hidden })
        val before = app.provider.state.value.controls.associate { it.key to it.last }
        ui.onNodeWithContentDescription("Bedroom Ceiling 1").performScrollTo().performClick()
        ui.activityRule.scenario.recreate()
        ui.waitUntil(5000) {
            app.provider.state.value.controls.single { it.key == "bedroom/1" }.last?.value == false
        }
        val changed =
            app.provider.state.value.controls.filter { before[it.key] != it.last }.map { it.key }
        assertEquals(listOf("bedroom/1"), changed)
        ui.onNodeWithContentDescription("Bedroom Ceiling 1").performScrollTo().performClick()
        ui.waitUntil(5000) {
            app.provider.state.value.controls.single { it.key == "bedroom/1" }.last?.value == true
        }
    }

    @Test
    fun plugSwitchesOnWithOneTap() {
        waitText("4.82")
        val app = ui.activity.application as AbodeApp
        fun geyser() = app.provider.state.value.controls.single { it.title == "Kitchen Geyser" }
        val snapshot = app.provider.state.value
        assertEquals(Kind.PLUG, geyser().kind)
        assertEquals(false, geyser().last?.value)
        ui.onNodeWithContentDescription("Kitchen Geyser").performScrollTo().performClick()
        ui.waitUntil(5000) { geyser().last?.value == true }
        ui.onNodeWithText("Switch on?").assertDoesNotExist()
        ui.onNodeWithContentDescription("Home settings").assertExists()
        ui.runOnIdle { app.provider.state.value = snapshot }
    }

    @Test
    fun rangeSurvivesRecreation() {
        waitText("Energy today")
        ui.onNodeWithText("Energy today").performClick()
        waitText("30 days")
        ui.onNodeWithText("30 days").performClick()
        waitText("126.62 kWh")
        ui.activityRule.scenario.recreate()
        waitText("Daily breakdown")
        ui.onNodeWithText("126.62 kWh").assertExists()
    }

    @Test
    fun noReportNeverConfirmsOrReplays() {
        waitText("4.82")
        val model = ViewModelProvider(ui.activity)[HomeModel::class.java]
        val provider = model.api as Provider
        val count = provider.dispatchCount
        val c = model.controls.first { it.device == "bath" }
        ui.runOnIdle {
            provider.scenario("No report")
            model.commandTimeoutMs = 550
        }
        ui.waitForIdle()
        ui.runOnIdle {
            val current = model.controls.first { it.key == c.key }
            model.send(current, IntentValue(false))
            model.send(current, IntentValue(false))
            assertTrue(c.key in model.pending)
        }
        ui.waitUntil(5000) { model.outcomes[c.key]?.startsWith("Unconfirmed") == true }
        ui.runOnIdle {
            provider.scenario("Normal")
            model.refresh()
            assertEquals(count + 1, provider.dispatchCount)
            assertTrue(model.controls.first { it.key == c.key }.current == true)
            model.commandTimeoutMs = 10000
        }
    }

    @Test
    fun partialSolarPairCanBeRepaired() {
        waitText("4.82")
        val model = ViewModelProvider(ui.activity)[HomeModel::class.java]
        val events = listOf(Rule("other-0/1", "sunset", true), Rule("other-0/1", "sunrise", false))
        val dao = (ui.activity.application as AbodeApp).db.archive()
        runBlocking { events.forEach { dao.delete(it.record(model.session.value.scope)) } }
        ui.waitUntil(5000) { model.rules.none { it.key == "other-0/1" } && !model.busy }
        ui.runOnIdle {
            model.api.scenario("Sunrise failure")
            model.saveRules(events)
        }
        ui.waitUntil(5000) { model.rules.count { it.key == "other-0/1" } == 1 }
        ui.runOnIdle {
            model.api.scenario("Normal")
            model.saveRules(
                events.filter { rule ->
                    model.rules.none { it.key == rule.key && it.event == rule.event }
                }
            )
        }
        ui.waitUntil(5000) { model.rules.count { it.key == "other-0/1" } == 2 }
    }

    @Test
    fun lampIsolationAndPartialRetry() {
        waitText("4.82")
        val model = ViewModelProvider(ui.activity)[HomeModel::class.java]
        val provider = model.api as Provider
        ui.runOnIdle { provider.scenario("White-only Left") }
        ui.waitUntil(5000) { model.lamps[1].rgb == null }
        val other = model.lamps.drop(1).map { it.reports }
        ui.runOnIdle { model.send(model.lamps.first(), IntentValue(brightness = 70)) }
        ui.waitUntil(5000) { model.lamps.first().brightness == 70 && model.pending.isEmpty() }
        assertEquals(other, model.lamps.drop(1).map { it.reports })
        ui.runOnIdle { provider.scenario("Offline Right") }
        ui.waitUntil(5000) { !model.lamps.last().online }
        ui.runOnIdle { model.group(model.lamps, IntentValue(brightness = 30)) }
        ui.waitUntil(5000) { model.pending.isEmpty() && model.failed.size == 1 }
        assertEquals("bulb-2/20", model.failed.single())
        val count = provider.dispatchCount
        ui.runOnIdle { provider.scenario("Normal") }
        ui.waitUntil(5000) { model.lamps.last().online }
        ui.runOnIdle { model.retry() }
        ui.waitUntil(5000) { model.lamps.all { it.brightness == 30 } && model.pending.isEmpty() }
        assertEquals(count + 1, provider.dispatchCount)
        ui.runOnIdle { model.scene(provider.presets.getValue("Read")) }
        ui.waitUntil(5000) {
            model.pending.isEmpty() && model.lamps.map { it.brightness } == listOf(85, 70, 70)
        }
        ui.runOnIdle { model.group(model.lamps, IntentValue(brightness = 45, temperature = 15)) }
        ui.waitUntil(5000) { model.lamps.all { it.brightness == 45 } && model.pending.isEmpty() }
    }

    @Test
    fun quickOffShowsOfflineMember() {
        waitText("4.82")
        val model = ViewModelProvider(ui.activity)[HomeModel::class.java]
        ui.runOnIdle { model.api.scenario("Offline plug") }
        ui.waitUntil(5000) { model.heaters.any { !it.online } }
        ui.runOnIdle { model.group(model.active.filter { it.quick }, IntentValue(false)) }
        ui.waitUntil(5000) { model.pending.isEmpty() && model.outcomes.size == 3 }
        assertEquals(listOf("bath/1"), model.failed)
        assertEquals(2, model.outcomes.values.count { it == "Reported" })
        ui.runOnIdle { model.api.scenario("Normal") }
    }

    @Test
    fun hiddenBoardCanBeRestored() {
        waitText("4.82")
        val model = ViewModelProvider(ui.activity)[HomeModel::class.java]
        val board = model.controls.filter { it.device == "bedroom" }
        val changes =
            board.associate { "hide:" + it.key to "true" } +
                mapOf("name:bedroom/1" to "Renamed ceiling", "order:bedroom/1" to "99")
        ui.runOnIdle { model.change(changes) }
        ui.waitUntil(5000) { model.active.none { it.device == "bedroom" } }
        ui.activityRule.scenario.recreate()
        waitText("Restore")
        assertEquals("Renamed ceiling", model.controls.last().title)
        assertEquals(3, model.active.count { it.device == "kitchen-board" })
        ui.runOnIdle { model.change(changes.mapValues { null }) }
        ui.waitUntil(5000) { model.active.count { it.device == "bedroom" } == 3 }
    }

    @Test
    fun migrationPreservesMeter() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-" + java.util.UUID.randomUUID() + ".db"
        app.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            db.execSQL(
                "CREATE TABLE Bucket (scope TEXT NOT NULL,device TEXT NOT NULL,day TEXT NOT NULL,zone TEXT NOT NULL,source TEXT NOT NULL,value TEXT,quality TEXT NOT NULL,fetched INTEGER NOT NULL,startUtc INTEGER NOT NULL,endUtc INTEGER NOT NULL,unit TEXT NOT NULL,interval TEXT NOT NULL,PRIMARY KEY(scope,device,day,zone,source))"
            )
            db.execSQL(
                "INSERT INTO Bucket VALUES ('test','a','2026-01-01','UTC','Demo','1.2','Measured',1,0,1,'kWh','day')"
            )
            db.version = 1
        }
        val db =
            Room.databaseBuilder(app, DatabaseFile::class.java, name)
                .addMigrations(DatabaseFile.upgrade)
                .build()
        try {
            runBlocking { assertEquals("1.2", db.archive().history("test").first().single().value) }
        } finally {
            db.close()
            app.deleteDatabase(name)
        }
    }
}
