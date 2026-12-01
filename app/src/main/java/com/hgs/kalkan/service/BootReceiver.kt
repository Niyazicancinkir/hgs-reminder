package com.hgs.kalkan.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hgs.kalkan.data.Graph

/**
 * Cihaz yeniden başladığında koruma açıksa konum servisini tekrar başlatır.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        Graph.init(context.applicationContext)
        if (Graph.prefs.protectionEnabled) {
            LocationService.start(context)
        }
    }
}
