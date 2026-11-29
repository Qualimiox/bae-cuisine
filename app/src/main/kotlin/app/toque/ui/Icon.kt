package app.toque.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.view.View
import app.toque.R

/** Icônes d'après Lucide (licence ISC) : un seul trait, une seule épaisseur, teintées à la couleur voulue. */
class Icon(context: Context, kind: Kind, color: Int) : View(context) {
    enum class Kind(val res: Int) {
        BACK(R.drawable.ic_back),
        BELL(R.drawable.ic_bell),
        BLEND(R.drawable.ic_blend),
        BOLT(R.drawable.ic_bolt),
        BOOK(R.drawable.ic_book),
        CAKE(R.drawable.ic_cake),
        CALENDAR(R.drawable.ic_calendar),
        CHECK(R.drawable.ic_check),
        CHEVRON(R.drawable.ic_chevron),
        CLOCK(R.drawable.ic_clock),
        CLOSE(R.drawable.ic_close),
        CPU(R.drawable.ic_cpu),
        DOWNLOAD(R.drawable.ic_download),
        FLAME(R.drawable.ic_flame),
        FOOD(R.drawable.ic_food),
        FRIDGE(R.drawable.ic_fridge),
        GLOBE(R.drawable.ic_globe),
        HEART(R.drawable.ic_heart),
        HOME(R.drawable.ic_home),
        IMAGE(R.drawable.ic_image),
        INFO(R.drawable.ic_info),
        KNEAD(R.drawable.ic_knead),
        LID(R.drawable.ic_lid),
        LINK(R.drawable.ic_link),
        LIST(R.drawable.ic_list),
        MINUS(R.drawable.ic_minus),
        PAUSE(R.drawable.ic_pause),
        PHONE(R.drawable.ic_phone),
        PLAY(R.drawable.ic_play),
        PLUS(R.drawable.ic_plus),
        POT(R.drawable.ic_pot),
        REVERSE(R.drawable.ic_reverse),
        SCALE(R.drawable.ic_scale),
        SEARCH(R.drawable.ic_search),
        SETTINGS(R.drawable.ic_settings),
        SHIELD(R.drawable.ic_shield),
        SLICE(R.drawable.ic_slice),
        SPARKLES(R.drawable.ic_sparkles),
        SPEED(R.drawable.ic_speed),
        STAR(R.drawable.ic_star),
        STAR_FILLED(R.drawable.ic_star_filled),
        STEAM(R.drawable.ic_steam),
        STOP(R.drawable.ic_stop),
        SWAP(R.drawable.ic_swap),
        SYNC(R.drawable.ic_sync),
        THERMO(R.drawable.ic_thermo),
        TIMER(R.drawable.ic_timer),
        VOLUME(R.drawable.ic_volume),
        WARNING(R.drawable.ic_warning),
        WHISK(R.drawable.ic_whisk),
        WIFI(R.drawable.ic_wifi),
        WRENCH(R.drawable.ic_wrench),
    }

    var kind: Kind = kind
        private set
    private var drawable: Drawable = load()

    var color: Int = color
        set(v) {
            if (v == field) return
            field = v
            drawable.setTint(v)
            invalidate()
        }

    private fun load(): Drawable = context.getDrawable(kind.res)!!.mutate().apply { setTint(this@Icon.color) }

    init {
        drawable.setTint(color)
    }

    fun set(k: Kind) {
        if (k != kind) {
            kind = k
            drawable = load()
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width - paddingLeft - paddingRight
        val h = height - paddingTop - paddingBottom
        val s = minOf(w, h)
        if (s <= 0) return
        val x = paddingLeft + (w - s) / 2
        val y = paddingTop + (h - s) / 2
        drawable.setBounds(x, y, x + s, y + s)
        drawable.draw(canvas)
    }
}
