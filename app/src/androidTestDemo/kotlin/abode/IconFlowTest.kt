// Compact heating cards, their exception states, and the icon picker through the real navigation.
package abode

import abode.home.IconLibrary
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

private const val BATH = "Bathroom Geyser"
private const val KITCHEN = "Kitchen Geyser"

class IconFlowTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val model
        get() = ViewModelProvider(ui.activity)[HomeModel::class.java]

    private lateinit var original: Session
    private lateinit var before: Options

    @Before
    fun remember() {
        waitText("4.82")
        original = model.session.value
        before = model.prefs
    }

    @After
    fun restore() {
        if (!::original.isInitialized) return
        ui.runOnIdle {
            (model.api as Provider).scenario("Normal")
            model.session.value = original
            val added = model.prefs.keys - before.keys
            model.change(added.associateWith { null } + before)
        }
        ui.waitUntil(5000) { model.prefs == before }
    }

    private fun waitText(text: String) {
        ui.waitUntil(12000) {
            ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        ui.waitForIdle()
    }

    private fun control(title: String) = model.controls.first { it.title == title }

    private fun tap(text: String) = ui.onNodeWithText(text).performScrollTo().performClick()

    private fun icon(text: String) =
        ui.onNodeWithContentDescription(text).performScrollTo().performClick()

    private fun change(title: String, edit: (Control) -> Control) =
        ui.runOnIdle {
            model.session.value =
                original.copy(
                    controls = original.controls.map { if (it.title == title) edit(it) else it }
                )
        }

    private fun pick(query: String, label: String) {
        if (ui.onAllNodesWithTag("iconSearch").fetchSemanticsNodes().isEmpty())
            ui.onNodeWithTag("iconGrid").performScrollToNode(hasTestTag("iconSearch"))
        ui.onNodeWithTag("iconSearch").performTextReplacement(query)
        ui.waitForIdle()
        ui.onNodeWithTag("iconGrid").performScrollToNode(hasText(label) and isSelectable())
        ui.onNode(hasText(label) and isSelectable()).performClick()
    }

    @Test
    fun heatingCardShowsOnlyIconSwitchAndName() {
        val bath = ui.onNodeWithContentDescription(BATH)
        bath.performScrollTo().assertIsOn()
        val size = bath.getUnclippedBoundsInRoot()
        assertTrue(size.right - size.left >= 48.dp && size.bottom - size.top >= 48.dp)
        val rows = hasAnyAncestor(hasTestTag("heatingRows"))
        listOf(" W", "kWh", "Off", "On ·").forEach {
            ui.onAllNodes(hasText(it, substring = true) and rows, true).assertCountEquals(0)
        }
        ui.onAllNodesWithText("of 3 on", substring = true).onFirst().assertExists()
        val icon = ui.onNodeWithContentDescription("$BATH icon").getUnclippedBoundsInRoot()
        val name = ui.onNodeWithText(BATH, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(icon.left.value, name.left.value, 1f)
        assertTrue(icon.right < size.left && name.top >= icon.bottom)
        val centre = { b: androidx.compose.ui.unit.DpRect -> (b.top + b.bottom).value / 2 }
        assertEquals(centre(icon), centre(size), 1f)
    }

    @Test
    fun switchControlsAndTheRestOfTheCardOpensDetails() {
        val provider = model.api as Provider
        val count = provider.dispatchCount
        ui.runOnIdle {
            provider.scenario("No report")
            model.commandTimeoutMs = 3000
        }
        val node = ui.onNodeWithContentDescription(BATH).performScrollTo()
        node.performClick()
        ui.waitUntil(2000) { model.pending.size == 1 }
        // A second tap neither repeats the command nor opens the device.
        node.assertIsNotEnabled().performTouchInput { click() }
        ui.waitForIdle()
        ui.onNodeWithTag("abodeHome").assertExists()
        assertEquals(count + 1, provider.dispatchCount)
        ui.waitUntil(8000) { model.pending.isEmpty() && !model.busy }
        ui.runOnIdle { provider.scenario("Normal") }
        ui.onNodeWithText(BATH).performScrollTo().performClick()
        waitText("Power now")
        ui.onAllNodesWithText("kWh", substring = true).onFirst().assertExists()
    }

    @Test
    fun exceptionStatesNeverLookLikeAnOffSwitch() {
        change(KITCHEN) { it.copy(online = false) }
        val card = hasTestTag("card-" + original.scope + "/" + control(KITCHEN).key)
        waitText("Offline")
        ui.onNodeWithContentDescription(KITCHEN).assertDoesNotExist()
        ui.onNode(card).assert(hasText("Offline"))
        change(KITCHEN) { it.copy(reports = emptyMap()) }
        ui.waitUntil(5000) { control(KITCHEN).let { it.online && it.current == null } }
        ui.waitForIdle()
        ui.onNodeWithContentDescription(KITCHEN).assertDoesNotExist()
        ui.onNode(card).assert(hasText("Unknown"))
        change(BATH) {
            it.copy(
                reports = it.reports + (it.relay to Reading(false, System.currentTimeMillis(), "Demo"))
            )
        }
        waitText("Conflicting power report")
        ui.onNodeWithContentDescription(BATH).assertIsOff()
    }

    @Test
    fun longPressPicksAnIconThatIsUsedEverywhereAndSurvives() {
        val key = control(BATH).key
        ui.onNodeWithContentDescription("$BATH icon").performScrollTo().performTouchInput {
            longClick()
        }
        waitText("Icon colour")
        ui.onNodeWithTag("iconPreview").assertExists()
        // Cancel keeps the automatic icon.
        pick("AC", "Air conditioner")
        tap2("Cancel")
        waitText("4.82")
        assertEquals("", model.prefs.iconChoice(key).icon)
        ui.onNodeWithContentDescription("$BATH icon").performScrollTo().performTouchInput {
            longClick()
        }
        waitText("Icon colour")
        ui.onNodeWithContentDescription("Pink").performClick()
        pick("AC", "Air conditioner")
        ui.activityRule.scenario.recreate()
        waitText("Save")
        tap2("Save")
        ui.waitUntil(5000) { model.prefs.iconChoice(key).icon == "air-conditioner" }
        assertEquals("pink", model.prefs.iconChoice(key).colour)
        assertEquals("air-conditioner", model.prefs.recentIcons.first().id)
        waitText("4.82")
        // A new name and room keep the choice.
        ui.runOnIdle { model.set("name:$key", "Renamed appliance") }
        waitText("Renamed appliance")
        change(BATH) { it.copy(room = "Terrace") }
        ui.activityRule.scenario.recreate()
        waitText("Renamed appliance")
        val c = model.controls.first { it.key == key }
        assertEquals("Terrace", c.room)
        assertEquals(IconLibrary["air-conditioner"]?.res, model.prefs.look(c).res)
        assertEquals(original.controls.size, model.controls.size)
    }

    private fun tap2(text: String) = ui.onNodeWithText(text).performClick()

    @Test
    fun hiddenIconMovesTheNameUpAndCanBeReset() {
        val key = control(KITCHEN).key
        ui.onNodeWithText(KITCHEN).performScrollTo().performClick()
        waitText("Device settings")
        tap("Device settings")
        waitText("Remove device")
        ui.onNodeWithText("Automatic").assertExists()
        tap("Device icon", last = true)
        waitText("Icon colour")
        tap2("Hide icon")
        tap2("Save")
        ui.waitUntil(5000) { model.prefs.iconChoice(key).hidden }
        waitText("Hidden")
        icon("Back")
        waitText("Controls")
        icon("Back")
        waitText("4.82")
        ui.onNodeWithContentDescription("$KITCHEN icon").assertDoesNotExist()
        val name = ui.onNodeWithText(KITCHEN, useUnmergedTree = true).performScrollTo()
        val toggle = ui.onNodeWithContentDescription(KITCHEN).getUnclippedBoundsInRoot()
        val text = name.getUnclippedBoundsInRoot()
        assertTrue(text.top < toggle.bottom && toggle.top < text.bottom)
        assertTrue(text.right <= toggle.left)
    }

    private fun tap(text: String, last: Boolean) {
        val nodes = ui.onAllNodes(hasText(text) and hasClickAction())
        (if (last) nodes.onLast() else nodes.onFirst()).performScrollTo().performClick()
    }

    @Test
    fun switchboardChannelAndGroupEachKeepTheirOwnIcon() {
        val channel = model.controls.first { it.kind == Kind.BOARD && !it.hidden }
        ui.runOnIdle {
            model.change(
                IconChoice("switchboard").entries(channel.device) +
                    IconChoice("cove-light").entries(channel.key) +
                    IconChoice("chandelier").entries(FLOWER) +
                    mapOf("group:Test evening" to model.lamps.joinToString(",") { it.key })
            )
        }
        ui.waitUntil(5000) { "group:Test evening" in model.prefs }
        assertEquals("switchboard", model.prefs.deviceLook(channel).icon)
        assertEquals("cove-light", model.prefs.look(channel).icon)
        assertEquals("chandelier", model.prefs.groupLook(FLOWER).icon)
        icon("Home settings")
        waitText("Groups & scenes")
        tap("Groups & scenes")
        waitText("Test evening")
        tap("Test evening", last = false)
        waitText("Edit group")
        tap2("Edit group")
        waitText("Group icon")
        tap("Group icon", last = false)
        waitText("Icon colour")
        pick("diwali", "Diya")
        tap2("Save")
        ui.waitUntil(5000) { model.prefs.groupLook("group:Test evening").icon == "diya" }
        waitText("Group name")
        ui.onNode(hasSetTextAction()).performTextReplacement("Diwali")
        tap("Save group", last = false)
        ui.waitUntil(5000) { "group:Diwali" in model.prefs }
        assertEquals("diya", model.prefs.groupLook("group:Diwali").icon)
        assertFalse(model.prefs.keys.any { "Test evening" in it })
    }
}
