package app.toque.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.view.View

/** Icône Wi-Fi de la barre du haut, comme sur Android : force du signal, barrée si le robot n'est pas connecté. */
class WifiIcon(c: Context) : View(c) {
    /** -1 = non connecté, sinon 0 à 4. */
    private var level = -1
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val r = RectF()

    fun refresh() {
        val n = read()
        if (n != level) {
            level = n
            invalidate()
        }
    }

    @Suppress("DEPRECATION")
    private fun read(): Int = try {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val info = cm.activeNetworkInfo
        if (info == null || !info.isConnected || info.type != ConnectivityManager.TYPE_WIFI) -1
        else {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            WifiManager.calculateSignalLevel(wm.connectionInfo.rssi, 5)
        }
    } catch (_: Throwable) {
        -1
    }

    override fun onDraw(canvas: Canvas) {
        val w = (width - paddingLeft - paddingRight).toFloat()
        val h = (height - paddingTop - paddingBottom).toFloat()
        val s = minOf(w, h) / 24f
        if (s <= 0f) return
        canvas.save()
        canvas.translate(paddingLeft + (w - 24 * s) / 2f, paddingTop + (h - 24 * s) / 2f)
        canvas.scale(s, s)
        paint.style = Paint.Style.FILL
        paint.color = if (level >= 0) Ui.TEXT else Ui.TEXT3
        canvas.drawCircle(12f, 19f, 1.9f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f
        for (i in 1..3) {
            paint.color = if (level > i || (level == i && i == 1)) Ui.TEXT else Ui.TEXT3
            if (level < 0 || level <= i && !(level == i && i == 1)) paint.alpha = 110
            val q = 4.7f * i
            r.set(12f - q, 19f - q, 12f + q, 19f + q)
            canvas.drawArc(r, -135f, 90f, false, paint)
        }
        if (level < 0) {
            paint.color = Ui.WARN
            canvas.drawLine(4f, 4f, 20f, 21f, paint)
        }
        canvas.restore()
    }
}
