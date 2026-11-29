package app.toque.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import app.toque.Prefs
import app.toque.R

/**
 * Sons de l'appli (créés pour elle : marimba et cloche de synthèse, aucun fichier extérieur). Chacun a un seul sens,
 * reconnaissable sans regarder l'écran. Volume propre à l'appli, réglable.
 */
class Sounds(private val c: Context, private val prefs: Prefs) {
    enum class Cue { TAP, NOTCH, START, PAUSE, YOUR_TURN, DONE, TIMER, WEIGHT, REFUSED, ALARM, COUNT }

    private val pool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val ids = HashMap<Cue, Int>()
    private val lastAt = HashMap<Cue, Long>()

    init {
        for ((cue, res) in listOf(Cue.TAP to R.raw.son_touche, Cue.NOTCH to R.raw.son_cran, Cue.START to R.raw.son_depart, Cue.PAUSE to R.raw.son_pause,
            Cue.YOUR_TURN to R.raw.son_a_toi, Cue.DONE to R.raw.son_pret, Cue.TIMER to R.raw.son_minuteur, Cue.WEIGHT to R.raw.son_poids,
            Cue.REFUSED to R.raw.son_refus, Cue.ALARM to R.raw.son_alerte, Cue.COUNT to R.raw.son_decompte)) ids[cue] = pool.load(c, res, 1)
        applyVolume()
    }

    /** Le volume du robot est mis au maximum utile ; l'appli dose elle-même chaque son. */
    fun applyVolume() {
        try {
            val am = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.setStreamVolume(AudioManager.STREAM_MUSIC, (am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) * 0.9f).toInt(), 0)
        } catch (_: Throwable) {
        }
    }

    fun play(cue: Cue) {
        if (!prefs.sound || prefs.soundLevel <= 0) return
        // bruits d'interface : désactivables à part, et discrets
        val ui = cue == Cue.TAP || cue == Cue.NOTCH
        if (ui && !prefs.soundTouch) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - (lastAt[cue] ?: 0L) < (if (ui) 40 else 400)) return
        lastAt[cue] = now
        val v = prefs.soundLevel / 10f
        val gain = v * v * (if (ui) 0.35f else if (cue == Cue.COUNT) 0.6f else 1f)
        ids[cue]?.let { pool.play(it, gain, gain, if (ui) 0 else 1, 0, 1f) }
    }
}
