package app.toque.core.recipes

import app.toque.core.cook.BowlLoad
import app.toque.core.cook.Norm
import app.toque.core.machine.Accessory

/**
 * Nettoyage des recettes importées : portage de nettoyer(), du filtre d'exclusion et des doublons de
 * tools/web-dev/robot-simule.js, et de safe() de tools/web-dev/autonomie.js. Ne change jamais un réglage
 * vers plus dangereux : il corrige les erreurs d'import (fouet oublié, durée composée mal lue…) et écarte
 * les recettes dont un réglage sort des limites du Connect.
 */
object RecipeCleaner {
    private val I = setOf(RegexOption.IGNORE_CASE)
    private const val SP = "[\\s\\u00a0\\u202f]"
    private val SANS_TEXTE = Regex("^(mode|étape|etape)$", I)
    private val FOUET = Regex("(installer|mettre|placer|insérer|monter|remettre)( en place)?( de nouveau)? (le )?(fouet|batteur)|avec le (fouet|batteur)|(fouet|batteur) en place", I)
    private val POSE_FOUET = Regex("\\b(ins[ée]rer|installer|mettre|placer|monter|remettre|équiper)\\s+(en place\\s+)?(de nouveau\\s+)?(le |un |du )?(batteur|fouet)|(batteur|fouet) en place", I)
    private val DEPOSE_FOUET = Regex("\\b(retirer|enlever|ôter|sortir)\\s+(le |du )?(batteur|fouet)|\\b(rincer|nettoyer|vider|transvaser|transférer)\\b", I)
    private val RETIRE_FOUET = Regex("(retirer|enlever|ôter) (le )?(fouet|batteur)", I)
    private val DUREE2 = Regex("(\\d+)\\s*(heures?|minutes?)\\s*(?:et\\s*)?(\\d+)\\s*(minutes?|secondes?)\\s*/", I)
    private val SENS_INVERSE = Regex("programme Sens inverse\\s*/", I)
    private val NOM_PESEE = Regex("\\d[\\d\\s]*\\s*(?:g|ml|kg)\\s+(?:de\\s+|d['’]\\s*)([^,.;:()]+?)(?=\\s+(?:dans|à|au|aux|sur|en|par|et|puis|pour|avec)\\b|[,.;:()]|$)", I)
    private val QTE_NOM = Regex("^\\s*(\\d+(?:[ ,./]\\d+)*|[½¼¾]|\\d+\\s*[½¼¾])$SP*(kg|g|ml|cl|l|c\\.\\s?[cs]\\.|cuil\\.? à (?:café|soupe)|cm|pincées?|sachets?|brins?|gousses?|tranches?|boîtes?|bottes?|feuilles?)?\\.?$SP+(?:de\\s+|d['’]\\s*)?(.+)$", I)
    private val TURBO_TEXTE = Regex("^appuyer (\\d+) secondes? sur la touche turbo\\.?$", I)
    // \s de JavaScript (espaces Unicode compris) ; pas de (?U) : l'ICU d'Android le refuse
    private val WS = Regex("[\\s\\u00a0\\u1680\\u2000-\\u200a\\u2028\\u2029\\u202f\\u205f\\u3000\\ufeff]+")
    private val TABS = Regex("[ \\t]{2,}")
    private val SPACES2 = Regex("\\s{2,}")
    private val TITRE_MC = Regex("^\\s*monsieur cuisine\\s+[ée]dit?ion\\s+(plus|smart|connect|trend)\\s*", I)
    private val MILLIERS = Regex("(\\d)$SP(?=\\d{3}\\b)")
    private val FRACTION = Regex("^(\\d*)\\s*([½¼¾])$")
    private val FRACTION2 = Regex("^(\\d+)\\s+(\\d)/(\\d)$")

    // ------------------------------------------------------------------ nettoyer()

