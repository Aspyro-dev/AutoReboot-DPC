package com.example.autoreboot

import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w392dp-h852dp-xxhdpi")
class DashboardTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun missingOwnerDoesNotClaimMonitoring() {
        ui.onNodeWithText("Setup required").assertIsDisplayed()
        ui.onNode(isToggleable()).assertIsOff().assertIsNotEnabled()
        ui.onNodeWithText("Recent activity").performScrollTo().performClick()
        ui.onNodeWithText("No activity yet.").assertIsDisplayed()
    }

    @Test fun setupGuideExplainsRequiredActivationWithoutChangingSettings() {
        ui.onNodeWithText("Set up AutoReboot").performScrollTo().performClick()
        ui.onNodeWithText("Setup guide").assertIsDisplayed()
        ui.onNodeWithText("Open QR releases").assertExists()
        ui.onNodeWithText("2. Back up before resetting").assertExists()
        ui.onNodeWithText("Open full setup guide").assertExists()
        ui.onNodeWithText("Done").performClick()
        ui.onNodeWithText("Setup required").assertExists()
        ui.onNode(isToggleable()).assertIsOff().assertIsNotEnabled()
    }

    @Test fun choosingDurationSurvivesRecreationAndCancelPreservesIt() {
        ui.onNodeWithText("Lock duration").performScrollTo().performClick()
        ui.onNodeWithText("5 minutes").performScrollTo().performClick()
        ui.waitForIdle()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("Lock duration").performScrollTo().performClick()
        ui.onNode(hasText("5 minutes") and isSelected()).assertIsDisplayed()
        ui.onNodeWithText("Cancel").performClick()
        ui.onAllNodesWithText("5 minutes").assertCountEquals(2)
        assertEquals(5 * MINUTE, ui.activity.monitor.state.value.settings.duration)
    }

    @Test fun switchAndStatusReflectEachOtherImmediately() {
        ui.runOnIdle {
            val app = ui.activity.application
            shadowOf(app.getSystemService(DevicePolicyManager::class.java))
                .setDeviceOwner(ComponentName(app, AutoRebootDeviceAdmin::class.java))
            shadowOf(app.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
            app.monitor.connect()
        }
        ui.onNodeWithText("Ready").assertIsDisplayed()
        ui.onNode(isToggleable()).assertIsOn().performClick()
        ui.onNodeWithText("Paused").assertIsDisplayed()
        ui.onNode(isToggleable()).assertIsOff().performClick()
        ui.onNodeWithText("Ready").assertIsDisplayed()
    }
}
