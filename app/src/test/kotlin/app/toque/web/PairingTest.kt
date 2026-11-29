package app.toque.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingTest {
    private var now = 1_000_000L
    private val limiter = RateLimiter { now }
    private val pairing = Pairing(limiter, { now })
    private fun wrong() = ((pairing.code.toInt() + 1) % 10_000).toString().padStart(4, '0')

    @Test fun goodCodeGivesAToken() {
        assertTrue(pairing.code.matches(Regex("\\d{4}")))
        val r = pairing.attempt("ip1", pairing.code) as Pairing.Result.Paired
        assertEquals(48, r.token.length)
        assertTrue(pairing.authorized("Bearer " + r.token))
        assertFalse(pairing.authorized(r.token))
        assertFalse(pairing.authorized("Bearer " + r.token.dropLast(1)))
        assertFalse(pairing.authorized("Bearer "))
        val r2 = pairing.attempt("ip1", pairing.code) as Pairing.Result.Paired
        assertNotEquals(r.token, r2.token)
    }

    @Test fun onlyFourDigits() {
        for (bad in listOf(null, "", "12", "12345", "abcd", " 123", pairing.code + " ", listOf(1)))
            assertEquals(Pairing.Result.Wrong, pairing.attempt("ip-$bad", bad))
    }

    @Test fun fiveFailuresBlockTheDeviceEvenWithTheRightCode() {
        repeat(5) { assertEquals(Pairing.Result.Wrong, pairing.attempt("ip1", wrong())) }
        assertEquals(Pairing.Result.Blocked, pairing.attempt("ip1", pairing.code))
        // un autre appareil n'est pas bloqué
        assertTrue(pairing.attempt("ip2", pairing.code) is Pairing.Result.Paired)
        now += Pairing.WINDOW_MS + 1
        assertTrue(pairing.attempt("ip1", pairing.code) is Pairing.Result.Paired)
    }

    @Test fun twentyFailuresChangeTheCode() {
        val first = pairing.code
        var changed: String? = null
        pairing.onCodeChanged = { changed = it }
        var n = 0
        for (ip in 1..4) repeat(5) { pairing.attempt("10.0.0.$ip", if (pairing.code == "0000") "0001" else "0000"); n++ }
        assertEquals(20, n)
        assertEquals(pairing.code, changed)
        // tout le monde attend la fin de la fenêtre, même avec le nouveau code
        assertEquals(Pairing.Result.Blocked, pairing.attempt("10.0.0.9", pairing.code))
        now += Pairing.WINDOW_MS + 1
        assertTrue(pairing.attempt("10.0.0.9", pairing.code) is Pairing.Result.Paired)
        assertTrue(first.isNotEmpty())
    }

    @Test fun resetForgetsTokens() {
        val t = (pairing.attempt("ip", pairing.code) as Pairing.Result.Paired).token
        pairing.reset()
        assertFalse(pairing.authorized("Bearer $t"))
    }
}
