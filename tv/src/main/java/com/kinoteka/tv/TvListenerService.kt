package com.kinoteka.tv

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Persistent START_STICKY ForegroundService that keeps the Firestore command listener
 * (`tv_devices/{tvDeviceId}/commands/latest`) active even after the user leaves TvMainActivity
 * for the Android TV launcher or another app, and executes incoming CloudStream intents directly.
 */
class TvListenerService : Service() {

    companion object {
        private const val CHANNEL_ID = "kinoteka_tv_listener_channel"
        private const val NOTIFICATION_ID = 1208

        fun start(context: Context) {
            val intent = Intent(context.applicationContext, TvListenerService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        TvRemoteLogger.info("TvListenerService.onCreate (${TvRemoteLogger.systemStatusSummary(applicationContext)})")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildPersistentNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        TvRemoteLogger.info("TvListenerService.onStartCommand (startId=$startId, ${TvRemoteLogger.systemStatusSummary(applicationContext)})")
        TvBridgeManager.getInstance(applicationContext).start()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        TvRemoteLogger.warn("TvListenerService.onTaskRemoved — повторний запуск фонового сервісу")
        // Re-ensure service stays running if task is swiped away on Android TV
        start(applicationContext)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        TvRemoteLogger.warn("TvListenerService.onDestroy")
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Кінотека TV",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Фонове очікування команд запуску CloudStream із телефона"
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildPersistentNotification(): Notification {
        val openIntent = Intent(this, TvMainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val contentPendingIntent = PendingIntent.getActivity(this, 0, openIntent, flags)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_tv)
            .setContentTitle("Кінотека ТБ активна • Очікування команд")
            .setContentText("Готово приймати посилання з телефона для CloudStream")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(contentPendingIntent)
            .build()
    }
}
