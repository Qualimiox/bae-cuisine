package app.toque.recipes

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream

/**
 * Photos des recettes sur le robot, le plus léger possible :
 * - grande photo en WebP (≈ 2 fois plus petit que le JPEG 85 d'avant, même rendu à l'écran) ;
 * - vignette carrée 360 px `small-<nom>` (~15 Ko) : les listes du téléphone ne chargent plus la grande photo.
 * Le nom garde l'extension d'origine : le décodage d'Android et le serveur web reconnaissent le WebP au contenu.
 */
object Thumbs {
    const val SMALL = 360
    private const val Q_LARGE = 72
    private const val Q_SMALL = 65

    fun saveLarge(bmp: Bitmap, dst: File) = write(bmp, dst, Q_LARGE)

    /** Vignette carrée recadrée au centre, décodée réduite (jamais la photo entière en mémoire). */
    fun makeSmall(src: File, dst: File): Boolean {
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(src.path, b)
        if (b.outWidth <= 0 || b.outHeight <= 0) return false
        var sample = 1
        while (minOf(b.outWidth, b.outHeight) / (sample * 2) >= SMALL) sample *= 2
        val full = BitmapFactory.decodeFile(src.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return false
        val side = minOf(full.width, full.height)
        val crop = Bitmap.createBitmap(full, (full.width - side) / 2, (full.height - side) / 2, side, side)
        val sq = if (side > SMALL) Bitmap.createScaledBitmap(crop, SMALL, SMALL, true) else crop
        write(sq, dst, Q_SMALL)
        if (sq !== crop) sq.recycle()
        if (crop !== full) crop.recycle()
        full.recycle()
        return true
    }

    /** Vignettes manquantes (photos copiées de l'appli Lidl, ou d'une ancienne version) ; une photo à la fois. */
    fun fillMissing(dir: File, onError: (File, Throwable) -> Unit = { _, _ -> }) {
        val files = dir.listFiles() ?: return
        for (f in files) {
            val n = f.name
            if (!f.isFile || n.startsWith("small-") || n.startsWith("large-") || n.endsWith(".part")) continue
            val dst = File(dir, "small-$n")
            if (dst.exists()) continue
            try { makeSmall(f, dst) } catch (t: Throwable) { onError(f, t) }
        }
    }

    private fun write(bmp: Bitmap, dst: File, quality: Int) {
        val tmp = File(dst.path + ".part")
        @Suppress("DEPRECATION")   // WEBP (avec perte) : le seul disponible sur Android 6
        FileOutputStream(tmp).use { bmp.compress(Bitmap.CompressFormat.WEBP, quality, it) }
        if (!tmp.renameTo(dst)) { dst.delete(); if (!tmp.renameTo(dst)) tmp.delete() }
    }
}
