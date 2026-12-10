package app.toque.core

import app.toque.core.machine.DisplaySleep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplaySleepTest {
    @Test fun sleepsOnlyWhenIdleInForegroundAndEnabled() {
        assertTrue(DisplaySleep.canSleep(60, resumed = true, vendorSession = false, snapshotBusy = false, hasFault = false, webPhase = ""))
        assertTrue(DisplaySleep.canSleep(60, resumed = true, vendorSession = false, snapshotBusy = false, hasFault = false, webPhase = "done"))
        assertTrue(DisplaySleep.canSleep(60, resumed = true, vendorSession = false, snapshotBusy = false, hasFault = false, webPhase = "stopped"))

        assertFalse(DisplaySleep.canSleep(0, resumed = true, vendorSession = false, snapshotBusy = false, hasFault = false, webPhase = ""))
        assertFalse(DisplaySleep.canSleep(60, resumed = false, vendorSession = false, snapshotBusy = false, hasFault = false, webPhase = ""))
        assertFalse(DisplaySleep.canSleep(60, resumed = true, vendorSession = true, snapshotBusy = false, hasFault = false, webPhase = ""))
        assertFalse(DisplaySleep.canSleep(60, resumed = true, vendorSession = false, snapshotBusy = true, hasFault = false, webPhase = ""))
        assertFalse(DisplaySleep.canSleep(60, resumed = true, vendorSession = false, snapshotBusy = false, hasFault = true, webPhase = ""))

        for (phase in listOf("cooking", "starting", "countdown", "timer", "add", "hand", "paused")) {
            assertFalse(phase, DisplaySleep.canSleep(60, resumed = true, vendorSession = false, snapshotBusy = false, hasFault = false, webPhase = phase))
        }
    }

    @Test fun timeoutConversion() {
        assertEquals(0L, DisplaySleep.timeoutMs(0))
        assertEquals(0L, DisplaySleep.timeoutMs(-5))
        assertEquals(60_000L, DisplaySleep.timeoutMs(60))
    }
}
