package com.example.autoreboot

import org.junit.Assert.*
import org.junit.Test

class LockTimerTest {
    private val settings = Settings(duration = MINUTE)
    private val locked = DeviceState(
        owner = true, secure = true, userUnlocked = true, locked = true, interactive = false,
    )
    private val grace = locked.copy(locked = false)
    private val awake = grace.copy(interactive = true)
    private var reboots = 0
    private var exact = true
    private var scheduleFailure = false
    private var cancelFailure = false
    private var rebootFailure = false
    private val scheduled = mutableMapOf<String, Alarm>()
    private val timer: LockTimer = LockTimer(object : TimerActions {
        override fun schedule(alarm: Alarm): Boolean {
            if (scheduleFailure) throw SecurityException()
            scheduled[alarm.id] = alarm
            return exact
        }

        override fun cancel(id: String) {
            if (cancelFailure) throw IllegalArgumentException()
            scheduled.remove(id)
        }

        override fun reboot() {
            assertNull(timer.alarm)
            reboots++
            if (rebootFailure) throw IllegalStateException()
        }

        override fun record(message: String) = Unit
    })

    private fun start(device: DeviceState = locked, now: Long = 100L): Alarm {
        timer.refresh(settings, device, now)
        return checkNotNull(timer.alarm)
    }

    private fun deliver(alarm: Alarm, device: DeviceState = locked, now: Long = alarm.deadline) {
        timer.deliver(alarm.id, settings, device, now)
    }

    @Test fun delayedLockBeyond500msGetsFullInterval() {
        val probe = start(grace, 0)
        timer.refresh(settings, grace, 500)
        assertSame(probe, timer.alarm)
        timer.refresh(settings, locked, 5_000)
        assertEquals(65_000L, timer.alarm!!.deadline)
        assertFalse(timer.alarm!!.checkingLock)
        assertEquals(1, scheduled.size)
        deliver(probe)
        assertEquals(0, reboots)
    }

    @Test fun sleepThroughGracePeriodStartsAtConfirmationEvenIfAlarmIsVeryLate() {
        val probe = start(grace)
        deliver(probe, locked, 15 * MINUTE)
        assertEquals(16 * MINUTE, timer.alarm!!.deadline)
        assertEquals(0, reboots)
        deliver(timer.alarm!!)
        assertEquals(1, reboots)
    }

    @Test fun extendedUntrustedScreenOffOnlyBacksOffAndNeverReboots() {
        var probe = start(grace)
        repeat(30) {
            deliver(probe, grace)
            val next = timer.alarm!!
            assertTrue(next.checkingLock)
            assertTrue(next.probeDelay in probe.probeDelay..5 * MINUTE)
            assertEquals(1, scheduled.size)
            probe = next
        }
        assertEquals(5 * MINUTE, probe.probeDelay)
        assertEquals(0, reboots)
    }

    @Test fun screenOffEventCanPrecedePowerStateUpdate() {
        timer.refresh(settings, awake, 0, screenOff = true)
        assertTrue(timer.alarm!!.checkingLock)
    }

    @Test fun screenOnWithoutAuthenticationKeepsOriginalDeadline() {
        val first = start()
        timer.refresh(settings, locked.copy(interactive = true), 30_000)
        timer.refresh(settings, locked, 35_000, screenOff = true)
        assertSame(first, timer.alarm)
    }

    @Test fun wakingDuringGraceCancelsChecks() {
        val probe = start(grace)
        timer.refresh(settings, awake, 1000)
        deliver(probe)
        assertNull(timer.alarm)
        assertTrue(scheduled.isEmpty())
    }

    @Test fun unlockCancelsPendingChecksAndActiveAlarms() {
        for (device in listOf(grace, locked)) {
            val old = start(device)
            timer.unlock()
            deliver(old)
            assertTrue(scheduled.isEmpty())
            assertNull(timer.alarm)
        }
        assertEquals(0, reboots)
    }

    @Test fun cancelledAlarmCannotRebootEvenWithSameDeadline() {
        val old = start()
        timer.unlock()
        val next = start()
        assertNotEquals(old.id, next.id)
        deliver(old)
        assertSame(next, timer.alarm)
        assertEquals(0, reboots)
    }

    @Test fun earlyDeliveryRearmsAtOriginalDeadlineOnlyOnce() {
        val first = start()
        deliver(first, now = first.deadline - 1)
        val next = timer.alarm!!
        assertNotEquals(first.id, next.id)
        assertEquals(first.deadline, next.deadline)
        assertEquals(0, reboots)
        deliver(first)
        deliver(next)
        deliver(next)
        assertEquals(1, reboots)
        assertTrue(scheduled.isEmpty())
    }

    @Test fun disabledBlocksStartAndDelivery() {
        val disabled = settings.copy(enabled = false)
        val old = start()
        timer.deliver(old.id, disabled, locked, old.deadline)
        timer.refresh(disabled, grace, 0)
        timer.refresh(disabled, locked, 1)
        assertNull(timer.alarm)
        assertEquals(0, reboots)
    }

    @Test fun requireFirstUnlockOwnerAndSecureKeyguardAtStartAndAtDelivery() {
        for (device in listOf(
            locked.copy(userUnlocked = false), locked.copy(owner = false), locked.copy(secure = false),
        )) {
            timer.refresh(settings, device, 0)
            assertNull(timer.alarm)
            deliver(start(), device)
            assertNull(timer.alarm)
        }
        assertEquals(0, reboots)
    }

    @Test fun unlockedAtExpiryWithoutUnlockBroadcastIsSafe() {
        deliver(start(), grace)
        assertNull(timer.alarm)
        assertEquals(0, reboots)
    }

    @Test fun inexactLateDeliveryIsAccepted() {
        exact = false
        val current = start()
        assertFalse(timer.exact)
        deliver(current, now = current.deadline + 12345L)
        assertEquals(1, reboots)
    }

    @Test fun failedSchedulingLeavesNoPhantomTimerAndNextLockRecovers() {
        scheduleFailure = true
        timer.refresh(settings, locked, 0)
        assertNull(timer.alarm)
        assertNotNull(timer.error)
        scheduleFailure = false
        start()
        assertNull(timer.error)
    }

    @Test fun failureToCancelStillInvalidatesOldAlarm() {
        cancelFailure = true
        val old = start()
        timer.unlock()
        deliver(old)
        assertNull(timer.alarm)
        assertEquals(0, reboots)
    }

    @Test fun rebootDeniedDuringCallIsReportedWithoutRetryLoop() {
        rebootFailure = true
        val current = start()
        deliver(current)
        deliver(current)
        assertEquals(1, reboots)
        assertNotNull(timer.error)
        assertNull(timer.alarm)
    }

    @Test fun defaultAndAllSelectableDurationsUseFullInterval() {
        assertEquals(10 * 60 * MINUTE, Settings().duration)
        assertEquals(10, durations.distinct().size)
        for (duration in durations) {
            timer.refresh(Settings(duration = duration), locked, 10)
            assertEquals(duration + 10, timer.alarm!!.deadline)
            timer.unlock()
        }
    }
}
