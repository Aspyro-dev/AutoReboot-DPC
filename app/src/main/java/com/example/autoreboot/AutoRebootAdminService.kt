package com.example.autoreboot

import android.app.admin.DeviceAdminService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat

class AutoRebootAdminService : DeviceAdminService() {
    private val lockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> monitor.refresh(screenOff = true)
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_UNLOCKED -> monitor.refresh()
                Intent.ACTION_USER_PRESENT -> monitor.unlock()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_UNLOCKED)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, lockReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        monitor.connect()
    }

    override fun onDestroy() {
        unregisterReceiver(lockReceiver)
        monitor.disconnect()
        super.onDestroy()
    }
}
