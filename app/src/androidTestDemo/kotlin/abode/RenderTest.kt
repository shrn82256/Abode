// Capture the integrated demo route only on an explicitly selected emulator.
package abode

import abode.home.AbodeHome
import abode.home.abodePalette
import abode.home.previewHome
import android.graphics.Bitmap
import android.view.WindowInsets
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class RenderTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val model
        get() = ViewModelProvider(ui.activity)[HomeModel::class.java]

    private fun waitText(text: String) =
        ui.waitUntil(12000) {
            ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }

    private fun tap(text: String) = ui.onNodeWithText(text).performScrollTo().performClick()

    private fun icon(text: String) =
        ui.onNodeWithContentDescription(text).performScrollTo().performClick()

    private fun shot(name: String) {
        ui.waitForIdle()
        Thread.sleep(290)
        val activity = ui.activity
        val insets =
            ui.runOnIdle {
                activity.window.decorView.rootWindowInsets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                )
            }
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val crop =
            Bitmap.createBitmap(
                bitmap,
                insets.left,
                insets.top,
                bitmap.width - insets.left - insets.right,
                bitmap.height - insets.top - insets.bottom,
            )
        activity.openFileOutput("render-$name.png", 0).use {
            check(crop.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    @Test
    fun gallery() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("capture") == "yes")
        val m = model
        waitText("4.82")
        val full = m.session.value
        for (theme in listOf("Dark", "Light")) {
            ui.runOnIdle {
                m.dismiss()
                m.session.value = full.copy(refresh = System.currentTimeMillis())
                m.change(mapOf("theme" to theme, "dynamic" to "false", "accent" to null))
            }
            ui.waitUntil(5000) { m.prefs["theme"] == theme && m.active.isNotEmpty() }
            waitText("4.82")
            shot("home-$theme")
            ui.runOnIdle {
                m.session.value =
                    full.copy(
                        controls = emptyList(),
                        refresh = System.currentTimeMillis(),
                        rooms = mapOf(1L to "Kitchen", 2L to "Living Room", 3L to "Bedroom"),
                    )
            }
            waitText("Welcome home")
            shot("empty-$theme")
            icon("Home settings")
            waitText("Time zone")
            shot("settings-$theme")
            icon("Back")
            waitText("Welcome home")
            tap("Groups & scenes")
            waitText("How it works")
            shot("groups-$theme")
            tap("Groups")
            waitText("One tap")
            shot("groupguide-$theme")
            icon("Back")
            tap("Scenes")
            waitText("Set the mood")
            shot("sceneguide-$theme")
            icon("Back")
            icon("Back")
            waitText("Welcome home")
            tap("Away check")
            waitText("Device alerts")
            shot("away-$theme")
            icon("Back")
            waitText("Welcome home")
            tap("Add device")
            waitText("Device type")
            shot("add-$theme")
            tap("Smart plug")
            waitText("My device is ready")
            shot("start-$theme")
            ui.runOnIdle { m.pairing!!.submit { throw FakeActivationTimeout() } }
            waitText("Troubleshooting")
            shot("pairing-$theme")
            icon("Back")
            waitText("Welcome home")
        }
        for (theme in listOf("Light", "Dark")) {
            val activity = ui.activity
            ui.runOnIdle {
                activity.setContent {
                    Box(Modifier.systemBarsPadding()) {
                        AbodeHome(previewHome(), {}, palette = abodePalette(theme == "Dark"))
                    }
                }
            }
            waitText("4.82")
            shot("preview-$theme")
        }
    }
}

internal class FakeActivationTimeout :
    Exception("Pairing timed out · Tuya 1006"), ActivationFailure {
    override val activationTimedOut = true
}
