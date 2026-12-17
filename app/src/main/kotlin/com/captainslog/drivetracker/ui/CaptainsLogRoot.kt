package com.captainslog.drivetracker.ui

import android.Manifest
import android.app.Activity
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.captainslog.drivetracker.export.TripExporter
import com.captainslog.drivetracker.ui.components.CockpitIcons
import com.captainslog.drivetracker.ui.screens.CockpitScreen
import com.captainslog.drivetracker.ui.screens.InsightsSettingsScreen
import com.captainslog.drivetracker.ui.screens.TripDetailBottomSheet
import com.captainslog.drivetracker.ui.screens.TripHistoryScreen
import com.captainslog.drivetracker.ui.theme.CockpitCard
import com.captainslog.drivetracker.ui.theme.CockpitSurface
import com.captainslog.drivetracker.ui.theme.ObsidianBg
import com.captainslog.drivetracker.ui.theme.TelemetryCyan
import com.captainslog.drivetracker.ui.theme.TelemetryEmerald
import com.captainslog.drivetracker.ui.theme.TextSecondaryDark

@Composable
fun CaptainsLogRoot(
    viewModel: DriveTrackerViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val liveSnapshot by viewModel.liveSnapshot.collectAsStateWithLifecycle()
    val trips by viewModel.trips.collectAsStateWithLifecycle()
    val insights by viewModel.insights.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategoryFilter.collectAsStateWithLifecycle()
    val selectedTripId by viewModel.selectedTripId.collectAsStateWithLifecycle()
    val lastCompletedTrip by viewModel.lastCompletedTrip.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableIntStateOf(0) }
    var permissionDeniedNotice by rememberSaveable { mutableStateOf(false) }

    val keepScreenOn = liveSnapshot.isRecordingOrPaused && settings.keepScreenOnDuringDrive
    DisposableEffect(keepScreenOn, context) {
        val window = (context as? Activity)?.window
        if (keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            permissionDeniedNotice = false
            viewModel.startRealDrive()
        } else {
            permissionDeniedNotice = true
        }
    }

    val requestOrStartGpsDrive = {
        if (viewModel.hasLocationPermission()) {
            permissionDeniedNotice = false
            viewModel.startRealDrive()
            Unit
        } else {
            val perms = buildList {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
            permissionLauncher.launch(perms)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ObsidianBg,
        bottomBar = {
            NavigationBar(
                containerColor = CockpitSurface,
            ) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = TelemetryCyan,
                    selectedTextColor = TelemetryCyan,
                    indicatorColor = CockpitCard,
                    unselectedIconColor = TextSecondaryDark,
                    unselectedTextColor = TextSecondaryDark,
                )

                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    colors = navColors,
                    icon = {
                        BadgedBox(
                            badge = {
                                if (liveSnapshot.isRecordingOrPaused) {
                                    Badge(containerColor = TelemetryEmerald)
                                }
                            }
                        ) {
                            Icon(CockpitIcons.Speedometer, contentDescription = "Cockpit")
                        }
                    },
                    label = { Text("Cockpit") },
                )

                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    colors = navColors,
                    icon = {
                        BadgedBox(
                            badge = {
                                if (trips.isNotEmpty()) {
                                    Badge(containerColor = CockpitCard) {
                                        Text(trips.size.toString(), color = TelemetryCyan)
                                    }
                                }
                            }
                        ) {
                            Icon(CockpitIcons.RouteLog, contentDescription = "Trip Log")
                        }
                    },
                    label = { Text("Trip Log") },
                )

                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    colors = navColors,
                    icon = { Icon(CockpitIcons.Insights, contentDescription = "Insights") },
                    label = { Text("Insights") },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (currentTab) {
                0 -> CockpitScreen(
                    snapshot = liveSnapshot,
                    settings = settings,
                    lastCompletedTrip = lastCompletedTrip,
                    permissionDeniedNotice = permissionDeniedNotice,
                    onStartGpsDrive = requestOrStartGpsDrive,
                    onStartSimulatedDrive = {
                        permissionDeniedNotice = false
                        viewModel.startSimulatedDrive()
                    },
                    onPauseDrive = viewModel::pauseDrive,
                    onResumeDrive = viewModel::resumeDrive,
                    onFinishDrive = { title, category ->
                        viewModel.finishDrive(title, category)
                    },
                    onInspectCompletedTrip = { trip ->
                        viewModel.dismissCompletedBanner()
                        viewModel.openTripDetail(trip.id)
                    },
                    onDismissCompletedBanner = viewModel::dismissCompletedBanner,
                )

                1 -> TripHistoryScreen(
                    trips = trips,
                    selectedCategory = selectedCategory,
                    onSelectCategory = viewModel::setCategoryFilter,
                    onTripClick = { viewModel.openTripDetail(it.id) },
                    onSeedSampleTrips = viewModel::seedSampleTrips,
                    onStartSimulatedDrive = {
                        currentTab = 0
                        viewModel.startSimulatedDrive()
                    },
                )

                else -> InsightsSettingsScreen(
                    insights = insights,
                    settings = settings,
                    onUpdateSettings = viewModel::updateSettings,
                    onSeedSampleTrips = viewModel::seedSampleTrips,
                    onClearAllTrips = viewModel::clearAllTrips,
                )
            }
        }
    }

    val activeDetailTrip = selectedTripId?.let { id -> trips.firstOrNull { it.id == id } }
    if (activeDetailTrip != null) {
        TripDetailBottomSheet(
            trip = activeDetailTrip,
            settings = settings,
            onDismiss = viewModel::closeTripDetail,
            onUpdateMeta = { title, category ->
                viewModel.updateTripMeta(activeDetailTrip.id, title, category)
            },
            onExportGpx = { trip ->
                TripExporter.shareTripFile(context, trip, asGpx = true)
            },
            onExportCsv = { trip ->
                TripExporter.shareTripFile(context, trip, asGpx = false)
            },
            onDeleteTrip = { trip ->
                viewModel.deleteTrip(trip.id)
            },
        )
    }
}
