// The gooey switch on its own: state, touch, motion and frames for comparison with the reference.
package abode

import abode.home.*
import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

private const val SWITCH = "switch"

class GooeySwitchTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    // The reference's own colours, used only for this comparison.
    private val art =
        abodePalette(false)
            .copy(
                track = Color(0xFFD3D3D6),
                active = Color(0xFF35C759),
                onActive = Color.White,
                dim = Color(0xFFEAEAEC),
            )
    private var on by mutableStateOf(false)
    private var enabled by mutableStateOf(true)
    private var pending by mutableStateOf(false)
    private var other by mutableIntStateOf(0)
    private val asked = mutableListOf<Boolean>()

    /** [follow] applies each request at once. Otherwise the state changes only from outside. */
    private fun show(start: Boolean = false, follow: Boolean = true, palette: HomePalette = art) {
        on = start
        ui.activity.runOnUiThread {
            ui.activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(3f)) {
                    Column(Modifier.background(Color.White).padding(top = 60.dp)) {
                        Box(Modifier.size(other.dp))
                        AbodeGooeySwitch(
                            on,
                            null,
                            palette,
                            Modifier.testTag("art"),
                            height = 142.dp,
                        )
                        AbodeGooeySwitch(
                            on,
                            {
                                asked += it
                                if (follow) on = it
                            },
                            palette,
                            Modifier.testTag(SWITCH),
                            enabled,
                            pending,
                        )
                    }
                }
            }
        }
        ui.waitForIdle()
    }

    private fun frame() = ui.onNodeWithTag("art").captureToImage().asAndroidBitmap()

    private fun Bitmap.same(b: Bitmap): Boolean {
        val x = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
        val y = IntArray(width * height).also { b.getPixels(it, 0, width, 0, 0, width, height) }
        return x.contentEquals(y)
    }

    @Test
    fun framesForTheReference() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("gooey") == "yes")
        val dir = File(ui.activity.filesDir, "goo").apply { check(isDirectory || mkdirs()) }
        for (way in listOf("on", "off")) {
            show(way == "off")
            ui.mainClock.autoAdvance = false
            ui.runOnIdle { on = !on }
            repeat(41) { i ->
                File(dir, "%s-%02d.png".format(way, i)).outputStream().use {
                    check(frame().compress(Bitmap.CompressFormat.PNG, 100, it))
                }
                ui.mainClock.advanceTimeByFrame()
            }
            ui.mainClock.autoAdvance = true
        }
    }

    /** Off and on, down: ready, disabled, pending, right to left. Across: light, dark, black. */
    @Test
    fun statesForReview() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("gooey") == "yes")
        ui.mainClock.autoAdvance = false // The spinners never settle.
        ui.activity.runOnUiThread {
            ui.activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(3.4f)) {
                    Row(Modifier.testTag("states")) {
                        for (p in
                            listOf(
                                abodePalette(false),
                                abodePalette(true),
                                abodePalette(true, amoled = true),
                            )) Column(Modifier.background(p.surface).padding(4.dp)) {
                            repeat(4) { row ->
                                val way = if (row == 3) LayoutDirection.Rtl else LayoutDirection.Ltr
                                CompositionLocalProvider(LocalLayoutDirection provides way) {
                                    Row {
                                        for (on in listOf(false, true)) AbodeGooeySwitch(
                                            on,
                                            {},
                                            p,
                                            enabled = row != 1 && row != 2,
                                            pending = row == 2,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        ui.mainClock.advanceTimeBy(320)
        val dir = File(ui.activity.filesDir, "goo").apply { check(isDirectory || mkdirs()) }
        val image = ui.onNodeWithTag("states").captureToImage().asAndroidBitmap()
        File(dir, "states.png").outputStream().use {
            check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    @Test
    fun appearsInItsStateAndNeverReplays() {
        show()
        val off = frame()
        show(start = true)
        val rest = frame()
        assertFalse(off.same(rest))
        // A new switch, an unrelated recomposition and a moved layout all draw the final frame.
        ui.mainClock.autoAdvance = false
        ui.runOnIdle { pending = true }
        ui.mainClock.advanceTimeByFrame()
        ui.runOnIdle {
            pending = false
            other = 40
        }
        repeat(3) {
            ui.mainClock.advanceTimeByFrame()
            assertTrue(rest.same(frame()))
        }
        ui.mainClock.autoAdvance = true
    }

    @Test
    fun rapidTapsAndReversalsEndInTheLastState() {
        show()
        val off = frame()
        ui.mainClock.autoAdvance = false
        val node = ui.onNodeWithTag(SWITCH)
        repeat(7) {
            node.performClick()
            ui.mainClock.advanceTimeBy(64)
        }
        assertEquals(List(7) { it % 2 == 0 }, asked.toList())
        node.assertIsOn()
        // Reversing early takes proportionally less time and passes back through the same shapes.
        ui.mainClock.advanceTimeBy(1000)
        val rest = frame()
        ui.runOnIdle { on = false }
        ui.mainClock.advanceTimeBy(96)
        assertFalse(rest.same(frame()))
        ui.runOnIdle { on = true }
        ui.mainClock.advanceTimeBy(480)
        assertTrue(rest.same(frame()))
        ui.runOnIdle { on = false }
        ui.mainClock.advanceTimeBy(700)
        assertTrue(off.same(frame()))
        ui.mainClock.autoAdvance = true
    }

    @Test
    fun followsOnlyTheOutsideState() {
        show(follow = false)
        val off = frame()
        ui.onNodeWithTag(SWITCH).performClick().assertIsOff()
        assertEquals(listOf(true), asked.toList())
        assertTrue(off.same(frame()))
        ui.runOnIdle { on = true }
        ui.onNodeWithTag(SWITCH).assertIsOn()
        assertFalse(off.same(frame()))
        assertEquals(1, asked.size)
    }

    @Test
    fun pendingAndDisabledSwitchesIgnoreTaps() {
        show(start = true)
        val node = ui.onNodeWithTag(SWITCH)
        node.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        node.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.Role,
                Role.Switch,
            )
        )
        ui.runOnIdle {
            pending = true
            enabled = false
        }
        ui.mainClock.autoAdvance = false // The spinner never settles.
        ui.mainClock.advanceTimeByFrame()
        node.assertIsNotEnabled().assertIsOn()
        node.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Pending"))
        node.performTouchInput { click() }
        ui.runOnIdle { pending = false }
        ui.mainClock.autoAdvance = true
        node.performTouchInput { click() }
        assertTrue(asked.isEmpty())
    }

    @Test
    fun rowWithoutAReportShowsNoSwitch() {
        val rows =
            listOf("" to "No recent report", "0" to "Reported off").map { (value, detail) ->
                UiPart("switch", detail, action = "row", value = value, enabled = value != "")
            }
        ui.activity.runOnUiThread {
            ui.activity.setContent {
                AbodePage(UiPage("rows", "Rows", "", rows, emptyList()), {})
            }
        }
        val switches = SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState)
        ui.onNodeWithText("No recent report").assertIsDisplayed()
        ui.onAllNodes(switches).assertCountEquals(1)
        ui.onNode(switches).assertIsOff().assertTextContains("Reported off")
    }
}

/** What Android's "Remove animations" setting asks of Compose. */
@OptIn(ExperimentalTestApi::class)
class GooeySwitchStillTest {
    @get:Rule
    val ui =
        createAndroidComposeRule<MainActivity>(
            object : MotionDurationScale {
                override val scaleFactor = 0f
            }
        )

    @Test
    fun removedAnimationsJumpToTheEnd() {
        var on by mutableStateOf(false)
        ui.activity.runOnUiThread {
            ui.activity.setContent {
                AbodeGooeySwitch(on, null, abodePalette(false), Modifier.testTag(SWITCH))
            }
        }
        ui.waitForIdle()
        fun pixels() =
            ui.onNodeWithTag(SWITCH).captureToImage().toPixelMap().buffer.copyOf()
        val off = pixels()
        ui.mainClock.autoAdvance = false
        ui.runOnIdle { on = true }
        repeat(3) { ui.mainClock.advanceTimeByFrame() }
        val soon = pixels()
        ui.mainClock.advanceTimeBy(1000)
        assertFalse(off.contentEquals(soon))
        assertTrue(soon.contentEquals(pixels()))
    }
}
