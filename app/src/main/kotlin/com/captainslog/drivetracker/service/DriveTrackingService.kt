package com.captainslog.drivetracker.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.captainslog.drivetracker.CaptainsLogApp
import com.captainslog.drivetracker.MainActivity
import com.captainslog.drivetracker.R
import com.captainslog.drivetracker.model.DriveStatus
import com.captainslog.drivetracker.model.LiveDriveSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Locale

class DriveTrackingService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as? CaptainsLogApp
        val controller = app?.container?.sessionController
        if (controller == null || !controller.hasLocationPermission()) {
            stopSelf()
            return START_NOT_STICKY
        }

        when (intent?.action) {
            ACTION_PAUSE -> controller.pauseDrive()
            ACTION_RESUME -> controller.resumeDrive()
            ACTION_STOP -> {
                controller.finishDrive()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val initialNotification = buildNotification(controller.liveSnapshot.value)
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    initialNotification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
                )
            } else {
                startForeground(NOTIFICATION_ID, initialNotification)
            }
        }.isSuccess

        if (!started) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (observerJob == null) {
            observerJob = serviceScope.launch {
                controller.liveSnapshot.collectLatest { snapshot ->
                    if (snapshot.status == DriveStatus.IDLE) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        val nm = getSystemService(NotificationManager::class.java)
                        nm?.notify(NOTIFICATION_ID, buildNotification(snapshot))
                    }
                }
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun buildNotification(snapshot: LiveDriveSnapshot): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val statusLabel = when (snapshot.status) {
            DriveStatus.MOVING -> String.format(Locale.US, "%.0f km/h • Moving", snapshot.currentSpeedKmh)
            DriveStatus.IN_TRAFFIC -> "Stopped in Traffic"
            DriveStatus.PAUSED -> "Drive Paused"
            DriveStatus.IDLE -> "Ready"
        }

        val driveMins = snapshot.activeDriveDurationMs / 60_000L
        val trafficMins = snapshot.trafficStoppedDurationMs / 60_000L
        val bodyText = String.format(
            Locale.US,
            "%.2f km • Drive %dm • Traffic %dm • Avg %.0f km/h",
            snapshot.distanceKm,
            driveMins,
            trafficMins,
            snapshot.movingAvgSpeedKmh,
        )

        val toggleIntent = Intent(this, DriveTrackingService::class.java).apply {
            action = if (snapshot.status == DriveStatus.PAUSED) ACTION_RESUME else ACTION_PAUSE
        }
        val togglePending = PendingIntent.getService(
            this,
            1,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = Intent(this, DriveTrackingService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            2,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("Captain's Log — $statusLabel")
            .setContentText(bodyText)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                0,
                if (snapshot.status == DriveStatus.PAUSED) "Resume" else "Pause",
                togglePending,
            )
            .addAction(0, "Finish", stopPending)
            .build()
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "captains_log_drive_tracking"
        const val NOTIFICATION_ID = 4201
        const val ACTION_START = "com.captainslog.drivetracker.action.START"
        const val ACTION_PAUSE = "com.captainslog.drivetracker.action.PAUSE"
        const val ACTION_RESUME = "com.captainslog.drivetracker.action.RESUME"
        const val ACTION_STOP = "com.captainslog.drivetracker.action.STOP"
    }
}
