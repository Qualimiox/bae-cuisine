package app.toque.core.machine

import kotlin.math.abs

/**
 * Poids du contenu sans le couvercle ni la main. Le couvercle pèse plusieurs centaines de grammes, et le verrouiller
 * ajoute jusqu'à 4,9 kg (relevé le 24/11) : seuls les poids stables comptent, un couvercle posé mais pas encore
 * verrouillé est reconnu à son poids, et ce poids s'apprend tout seul (fermé, puis ouvert juste après).
 */
class LidTracker {
    /** Poids du couvercle en grammes, null tant qu'il n'a pas été mesuré. */
    var lidWeight: Int? = null
    /** Couvercle posé sur le bol sans être verrouillé. */
    var lidOn = false
        private set
    /** Contenu du bol, sans couvercle. */
    var net = 0
        private set
    var steady = false
        private set

    private var last = Int.MIN_VALUE
    private var steadyAt = 0L
    private var lidOpen: Boolean? = null
    private var plateau: Int? = null
    private var openNet: Int? = null
    private var closedBase: Int? = null
    private var closedAt = 0L
    private var closedSteady: Int? = null
    private var learning: Int? = null

    fun feed(nowMs: Long, s: Snapshot) {
        if (!s.hasSample) { forget(); lidOpen = null; net = 0; return }
        val w = s.weightG
        // pendant un programme la base n'envoie pas de poids
        if (s.running) { closedBase = null; closedSteady = null; last = Int.MIN_VALUE; steady = false; return }
        if (last == Int.MIN_VALUE || abs(w - last) > STEADY_G) { last = w; steadyAt = nowMs }
        steady = nowMs - steadyAt >= STEADY_MS
        if (!s.bowlDetected) { forget(); lidOpen = s.lidOpen; net = w; return }
        if (lidOpen != s.lidOpen) {
            if (s.lidOpen) learning = closedSteady else { closedBase = null; closedSteady = null; closedAt = nowMs; learning = null }
            lidOpen = s.lidOpen
        }
        if (s.lidOpen) open(w) else closed(nowMs, w)
    }

    private fun open(w: Int) {
        if (steady) {
            val c = learning
            if (c != null) {
                val d = c - w
                if (d in MIN_LID..MAX_LID) { learn(d); lidOn = false; learning = null } else if (abs(d) <= SAME_G) { lidOn = lidWeight != null } else learning = null
            }
            val p = plateau
            val lw = lidWeight
            if (p != null && lw != null) {
                if (abs(w - p - lw) <= MATCH_G) lidOn = true else if (abs(w - p + lw) <= MATCH_G) lidOn = false
            }
            plateau = w
            openNet = w - rest()
            net = w - rest()
        } else {
            // la main qui appuie : on garde le dernier poids sûr
            val o = openNet
            net = if (o != null && abs(w - rest() - o) > HAND_G) o else w - rest()
        }
    }

    private fun closed(nowMs: Long, w: Int) {
        val o = openNet
        if (!steady) { if (o == null) net = w; return }
        if (nowMs - closedAt > 3_000) closedSteady = w
        if (o == null) { net = w; return }
        val b = closedBase
        // on ne peut rien retirer couvercle fermé : une baisse, c'est la main qui lâche
        if (b == null || w < b - SAME_G) closedBase = w
        net = o + (w - (closedBase ?: w))
    }

    private fun rest() = if (lidOn) lidWeight ?: 0 else 0

    private fun learn(d: Int) {
        val l = lidWeight
        // la mesure se stabilise au fil des ouvertures ; un écart énorme remplace tout (autre couvercle : vapeur)
        lidWeight = if (l == null || abs(d - l) > 120) d else (l * 2 + d) / 3
    }

    private fun forget() {
        plateau = null
        openNet = null
        closedBase = null
        closedSteady = null
        learning = null
        lidOn = false
    }

    /** Remise à zéro de la balance : les repères changent, pas le poids du couvercle. */
    fun tared() {
        plateau = null
        openNet = null
        closedBase = null
        closedSteady = null
        learning = null
        last = Int.MIN_VALUE
    }

    companion object {
        const val STEADY_G = 5
        const val STEADY_MS = 1_200L
        private const val SAME_G = 15
        private const val MATCH_G = 40
        private const val HAND_G = 1_200
        private const val MIN_LID = 150
        private const val MAX_LID = 1_500
    }
}
