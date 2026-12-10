package app.toque.core.machine

/** Règle de mise en veille de l'écran après inactivité (uniquement hors cuisson et au premier plan). */
object DisplaySleep {
    private val ACTIVE_PHASES = setOf("cooking", "starting", "countdown", "timer", "add", "hand", "paused")

    fun canSleep(
        timeoutSec: Int,
        resumed: Boolean,
        vendorSession: Boolean,
        snapshotBusy: Boolean,
        hasFault: Boolean,
        webPhase: String,
    ): Boolean {
        if (timeoutSec <= 0 || !resumed || vendorSession) return false
        if (snapshotBusy || hasFault) return false
        return webPhase !in ACTIVE_PHASES
    }

    fun timeoutMs(timeoutSec: Int): Long = if (timeoutSec > 0) timeoutSec * 1000L else 0L
}
