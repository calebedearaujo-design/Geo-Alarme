package com.example.service

import android.location.Location
import com.example.data.GeoAlarm
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object LocationStateTracker {
    private val _currentLocation = MutableStateFlow<Location?>(null)
    val currentLocation: StateFlow<Location?> = _currentLocation

    private val _distancesMap = MutableStateFlow<Map<Long, Float>>(emptyMap())
    val distancesMap: StateFlow<Map<Long, Float>> = _distancesMap

    private val _triggeredAlarm = MutableStateFlow<GeoAlarm?>(null)
    val triggeredAlarm: StateFlow<GeoAlarm?> = _triggeredAlarm

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning

    fun updateLocation(location: Location?) {
        _currentLocation.value = location
    }

    fun updateDistances(distances: Map<Long, Float>) {
        _distancesMap.value = distances
    }

    fun setTriggeredAlarm(alarm: GeoAlarm?) {
        _triggeredAlarm.value = alarm
    }

    fun setServiceRunning(running: Boolean) {
        _isServiceRunning.value = running
    }
}
