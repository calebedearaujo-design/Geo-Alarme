package com.example.viewmodel

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.service.GeoAlarmService
import com.example.data.AppDatabase
import com.example.data.GeoAlarm
import com.example.data.GeoAlarmRepository
import com.example.service.LocationStateTracker
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GeoAlarmViewModel(private val repository: GeoAlarmRepository) : ViewModel() {

    val allAlarms: StateFlow<List<GeoAlarm>> = repository.allAlarmsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val currentLocation = LocationStateTracker.currentLocation
    val distancesMap = LocationStateTracker.distancesMap
    val triggeredAlarm = LocationStateTracker.triggeredAlarm
    val isServiceRunning = LocationStateTracker.isServiceRunning

    fun addAlarm(name: String, latitude: Double, longitude: Double, radius: Double) {
        viewModelScope.launch {
            repository.insertAlarm(
                GeoAlarm(
                    name = name,
                    latitude = latitude,
                    longitude = longitude,
                    radiusInMeters = radius
                )
            )
        }
    }

    fun toggleAlarm(alarm: GeoAlarm) {
        viewModelScope.launch {
            val updated = alarm.copy(isEnabled = !alarm.isEnabled, isTriggered = false)
            repository.updateAlarm(updated)
        }
    }

    fun deleteAlarm(alarm: GeoAlarm) {
        viewModelScope.launch {
            repository.deleteAlarm(alarm)
        }
    }

    fun startTrackingService(context: Context) {
        val intent = Intent(context, GeoAlarmService::class.java).apply {
            action = GeoAlarmService.ACTION_START_SERVICE
        }
        context.startService(intent)
    }

    fun stopTrackingService(context: Context) {
        val intent = Intent(context, GeoAlarmService::class.java).apply {
            action = GeoAlarmService.ACTION_STOP_SERVICE
        }
        context.startService(intent)
    }

    fun dismissRingingAlarm(context: Context) {
        val intent = Intent(context, GeoAlarmService::class.java).apply {
            action = GeoAlarmService.ACTION_DISMISS_ALARM
        }
        context.startService(intent)
    }
}

class GeoAlarmViewModelFactory(private val repository: GeoAlarmRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(GeoAlarmViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return GeoAlarmViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
