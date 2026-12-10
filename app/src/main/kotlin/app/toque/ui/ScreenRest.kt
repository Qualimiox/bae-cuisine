package app.toque.ui

import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import app.toque.Prefs
import app.toque.core.machine.DisplaySleep
import app.toque.core.machine.Snapshot
import java.io.OutputStream

/**
 * Mise en veille de l'écran hors cuisson après [Prefs.screenTimeoutSec] d'inactivité :
 * pose un voile noir qui absorbe le premier appui/tour de bouton pour réveiller sans déclencher
 * l'écran dessous, baisse la luminosité de la fenêtre au minimum et coupe le rétroéclairage LCD
 * via root (/sys/class/leds/lcd-backlight ou /sys/class/backlight) tout en gardant le tactile réactif.
 */
class ScreenRest(private val a: MainActivity, root: FrameLayout) {
    private val main = Handler(Looper.getMainLooper())
    private val curtain = View(a).apply {
        setBackgroundColor(0xFF000000.toInt())
        visibility = View.GONE
        isClickable = true
    }
    private val thread = HandlerThread("toque-rest", android.os.Process.THREAD_PRIORITY_BACKGROUND).apply { start() }
    private val bg = Handler(thread.looper)
    private var proc: Process? = null
    private var out: OutputStream? = null
    private var shellFailed = false

    private var resumed = false
    private var asleep = false
    private var lastCanSleep = false
    private var lastBusy = false
    private var suppressTouch = false
    private var suppressKey = -1

    private val sleepTask = Runnable { enterSleep() }
    private val reassertDark = Runnable { runShell(REASSERT_DARK_CMD) }

    init {
        root.addView(curtain, Ui.flp())
    }

    fun setResumed(on: Boolean) {
        resumed = on
        if (!on) {
            main.removeCallbacks(sleepTask)
            suppressTouch = false
            suppressKey = -1
            if (asleep) wake(poke = false)
        } else {
            lastCanSleep = canSleepNow()
            schedule()
        }
    }

    fun refresh() {
        if (!canSleepNow()) {
            main.removeCallbacks(sleepTask)
            if (asleep) wake(poke = false)
            return
        }
        if (!asleep) schedule()
    }

    fun poke() {
        if (asleep) {
            wake(poke = true)
            return
        }
        schedule()
    }

    fun wake(poke: Boolean = true) {
        if (asleep) {
            asleep = false
            bg.removeCallbacks(reassertDark)
            curtain.visibility = View.GONE
            setWindowBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
            bg.post { runShell(RESTORE_CMD) }
            a.app.led.touch()
        }
        if (poke) schedule()
    }

    fun onState(s: Snapshot, webPhase: String) {
        val nowBusy = s.busy || s.hasFault || webPhase in ACTIVE_PHASES
        val can = DisplaySleep.canSleep(
            a.prefs.screenTimeoutSec,
            resumed,
            a.prefs.vendorSession,
            s.busy,
            s.hasFault,
            webPhase,
        )
        if (!can) {
            main.removeCallbacks(sleepTask)
            if (asleep) wake(poke = false)
            lastCanSleep = false
            lastBusy = nowBusy
            return
        }
        if (lastBusy && !nowBusy) {
            lastBusy = false
            lastCanSleep = true
            schedule()
            return
        }
        lastBusy = false
        if (!lastCanSleep) {
            lastCanSleep = true
            if (!asleep) schedule()
        }
    }

