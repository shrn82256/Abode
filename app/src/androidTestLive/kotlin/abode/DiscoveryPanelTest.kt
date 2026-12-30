// Check automatic discovery, selection and foreground lifetime with an offline scanner.
package abode

import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiscoveryPanelTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private class TestSearch : NearbySearch {
        override val results = MutableStateFlow(Discovery())
        var starts = 0

        override fun start(bluetooth: Boolean) {
            starts++
            results.value =
                Discovery(searching = true, bluetoothHint = if (bluetooth) "" else "Access needed")
        }

        override fun stop() {
            results.value = results.value.copy(searching = false)
        }

        override fun clear() {
            results.value = Discovery()
        }
    }

    @Test
    fun startsOnEntryStopsOnPauseAndSelectsOnlyOnTap() {
        val scanner = TestSearch()
        val show = mutableStateOf(true)
        var selected: NearbyDevice? = null
        ui.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                if (show.value)
                    DiscoveryPanel(scanner, true, true) {
                        selected = it
                        show.value = false
                    }
            }
        }
        ui.waitUntil(5000) { scanner.results.value.searching }
        ui.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        assertFalse(scanner.results.value.searching)
        ui.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        ui.waitUntil(5000) { scanner.starts == 2 }
        val candidate = NearbyDevice(17, "Example plug")
        ui.runOnIdle { scanner.results.value = Discovery(true, listOf(candidate)) }
        ui.onNodeWithText("Example plug").assertExists()
        assertNull(selected)
        ui.onNodeWithText("Example plug").performClick()
        ui.waitForIdle()
        assertSame(candidate, selected)
        assertFalse(scanner.results.value.searching)
    }

    @Test
    fun hotspotDiscoveryWorksWithoutBluetoothAndAllowsRescan() {
        val scanner = TestSearch()
        var selected: NearbyDevice? = null
        ui.activityRule.scenario.onActivity { activity ->
            activity.setContent { DiscoveryPanel(scanner, false, true) { selected = it } }
        }
        ui.waitUntil(5000) { scanner.results.value.searching }
        ui.onNodeWithText("Access needed").assertExists()
        ui.runOnIdle { scanner.stop() }
        ui.onNodeWithText("Scan again").performClick()
        ui.waitUntil(5000) { scanner.starts == 2 }
        ui.runOnIdle {
            scanner.results.value = Discovery(true, listOf(NearbyDevice(2, "SmartLife-1234", true)))
        }
        ui.onNodeWithText("Possible setup hotspot", substring = true).assertExists()
        ui.onNodeWithText("SmartLife-1234").performClick()
        ui.runOnIdle { assertTrue(selected?.hotspot == true) }
    }
}
