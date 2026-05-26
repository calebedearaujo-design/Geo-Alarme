package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppDatabase
import com.example.data.GeoAlarm
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GeoAlarmService : Service() {

    companion object {
        const val ACTION_START_SERVICE = "ACTION_START_SERVICE"
        const val ACTION_STOP_SERVICE = "ACTION_STOP_SERVICE"
        const val ACTION_DISMISS_ALARM = "ACTION_DISMISS_ALARM"

        private const val NOTIFICATION_ID_TRACKING = 101
        private const val NOTIFICATION_ID_ALARM = 102

        private const val TRACKING_CHANNEL_ID = "geo_alarm_tracking_channel"
        private const val ALARM_CHANNEL_ID = "geo_alarm_triggered_channel"
    }

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var locationCallback: LocationCallback? = null
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    private lateinit var database: AppDatabase

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getDatabase(this)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        initVibrator()
        createNotificationChannels()
    }

    private fun initVibrator() {
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START_SERVICE

        when (action) {
            ACTION_START_SERVICE -> {
                startForegroundTracking()
            }
            ACTION_STOP_SERVICE -> {
                stopForegroundTracking()
            }
            ACTION_DISMISS_ALARM -> {
                dismissRingingAlarm()
            }
        }

        return START_STICKY
    }

    private fun startForegroundTracking() {
        LocationStateTracker.setServiceRunning(true)

        val trackingNotification = buildTrackingNotification(getString(R.string.app_name), "Procurando sinal de GPS...")
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID_TRACKING, 
                trackingNotification, 
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID_TRACKING, trackingNotification)
        }

        startLocationUpdates()
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (locationCallback != null) return // Already updating

        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000L).apply {
            setMinUpdateIntervalMillis(3000L)
            setWaitForAccurateLocation(false)
        }.build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                val lastLocation = locationResult.lastLocation ?: return
                LocationStateTracker.updateLocation(lastLocation)
                checkProximity(lastLocation)
            }
        }

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest, 
                locationCallback!!, 
                mainLooper
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun checkProximity(location: Location) {
        serviceScope.launch {
            val activeAlarms = withContext(Dispatchers.IO) {
                database.geoAlarmDao().getActiveAlarms()
            }

            val distances = mutableMapOf<Long, Float>()
            var triggered: GeoAlarm? = null

            for (alarm in activeAlarms) {
                val results = FloatArray(1)
                Location.distanceBetween(
                    location.latitude,
                    location.longitude,
                    alarm.latitude,
                    alarm.longitude,
                    results
                )
                val distanceInMeters = results[0]
                distances[alarm.id] = distanceInMeters

                // If within radius and not already triggered
                if (distanceInMeters <= alarm.radiusInMeters && !alarm.isTriggered) {
                    triggered = alarm
                }
            }

            LocationStateTracker.updateDistances(distances)

            if (triggered != null) {
                triggerAlarm(triggered)
            }
        }
    }

    private fun triggerAlarm(alarm: GeoAlarm) {
        serviceScope.launch {
            // Update database so we don't spam trigger
            withContext(Dispatchers.IO) {
                database.geoAlarmDao().setTriggered(alarm.id, true)
            }

            LocationStateTracker.setTriggeredAlarm(alarm)
            startAlarmSound()
            startVibration()
            showAlarmNotification(alarm)
        }
    }

    private fun startAlarmSound() {
        if (mediaPlayer?.isPlaying == true) return
        try {
            val alarmUri: Uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            mediaPlayer = MediaPlayer().apply {
                setDataSource(applicationContext, alarmUri)
                setAudioStreamType(AudioManager.STREAM_ALARM)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            try {
                val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                mediaPlayer = MediaPlayer().apply {
                    setDataSource(applicationContext, fallbackUri)
                    setAudioStreamType(AudioManager.STREAM_ALARM)
                    isLooping = true
                    prepare()
                    start()
                }
            } catch (ex: Exception) {
                ex.printStackTrace()
            }
        }
    }

    private fun startVibration() {
        vibrator?.let { v ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val pattern = longArrayOf(0, 800, 400, 800, 400)
                val amplitudes = intArrayOf(0, 255, 0, 255, 0)
                v.vibrate(VibrationEffect.createWaveform(pattern, amplitudes, 1))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(longArrayOf(0, 1000, 500, 1000), 1)
            }
        }
    }

    private fun stopVibration() {
        try {
            vibrator?.cancel()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun stopAlarmSound() {
        mediaPlayer?.let {
            try {
                if (it.isPlaying) {
                    it.stop()
                }
                it.release()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        mediaPlayer = null
    }

    private fun showAlarmNotification(alarm: GeoAlarm) {
        val dismissIntent = Intent(this, GeoAlarmService::class.java).apply {
            action = ACTION_DISMISS_ALARM
        }
        val dismissPendingIntent = PendingIntent.getService(
            this,
            1,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            2,
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmNotification = NotificationCompat.Builder(this, ALARM_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Alarme Ativo! Próximo ao destino")
            .setContentText("Você está a poucos metros de: ${alarm.name}")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Desligar Alarme", dismissPendingIntent)
            .build()

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID_ALARM, alarmNotification)
    }

    private fun dismissRingingAlarm() {
        stopAlarmSound()
        stopVibration()

        val triggered = LocationStateTracker.triggeredAlarm.value
        LocationStateTracker.setTriggeredAlarm(null)

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(NOTIFICATION_ID_ALARM)

        if (triggered != null) {
            serviceScope.launch {
                withContext(Dispatchers.IO) {
                    // Turn off and reset trigger for the alarm so the user must toggle it again to reuse, or it's simply silenced
                    val updated = triggered.copy(isEnabled = false, isTriggered = false)
                    database.geoAlarmDao().updateAlarm(updated)
                }
            }
        }
    }

    private fun stopForegroundTracking() {
        stopLocationUpdates()
        stopAlarmSound()
        stopVibration()

        LocationStateTracker.setServiceRunning(false)
        LocationStateTracker.setTriggeredAlarm(null)

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(NOTIFICATION_ID_ALARM)
        notificationManager.cancel(NOTIFICATION_ID_TRACKING)

        stopSelf()
    }

    private fun stopLocationUpdates() {
        locationCallback?.let {
            fusedLocationClient.removeLocationUpdates(it)
        }
        locationCallback = null
    }

    private fun buildTrackingNotification(title: String, text: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, GeoAlarmService::class.java).apply {
            action = ACTION_STOP_SERVICE
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            3,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, TRACKING_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppPendingIntent)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Encerrar Rastreamento", stopPendingIntent)
            .build()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val trackingChannel = NotificationChannel(
                TRACKING_CHANNEL_ID,
                "Monitoramento de GPS",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notificação permanente mostrando que o app está ativo monitorando sua localização."
                setShowBadge(false)
            }

            val alarmChannel = NotificationChannel(
                ALARM_CHANNEL_ID,
                "Lembrete Geográfico (Alarme)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Canal prioritário para alertas quando você chega ao local ideal."
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }

            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(trackingChannel)
            notificationManager.createNotificationChannel(alarmChannel)
        }
    }

    override fun onDestroy() {
        stopLocationUpdates()
        stopAlarmSound()
        stopVibration()
        LocationStateTracker.setServiceRunning(false)
        LocationStateTracker.setTriggeredAlarm(null)
        serviceJob.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
