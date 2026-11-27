package com.personal.rotationcontroller

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * After a restart (or an app update) the foreground app is the launcher, so any per-app override
 * left over from before must be undone. The accessibility service itself is restarted by Android.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            RotationEngine.restoreBaseline(context)
        }
    }
}
