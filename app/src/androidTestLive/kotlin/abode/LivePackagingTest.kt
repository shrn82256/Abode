// Check a fresh live installation without granting consent, authenticating or pairing.
package abode

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.zip.ZipFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LivePackagingTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun optimusCannotRegisterBeforeConsent() {
        val app = ui.activity.application
        assertTrue(app is LiveApplication)
        val providers =
            app.packageManager
                .getPackageInfo(app.packageName, PackageManager.GET_PROVIDERS)
                .providers
                .orEmpty()
        assertFalse(
            "Early Optimus callbacks access uninitialised Tuya account storage",
            providers.any { it.name == "com.thingclips.smart.optimus.sdk.ThingOptimusProvider" },
        )
    }

    @Test
    fun delayedRegistrationHandsOffOnlyCurrentActivityOnce() {
        val tracker = PendingActivities()
        val created = mutableListOf<Activity>()
        val listener =
            object : Application.ActivityLifecycleCallbacks by PendingActivities() {
                override fun onActivityCreated(activity: Activity, state: Bundle?) {
                    created.add(activity)
                }
            }
        val scenario = ui.activityRule.scenario
        val app = ui.activity.application
        scenario.onActivity {
            app.registerActivityLifecycleCallbacks(tracker)
            tracker.onActivityCreated(it, null)
        }
        try {
            scenario.recreate()
            scenario.onActivity {
                assertTrue(created.isEmpty())
                tracker.handoff(listener)
                tracker.handoff(listener)
                assertEquals(listOf(it), created)
            }
        } finally {
            app.unregisterActivityLifecycleCallbacks(tracker)
        }
    }

    @Test
    fun freshInstallStaysAtConsentAfterRecreation() {
        val app = ui.activity.application as AbodeApp
        assertFalse(app.provider.demo)
        repeat(2) { pass ->
            if (pass == 1) ui.activityRule.scenario.recreate()
            ui.onNodeWithText("Connect your home").assertIsDisplayed()
            ui.onNodeWithText("Agree and continue").assertExists()
            assertEquals("Consent", app.provider.state.value.stage)
            assertTrue(app.provider.state.value.controls.isEmpty())
        }
    }

    @Test
    fun sdkComponentsArePackagedWithoutStartingSdk() {
        val app = ui.activity.application
        val info =
            app.packageManager.getApplicationInfo(app.packageName, PackageManager.GET_META_DATA)
        for (name in listOf("THING_SMART_APPKEY", "THING_SMART_SECRET")) {
            assertFalse("Missing SDK metadata", info.metaData.getString(name).isNullOrBlank())
        }
        val loader = Class.forName("com.facebook.soloader.SoLoader", false, app.classLoader)
        loader.getMethod("init", Context::class.java, Boolean::class.javaPrimitiveType)
        loader.getMethod("loadLibrary", String::class.java)
        Class.forName("com.google.gson.JsonParser", false, app.classLoader)
        Class.forName("com.thingclips.smart.home.sdk.ThingHomeSdk", false, app.classLoader)
        ZipFile(info.sourceDir).use { apk ->
            assertNotNull(apk.getEntry("lib/arm64-v8a/libthing_security_algorithm.so"))
            assertNotNull(apk.getEntry("assets/t_s.bmp"))
            assertFalse(apk.entries().asSequence().any { it.name.endsWith("/home.json") })
        }
    }
}
