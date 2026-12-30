// Exercise the production navigation graph, transient pairing attempts and relay-safe demo
// controls.
package abode

import abode.home.checks.verifyTimeoutIsolation
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class RepairTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val model
        get() = ViewModelProvider(ui.activity)[HomeModel::class.java]

    private lateinit var original: Session

    @Before
    fun rememberHome() {
        waitText("Heating today")
        original = model.session.value
    }

    @After
    fun restoreHome() {
        if (::original.isInitialized)
            ui.runOnIdle {
                model.exitPairing()
                (model.api as Provider).beforeRefresh = {}
                (model.api as Provider).afterReport = {}
                model.session.value = original
            }
    }

    private fun waitText(text: String) {
        ui.waitUntil(12000) {
            ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        ui.waitForIdle()
    }

    private fun tap(text: String) = ui.onNodeWithText(text).performScrollTo().performClick()

    @Test
    fun offReportReleasesPlugWhileAcknowledgementIsMissing() {
        val m = model
        val provider = m.api as Provider
        val plug = original.controls.single { it.device == "other-0" }
        val ack = CompletableDeferred<Unit>()
        val count = provider.dispatchCount
        try {
            ui.runOnIdle {
                provider.afterReport = { ack.await() }
                provider.state.value = original.copy(controls = listOf(plug))
            }
            waitText(plug.title)
            icon(plug.title)
            ui.waitUntil(4000) { m.controls.single().last?.value == false }
            ui.waitForIdle()
            ui.onNodeWithText("Pending").assertDoesNotExist()
            ui.onNodeWithContentDescription(plug.title).assertIsOff()
            assertEquals("Reported", m.outcomes[plug.key])
            assertEquals(count + 1, provider.dispatchCount)
        } finally {
            ack.complete(Unit)
        }
    }

    @Test
    fun offTimeoutReleasesPlugBeforeSlowRefresh() {
        val m = model
        val provider = m.api as Provider
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        val count = provider.dispatchCount
        try {
            ui.runOnIdle {
                provider.scenario("No report")
                provider.beforeRefresh = {
                    started.complete(Unit)
                    gate.await()
                }
                m.commandTimeoutMs = 650
            }
            ui.waitForIdle()
            icon("Bathroom Geyser, On")
            ui.waitUntil(4000) { started.isCompleted }
            ui.waitForIdle()
            ui.onNodeWithContentDescription("Bathroom Geyser, Pending").assertDoesNotExist()
            assertTrue(m.pending.isEmpty())
            assertTrue(m.outcomes["bath/1"]?.startsWith("Unconfirmed") == true)
            ui.runOnIdle {
                val snapshot = provider.state.value
                val late = Reading(false, System.currentTimeMillis(), "Report")
                provider.state.value =
                    snapshot.copy(
                        controls =
                            snapshot.controls.map {
                                if (it.key == "bath/1")
                                    it.copy(reports = it.reports + ("1" to late))
                                else it
                            }
                    )
            }
            ui.waitUntil(4000) { m.outcomes["bath/1"] == "Reported" }
            ui.onNodeWithContentDescription("Bathroom Geyser, Off").assertExists()
            assertTrue(m.failed.isEmpty())
            assertEquals(count + 1, provider.dispatchCount)
        } finally {
            gate.complete(Unit)
            ui.runOnIdle { provider.scenario("Normal") }
        }
    }

    private fun icon(text: String) =
        ui.onNodeWithContentDescription(text).performScrollTo().performClick()

    private fun empty(): HomeModel {
        waitText("4.82")
        val m = model
        ui.runOnIdle {
            m.session.value =
                m.session.value.copy(controls = emptyList(), refresh = System.currentTimeMillis())
        }
        waitText("Welcome home")
        return m
    }

    @Test
    fun timeoutBelongsOnlyToOneDestination() {
        val m = empty()
        val calls = (m.api as Provider).dispatchCount
        lateinit var first: PairSession
        ui.verifyTimeoutIsolation(
            triggerTimeout = {
                tap("Add device")
                waitText("Device type")
                tap("Smart plug")
                waitText("My device is ready")
                ui.runOnIdle {
                    first = requireNotNull(m.pairing)
                    first.submit { throw FakeActivationTimeout() }
                }
                waitText("Troubleshooting")
            },
            home = {
                icon("Back")
                waitText("Welcome home")
            },
            settings = {
                icon("Home settings")
                waitText("Time zone")
            },
            groups = {
                tap("Groups & scenes")
                waitText("How it works")
            },
            away = {
                tap("Away check")
                waitText("No appliances to check")
            },
            newAttempt = {
                tap("Add device")
                waitText("Device type")
                tap("Smart plug")
                waitText("My device is ready")
            },
            emitLateFailureForFirstAttempt = {
                ui.runOnIdle {
                    assertNotEquals(first.sessionId, m.pairing?.sessionId)
                    first.submit { throw FakeActivationTimeout() }
                }
            },
        )
        assertEquals(calls, (m.api as Provider).dispatchCount)
    }

    @Test
    fun retryRequiresOneCompletedCheckAndNeverBindsOnRecreation() {
        val m = empty()
        tap("Add device")
        waitText("Device type")
        tap("Smart plug")
        waitText("My device is ready")
        val f = requireNotNull(m.pairing)
        var checks = 0
        var binds = 0
        val gate = CompletableDeferred<Unit>()
        ui.runOnIdle {
            f.submit {
                binds++
                throw FakeActivationTimeout()
            }
        }
        waitText("Troubleshooting")
        ui.runOnIdle {
            (m.api as Provider).beforeRefresh = {
                checks++
                gate.await()
            }
        }
        tap("Check devices")
        ui.runOnIdle { f.checkDevices() }
        waitText("Checking devices")
        ui.onNodeWithText("Checking devices…").assertIsNotEnabled()
        ui.onNodeWithText("Checking devices…").performTouchInput { click() }
        ui.activityRule.scenario.recreate()
        waitText("Troubleshooting")
        ui.runOnIdle {
            f.submit { binds++ }
            gate.complete(Unit)
        }
        waitText("Try again")
        assertEquals(1, checks)
        assertEquals(1, binds)
        tap("Try again")
        waitText("My device is ready")
        assertEquals(1, binds)
    }

    @Test
    fun missingInventoryIsNotEmptyAndOnePlugIsVisible() {
        waitText("4.82")
        val m = model
        val s = m.session.value
        ui.runOnIdle { m.session.value = s.copy(controls = emptyList(), refresh = 0) }
        waitText("needs a refresh")
        ui.onNodeWithTag("emptyHome").assertDoesNotExist()
        ui.runOnIdle { m.session.value = s.copy(controls = emptyList(), inventoryFailed = true) }
        waitText("Couldn’t refresh devices")
        ui.onNodeWithTag("emptyHome").assertDoesNotExist()
        val plug = s.controls.first { it.device == "other-0" }
        ui.runOnIdle { m.session.value = s.copy(controls = listOf(plug.copy(online = false))) }
        waitText(plug.title)
        waitText("Offline")
        ui.runOnIdle { m.session.value = s.copy(controls = listOf(plug.copy(hidden = true))) }
        waitText("All devices hidden")
        ui.onNodeWithTag("emptyHome").assertDoesNotExist()
    }

    @Test
    fun realDashboardDispatchesByChannelAndOpensEditors() {
        waitText("4.82")
        val m = model
        icon("Kitchen Counter")
        ui.waitUntil(6000) { m.active.single { it.key == "kitchen-board/4" }.last?.value == true }
        assertTrue(m.controls.single { it.key == "kitchen-board/3" }.hidden)
        tap("Other plugs (4)")
        waitText("Desk Plug")
        tap("Desk Plug")
        waitText("Countdown")
        icon("Back")
        waitText("Heating today")
        tap("On at sunset")
        waitText("Automations")
        icon("Back")
        waitText("Heating today")
        ui.onNodeWithContentDescription("Flower Lamp brightness")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(63f) }
        ui.waitUntil(6000) { m.lamps.all { it.brightness == 63 } && m.pending.isEmpty() }
        tap("Read")
        ui.waitUntil(6000) { m.lamps.first().brightness == 85 && m.pending.isEmpty() }
        tap("Flower Lamp")
        waitText("3 bulbs")
        ui.activityRule.scenario.recreate()
        waitText("3 bulbs")
    }

    @Test
    fun themeSurvivesRecreationAndTealClearsTheOverride() {
        val m = model
        icon("Home settings")
        tap("Appearance")
        waitText("Abode teal")
        tap("AMOLED")
        ui.waitUntil(5000) { m.prefs["theme"] == "AMOLED" }
        tap("Use system colour palette")
        ui.waitUntil(5000) { m.prefs["dynamic"] == "true" }
        ui.activityRule.scenario.recreate()
        waitText("Abode teal")
        ui.onNodeWithText("Use system colour palette").assertIsOn()
        assertEquals("AMOLED", model.prefs["theme"])
        tap("Use accent")
        ui.waitUntil(5000) { "accent" in m.prefs }
        tap("Abode teal")
        ui.waitUntil(5000) { "accent" !in m.prefs && m.prefs["dynamic"] == "false" }
        tap("System")
        ui.waitUntil(5000) { m.prefs["theme"] == "System" }
    }

    @Test
    fun timeoutCheckFailureAndAmbiguousInventoryNeverEnableRetry() {
        val m = empty()
        val provider = m.api as Provider
        tap("Add device")
        waitText("Device type")
        tap("Smart plug")
        waitText("My device is ready")
        val f = requireNotNull(m.pairing)
        ui.runOnIdle { f.submit { throw FakeActivationTimeout() } }
        waitText("Troubleshooting")
        tap("Wi-Fi · AP mode")
        tap("Troubleshooting")
        waitText("EZ · Pairing timed out · Tuya 1006")
        ui.onNodeWithText("Close").performClick()
        ui.runOnIdle { provider.beforeRefresh = { error("Synthetic offline failure") } }
        tap("Check devices")
        waitText("Couldn’t check devices")
        ui.onNodeWithText("Try again").assertDoesNotExist()
        ui.runOnIdle { provider.beforeRefresh = { m.session.value = original } }
        tap("Check devices")
        waitText("Select the device")
        assertEquals(original.controls.distinctBy { it.device }.size, f.matches.size)
        ui.onNodeWithText("Try again").assertDoesNotExist()
        tap("Desk Plug")
        waitText("Device settings")
        assertNull(model.pairing)
    }

    @Test
    fun finishSetupUsesTheActivatedDeviceEvenIfAnotherArrives() {
        val m = model
        val provider = m.api as Provider
        val count = provider.dispatchCount
        icon("Add device")
        tap("Smart plug")
        tap("My device is ready")
        tap("Add sample plug")
        waitText("Sample plug added")
        val id = requireNotNull(m.pairing?.pairedDevice)
        ui.runOnIdle {
            val s = m.session.value
            provider.state.value =
                s.copy(
                    controls =
                        s.controls +
                            original.controls
                                .first()
                                .copy(device = "another-test-device", title = "Other plug")
                )
        }
        ui.onNode(hasSetTextAction()).performScrollTo().performTextReplacement("Reading plug")
        tap("Kitchen")
        tap("Finish")
        waitText("Heating today")
        ui.waitUntil(5000) {
            m.controls.any { it.device == id && it.title == "Reading plug" && it.room == "Kitchen" }
        }
        assertEquals("Other plug", m.controls.single { it.device == "another-test-device" }.title)
        assertEquals(count, provider.dispatchCount)
    }

    @Test
    fun editRoomsAndCancelRemovalDoesNotOperateDevices() {
        val m = model
        val count = (m.api as Provider).dispatchCount
        icon("Home settings")
        tap("Rooms")
        waitText("Dashboard filter")
        tap("Kitchen")
        waitText("Edit room")
        tap("Edit room")
        tap("Remove room")
        tap("Cancel")
        waitText("Save changes")
        icon("Back")
        waitText("Assign devices")
        icon("Back")
        waitText("Dashboard filter")
        assertTrue("Kitchen" in m.session.value.rooms.values)
        assertEquals(count, (m.api as Provider).dispatchCount)
    }

    @Test
    fun bluetoothFailureRetiresTheOldSelectionWithoutReplaying() {
        val m = empty()
        tap("Add device")
        waitText("Device type")
        tap("Smart plug")
        waitText("My device is ready")
        val flow = requireNotNull(m.pairing)
        var attempts = 0
        ui.runOnIdle {
            flow.choose("Bluetooth", NearbyDevice(3, "Example plug"))
            flow.wifi.ssid = "offline fixture"
            flow.submit {
                attempts++
                throw NullPointerException("Synthetic SDK failure")
            }
        }
        ui.waitUntil(5000) { !flow.busy && flow.notice.isNotBlank() }
        assertNull(flow.selected)
        assertFalse(flow.ready)
        assertEquals("offline fixture", flow.wifi.ssid)
        ui.onNodeWithText("Example plug").assertDoesNotExist()
        ui.onNodeWithText("Select a compatible nearby device.").assertDoesNotExist()
        assertFalse(flow.notice.contains("Synthetic SDK failure"))
        ui.runOnIdle { flow.choose("Bluetooth", NearbyDevice(42, "Example plug")) }
        waitText("Add sample plug")
        assertEquals(42, flow.selected?.key)
        assertTrue(flow.ready)
        assertEquals(1, attempts)
    }
}
