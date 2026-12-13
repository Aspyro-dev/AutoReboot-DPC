package com.example.autoreboot

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test

/** Only opens controls. Never changes the device owner's settings. */
class DashboardSmokeTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun durationDialogAndActivityLogAreReachable() {
        ui.onNodeWithText("Lock duration").performScrollTo().performClick()
        ui.onNodeWithText("Cancel").performClick()
        ui.onNodeWithText("Recent activity").performScrollTo().performClick()
        ui.onNodeWithText("Hide").assertIsDisplayed()
    }
}
