package com.example.autoreboot

import java.util.UUID

internal const val MINUTE = 60_000L
internal const val DEFAULT_DURATION = 600 * MINUTE
internal val durations = listOf(1, 5, 10, 30, 60, 120, 300, 600, 720, 1440).map { it * MINUTE }

internal data class Settings(val enabled: Boolean = true, val duration: Long = DEFAULT_DURATION)

internal data class DeviceState(
    val owner: Boolean,
    val secure: Boolean,
    val userUnlocked: Boolean, // Credential storage is available after the first unlock.
    val locked: Boolean, // Keyguard currently requires authentication.
    val interactive: Boolean,
)

internal data class Alarm(
    val deadline: Long,
    val probeDelay: Long = 0,
    val id: String = UUID.randomUUID().toString(),
) {
    val checkingLock get() = probeDelay > 0
}

internal interface TimerActions {
    fun schedule(alarm: Alarm): Boolean // true for exact delivery, false for inexact
    fun cancel(id: String)
    fun reboot()
    fun record(message: String)
}

/**
 * Called serially on the main thread. A session only lives as long as its screen
 * receiver. After a gap we cannot prove that the user stayed locked.
 * All deadlines and inputs named now use elapsedRealtime, including deep sleep.
 */
internal class LockTimer(private val actions: TimerActions) {
    var alarm: Alarm? = null
        private set
    var exact = false
        private set
    var error: String? = null
        private set

    fun stop() {
        val old = alarm ?: return
        alarm = null
        exact = false
        try {
            actions.cancel(old.id)
        } catch (_: RuntimeException) {
            // Even if cancellation failed, delivery cannot match a live session.
            actions.record("Could not remove a retired alarm")
        }
    }

    fun unlock() {
        if (alarm != null) actions.record("Unlocked · timer cleared")
        stop()
    }

    fun refresh(settings: Settings, device: DeviceState, now: Long, screenOff: Boolean = false) {
        if (!eligible(settings, device)) {
            stop()
            error = null
            return
        }
        val current = alarm
        when {
            device.locked -> {
                if (current == null || current.checkingLock) {
                    arm(Alarm(now + settings.duration))
                }
            }
            screenOff || !device.interactive -> {
                if (current?.checkingLock != true) arm(Alarm(now + FIRST_CHECK, FIRST_CHECK))
            }
            else -> unlock()
        }
    }

    fun deliver(id: String, settings: Settings, device: DeviceState, now: Long) {
        val current = alarm ?: return
        if (id != current.id) return
        if (!eligible(settings, device)) {
            stop()
            return
        }
        when {
            !device.locked && (!current.checkingLock || device.interactive) -> unlock()
            current.checkingLock && device.locked -> refresh(settings, device, now)
            now < current.deadline -> arm(current.copy(id = UUID.randomUUID().toString()))
            current.checkingLock -> {
                val delay = (current.probeDelay * 2).coerceAtMost(MAX_CHECK_INTERVAL)
                arm(Alarm(now + delay, delay))
            }
            else -> {
                stop()
                actions.record("Reboot requested · ${now - current.deadline} ms after deadline")
                try {
                    actions.reboot()
                } catch (e: RuntimeException) {
                    fail("Reboot declined", e)
                }
            }
        }
    }

    private fun eligible(settings: Settings, device: DeviceState) =
        settings.enabled && device.owner && device.secure && device.userUnlocked

    private fun arm(next: Alarm) {
        stop()
        try {
            exact = actions.schedule(next)
            alarm = next
            error = null
        } catch (e: RuntimeException) {
            fail("Alarm unavailable", e)
            return
        }
        val mode = if (exact) "exact" else "inexact"
        if (!next.checkingLock) actions.record("Lock confirmed · $mode alarm set")
        else if (next.probeDelay == FIRST_CHECK) actions.record("Waiting for secure lock")
    }

    private fun fail(reason: String, e: RuntimeException) {
        val message = "$reason · ${e.javaClass.simpleName}"
        error = message
        actions.record(message)
    }

    companion object {
        const val FIRST_CHECK = 15_000L
        const val MAX_CHECK_INTERVAL = 5 * MINUTE
    }
}
