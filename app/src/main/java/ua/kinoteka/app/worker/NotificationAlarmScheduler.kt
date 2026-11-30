package ua.kinoteka.app.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import ua.kinoteka.app.util.AppLogger
import ua.kinoteka.app.util.LogSource
import ua.kinoteka.app.util.NotificationHelper

/**
 * Doze / ColorOS-safe repeating 5-minute exact alarm scheduler that kicks off a lightweight
 * Firestore check via [NotificationPollWorker.enqueueImmediatePoll].
 */
object NotificationAlarmScheduler {
    const val ACTION_POLL_NOTIFICATIONS = "ua.kinoteka.app.ACTION_POLL_NOTIFICATIONS"
    private const val REQUEST_CODE = 7401
    private const val INTERVAL_MS = 5L * 60L * 1000L

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, NotificationAlarmReceiver::class.java).apply {
            action = ACTION_POLL_NOTIFICATIONS
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun scheduleNext(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = SystemClock.elapsedRealtime() + INTERVAL_MS
        val pi = buildPendingIntent(context)

        try {
            if (NotificationHelper.canScheduleExactAlarms(context)) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAt,
                    pi
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAt,
                    pi
                )
            }
        } catch (se: SecurityException) {
            AppLogger.warn(LogSource.APP, "Немає дозволу точних будильників, перехід на стандартний alarm: ${se.message}")
            runCatching {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAt,
                    pi
                )
            }
        }
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildPendingIntent(context))
    }
}
