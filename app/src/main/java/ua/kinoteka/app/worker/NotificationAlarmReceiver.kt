package ua.kinoteka.app.worker

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Handles repeating 5-minute notification poll alarms as well as device reboot / app update /
 * exact-alarm permission changes to keep background recommendation delivery always-on.
 */
class NotificationAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            NotificationAlarmScheduler.ACTION_POLL_NOTIFICATIONS -> {
                NotificationAlarmScheduler.scheduleNext(context)
                NotificationPollWorker.enqueueImmediatePoll(context)
            }
            ReleaseCheckWorker.ACTION_CHECK_RELEASES -> {
                ReleaseCheckWorker.enqueueImmediateCheck(context, refreshFromTmdb = false)
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                NotificationAlarmScheduler.scheduleNext(context)
                NotificationPollWorker.schedule(context)
                ReleaseCheckWorker.schedulePeriodic(context)
                ReleaseCheckWorker.enqueueImmediateCheck(context, refreshFromTmdb = false)
            }
        }
    }
}
