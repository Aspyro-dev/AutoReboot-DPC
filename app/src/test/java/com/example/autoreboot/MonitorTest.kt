package com.example.autoreboot

import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.UserManager
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowDevicePolicyManager
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 36, 37])
class MonitorTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val monitor get() = app.monitor
    private val state get() = monitor.state.value
    private val keyguard get() = shadowOf(app.getSystemService(KeyguardManager::class.java))
    private val power get() = shadowOf(app.getSystemService(PowerManager::class.java))
    private val user get() = shadowOf(app.getSystemService(UserManager::class.java))
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val main get() = shadowOf(Looper.getMainLooper())

    @Before fun setup() {
        shadowOf(app.getSystemService(DevicePolicyManager::class.java))
            .setDeviceOwner(ComponentName(app, AutoRebootDeviceAdmin::class.java))
        keyguard.setIsDeviceSecure(true)
        keyguard.setIsDeviceLocked(false)
        user.setUserUnlocked(true)
        power.turnScreenOn(true)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        if (Build.VERSION.SDK_INT < 33) {
            // AndroidX merges this signature permission. Robolectric on API 28
            // requires an explicit grant even when the app owns the permission.
            val permission = "${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
            assertEquals(app.packageName, app.packageManager.getPermissionInfo(permission, 0).packageName)
            shadowOf(app).grantPermissions(permission)
        }
    }

    private fun broadcast(action: String) {
        app.sendBroadcast(Intent(action))
        main.idle()
    }

    @Test fun delayedSamsungLockAndUnlockThroughRealService() {
        val service = Robolectric.buildService(AutoRebootAdminService::class.java).create()
        power.turnScreenOn(false)
        main.idle()
        main.idleFor(Duration.ofMillis(501))
        assertTrue(state.alarm!!.checkingLock)
        keyguard.setIsDeviceLocked(true)
        main.idleFor(Duration.ofMillis(1500))
        val active = state.alarm!!
        assertFalse(active.checkingLock)
        assertTrue(active.deadline - SystemClock.elapsedRealtime() in DEFAULT_DURATION - 5..DEFAULT_DURATION)
        val scheduled = alarms.scheduledAlarms.single()
        assertEquals(AlarmManager.ELAPSED_REALTIME_WAKEUP, scheduled.getType())
        assertTrue(scheduled.isAllowWhileIdle)
        assertEquals(active.deadline, scheduled.triggerAtMs)
        keyguard.setIsDeviceLocked(false)
        power.turnScreenOn(true)
        broadcast(Intent.ACTION_USER_PRESENT)
        main.idleFor(Duration.ofSeconds(20))
        assertNull(state.alarm)
        assertTrue(alarms.scheduledAlarms.isEmpty())
        service.destroy()
    }

    @Test fun sleepWakeupIntentStartsFreshCountdownAfterGrace() {
        power.turnScreenOn(false)
        monitor.connect()
        main.idleFor(Duration.ofSeconds(11)) // Exhaust the awake checks.
        val old = state.alarm!!
        ShadowSystemClock.advanceBy(Duration.ofMinutes(2))
        keyguard.setIsDeviceLocked(true)
        alarms.fireAlarm(alarms.scheduledAlarms.single())
        main.idle()
        val current = state.alarm!!
        assertFalse(current.checkingLock)
        assertEquals(DEFAULT_DURATION, current.deadline - SystemClock.elapsedRealtime())
        monitor.deliver(old.id)
        assertEquals(current, state.alarm)
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test fun firstUnlockGateRecoversWithoutUserPresentAndLateBootKeepsTimer() {
        keyguard.setIsDeviceLocked(true)
        user.setUserUnlocked(false)
        monitor.connect()
        BootReceiver().onReceive(app, Intent(Intent.ACTION_LOCKED_BOOT_COMPLETED))
        assertNull(state.alarm)
        user.setUserUnlocked(true)
        monitor.refresh()
        val id = state.alarm!!.id
        BootReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(id, state.alarm!!.id)
    }

    @Test fun monitorGapAndPreferenceChangesInvalidateSessions() {
        keyguard.setIsDeviceLocked(true)
        monitor.connect()
        val old = state.alarm!!
        monitor.disconnect()
        assertTrue(alarms.scheduledAlarms.isEmpty())
        ShadowSystemClock.advanceBy(Duration.ofMinutes(1))
        monitor.connect()
        assertTrue(state.alarm!!.deadline > old.deadline)
        monitor.update(Settings(duration = MINUTE))
        assertEquals(MINUTE, state.alarm!!.deadline - SystemClock.elapsedRealtime())
        monitor.update(Settings(enabled = false))
        monitor.deliver(old.id)
        assertNull(state.alarm)
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test fun inexactFallbackOnModernAndroid() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        keyguard.setIsDeviceLocked(true)
        monitor.connect()
        assertEquals(Build.VERSION.SDK_INT < 31, state.exact)
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test fun migrationKeepsChoicesAndRejectsLegacyTimers() {
        val prefs = app.createDeviceProtectedStorageContext()
            .getSharedPreferences("auto_reboot_state", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("enabled", false).putLong("duration_ms", 5 * MINUTE)
            .putLong("timer_end", Long.MAX_VALUE).putBoolean("waiting_first_unlock", true).apply()
        monitor.connect()
        assertEquals(Settings(false, 5 * MINUTE), state.settings)
        assertFalse(prefs.contains("timer_end"))
        assertFalse(prefs.contains("waiting_first_unlock"))
        assertNull(state.alarm)
    }

    @Test fun freshProcessRetiresPreviousWakeupWithoutReusingDeadline() {
        keyguard.setIsDeviceLocked(true)
        monitor.connect()
        val oldId = state.alarm!!.id
        val fresh = AutoRebootState(app)
        fresh.deliver(oldId)
        assertTrue(alarms.scheduledAlarms.isEmpty())
        fresh.connect()
        assertNotEquals(oldId, fresh.state.value.alarm!!.id)
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test
    @Config(shadows = [RecordingPolicy::class])
    fun validAlarmReachesDeviceOwnerExactlyOnce() {
        val policy = shadowOf(app.getSystemService(DevicePolicyManager::class.java)) as RecordingPolicy
        keyguard.setIsDeviceLocked(true)
        monitor.update(Settings(duration = MINUTE))
        monitor.connect()
        val active = state.alarm!!
        assertTrue(policy.requests.isEmpty())
        ShadowSystemClock.advanceBy(Duration.ofMinutes(1))
        alarms.fireAlarm(alarms.scheduledAlarms.single())
        main.idle()
        monitor.deliver(active.id)
        assertNull(state.alarm)
        assertEquals(listOf(ComponentName(app, AutoRebootDeviceAdmin::class.java)), policy.requests)
    }

    @Implements(DevicePolicyManager::class)
    class RecordingPolicy : ShadowDevicePolicyManager() {
        val requests = mutableListOf<ComponentName>()

        @Implementation
        fun reboot(admin: ComponentName) {
            requests.add(admin)
        }
    }

    @Test fun disablingDuringGraceStopsHandlerAndWakeup() {
        power.turnScreenOn(false)
        monitor.connect()
        assertTrue(state.alarm!!.checkingLock)
        monitor.update(Settings(enabled = false))
        keyguard.setIsDeviceLocked(true)
        main.idleFor(Duration.ofSeconds(30))
        assertNull(state.alarm)
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }
}