    private fun cleanQty(it0: Ingredient): Ingredient {
        var it = it0
        if (it.qty.isBlank()) {
            QTE_NOM.find(it.name)?.let { q -> it = it.copy(qty = q.groupValues[1].trim(), unit = q.groupValues[2], name = q.groupValues[3].trim()) }
        }
        // « 1 000 » -> 1000 ; « ½ », « 1 ½ », « 1 1/2 » -> 0.5, 1.5 : lisibles par la mise à l'échelle des portions et les courses
        val q0 = it.qty.trim()
        var qty = MILLIERS.replace(q0, "$1")
        FRACTION.matchEntire(qty)?.let { m ->
            val f = when (m.groupValues[2]) { "½" -> 0.5; "¼" -> 0.25; else -> 0.75 }
            qty = BowlLoad.jsNumber((m.groupValues[1].toIntOrNull() ?: 0) + f)
        }
        FRACTION2.matchEntire(qty)?.let { m ->
            val d = m.groupValues[3].toDouble()
            qty = BowlLoad.jsNumber(m.groupValues[1].toDouble() + m.groupValues[2].toDouble() / d)
        }
        return if (qty == q0) it else it.copy(qty = qty)
    }

    private fun summaryText(m: StepMachine): String = listOf(
        if (m.seconds >= 60) "${Math.round(m.seconds / 60.0)} min" else "${m.seconds} s",
        if (m.tempC != 0) "${m.tempC} °C" else "",
        when (m.program) {
            StepProgram.MANUAL -> "vitesse ${m.speed}"
            StepProgram.KNEAD -> "pétrir"; StepProgram.STEAM -> "vapeur"; StepProgram.TOAST -> "rissoler"; StepProgram.TURBO -> "turbo"
        },
    ).filter { it.isNotEmpty() }.joinToString(" · ")

    fun clean(r: Recipe): Recipe {
        val groups = r.ingredients.map { g -> g.copy(items = g.items.map { cleanQty(it) }) }
        val steps = ArrayList<Step>(r.steps.size)
        var fouet = false   // batteur/fouet posé et pas encore retiré
        for (s0 in r.steps) {
            var s = s0.copy(text = WS.replace(s0.text, " ").trim())
            val tx = s.text
            // « Appuyer 5 secondes sur la touche Turbo. » sans réglage : un Turbo de 5 coups
            if (s.machine == null) TURBO_TEXTE.find(tx.trim())?.let { t ->
                val n = t.groupValues[1].toInt()
                if (n in 1..10) s = s.copy(machine = StepMachine(StepProgram.TURBO, seconds = n, speed = 0, tempC = 0, pulses = n))
            }
            if (DEPOSE_FOUET.containsMatchIn(tx)) fouet = false
            if (POSE_FOUET.containsMatchIn(tx)) fouet = true
            s.machine?.let { m0 ->
                if (m0.program != StepProgram.MANUAL) return@let
                var m = m0
                DUREE2.find(tx)?.let { d ->
                    val b = d.groupValues[3].toInt() * (if (d.groupValues[4].startsWith("m", true)) 60 else 1)
                    val a = d.groupValues[1].toInt() * (if (d.groupValues[2].startsWith("h", true)) 3600 else 60)
                    if (m.seconds == b) m = m.copy(seconds = a + b)
                }
                if (SENS_INVERSE.containsMatchIn(tx) && !m.reverse) m = m.copy(reverse = true)
                if (m != m0) s = s.copy(machine = m)
            }
            s.weigh?.let { w ->
                var label = SPACES2.replace(w.label, " ").trim()
                val full = SPACES2.replace(tx, " ").trim()
                // coupée par l'import : début du texte de l'étape, à 39-40 caractères
                val cut = label.length >= 35 && label.length < full.length && SPACES2.replace(tx, " ").startsWith(label)
                if (cut || label.length >= 40) label = NOM_PESEE.find(tx)?.groupValues?.get(1)?.trim()?.take(40) ?: ""
                s = s.copy(weigh = w.copy(label = label))
            }
            if (SANS_TEXTE.matches(s.text.trim())) {
                if (s.machine == null && s.weigh == null) continue
                s = s.copy(text = s.machine?.let { summaryText(it) } ?: "Peser")
            }
            if ((s.weigh?.grams ?: 0) > 2200) s = s.copy(weigh = null)
            val prev = steps.lastOrNull()
            // même texte deux fois de suite
            val t = s.text.trim()
            if (prev != null && t.isNotEmpty() && t == prev.text.trim()) {
                if (s.machine == null && s.weigh == null) continue
                if (s.machine == null && prev.machine == null && s.weigh != null && prev.weigh != null && s.weigh!!.grams == prev.weigh.grams) continue
                if (prev.machine == null && prev.weigh == null) steps.removeAt(steps.size - 1)
                else if (s.weigh != null && s.machine == null && prev.machine != null) s = s.copy(text = "Peser ${s.weigh!!.grams} g")
            }
            val ctx = s.text + " " + (prev?.text ?: "")
            val m = s.machine
            if (m != null && m.program == StepProgram.MANUAL && m.accessory != Accessory.WHISK && m.speed <= 4 && FOUET.containsMatchIn(ctx) && !RETIRE_FOUET.containsMatchIn(s.text))
                s = s.copy(machine = m.copy(accessory = Accessory.WHISK))
            s.machine?.let { mm ->
                // vitesse > 4, Turbo, pétrir… : forcément la lame
                if (mm.program != StepProgram.MANUAL || mm.speed > 4) fouet = false
                else if (fouet && mm.accessory != Accessory.WHISK) s = s.copy(machine = mm.copy(accessory = Accessory.WHISK))
            }
            steps += s
        }
        val title = SPACES2.replace(TITRE_MC.replace(r.title, ""), " ").trim()
        return r.copy(title = title, ingredients = groups, steps = steps.map { it.copy(text = TABS.replace(it.text, " ").trim()) })
    }

