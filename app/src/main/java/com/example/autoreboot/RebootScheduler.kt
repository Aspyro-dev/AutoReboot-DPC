package com.example.autoreboot

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.net.toUri

internal class RebootScheduler(private val context: Context) {
    private val alarms = requireNotNull(context.getSystemService(AlarmManager::class.java))

    fun schedule(alarm: Alarm): Boolean {
        val operation = checkNotNull(operation(alarm.id, 0))
        val type = AlarmManager.ELAPSED_REALTIME_WAKEUP
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
                alarms.setExactAndAllowWhileIdle(type, alarm.deadline, operation)
                return true
            }
        } catch (_: SecurityException) {
            // Access can be revoked between canScheduleExactAlarms and setExact.
        }
        alarms.setAndAllowWhileIdle(type, alarm.deadline, operation)
        return false
    }

    fun cancel(id: String) {
        val existing = operation(id, PendingIntent.FLAG_NO_CREATE) ?: return
        alarms.cancel(existing)
        existing.cancel()
    }

    private fun operation(id: String, flags: Int): PendingIntent? {
        // Intent extras are ignored by PendingIntent identity. Use the full
        // per-alarm nonce in the data URI, including for lock checks.
        val intent = Intent(context, RebootAlarmReceiver::class.java)
            .setAction(ACTION)
            .setData("autoreboot://timer/$id".toUri())
        return PendingIntent.getBroadcast(context, 0, intent, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    companion object {
        const val ACTION = "com.example.autoreboot.CHECK_TIMER"
    }
}
