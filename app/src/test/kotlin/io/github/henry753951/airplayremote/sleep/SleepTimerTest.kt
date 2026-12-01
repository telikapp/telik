package io.github.henry753951.airplayremote.sleep

import io.github.henry753951.airplayremote.sleep.SleepTimer.Start
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A fake TV. [pass] moves its clock and runs the ticks at their time. */
internal class FakeTv : SleepTimer.Env {
    var time = 1_000_000L
    var bootCount: Int? = 7
    var on = true
    var access = true
    var standbyWorks = true
    var standbyCalls = mutableListOf<Long>()
    var warning: Int? = null
    var saved: SleepTimer.Saved? = null
    var due: Long? = null
    var timer = SleepTimer(this)

    override fun now() = time
    override fun boot() = bootCount
    override fun interactive() = on
    override fun canStandby() = access
    override fun standby(): Boolean { standbyCalls += time; return standbyWorks }
    override fun schedule(delayMs: Long?) { due = delayMs?.let { time + it } }
    override fun showWarning(seconds: Int) { warning = seconds }
    override fun hideWarning() { warning = null }
    override fun load() = saved
    override fun save(saved: SleepTimer.Saved?) { this.saved = saved }

    fun pass(ms: Long) {
        val until = time + ms
        while (true) {
            val at = due?.takeIf { it <= until } ?: break
            time = at
            due = null
            timer.tick()
        }
        time = until
    }

    /** The Telik process starts again: the state in memory is gone. */
    fun restartTelik(awayMs: Long = 0) {
        time += awayMs
        due = null
        warning = null
        timer = SleepTimer(this)
        timer.restore()
    }
}

class SleepTimerTest {
    private val tv = FakeTv()
    private val timer get() = tv.timer
    private fun minutes(n: Int) = n * 60_000L

    @Test fun oneOkGoesThroughTheChoicesAndOff() {
        for (want in listOf(30, 60, 90, null, 30)) {
            assertEquals(Start.STARTED, timer.next())
            assertEquals(want, timer.minutesLeft())
        }
    }

    @Test fun okTakesTheNextLargerChoice() {
        assertEquals(30, SleepTimer.nextChoice(29))
        assertEquals(60, SleepTimer.nextChoice(30))
        assertEquals(60, SleepTimer.nextChoice(47))
        assertEquals(90, SleepTimer.nextChoice(87))
        assertNull(SleepTimer.nextChoice(90))
        assertNull(SleepTimer.nextChoice(480))
    }

    @Test fun theMinutesRoundUp() {
        timer.start(30)
        assertEquals(30, timer.minutesLeft())
        assertEquals(minutes(1), SleepTimer.nextMinuteIn(tv.time + minutes(30), tv.time))
        tv.pass(1)
        assertEquals(30, timer.minutesLeft())
        assertEquals(minutes(1) - 1, SleepTimer.nextMinuteIn(timer.end.value!!, tv.time))
        tv.pass(minutes(1) - 1)
        assertEquals(29, timer.minutesLeft())
        tv.pass(minutes(29) - 1)
        assertEquals(1, timer.minutesLeft())
    }

    @Test fun theTvGoesToStandbyOnceAtTheEnd() {
        timer.start(30)
        val end = timer.end.value!!
        tv.pass(minutes(30) - 1)
        assertTrue(tv.standbyCalls.isEmpty())
        tv.pass(minutes(60))
        assertEquals(listOf(end), tv.standbyCalls)
        assertNull(timer.end.value)
        assertNull(tv.saved)
        assertNull(tv.warning)
    }

    @Test fun theWarningCountsDownTheLastMinute() {
        timer.start(30)
        tv.pass(minutes(29) - 1)
        assertNull(tv.warning)
        tv.pass(1)
        assertEquals(60, tv.warning)
        tv.pass(1_000)
        assertEquals(59, tv.warning)
        tv.pass(58_000)
        assertEquals(1, tv.warning)
    }

    @Test fun okOnTheWarningAddsThirtyMinutes() {
        timer.start(30)
        val end = timer.end.value!!
        tv.pass(minutes(29) + 30_000)
        timer.extend()
        assertEquals(end + minutes(30), timer.end.value)
        assertNull(tv.warning)
        tv.pass(minutes(29) + 29_999)
        assertNull(tv.warning)
        assertTrue(tv.standbyCalls.isEmpty())
        tv.pass(1)
        assertEquals(60, tv.warning)
        tv.pass(minutes(1))
        assertEquals(listOf(end + minutes(30)), tv.standbyCalls)
    }

    @Test fun extendWithoutATimerDoesNothing() {
        timer.extend()
        assertNull(timer.end.value)
        assertNull(tv.due)
    }

