package com.captainslog.drivetracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.captainslog.drivetracker.AppContainer
import com.captainslog.drivetracker.data.SettingsStore
import com.captainslog.drivetracker.data.TripRepository
import com.captainslog.drivetracker.model.DriveSettings
import com.captainslog.drivetracker.model.DriverBadgeStatus
import com.captainslog.drivetracker.model.GForceSnapshot
import com.captainslog.drivetracker.model.LifetimeInsights
import com.captainslog.drivetracker.model.LiveDriveSnapshot
import com.captainslog.drivetracker.model.TrackSessionSnapshot
import com.captainslog.drivetracker.model.TripCategory
import com.captainslog.drivetracker.model.TripRecord
import com.captainslog.drivetracker.service.DriveSessionController
import com.captainslog.drivetracker.tracking.BadgeEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DriveTrackerViewModel(
    private val sessionController: DriveSessionController,
    private val tripRepository: TripRepository,
    private val settingsStore: SettingsStore,
) : ViewModel() {

    val liveSnapshot: StateFlow<LiveDriveSnapshot> = sessionController.liveSnapshot
    val trackSnapshot: StateFlow<TrackSessionSnapshot> = sessionController.trackSnapshot
    val gForce: StateFlow<GForceSnapshot> = sessionController.gForce
    val trips: StateFlow<List<TripRecord>> = tripRepository.trips
    val insights: StateFlow<LifetimeInsights> = tripRepository.insights
    val settings: StateFlow<DriveSettings> = settingsStore.settings
    val lastCompletedTrip: StateFlow<TripRecord?> = sessionController.lastCompletedTrip

    val badges: StateFlow<List<DriverBadgeStatus>> = combine(
        trips,
        insights,
        liveSnapshot,
        trackSnapshot,
    ) { tripList, insightData, live, track ->
        BadgeEngine.evaluateBadges(tripList, insightData, live, track)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedCategoryFilter = MutableStateFlow<TripCategory?>(null)
    val selectedCategoryFilter: StateFlow<TripCategory?> = _selectedCategoryFilter.asStateFlow()

    private val _selectedTripId = MutableStateFlow<Long?>(null)
    val selectedTripId: StateFlow<Long?> = _selectedTripId.asStateFlow()

    fun hasLocationPermission(): Boolean = sessionController.hasLocationPermission()

    fun startRealDrive(): Boolean = sessionController.startRealDrive()

    fun startSimulatedDrive() {
        sessionController.startSimulatedDrive()
    }

    fun pauseDrive() {
        sessionController.pauseDrive()
    }

    fun resumeDrive() {
        sessionController.resumeDrive()
    }

    fun finishDrive(customTitle: String?, category: TripCategory) {
        sessionController.finishDrive(customTitle = customTitle, category = category)
    }

    // Track Mode & G-Meter controls
    fun setTrackStartGateHere(): Boolean = sessionController.setTrackStartGateHere()

    fun clearTrackGate() {
        sessionController.clearTrackGate()
    }

    fun resetTrackLaps() {
        sessionController.resetTrackLaps()
    }

    fun startRealTrackSession(): Boolean = sessionController.startRealTrackSession()

    fun startSimulatedTrackSession() {
        sessionController.startSimulatedTrackSession()
    }

    fun stopTrackSession() {
        sessionController.stopTrackSession(saveToLogbook = true)
    }

    fun calibrateGMeter() {
        sessionController.calibrateGMeter()
    }

    fun resetPerformanceRuns() {
        sessionController.resetPerformanceRuns()
    }

    fun playTestSpeedChime() {
        sessionController.playTestSpeedChime()
    }

    fun dismissCompletedBanner() {
        sessionController.clearCompletedTripBanner()
    }

    fun setCategoryFilter(category: TripCategory?) {
        _selectedCategoryFilter.value = category
    }

    fun openTripDetail(tripId: Long) {
        _selectedTripId.value = tripId
    }

    fun closeTripDetail() {
        _selectedTripId.value = null
    }

    fun updateTripMeta(tripId: Long, title: String, category: TripCategory) {
        viewModelScope.launch {
            tripRepository.renameOrRecategorize(tripId, title, category)
        }
    }

    fun deleteTrip(tripId: Long) {
        viewModelScope.launch {
            if (_selectedTripId.value == tripId) {
                _selectedTripId.value = null
            }
            tripRepository.deleteTrip(tripId)
        }
    }

    fun seedSampleTrips() {
        viewModelScope.launch {
            tripRepository.seedSampleTrips()
        }
    }

    fun clearAllTrips() {
        viewModelScope.launch {
            _selectedTripId.value = null
            tripRepository.clearAllTrips()
        }
    }

    fun updateSettings(transform: (DriveSettings) -> DriveSettings) {
        settingsStore.update(transform)
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return DriveTrackerViewModel(
                        sessionController = container.sessionController,
                        tripRepository = container.tripRepository,
                        settingsStore = container.settingsStore,
                    ) as T
                }
            }
    }
}
