package com.example.data

import kotlinx.coroutines.flow.Flow

class GeoAlarmRepository(private val dao: GeoAlarmDao) {
    val allAlarmsFlow: Flow<List<GeoAlarm>> = dao.getAllAlarmsFlow()

    suspend fun getAllAlarms(): List<GeoAlarm> = dao.getAllAlarms()

    suspend fun getActiveAlarms(): List<GeoAlarm> = dao.getActiveAlarms()

    suspend fun insertAlarm(alarm: GeoAlarm): Long = dao.insertAlarm(alarm)

    suspend fun updateAlarm(alarm: GeoAlarm) = dao.updateAlarm(alarm)

    suspend fun deleteAlarm(alarm: GeoAlarm) = dao.deleteAlarm(alarm)

    suspend fun deleteAlarmById(id: Long) = dao.deleteAlarmById(id)

    suspend fun setTriggered(id: Long, isTriggered: Boolean) = dao.setTriggered(id, isTriggered)

    suspend fun resetAllTriggered() = dao.resetAllTriggered()
}