    @Test fun aClosedWarningStaysClosedAndTheTimerContinues() {
        timer.start(30)
        tv.pass(minutes(29) + 10_000)
        timer.closeWarning()
        tv.pass(20_000)
        assertNull(tv.warning)
        tv.pass(30_000)
        assertEquals(1, tv.standbyCalls.size)
        // The next timer warns again.
        timer.start(1)
        tv.pass(0)
        assertEquals(60, tv.warning)
    }

    @Test fun cancelStopsTheTimerAndTheWarning() {
        timer.start(30)
        tv.pass(minutes(29) + 10_000)
        timer.cancel()
        assertNull(timer.end.value)
        assertNull(tv.warning)
        assertNull(tv.saved)
        tv.pass(minutes(120))
        assertTrue(tv.standbyCalls.isEmpty())
    }

    @Test fun aNewStartReplacesTheOldTimer() {
        timer.start(30)
        tv.pass(minutes(10))
        timer.start(90)
        val end = timer.end.value!!
        tv.pass(minutes(200))
        assertEquals(listOf(end), tv.standbyCalls)
    }

    @Test fun manualStandbyEndsTheTimer() {
        timer.start(30)
        tv.pass(minutes(10))
        tv.on = false
        timer.onStandby()
        assertNull(timer.end.value)
        assertNull(tv.saved)
        tv.on = true
        tv.pass(minutes(120))
        assertTrue(tv.standbyCalls.isEmpty())
    }

    @Test fun aTvInStandbyAtTheEndGetsNoRequest() {
        timer.start(30)
        tv.on = false
        tv.pass(minutes(40))
        assertTrue(tv.standbyCalls.isEmpty())
        assertNull(timer.end.value)
    }

    @Test fun aRestartOfTheTvDropsTheTimer() {
        timer.start(30)
        // After the restart, the clock starts near zero, so the old end looks like the future.
        tv.bootCount = 8
        tv.time = 20_000
        tv.restartTelik()
        assertNull(timer.end.value)
        assertNull(tv.saved)
        tv.pass(minutes(240))
        assertTrue(tv.standbyCalls.isEmpty())
    }

    @Test fun anUnknownBootDropsTheTimer() {
        tv.bootCount = null
        timer.start(30)
        assertNull(tv.saved)
        tv.restartTelik()
        assertNull(timer.end.value)
    }

    @Test fun aRestartOfTelikKeepsTheTimer() {
        timer.start(30)
        val end = timer.end.value!!
        tv.restartTelik(awayMs = minutes(5))
        assertEquals(25, timer.minutesLeft())
        tv.pass(minutes(25))
        assertEquals(listOf(end), tv.standbyCalls)
    }

    @Test fun restoreDropsAnOldTimerAndATimerInStandby() {
        timer.start(30)
        tv.restartTelik(awayMs = minutes(30))
        assertNull(timer.end.value)
        assertNull(tv.saved)
        timer.start(30)
        tv.on = false
        tv.restartTelik()
        assertNull(timer.end.value)
        assertNull(tv.saved)
    }

    @Test fun restoreDoesNotReplaceARunningTimer() {
        timer.start(30)
        tv.pass(minutes(29) + 10_000)
        timer.closeWarning()
        timer.restore()
        tv.pass(10_000)
        assertNull(tv.warning)
        assertEquals(1, timer.minutesLeft())
    }

    @Test fun theTimerTriesAgainForOneMinute() {
        timer.start(30)
        val end = timer.end.value!!
        tv.standbyWorks = false
        tv.pass(minutes(30) + 7_000)
        assertEquals(listOf(end, end + 5_000), tv.standbyCalls)
        tv.standbyWorks = true
        tv.pass(minutes(5))
        assertEquals(listOf(end, end + 5_000, end + 10_000), tv.standbyCalls)

        tv.standbyCalls.clear()
        tv.standbyWorks = false
        timer.start(30)
        tv.pass(minutes(60))
        assertEquals(13, tv.standbyCalls.size)
        assertNull(timer.end.value)
    }

    @Test fun extendDuringTheRetriesCountsFromNow() {
        timer.start(30)
        tv.standbyWorks = false
        tv.pass(minutes(30) + 7_000)
        timer.extend()
        assertEquals(tv.time + minutes(30), timer.end.value)
    }

    @Test fun noTimerWithoutAccessOrInStandby() {
        tv.access = false
        assertEquals(Start.NO_ACCESS, timer.next())
        assertFalse(timer.end.value != null)
        tv.access = true
        tv.on = false
        assertEquals(Start.STANDBY, timer.start(60))
        assertNull(timer.end.value)
        assertNull(tv.due)
    }
}
