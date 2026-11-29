package app.toque.core.recipes

import app.toque.core.json.Json

/**
 * Import d'une recette publique de cookomix.com (idée de la communauté).
 * Les pages de recette décrivent la recette en schema.org (`application/ld+json`) : titre, portions, temps,
 * ingrédients (« Chocolat noir - 200 grammes ») et étapes. Les réglages Thermomix écrits dans les étapes
 * (« 15 sec/vitesse 10 », « 5 min/100°C/vitesse 1 ») sont reconnus ensuite par l'appli, puis passent par les
 * limites de sécurité du robot comme toute recette créée.
 */
object Cookomix {
    data class Imported(
        val title: String,
        val servings: Int,
        val totalMinutes: Int,
        /** « 200 g Chocolat noir » : quantité et unité en tête, comme une recette collée. */
        val ingredients: List<String>,
        val steps: List<String>,
        val image: String?,
        val source: String,
    )

    private val URL_RE = Regex("""^https://(www\.)?cookomix\.com/recettes/[a-z0-9][a-z0-9-]{0,150}/?$""")

    /** Seules les pages de recette de cookomix.com sont acceptées : le robot ne va chercher rien d'autre. */
    fun normalize(url: String): String? {
        val u = url.trim().substringBefore('#').substringBefore('?')
        if (!URL_RE.matches(u) || u.contains("/categories/")) return null
        return u.replace("://cookomix.com", "://www.cookomix.com").let { if (it.endsWith("/")) it else "$it/" }
    }

    fun parse(html: String, source: String): Imported? {
        val recipe = blocks(html).firstNotNullOfOrNull { findRecipe(it) } ?: return null
        val title = text(recipe["name"]).ifBlank { return null }
        val ingredients = (recipe["recipeIngredient"] as? List<*>).orEmpty().mapNotNull { (it as? String)?.let(::ingredient) }.filter { it.isNotBlank() }
        val steps = instructions(recipe["recipeInstructions"]).map { robot(clean(it)) }.filter { it.isNotBlank() && !THERMOMIX_ONLY.containsMatchIn(it) }
        if (steps.isEmpty()) return null
        val shortTitle = title.replace(Regex("""\s+(au|avec le|avec)\s+thermomix\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*thermomix\b""", RegexOption.IGNORE_CASE), "").trim()
        val yieldText = text(recipe["recipeYield"].let { if (it is List<*>) it.firstOrNull() else it })
        return Imported(
            title = shortTitle.ifBlank { title },
            servings = Regex("""\d+""").find(yieldText)?.value?.toIntOrNull()?.coerceIn(1, 20) ?: 4,
            totalMinutes = minutes(text(recipe["totalTime"])).takeIf { it > 0 } ?: (minutes(text(recipe["prepTime"])) + minutes(text(recipe["cookTime"]))),
            ingredients = ingredients,
            steps = steps,
            image = image(recipe["image"]),
            source = source,
        )
    }

    // le gobelet doseur posé sur le couvercle n'a pas d'équivalent à garder comme étape
    private val THERMOMIX_ONLY = Regex("""^(ajoute[rz]? le couvercle|retire[rz]? le gobelet|placer le gobelet|mettre le gobelet)""", RegexOption.IGNORE_CASE)

    private fun blocks(html: String): List<Any?> =
        Regex("""<script[^>]*application/ld\+json[^>]*>(.*?)</script>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .findAll(html).mapNotNull { m -> try { Json.parse(m.groupValues[1].trim()) } catch (_: Throwable) { null } }.toList()

    @Suppress("UNCHECKED_CAST")
    private fun findRecipe(node: Any?): Map<String, Any?>? = when (node) {
        is Map<*, *> -> {
            val m = node as Map<String, Any?>
            val type = m["@type"]
            if (type == "Recipe" || (type is List<*> && "Recipe" in type)) m else findRecipe(m["@graph"])
        }
        is List<*> -> node.firstNotNullOfOrNull { findRecipe(it) }
        else -> null
    }

    private fun instructions(v: Any?): List<String> = when (v) {
        is String -> v.split(Regex("""\n+""")).map { it.trim() }
        is List<*> -> v.flatMap { s ->
            when (s) {
                is String -> listOf(s)
                is Map<*, *> -> if (s["itemListElement"] != null) instructions(s["itemListElement"]) else listOf(text(s["text"]).ifBlank { text(s["name"]) })
                else -> emptyList()
            }
        }
        else -> emptyList()
    }

    private val UNITS = listOf(
        Regex("""^kilogrammes?$""", RegexOption.IGNORE_CASE) to "kg", Regex("""^grammes?$""", RegexOption.IGNORE_CASE) to "g",
        Regex("""^millilitres?$""", RegexOption.IGNORE_CASE) to "ml", Regex("""^centilitres?$""", RegexOption.IGNORE_CASE) to "cl",
        Regex("""^décilitres?$""", RegexOption.IGNORE_CASE) to "dl", Regex("""^litres?$""", RegexOption.IGNORE_CASE) to "l",
    )

    /** « Chocolat noir - 200 grammes » → « 200 g Chocolat noir » ; « Sel » reste « Sel ». */
    fun ingredient(raw: String): String {
        val s = clean(raw)
        val cut = s.lastIndexOf(" - ")
        if (cut < 0) return s
        val name = s.substring(0, cut).trim()
        val amount = s.substring(cut + 3).trim()
        if (amount.isEmpty()) return name
        val m = Regex("""^(\d+(?:[.,]\d+)?|\d+/\d+)\s*(.*)$""").find(amount) ?: return "$name ($amount)"
        val unit = m.groupValues[2].trim()
        val short = UNITS.firstOrNull { it.first.matches(unit) }?.second ?: unit
        return listOf(m.groupValues[1], short, name).filter { it.isNotEmpty() }.joinToString(" ")
    }

    /** « le bol du Thermomix » → « le bol du robot ». */
    private fun robot(s: String): String =
        Regex("""\b(du|le|au|ton|votre) Thermomix\b""", RegexOption.IGNORE_CASE).replace(s) { it.groupValues[1] + " robot" }

    /** « PT1H20M » → 80. */
    fun minutes(iso: String): Int {
        val m = Regex("""^P(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?""").find(iso.trim()) ?: return 0
        val (d, h, mi) = m.destructured
        return (d.toIntOrNull() ?: 0) * 1440 + (h.toIntOrNull() ?: 0) * 60 + (mi.toIntOrNull() ?: 0)
    }

    private fun image(v: Any?): String? = when (v) {
        is String -> v
        is List<*> -> v.firstNotNullOfOrNull { image(it) }
        is Map<*, *> -> v["url"] as? String
        else -> null
    }?.takeIf { it.startsWith("https://") }

    private fun text(v: Any?): String = clean(v as? String ?: v?.toString() ?: "")

    /** Balises, entités HTML courantes et espaces. */
    private fun clean(s: String): String = s
        .replace(Regex("""<[^>]+>"""), " ")
        .replace("&nbsp;", " ").replace("&#039;", "'").replace("&rsquo;", "’").replace("&amp;", "&")
        .replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").replace("&deg;", "°")
        .replace(Regex("""\s+"""), " ").trim()
}
