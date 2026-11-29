package app.toque.core.machine

import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** Couleur de l'anneau lumineux du robot (rouge, vert, bleu de 0 à 255). */
data class Rgb(val r: Int, val g: Int, val b: Int)

/** Ce que montre l'anneau lumineux, du plus urgent au moins urgent. */
enum class LedMode { FAULT, HOT_LID, REFUSED, WEIGHING, COUNTDOWN, PHONE, YOUR_TURN, PAUSED, HEATING, RUNNING, DONE, ATTENTION, TOUCH, IDLE, OFF }

/** Choix de la lumière d'après l'état du robot : logique pure, testée, sans accès au matériel. */
object LedLogic {
    private val WARM = Rgb(255, 70, 0)

    /** [phase] : étape de la cuisson pilotée (add, hand = à toi de jouer ; done = terminé), vide sinon. */
    fun mode(s: Snapshot, phase: String, doneMs: Long, touchMs: Long, refusedMs: Long = -1, phoneMs: Long = -1, weighing: Boolean = false): LedMode = when {
        s.hasFault || s.link == LinkState.LOST -> LedMode.FAULT
        s.hasSample && s.lidOpen && s.actualTempC >= Limits.HOT_C -> LedMode.HOT_LID
        refusedMs in 0 until REFUSED_MS -> LedMode.REFUSED
        phoneMs in 0 until PHONE_MS -> LedMode.PHONE
        phase == "add" && weighing -> LedMode.WEIGHING
        phase == "countdown" || (s.running && s.totalMs > 30_000 && s.remainingMs in 1..LAST_MS) -> LedMode.COUNTDOWN
        phase == "add" || phase == "hand" -> LedMode.YOUR_TURN
        s.state == JobState.PAUSED || phase == "paused" -> LedMode.PAUSED
        s.running && (s.heaterOn || s.jobTempLevel > 0) -> LedMode.HEATING
        s.running || s.turboActive -> LedMode.RUNNING
        phase == "done" || doneMs in 0 until DONE_MS -> LedMode.DONE
        s.link == LinkState.ARMING -> LedMode.ATTENTION
        touchMs in 0 until TOUCH_MS -> LedMode.TOUCH
        else -> LedMode.IDLE
    }

    /** Couleur à l'instant [t] (ms). */
    fun color(m: LedMode, tempC: Int, t: Long, ratio: Double = 0.0): Rgb = when (m) {
        LedMode.REFUSED -> if (t / 120 % 2 == 0L) Rgb(255, 0, 0) else Rgb(0, 0, 0)
        LedMode.WEIGHING -> weigh(ratio, t)
        LedMode.COUNTDOWN -> scale(Rgb(255, 255, 255), if (t % 1000 < 350) 1.0 else 0.12)
        LedMode.PHONE -> scale(Rgb(0, 200, 255), if (t / 180 % 2 == 0L) 1.0 else 0.1)
        LedMode.FAULT -> if (t / 300 % 2 == 0L) Rgb(255, 0, 0) else Rgb(0, 0, 0)
        LedMode.HOT_LID -> if (t / 250 % 2 == 0L) Rgb(255, 30, 0) else Rgb(60, 5, 0)
        LedMode.YOUR_TURN -> scale(Rgb(255, 170, 0), pulse(t, 1000, 0.15))
        LedMode.PAUSED -> scale(Rgb(255, 170, 0), pulse(t, 3000, 0.25))
        LedMode.HEATING -> scale(heat(tempC), pulse(t, 2600, 0.55))
        LedMode.RUNNING -> scale(Rgb(0, 140, 255), pulse(t, 1800, 0.4))
        LedMode.DONE -> scale(Rgb(0, 255, 40), pulse(t, 1400, 0.2))
        LedMode.ATTENTION -> scale(Rgb(255, 255, 255), pulse(t, 1200, 0.2))
        LedMode.TOUCH -> Rgb(255, 110, 20)
        // au repos : braise orange ; bol encore chaud : rouge fixe, on sait qu'il ne faut pas toucher le fond
        LedMode.IDLE -> if (tempC >= Limits.HOT_C) scale(Rgb(255, 0, 0), 0.5) else scale(WARM, 0.35)
        LedMode.OFF -> Rgb(0, 0, 0)
    }

    /** Lumière fixe : rien à rafraîchir. */
    fun still(m: LedMode) = m == LedMode.IDLE || m == LedMode.TOUCH || m == LedMode.OFF

    /** Du bleu (tiède) au rouge (130 °C) en passant par l'orange. */
    fun heat(tempC: Int): Rgb {
        val x = ((tempC - 25) / 95.0).coerceIn(0.0, 1.0)
        return if (x < 0.4) mix(Rgb(0, 110, 255), Rgb(255, 120, 0), x / 0.4) else mix(Rgb(255, 120, 0), Rgb(255, 0, 0), (x - 0.4) / 0.6)
    }

    /** Pesée : bleu quand il manque beaucoup, vert fixe dans la cible (± 5 %), rouge battant si on a dépassé. */
    fun weigh(ratio: Double, t: Long): Rgb = when {
        ratio > 1.05 -> scale(Rgb(255, 0, 0), pulse(t, 500, 0.2))
        ratio >= 0.95 -> Rgb(0, 255, 40)
        else -> mix(Rgb(0, 60, 255), Rgb(0, 220, 120), ratio.coerceIn(0.0, 1.0))
    }

    private fun pulse(t: Long, period: Long, low: Double): Double =
        low + (1 - low) * (0.5 + 0.5 * sin(2 * PI * (t % period) / period))

    private fun scale(c: Rgb, k: Double) = Rgb((c.r * k).roundToInt(), (c.g * k).roundToInt(), (c.b * k).roundToInt())

    private fun mix(a: Rgb, b: Rgb, x: Double) = Rgb(
        (a.r + (b.r - a.r) * x).roundToInt(), (a.g + (b.g - a.g) * x).roundToInt(), (a.b + (b.b - a.b) * x).roundToInt())

    const val DONE_MS = 60_000L
    const val TOUCH_MS = 500L
    const val REFUSED_MS = 720L
    const val PHONE_MS = 1_440L
    const val LAST_MS = 10_000L
}
