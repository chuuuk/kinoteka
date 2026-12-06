package com.kinoteka.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Automatically starts [TvListenerService] after Android TV reboot or app update
 * so the phone-to-TV CloudStream bridge stays ready without manually opening the TV app.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON"
        ) {
            TvRemoteLogger.info("BootReceiver: отримано $action — автозапуск TvListenerService")
            TvListenerService.start(context.applicationContext)
        }
    }
}
