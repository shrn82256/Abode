// Exercise encrypted Wi-Fi preferences and the editor offline with ephemeral test data.
package abode

import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeWifiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun encryptedDetailsStayWithinOneHome() = runBlocking {
        val ctx = ui.activity.application
        val scope = UUID.randomUUID().toString()
        val primary = HomeWifi(ctx, scope)
        val other = HomeWifi(ctx, UUID.randomUUID().toString())
        val details = WifiDetails("Example " + UUID.randomUUID(), " " + UUID.randomUUID() + "  ")
        try {
            assertNull(primary.load())
            primary.save(details)
            val saved = HomeWifi(ctx, scope).load()
            assertTrue(saved?.ssid == details.ssid && saved.password == details.password)
            val settings = ctx.settings.data.first().asMap().values.joinToString()
            assertFalse(settings.contains(details.ssid) || settings.contains(details.password))
            assertNull(other.load())
            other.save(WifiDetails("Second", ""))
            primary.save(WifiDetails("Replacement", "updated"))
            assertTrue(primary.load()?.password == "updated")
            primary.forget()
            assertNull(primary.load())
            assertTrue(other.load()?.ssid == "Second")
        } finally {
            primary.forget()
            other.forget()
        }
    }

    @Test
    fun optInEditorShowsHidesRestoresAndForgets() {
        val store = HomeWifi(ui.activity.application, UUID.randomUUID().toString())
        fun show(): WifiDraft {
            val draft = WifiDraft()
            ui.activityRule.scenario.onActivity { activity ->
                activity.setContent {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        WifiEditor(store, draft, false)
                    }
                }
            }
            ui.waitUntil(10000) { draft.loaded }
            return draft
        }
        try {
            val first = show()
            assertTrue(first.visible)
            ui.runOnIdle {
                assertTrue(
                    ui.activity.window.attributes.flags and
                        WindowManager.LayoutParams.FLAG_SECURE != 0
                )
                first.ssid = "Example"
                first.password = UUID.randomUUID().toString()
            }
            ui.onNodeWithText("Hide").performScrollTo().performClick()
            ui.runOnIdle { assertFalse(first.visible) }
            ui.onNodeWithText("Show").performScrollTo().performClick()
            assertNull(runBlocking { store.load() })
            ui.onNodeWithText("Save for this home").performScrollTo().performClick()
            ui.waitUntil(10000) { first.saved }
            ui.activityRule.scenario.recreate()
            val next = show()
            assertTrue(next.ssid == first.ssid && next.password == first.password && next.visible)
            ui.onNodeWithText("Forget Wi-Fi").performScrollTo().performClick()
            ui.waitUntil(10000) { !next.saved && !next.writing }
            assertTrue(next.ssid.isEmpty() && next.password.isEmpty())
            assertNull(runBlocking { store.load() })
        } finally {
            runBlocking { store.forget() }
        }
    }
}
