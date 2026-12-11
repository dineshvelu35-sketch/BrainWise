package com.brainwise.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.brainwise.app.BrainWiseApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Restores the usage bubble after a reboot. Focus Mode needs nothing here: the session end time is stored and the accessibility service is restarted by Android. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as BrainWiseApp
        val s = runBlocking { app.store.flow.first() }
        if (s.bubble && Settings.canDrawOverlays(context)) startBubble(context)
    }
}
