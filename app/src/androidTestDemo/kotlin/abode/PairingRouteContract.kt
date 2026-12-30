// Route isolation assertions shared by the Full UI and repair packets.
package abode.home.checks

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeTestRule

// Use in androidTest with the actual navigation graph and a fake SDK.
// Supply actions that wait for the target route and assert its own unique marker.
// Each visit callback starts at Home and stays at that destination. home() returns to Home.
fun ComposeTestRule.verifyTimeoutIsolation(
    triggerTimeout: () -> Unit,
    home: () -> Unit,
    settings: () -> Unit,
    groups: () -> Unit,
    away: () -> Unit,
    newAttempt: () -> Unit,
    emitLateFailureForFirstAttempt: () -> Unit,
) {
    fun expectClean() {
        waitForIdle()
        onNodeWithTag("pairingRecovery").assertDoesNotExist()
        onAllNodes(
                hasText("Pairing timed out", substring = true, ignoreCase = true) or
                    hasText("Tuya 1006", substring = true, ignoreCase = true)
            )
            .assertCountEquals(0)
    }
    triggerTimeout()
    waitForIdle()
    onNodeWithTag("pairingRecovery").assertIsDisplayed()
    onNodeWithText("Check devices").assertIsEnabled().assertHasClickAction()
    home()
    onNodeWithTag("emptyHome").assertExists()
    expectClean()
    for (visit in listOf(settings, groups, away)) {
        visit()
        expectClean()
        home()
        expectClean()
    }
    newAttempt()
    emitLateFailureForFirstAttempt()
    expectClean()
}
