package com.captainslog.drivetracker.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.captainslog.drivetracker.model.DriveSettings
import com.captainslog.drivetracker.model.DriveStatus
import com.captainslog.drivetracker.model.GForceSnapshot
import com.captainslog.drivetracker.model.LiveDriveSnapshot
import com.captainslog.drivetracker.model.ThemeMode
import com.captainslog.drivetracker.ui.screens.CockpitScreen
import com.captainslog.drivetracker.ui.theme.CaptainsLogTheme
import org.junit.Rule
import org.junit.Test

class CockpitScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun cockpitScreen_displaysDistanceSpeedsAndTrafficTime() {
        composeTestRule.setContent {
            CaptainsLogTheme(themeMode = ThemeMode.LIGHT) {
                CockpitScreen(
                    snapshot = LiveDriveSnapshot(
                        status = DriveStatus.MOVING,
                        currentSpeedKmh = 64.0,
                        distanceKm = 12.45,
                        activeDriveDurationMs = 15 * 60_000L,
                        trafficStoppedDurationMs = 4 * 60_000L,
                        movingAvgSpeedKmh = 49.8,
                        overallAvgSpeedKmh = 39.3,
                        maxSpeedKmh = 88.5,
                        minMovingSpeedKmh = 14.2,
                        trafficStopCount = 3,
                    ),
                    gForce = GForceSnapshot(),
                    settings = DriveSettings(themeMode = ThemeMode.LIGHT),
                    lastCompletedTrip = null,
                    permissionDeniedNotice = false,
                    onStartGpsDrive = {},
                    onStartSimulatedDrive = {},
                    onPauseDrive = {},
                    onResumeDrive = {},
                    onFinishDrive = { _, _ -> },
                    onInspectCompletedTrip = {},
                    onDismissCompletedBanner = {},
                )
            }
        }

        composeTestRule.onNodeWithText("12.5 km").assertExists()
        composeTestRule.onNodeWithText("ACTUAL DRIVE TIME").assertExists()
        composeTestRule.onNodeWithText("TIME IN TRAFFIC").assertExists()
        composeTestRule.onNodeWithText("49.8 km/h").assertExists()
        composeTestRule.onNodeWithText("88.5 km/h").assertExists()
        composeTestRule.onNodeWithText("14.2 km/h").assertExists()
    }
}
