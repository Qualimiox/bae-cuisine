package app.toque.web

import java.io.IOException
import java.net.Socket

/**
 * Flux en direct (SSE) : l'état est poussé dès qu'il change, « : ping » toutes les 15 s.
 * 16 flux au plus (mémoire du robot) et 4 par appareil ; un fil par flux, pour qu'un téléphone lent ne bloque pas les autres.
 */
class EventHub(private val onError: (Throwable) -> Unit = {}) {
    private val lock = Object()
    private val streams = HashMap<Socket, String>()
    private var latest = ""
    private var version = 0L
    @Volatile private var running = true

    /** Réserve une place pour [ip] ; faux si les limites sont atteintes (réponse 503 avant tout envoi). */
    fun reserve(ip: String, socket: Socket): Boolean = synchronized(lock) {
        if (!running || streams.size >= MAX_STREAMS || streams.values.count { it == ip } >= MAX_PER_DEVICE) false
        else { streams[socket] = ip; true }
    }

    fun count(): Int = synchronized(lock) { streams.size }

    /** Nouvel état (JSON) ; ignoré s'il n'a pas changé. */
    fun publish(json: String) = synchronized(lock) {
        if (json == latest) return@synchronized
        latest = json
        version++
        lock.notifyAll()
    }

    /** Sert le flux sur une connexion déjà réservée, jusqu'à sa fermeture (appelé sur un fil dédié). */
    fun serve(socket: Socket) {
        try {
            val out = socket.getOutputStream()
            HttpWriter.writeSseHead(out)
            var seen = -1L
            while (running) {
                var data: String? = null
                synchronized(lock) {
                    if (version == seen) lock.wait(PING_MS)
                    if (version != seen) { seen = version; data = latest }
                }
                if (!running) break
                val d = data
                out.write((if (d != null && d.isNotEmpty()) "data: $d\n\n" else ": ping\n\n").toByteArray(Charsets.UTF_8))
                out.flush()
            }
        } catch (_: IOException) {
            // téléphone parti
        } catch (_: InterruptedException) {
        } catch (e: Throwable) {
            onError(e)
        } finally {
            synchronized(lock) { streams.remove(socket) }
            try { socket.close() } catch (_: Throwable) {}
        }
    }

    fun stop() {
        val all = synchronized(lock) {
            running = false
            lock.notifyAll()
            ArrayList(streams.keys)
        }
        for (s in all) try { s.close() } catch (_: Throwable) {}
    }

    companion object {
        // un fil par flux en direct : 4 téléphones au plus, 2 par téléphone (un onglet + une reconnexion en cours) ;
        // au-delà, l'appli passe en interrogation toutes les secondes, sans fil réservé
        const val MAX_STREAMS = 4
        const val MAX_PER_DEVICE = 2
        const val PING_MS = 15_000L
    }
}
