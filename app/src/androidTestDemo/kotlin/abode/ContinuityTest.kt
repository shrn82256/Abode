// Resize the isolated demo emulator while a synthetic command and an unsaved lamp draft are active.
package abode

import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class ContinuityTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun resize(width: Int, height: Int) {
        val result =
            instrumentation.uiAutomation.executeShellCommand("wm size ${width*2}x${height*2}")
        ParcelFileDescriptor.AutoCloseInputStream(result).bufferedReader().use {
            assertEquals("", it.readText().trim())
        }
        ui.waitUntil(12000) { ui.activity.window.decorView.width == width * 2 }
        ui.waitForIdle()
    }

    @Test
    fun resizeDuringPendingRequestAndLampEdit() {
        assumeTrue(
            InstrumentationRegistry.getArguments().getString("windows") == "yes" &&
                Build.HARDWARE in setOf("ranchu", "goldfish")
        )
        ui.waitUntil(12000) { ui.onAllNodesWithText("4.82").fetchSemanticsNodes().isNotEmpty() }
        val m = ViewModelProvider(ui.activity)[HomeModel::class.java]
        val provider = m.api as Provider
        val count = provider.dispatchCount
        try {
            ui.runOnIdle {
                provider.scenario("No report")
                m.commandTimeoutMs = 60000
            }
            ui.onNodeWithContentDescription("Bathroom Geyser, On")
                .performScrollTo()
                .performClick()
            ui.waitUntil(5000) { provider.dispatchCount == count + 1 && m.pending.size == 1 }
            resize(838, 850)
            ui.onNodeWithTag("otherPlugs").assertExists()
            resize(319, 830)
            assertEquals(1, m.pending.size)
            ui.onNodeWithText("Flower Lamp").performScrollTo().performClick()
            ui.waitUntil(6000) {
                ui.onAllNodesWithText("Colour").fetchSemanticsNodes().isNotEmpty()
            }
            ui.onNodeWithText("Colour").performScrollTo().performClick()
            ui.onNodeWithText("Custom colour").performScrollTo().performClick()
            ui.waitUntil(6000) {
                ui.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
            }
            ui.onNode(hasSetTextAction()).performScrollTo().performTextInput("#AA7722")
            resize(838, 770)
            ui.onNodeWithText("#AA7722").assertExists()
            resize(398, 930)
            ui.onNodeWithText("#AA7722").assertExists()
            assertEquals(count + 1, provider.dispatchCount)
        } finally {
            ui.runOnIdle { provider.scenario("Normal") }
            resize(398, 930)
        }
    }
}