    // ------------------------------------------------------------------ safe() : limites du Connect (Safety.kt)

    private val TEMPS = setOf(0, 37, 45, 50, 55, 60, 65, 70, 75, 80, 85, 90, 95, 100, 105, 110, 115, 120, 125, 130)
    private val RINCE = Regex("rincer [^.]*(à l['’]eau froide|sous l['’]eau froide)|laver le bol|bol (mixeur )?(propre|lavé|nettoyé et refroidi)", I)

    fun safe(r: Recipe): Boolean {
        var hot = 0
        for (s in r.steps) {
            // bol vidé et rincé à l'eau froide (ou lavé) : il n'est plus chaud (le robot revérifie la vraie température avant un Turbo)
            if (RINCE.containsMatchIn(s.text)) hot = 0
            val m = s.machine ?: continue
            if (m.program == StepProgram.TURBO) { if (m.accessory == Accessory.WHISK || hot >= 60) return false; continue }
            if (m.seconds < 1) return false
            if (m.tempC != 0 && m.tempC !in TEMPS) return false
            when (m.program) {
                StepProgram.MANUAL -> {
                    if (m.speed < 1 || m.speed > 10) return false
                    if ((m.tempC > 0 || m.reverse) && m.speed > 3) return false
                    if (m.accessory == Accessory.WHISK && m.speed > 4) return false
                    if (m.seconds > (if (m.speed > 6) 15 else 99) * 60) return false
                    if (m.tempC > 0) hot = m.tempC
                }
                StepProgram.KNEAD -> if (m.seconds > 120) return false
                StepProgram.TOAST -> { if (m.seconds > 840) return false; hot = 130 }
                StepProgram.STEAM -> { if (m.seconds > 99 * 60) return false; hot = 100 }
                StepProgram.TURBO -> Unit
            }
        }
        return true
    }

    // ------------------------------------------------------------------ exclusion

    private val ETOILE = Regex("^\\*")
    private val RINCAGE = Regex("^\\s*rin[cç]age\\b", I)
    private val NON_PRIS = Regex("non pris en charge")
    private val CITE_REGLAGE = Regex("programme (Saisir|Malaxer|Cuisson vapeur|Sens inverse)|\\d+\\s*(secondes?|seondes?|minutes?)\\s*/\\s*(vitesse|\\d+\\s*°)|touche (Turbo|Cuisson)", I)
    private val PAQUET = Regex("paquet[^.]*\\+\\s*(\\d+)\\s*min", I)

    /** Recette proposée au robot ? (entretien, sans réglage, réglage hors limites ou cité sans réglage : écartée). */
    fun keep(r: Recipe): Boolean {
        if (ETOILE.containsMatchIn(r.title) || RINCAGE.containsMatchIn(r.title)) return false
        if (r.steps.none { it.machine != null } || !safe(r)) return false
        return r.steps.none { s ->
            val m = s.machine
            NON_PRIS.containsMatchIn(s.text) ||
                (m != null && m.program != StepProgram.TURBO && m.seconds <= 0) ||
                (m == null && CITE_REGLAGE.containsMatchIn(s.text)) ||
                (m != null && PAQUET.find(s.text)?.groupValues?.get(1)?.toIntOrNull()?.let { it * 60 == m.seconds } == true)
        }
    }

