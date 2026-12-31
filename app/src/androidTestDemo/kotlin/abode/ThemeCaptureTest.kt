// Opt-in captures of the running demo in each theme, with element bounds for layout comparisons.
package abode

import android.graphics.Bitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class ThemeCaptureTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val model
        get() = ViewModelProvider(ui.activity)[HomeModel::class.java]

    private val themes =
        mapOf(
            "light-teal" to listOf("Light", "false", null),
            "dark-teal" to listOf("Dark", "false", null),
            "amoled-teal" to listOf("AMOLED", "false", null),
            "light-system" to listOf("Light", "true", null),
            "dark-system" to listOf("Dark", "true", null),
            "amoled-system" to listOf("AMOLED", "true", null),
            "light-custom" to listOf("Light", "false", "#D81B60"),
            "dark-custom" to listOf("Dark", "false", "#D81B60"),
        )

    private fun wait(text: String) {
        ui.waitUntil(12000) {
            ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        ui.waitForIdle()
    }

    private fun tap(text: String) =
        ui.onAllNodes(hasText(text) and hasClickAction())
            .onFirst()
            .performScrollTo()
            .performClick()

    private fun icon(text: String) =
        ui.onAllNodesWithContentDescription(text).onFirst().performSemanticsAction(
            SemanticsActions.OnClick
        )

    @Test
    fun captureThemes() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("themes") == "yes")
        val only = args.getString("only")?.split(",") ?: themes.keys.toList()
        val prefix = args.getString("prefix").orEmpty()
        val dir = File(ui.activity.filesDir, "themes").apply { check(isDirectory || mkdirs()) }
        wait("4.82")
        fun shot(theme: String, page: String) {
            ui.waitForIdle()
            Thread.sleep(600)
            val image = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            File(dir, "$prefix-$theme-$page.png").outputStream().use {
                check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            val lines = mutableListOf<String>()
            fun walk(n: SemanticsNode) {
                val text = n.config.getOrNull(SemanticsProperties.Text)?.joinToString("|")
                val label = n.config.getOrNull(SemanticsProperties.ContentDescription)
                val tag = n.config.getOrNull(SemanticsProperties.TestTag)
                lines += "${n.boundsInRoot} text=$text label=$label tag=$tag"
                n.children.forEach(::walk)
            }
            walk(ui.onRoot(useUnmergedTree = true).fetchSemanticsNode())
            File(dir, "$prefix-$theme-$page.txt").writeText(lines.joinToString("\n"))
        }
        val original = model.session.value
        for (name in only) {
            val (theme, dynamic, accent) = themes.getValue(name)
            ui.runOnIdle {
                model.change(mapOf("theme" to theme, "dynamic" to dynamic, "accent" to accent))
            }
            ui.waitUntil(5000) {
                listOf("theme", "dynamic", "accent").map { model.prefs[it] } ==
                    listOf(theme, dynamic, accent)
            }
            shot(name, "home")
            tap("Flower Lamp")
            wait("Brightness")
            shot(name, "lamp")
            tap("Colour")
            wait("Custom colour")
            shot(name, "colour")
            icon("Back")
            wait("Energy today")
            tap("Energy today")
            wait("By appliance")
            shot(name, "energy")
            icon("Back")
            wait("Energy today")
            tap("On at sunset")
            wait("New automation")
            shot(name, "routines")
            tap("Sunset")
            wait("Save schedule")
            shot(name, "schedule")
            icon("Back")
            icon("Back")
            wait("Energy today")
            tap("Bathroom Geyser")
            wait("Controls")
            shot(name, "plug")
            tap("Device settings")
            wait("Remove device")
            shot(name, "iconsettings")
            tap("Device icon")
            wait("Icon colour")
            shot(name, "picker")
            // Beside the grid on a wide window, inside it on a narrow one.
            if (ui.onAllNodesWithTag("iconSearch").fetchSemanticsNodes().isEmpty())
                ui.onNodeWithTag("iconGrid").performScrollToNode(hasTestTag("iconSearch"))
            ui.onNodeWithTag("iconSearch").performTextInput("geyser")
            wait("Water heater")
            shot(name, "search")
            icon("Back")
            wait("Remove device")
            icon("Back")
            wait("Controls")
            icon("Back")
            wait("Energy today")
            tap("Kitchen")
            wait("Control as one switch")
            shot(name, "board")
            icon("Back")
            wait("Energy today")
            icon("Home settings")
            wait("Appearance")
            shot(name, "settings")
            tap("Appearance")
            wait("Accent colour")
            shot(name, "appearance")
            icon("Back")
            icon("Back")
            wait("Energy today")
            icon("Add device")
            wait("Check devices")
            shot(name, "add")
            icon("Back")
            wait("Energy today")
            // Injected device states. No command is sent.
            val heaters = original.controls.filter { it.heating }.map { it.key }
            ui.runOnIdle {
                model.session.value =
                    original.copy(
                        controls =
                            original.controls.map { c ->
                                when (heaters.indexOf(c.key)) {
                                    0 -> c.copy(reports = c.reports + (c.relay to off()))
                                    1 -> c.copy(online = false)
                                    2 -> c.copy(reports = emptyMap())
                                    else -> c
                                }
                            }
                    )
            }
            wait("Conflicting power report")
            shot(name, "states")
            ui.runOnIdle { model.session.value = original }
            wait("4.82")
            // Custom, coloured and hidden icons on every kind of card.
            fun key(title: String) = model.controls.first { it.title == title }.key
            val hidden = key("Kitchen Geyser")
            val icons =
                IconChoice("shower", colour = "pink").entries(key("Bathroom Geyser")) +
                    IconChoice(hidden = true).entries(hidden) +
                    IconChoice("mosquito-repellent").entries(key("Bedroom Repellent")) +
                    IconChoice("computer", colour = "lavender").entries(key("Desk Plug")) +
                    IconChoice("cove-light").entries(key("Cove")) +
                    IconChoice("chandelier", colour = "custom", hex = "#3366FF").entries(FLOWER)
            ui.runOnIdle { model.change(icons) }
            ui.waitUntil(5000) { model.prefs.iconChoice(hidden).hidden }
            shot(name, "icons")
            // Names longer than the two lines a card allows.
            val names =
                model.controls.filter { it.heating }.associate {
                    "name:${it.key}" to "Upstairs guest bathroom instant water geyser and heater"
                }
            ui.runOnIdle { model.change(names) }
            wait("Upstairs guest")
            shot(name, "long")
            ui.runOnIdle { model.change((icons + names).mapValues { null }) }
            ui.waitUntil(5000) { !model.prefs.iconChoice(hidden).hidden }
        }
    }

    private fun off() = Reading(false, System.currentTimeMillis(), "Demo")
}
