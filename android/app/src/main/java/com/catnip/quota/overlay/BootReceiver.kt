package com.catnip.quota.overlay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.catnip.quota.data.QuotaRepository

/**
 * Automatically starts the Floating Catnip Cat overlay on device boot
 * when the user has enabled "auto-start on boot" and granted overlay permission.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            if (QuotaRepository.isAutoStartEnabledSync(context) && Settings.canDrawOverlays(context)) {
                FloatingCatnipService.start(context)
            }
        }
    }
}
