package com.captainslog.drivetracker.ui

import android.Manifest
import android.app.Activity
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.captainslog.drivetracker.export.TripExporter
import com.captainslog.drivetracker.ui.components.CockpitIcons
import com.captainslog.drivetracker.ui.i18n.AppTranslations
import com.captainslog.drivetracker.ui.i18n.LocalAppStrings
import com.captainslog.drivetracker.ui.i18n.appStrings
import com.captainslog.drivetracker.ui.screens.CockpitScreen
import com.captainslog.drivetracker.ui.screens.InsightsSettingsScreen
import com.captainslog.drivetracker.ui.screens.TrackModeScreen
import com.captainslog.drivetracker.ui.screens.TripDetailBottomSheet
import com.captainslog.drivetracker.ui.screens.TripHistoryScreen
import com.captainslog.drivetracker.ui.theme.CaptainsLogTheme
import com.captainslog.drivetracker.ui.theme.CockpitTheme

@Composable
fun CaptainsLogRoot(
    viewModel: DriveTrackerViewModel,
    onSystemBarDarkChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val liveSnapshot by viewModel.liveSnapshot.collectAsStateWithLifecycle()
    val trackSnapshot by viewModel.trackSnapshot.collectAsStateWithLifecycle()
    val gForce by viewModel.gForce.collectAsStateWithLifecycle()
    val trips by viewModel.trips.collectAsStateWithLifecycle()
    val insights by viewModel.insights.collectAsStateWithLifecycle()
    val badges by viewModel.badges.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategoryFilter.collectAsStateWithLifecycle()
    val selectedTripId by viewModel.selectedTripId.collectAsStateWithLifecycle()
    val lastCompletedTrip by viewModel.lastCompletedTrip.collectAsStateWithLifecycle()

    val resolvedStrings = AppTranslations.resolve(settings.language)

    CaptainsLogTheme(themeMode = settings.themeMode) {
        val palette = CockpitTheme.palette
        DisposableEffect(palette.isDark) {
            onSystemBarDarkChanged(palette.isDark)
            onDispose {}
        }

        CompositionLocalProvider(LocalAppStrings provides resolvedStrings) {
            val strings = appStrings()
            var currentTab by rememberSaveable { mutableIntStateOf(0) }
            var permissionDeniedNotice by rememberSaveable { mutableStateOf(false) }
            var pendingTrackStartAfterPerm by rememberSaveable { mutableStateOf(false) }

            val keepScreenOn = (liveSnapshot.isRecordingOrPaused || trackSnapshot.isActive) &&
                settings.keepScreenOnDuringDrive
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
                    if (pendingTrackStartAfterPerm) {
                        pendingTrackStartAfterPerm = false
                        viewModel.startRealTrackSession()
                    } else {
                        viewModel.startRealDrive()
                    }
                } else {
                    pendingTrackStartAfterPerm = false
                    permissionDeniedNotice = true
                }
            }

            val launchPermissions = { forTrack: Boolean ->
                pendingTrackStartAfterPerm = forTrack
                val perms = buildList {
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }.toTypedArray()
                permissionLauncher.launch(perms)
            }

            val requestOrStartGpsDrive = {
                if (viewModel.hasLocationPermission()) {
                    permissionDeniedNotice = false
                    viewModel.startRealDrive()
                    Unit
                } else {
                    launchPermissions(false)
                }
            }

            val requestOrStartGpsTrack = {
                if (viewModel.hasLocationPermission()) {
                    permissionDeniedNotice = false
                    viewModel.startRealTrackSession()
                    Unit
                } else {
                    launchPermissions(true)
                }
            }

            // Selecting Petrolhead mode switches to the Petrolhead screen & automatically arms GPS Start Point capture
            val selectPetrolheadMode = {
                currentTab = 1
                if (!trackSnapshot.isActive) {
                    if (viewModel.hasLocationPermission()) {
                        permissionDeniedNotice = false
                        viewModel.onSelectPetrolheadMode()
                    } else {
                        launchPermissions(true)
                    }
                }
            }

            Scaffold(
                modifier = modifier.fillMaxSize(),
                containerColor = palette.background,
                bottomBar = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(thickness = 1.dp, color = palette.border)
                        NavigationBar(
                            containerColor = palette.navBar,
                            tonalElevation = 0.dp,
                        ) {
                            val navColors = NavigationBarItemDefaults.colors(
                                selectedIconColor = palette.primaryAccent,
                                selectedTextColor = palette.primaryAccent,
                                indicatorColor = palette.primaryAccent.copy(alpha = 0.12f),
                                unselectedIconColor = palette.textSecondary,
                                unselectedTextColor = palette.textSecondary,
                            )

                            NavigationBarItem(
                                selected = currentTab == 0,
                                onClick = { currentTab = 0 },
                                colors = navColors,
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (liveSnapshot.isRecordingOrPaused && !trackSnapshot.isActive) {
                                                Badge(containerColor = palette.emerald)
                                            }
                                        }
                                    ) {
                                        Icon(CockpitIcons.Speedometer, contentDescription = strings.navCockpit)
                                    }
                                },
                                label = { Text(strings.navCockpit) },
                            )

                            NavigationBarItem(
                                selected = currentTab == 1,
                                onClick = selectPetrolheadMode,
                                colors = navColors,
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (trackSnapshot.isActive) {
                                                Badge(containerColor = palette.purple)
                                            }
                                        }
                                    ) {
                                        Icon(CockpitIcons.TrackFlag, contentDescription = strings.navPetrolhead)
                                    }
                                },
                                label = { Text(strings.navPetrolhead) },
                            )

                            NavigationBarItem(
                                selected = currentTab == 2,
                                onClick = { currentTab = 2 },
                                colors = navColors,
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (trips.isNotEmpty()) {
                                                Badge(
                                                    containerColor = palette.primaryAccent.copy(alpha = 0.18f),
                                                ) {
                                                    Text(trips.size.toString(), color = palette.primaryAccent)
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(CockpitIcons.RouteLog, contentDescription = strings.navLogbook)
                                    }
                                },
                                label = { Text(strings.navLogbook) },
                            )

                            val unlockedBadges = badges.count { it.isUnlocked }
                            NavigationBarItem(
                                selected = currentTab == 3,
                                onClick = { currentTab = 3 },
                                colors = navColors,
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (unlockedBadges > 0) {
                                                Badge(containerColor = palette.amber.copy(alpha = 0.22f)) {
                                                    Text(unlockedBadges.toString(), color = palette.amber)
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(CockpitIcons.Insights, contentDescription = strings.navInsights)
                                    }
                                },
                                label = { Text(strings.navInsights) },
                            )
                        }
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
                            gForce = gForce,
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
                            onSwitchToPetrolheadMode = selectPetrolheadMode,
                            onInspectCompletedTrip = { trip ->
                                viewModel.dismissCompletedBanner()
                                viewModel.openTripDetail(trip.id)
                            },
                            onDismissCompletedBanner = viewModel::dismissCompletedBanner,
                        )

                        1 -> TrackModeScreen(
                            trackSnapshot = trackSnapshot,
                            gForce = gForce,
                            performance = liveSnapshot.performance,
                            permissionDeniedNotice = permissionDeniedNotice,
                            onStartGpsTrack = requestOrStartGpsTrack,
                            onStartSimulatedCircuit = {
                                permissionDeniedNotice = false
                                viewModel.startSimulatedTrackSession()
                            },
                            onStopTrackSession = viewModel::stopTrackSession,
                            onRelocateStartPointHere = {
                                if (!viewModel.relocateTrackStartPointHere() && !viewModel.hasLocationPermission()) {
                                    launchPermissions(true)
                                }
                            },
                            onCalibrateGMeter = viewModel::calibrateGMeter,
                            onResetSession = viewModel::resetTrackSession,
                        )

                        2 -> TripHistoryScreen(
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
                            badges = badges,
                            settings = settings,
                            onUpdateSettings = viewModel::updateSettings,
                            onPlayTestChime = viewModel::playTestSpeedChime,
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
    }
}