    /** Vrai si le tactile a été consommé pour réveiller l'écran (évite un clic accidentel dessous). */
    fun onTouch(ev: MotionEvent): Boolean {
        val action = ev.actionMasked
        if (asleep) {
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                suppressTouch = true
                wake(poke = true)
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) suppressTouch = false
            return true
        }
        if (suppressTouch) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) suppressTouch = false
            return true
        }
        if (action == MotionEvent.ACTION_DOWN) schedule()
        return false
    }

    /** Vrai si la touche du bouton rotatif a servi à réveiller l'écran. */
    fun onKey(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (asleep) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                suppressKey = code
                wake(poke = true)
            }
            return true
        }
        if (suppressKey == code) {
            if (event.action == KeyEvent.ACTION_UP) suppressKey = -1
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) schedule()
        return false
    }

    /** Vrai si un cran de rotation du bouton a servi à réveiller l'écran. */
    fun onScroll(): Boolean {
        if (asleep) {
            wake(poke = true)
            return true
        }
        schedule()
        return false
    }

    fun shutdown() {
        main.removeCallbacks(sleepTask)
        bg.removeCallbacks(reassertDark)
        val wasAsleep = asleep
        if (wasAsleep) {
            asleep = false
            setWindowBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
        }
        bg.post {
            if (wasAsleep) runShell(RESTORE_CMD)
            try { out?.close() } catch (_: Throwable) {}
            proc?.destroy()
            out = null
            proc = null
            thread.quitSafely()
        }
    }

    private fun canSleepNow(): Boolean {
        val phase = try { app.toque.web.WebControl.phase() } catch (_: Throwable) { "" }
        val s = a.snapshot
        return DisplaySleep.canSleep(
            a.prefs.screenTimeoutSec,
            resumed,
            a.prefs.vendorSession,
            s.busy,
            s.hasFault,
            phase,
        )
    }

    private fun schedule() {
        main.removeCallbacks(sleepTask)
        val ms = DisplaySleep.timeoutMs(a.prefs.screenTimeoutSec)
        if (ms > 0 && canSleepNow() && !asleep) main.postDelayed(sleepTask, ms)
    }

    private fun enterSleep() {
        if (asleep || !canSleepNow()) return
        asleep = true
        curtain.visibility = View.VISIBLE
        curtain.bringToFront()
        setWindowBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_OFF)
        bg.post { runShell(SLEEP_CMD) }
        // Android applique BRIGHTNESS_OVERRIDE_OFF de manière asynchrone : on réapplique 0 après 250 ms si toujours en veille.
        bg.removeCallbacks(reassertDark)
        bg.postDelayed(reassertDark, 250)
    }

    private fun setWindowBrightness(v: Float) {
        val lp = a.window.attributes
        if (lp.screenBrightness != v) {
            lp.screenBrightness = v
            a.window.attributes = lp
        }
    }

    private fun runShell(cmd: String) {
        if (shellFailed) return
        try {
            val o = out ?: openShell() ?: return
            o.write(cmd.toByteArray())
            o.flush()
        } catch (_: Throwable) {
            try { out?.close() } catch (_: Throwable) {}
            proc?.destroy()
            out = null
            proc = null
        }
    }

    private fun openShell(): OutputStream? = try {
        val p = ProcessBuilder("su", "-c", "sh").redirectErrorStream(true).start()
        Thread({ try { val b = ByteArray(256); while (p.inputStream.read(b) >= 0) { /* vide */ } } catch (_: Throwable) {} }, "toque-rest-out")
            .apply { isDaemon = true }.start()
        proc = p
        out = p.outputStream
        out
    } catch (_: Throwable) {
        shellFailed = true
        null
    }

    private companion object {
        val ACTIVE_PHASES = setOf("cooking", "starting", "countdown", "timer", "add", "hand", "paused")
        const val FIND_BL = "for p in /sys/class/leds/lcd-backlight/brightness /sys/class/backlight/*/brightness; do [ -w \"\$p\" ] && "
        const val SLEEP_CMD = "${FIND_BL}{ if [ \"\$CUR_Z\" != \"1\" ]; then v=\$(cat \"\$p\" 2>/dev/null); case \"\$v\" in ''|*[!0-9]*|0) ;; *) SAVED=\"\$v\";; esac; fi; CUR_Z=1; echo 0 > \"\$p\"; break; }; done\n"
        const val REASSERT_DARK_CMD = "${FIND_BL}{ [ \"\$CUR_Z\" = \"1\" ] && echo 0 > \"\$p\"; break; }; done\n"
        const val RESTORE_CMD = "${FIND_BL}{ CUR_Z=0; echo \${SAVED:-128} > \"\$p\"; break; }; done\n"
    }
}
