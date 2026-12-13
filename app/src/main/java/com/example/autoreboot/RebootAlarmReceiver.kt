package com.example.autoreboot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class RebootAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != RebootScheduler.ACTION) return
        val id = intent.data?.lastPathSegment ?: return
        context.monitor.deliver(id)
    }
}
