package com.example.autoreboot

import android.app.Application
import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.UserManager
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class AutoRebootApp : Application() {
    internal val monitor by lazy { AutoRebootState(this) }
}

internal val Context.monitor get() = (applicationContext as AutoRebootApp).monitor

internal data class Dashboard(
    val settings: Settings,
    val device: DeviceState,
    val connected: Boolean,
    val alarm: Alarm?,
    val exact: Boolean,
    val error: String?,
    val events: List<String>,
)

/** The activity, service and receivers all run in one process on the main looper. */
internal class AutoRebootState(private val context: Context) : TimerActions {
    private val prefs = context.createDeviceProtectedStorageContext()
        .getSharedPreferences("auto_reboot_state", Context.MODE_PRIVATE)
    private val policy = requireNotNull(context.getSystemService(DevicePolicyManager::class.java))
    private val keyguard = requireNotNull(context.getSystemService(KeyguardManager::class.java))
    private val user = requireNotNull(context.getSystemService(UserManager::class.java))
    private val power = requireNotNull(context.getSystemService(PowerManager::class.java))
    private val scheduler = RebootScheduler(context)
    private val handler = Handler(Looper.getMainLooper())
    private val timer = LockTimer(this)
    private var connected = false
    private var settings = Settings(
        prefs.getBoolean("enabled", true),
        prefs.getLong("duration_ms", DEFAULT_DURATION).takeIf { it in durations } ?: DEFAULT_DURATION,
    )
    private var events = prefs.getString("events", null)?.lines().orEmpty()
    private val dashboard = MutableStateFlow(snapshot())
    val state = dashboard.asStateFlow()

    init {
        // Preserve user choices on upgrade, never import an old wall-clock deadline.
        if (!prefs.contains("schema")) {
            prefs.edit {
                clear()
                putInt("schema", 2)
                putBoolean("enabled", settings.enabled)
                putLong("duration_ms", settings.duration)
            }
        }
        // A killed process may have missed an unlock. Retire its wakeup.
        prefs.getString("pending", null)?.let { id ->
            runCatching { cancel(id) }
            record("Monitoring interrupted · old timer cleared")
        }
    }

    fun connect() {
        connected = true
        record("Monitor connected")
        refresh()
    }

    fun disconnect() {
        connected = false
        timer.stop()
        record("Monitor disconnected")
        publish()
    }

    fun update(next: Settings) {
        require(next.duration in durations)
        if (next == settings) return
        settings = next
        prefs.edit {
            putBoolean("enabled", next.enabled)
            putLong("duration_ms", next.duration)
        }
        timer.stop()
        record(if (next.enabled) "Timer set to ${next.duration / MINUTE} min" else "Timer paused")
        refresh()
    }

    fun refresh(screenOff: Boolean = false) {
        if (connected) timer.refresh(settings, device(), SystemClock.elapsedRealtime(), screenOff)
        publish()
    }

    fun unlock() {
        timer.unlock()
        publish()
    }

    fun deliver(id: String) {
        if (!connected || id != timer.alarm?.id) return
        timer.deliver(id, settings, device(), SystemClock.elapsedRealtime())
        publish()
    }

    override fun schedule(alarm: Alarm): Boolean {
        val exact = scheduler.schedule(alarm)
        prefs.edit { putString("pending", alarm.id) }
        if (alarm.checkingLock && alarm.probeDelay == LockTimer.FIRST_CHECK) {
            // Quick checks while awake. AlarmManager also wakes us after sleep.
            for (delay in listOf(500L, 2_000L, 5_000L, 10_000L)) {
                handler.postDelayed({
                    if (timer.alarm?.id == alarm.id) refresh()
                }, delay)
            }
        }
        return exact
    }

    override fun cancel(id: String) {
        handler.removeCallbacksAndMessages(null)
        prefs.edit { remove("pending") }
        scheduler.cancel(id)
    }

    override fun reboot() {
        // Re-read the lock after cleanup, immediately before the privileged call.
        if (!keyguard.isDeviceLocked) {
            record("Reboot skipped · device unlocked")
            return
        }
        policy.reboot(ComponentName(context, AutoRebootDeviceAdmin::class.java))
    }

    override fun record(message: String) {
        events = (listOf("${System.currentTimeMillis()}|$message") + events).take(25)
        prefs.edit { putString("events", events.joinToString("\n")) }
    }

    private fun device() = DeviceState(
        owner = policy.isDeviceOwnerApp(context.packageName),
        secure = keyguard.isDeviceSecure,
        userUnlocked = user.isUserUnlocked,
        locked = keyguard.isDeviceLocked,
        interactive = power.isInteractive,
    )

    private fun publish() {
        dashboard.value = snapshot()
    }

    private fun snapshot() =
        Dashboard(settings, device(), connected, timer.alarm, timer.exact, timer.error, events)
}
