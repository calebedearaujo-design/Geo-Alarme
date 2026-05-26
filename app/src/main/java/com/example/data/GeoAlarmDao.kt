package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface GeoAlarmDao {
    @Query("SELECT * FROM geo_alarms ORDER BY id DESC")
    fun getAllAlarmsFlow(): Flow<List<GeoAlarm>>

    @Query("SELECT * FROM geo_alarms")
    suspend fun getAllAlarms(): List<GeoAlarm>

    @Query("SELECT * FROM geo_alarms WHERE isEnabled = 1")
    suspend fun getActiveAlarms(): List<GeoAlarm>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlarm(alarm: GeoAlarm): Long

    @Update
    suspend fun updateAlarm(alarm: GeoAlarm)

    @Delete
    suspend fun deleteAlarm(alarm: GeoAlarm)

    @Query("DELETE FROM geo_alarms WHERE id = :id")
    suspend fun deleteAlarmById(id: Long)

    @Query("UPDATE geo_alarms SET isTriggered = :isTriggered WHERE id = :id")
    suspend fun setTriggered(id: Long, isTriggered: Boolean)

    @Query("UPDATE geo_alarms SET isTriggered = 0")
    suspend fun resetAllTriggered()
}
