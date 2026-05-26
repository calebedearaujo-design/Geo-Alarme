package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "geo_alarms")
data class GeoAlarm(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusInMeters: Double,
    val isEnabled: Boolean = true,
    val isTriggered: Boolean = false
)
