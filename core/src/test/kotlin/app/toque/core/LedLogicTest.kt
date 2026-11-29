package app.toque.core

import app.toque.core.machine.JobState
import app.toque.core.machine.LedLogic
import app.toque.core.machine.LedMode
import app.toque.core.machine.LinkState
import app.toque.core.machine.Snapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LedLogicTest {
    private val ready = Snapshot(link = LinkState.READY, hasSample = true, actualTempC = 22)

    private fun mode(s: Snapshot, phase: String = "", done: Long = -1, touch: Long = -1) = LedLogic.mode(s, phase, done, touch)

    @Test fun mostUrgentFirst() {
        assertEquals(LedMode.IDLE, mode(ready))
        assertEquals(LedMode.TOUCH, mode(ready, touch = 100))
        val heating = ready.copy(jobState = JobState.RUNNING.name, jobTempLevel = 5)
        assertEquals(LedMode.HEATING, mode(heating))
        assertEquals(LedMode.HEATING, mode(heating, touch = 100))
        assertEquals(LedMode.RUNNING, mode(ready.copy(jobState = JobState.RUNNING.name)))
        assertEquals(LedMode.PAUSED, mode(ready.copy(jobState = JobState.PAUSED.name)))
        assertEquals(LedMode.YOUR_TURN, mode(ready, phase = "add"))
        assertEquals(LedMode.YOUR_TURN, mode(ready, phase = "hand"))
        assertEquals(LedMode.DONE, mode(ready, phase = "done"))
        assertEquals(LedMode.DONE, mode(ready, done = 1_000))
        assertEquals(LedMode.IDLE, mode(ready, done = LedLogic.DONE_MS))
        // danger : couvercle ouvert sur contenu chaud, puis panne
        assertEquals(LedMode.HOT_LID, mode(heating.copy(lidOpen = true, actualTempC = 90), phase = "add"))
        assertEquals(LedMode.FAULT, mode(heating.copy(faultCode = "X", lidOpen = true, actualTempC = 90)))
    }

    @Test fun newSignals() {
        val run = ready.copy(jobState = JobState.RUNNING.name, totalMs = 60_000, remainingMs = 5_000)
        assertEquals(LedMode.COUNTDOWN, mode(run))
        assertEquals(LedMode.RUNNING, mode(run.copy(remainingMs = 30_000)))
        assertEquals(LedMode.WEIGHING, LedLogic.mode(ready, "add", -1, -1, weighing = true))
        assertEquals(LedMode.REFUSED, LedLogic.mode(ready, "", -1, -1, refusedMs = 100))
        assertEquals(LedMode.PHONE, LedLogic.mode(ready, "", -1, -1, phoneMs = 100))
        // une panne passe avant tout
        assertEquals(LedMode.FAULT, LedLogic.mode(ready.copy(faultCode = "X"), "add", -1, -1, 100, 100, true))
        assertEquals(255, LedLogic.weigh(1.0, 0).g)
        assertEquals(0, LedLogic.weigh(1.2, 0).g)
        assertEquals(0, LedLogic.weigh(0.0, 0).r)
        assertEquals(0, LedLogic.color(LedMode.IDLE, 80, 0).g)
    }

    @Test fun colorsStayInRange() {
        for (m in LedMode.values()) for (t in 0L..5_000L step 37) for (c in listOf(0, 22, 60, 130, 400)) {
            val k = LedLogic.color(m, c, t)
            assertTrue("$m $k", k.r in 0..255 && k.g in 0..255 && k.b in 0..255)
        }
        assertEquals(255, LedLogic.heat(130).r)
        assertEquals(0, LedLogic.heat(130).g)
        assertEquals(255, LedLogic.heat(20).b)
    }
}
