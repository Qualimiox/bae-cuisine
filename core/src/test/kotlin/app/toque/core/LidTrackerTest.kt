package app.toque.core

import app.toque.core.machine.LidTracker
import app.toque.core.machine.Snapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LidTrackerTest {
    private val t = LidTracker()
    private var now = 10_000L

    private fun hold(w: Int, open: Boolean, ms: Long = 2_000, bowl: Boolean = true) {
        var left = ms
        while (left > 0) {
            t.feed(now, Snapshot(hasSample = true, weightG = w, lidOpen = open, bowlDetected = bowl))
            now += 200
            left -= 200
        }
    }

    /** Verrouillage relevé sur le robot : jusqu'à 4,9 kg, jamais stable. */
    private fun press(open: Boolean) {
        for (w in listOf(845, 2700, 4070, 4920, 3150, 1990)) hold(w, open, 200)
    }

    private fun learnLid() {
        hold(500, true)
        press(true); press(false)
        hold(1_150, false, 5_000)
        hold(500, true, 3_000)
        assertEquals(650, t.lidWeight)
        assertEquals(500, t.net)
    }

    @Test fun pressingTheLidDoesNotCount() {
        hold(500, true)
        assertEquals(500, t.net)
        press(true)
        press(false)
        hold(1_150, false, 5_000)
        assertEquals(500, t.net)
    }

    @Test fun lidRestingBeforeLockingDoesNotCount() {
        learnLid()
        hold(700, true)                 // 200 g versés
        assertEquals(700, t.net)
        hold(1_352, true, 4_000)        // couvercle posé, on attend
        assertTrue(t.lidOn)
        assertEquals(702, t.net)
        press(true); press(false)
        hold(1_350, false, 4_000)
        assertEquals(702, t.net)
        hold(700, true, 3_000)
        assertFalse(t.lidOn)
        assertEquals(700, t.net)
    }

    @Test fun lidLiftedAgainWithoutLocking() {
        learnLid()
        hold(1_150, true)
        assertEquals(500, t.net)
        hold(500, true)
        assertFalse(t.lidOn)
        assertEquals(500, t.net)
    }

    @Test fun pouringThroughTheHoleCounts() {
        hold(500, true)
        press(false)
        hold(1_150, false, 4_000)
        hold(1_250, false, 2_000)
        assertEquals(600, t.net)
    }

    @Test fun aHandLeaningThenReleasingIsForgotten() {
        hold(500, true)
        hold(2_000, false, 3_000)       // main posée, anormalement stable
        hold(1_150, false, 3_000)
        assertEquals(500, t.net)
    }

    @Test fun bowlRemovedForgets() {
        learnLid()
        hold(-1_600, true, 2_000, bowl = false)
        hold(0, true)
        assertEquals(0, t.net)
        assertEquals(650, t.lidWeight)
    }
}