    // ------------------------------------------------------------------ doublons

    private val DUP_STOP = ("de du des la le les au aux a et en d l un une sur pour ma mon mes son sa facile maison rapide express classique " +
        "traditionnel traditionnelle recette minute mr monsieur cuisine connect facon fait home simple vite").split(" ").toSet()
    private val PAREN = Regex("\\(.*?\\)")
    private val NON_ALNUM = Regex("[^a-z0-9]+")
    private val PLURAL = Regex("[sx]$")

    fun titleKey(t: String): String = NON_ALNUM.replace(Norm.of(t), " ").trim()

    fun dupKey(t: String): String = Norm.of(t).replace(PAREN, " ").split(NON_ALNUM)
        .filter { it.isNotEmpty() && it !in DUP_STOP }.map { if (it.length > 3) it.replace(PLURAL, "") else it }.sorted().joinToString(" ")

    /**
     * Nettoie, filtre et dédoublonne une liste (dans l'ordre de préférence des sources) :
     * même id ou même titre → la première ; titres proches → Lidl (« web-… ») d'abord, puis avec photo ;
     * même recette sous un autre nom (80 % d'ingrédients et de réglages identiques) → la mieux classée.
     */
    fun prepareAll(all: List<Recipe>): List<Recipe> {
        val ids = HashSet<String>()
        val titles = HashSet<String>()
        val list = ArrayList<Recipe>(all.size)
        for (r0 in all) {
            val r = try { clean(r0) } catch (_: Exception) { continue }
            if (!keep(r)) continue
            if (!ids.add(r.id)) continue
            if (!titles.add(titleKey(r.title))) continue
            list += r
        }
        fun rank(r: Recipe) = (if (r.id.startsWith("web-")) 0 else 10) + (if (r.image.isNotBlank()) 0 else 1)
        val best = HashMap<String, Recipe>()
        for (r in list) { val k = dupKey(r.title); val b = best[k]; if (b == null || rank(r) < rank(b)) best[k] = r }
        val byTitle = list.filter { best[dupKey(it.title)] === it }
        class Sig(val r: Recipe, val ing: Set<String>, val mac: List<String>)
        val sigs = byTitle.map { r ->
            Sig(r, r.allIngredients.map { Norm.of(it.name).split(',', '(')[0].trim() + "|" + it.qty }.toSet(),
                r.steps.mapNotNull { it.machine }.map { m -> listOf(m.program.key, m.seconds, m.speed, m.tempC, m.reverse).joinToString(":") })
        }
        // Index inversé : on ne compare que les recettes qui partagent des ingrédients (comparer toutes les paires, avec
        // l'empreinte complète de chaque recette, prenait plus de 2 minutes sur le robot).
        val n = sigs.size
        val posts = HashMap<String, ArrayList<Int>>()
        for (x in 0 until n) if (sigs[x].ing.size >= 3) for (g in sigs[x].ing) posts.getOrPut(g) { ArrayList() }.add(x)
        val gone = BooleanArray(n)
        val common = IntArray(n)
        for (x in 0 until n) {
            val a = sigs[x]
            if (gone[x] || a.ing.size < 3) continue
            java.util.Arrays.fill(common, 0)
            for (g in a.ing) posts[g]?.let { l -> for (y in l) if (y > x) common[y]++ }
            for (y in x + 1 until n) {
                val c = common[y]
                if (c == 0 || gone[y]) continue
                val b = sigs[y]
                if (c.toDouble() / (a.ing.size + b.ing.size - c) < 0.8) continue
                if (Math.abs(a.mac.size - b.mac.size) > maxOf(a.mac.size, b.mac.size) * 0.2) continue
                val rest = b.mac.toMutableList()
                var k = 0
                for (m in a.mac) { val q = rest.indexOf(m); if (q >= 0) { k++; rest.removeAt(q) } }
                if (k.toDouble() / maxOf(a.mac.size, b.mac.size, 1) >= 0.8) {
                    if (rank(b.r) < rank(a.r)) { gone[x] = true; break } else gone[y] = true
                }
            }
        }
        return byTitle.filterIndexed { x, _ -> !gone[x] }
    }
}
