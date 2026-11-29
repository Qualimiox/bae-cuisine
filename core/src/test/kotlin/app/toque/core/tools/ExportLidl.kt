package app.toque.core.tools

import app.toque.core.recipes.McOnline
import app.toque.core.recipes.Recipe
import app.toque.core.recipes.RecipeCodec
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Outil de développement : télécharge les recettes officielles du Monsieur Cuisine connect
 * (même API et même conversion que la synchro du robot, McOnline) et les écrit au format
 * « toque-recettes-1 ». Sert à alimenter le robot simulé de l'appli web.
 *
 *   gradlew :core:exportLidl -Pout=chemin/lidl.json
 */
fun main(args: Array<String>) {
    val out = File(args.getOrElse(0) { "lidl.json" })
    val lang = "fr-FR"
    // 2e argument facultatif : autre modèle (ex. « MC3.0 » = Monsieur Cuisine Smart) ; 3e : fichier d'ids à exclure (déjà exportés)
    val device = args.getOrElse(1) { McOnline.DEVICE }
    val skip: Set<String> = args.getOrNull(2)?.let { f -> Regex(""""id"\s*:\s*"(web-\d+)"""").findAll(File(f).readText()).map { it.groupValues[1] }.toSet() } ?: emptySet()
    fun get(url: String): String {
        var last: Exception? = null
        repeat(3) { attempt ->
            try {
                val c = URL(url).openConnection() as HttpURLConnection
                c.connectTimeout = 15000; c.readTimeout = 30000
                McOnline.headers(lang).forEach { (k, v) -> c.setRequestProperty(k, v) }
                c.setRequestProperty("User-Agent", "toque-dev-export")
                if (c.responseCode != 200) throw RuntimeException("HTTP ${c.responseCode} pour $url")
                return c.inputStream.bufferedReader(Charsets.UTF_8).readText()
            } catch (e: Exception) { last = e; Thread.sleep(2000L * (attempt + 1)) }
        }
        throw last!!
    }
    val entries = ArrayList<McOnline.Entry>()
    var page = 1
    while (true) {
        val p = McOnline.parsePage(get(McOnline.listUrl(page).replace("=" + McOnline.DEVICE, "=" + device)))
        entries += p.entries
        println("Liste : page $page / ${p.totalPages} (${entries.size} recettes)")
        if (page >= p.totalPages || p.entries.isEmpty()) break
        page++; Thread.sleep(250)
    }
    val recipes = ArrayList<Recipe>()
    var failed = 0
    entries.removeAll { McOnline.toqueId(it.apiId) in skip }
    println("${entries.size} recettes à télécharger (${skip.size} déjà connues)")
    entries.forEachIndexed { i, e ->
        try {
            McOnline.parseRecipe(get(McOnline.recipeUrl(e.apiId)))?.let {
                recipes += it.copy(author = it.author.ifBlank { e.author }, rating = e.rating, ratingCount = e.ratingCount)
            }
        } catch (ex: Exception) { failed++; println("échec ${e.apiId} : ${ex.message}") }
        if ((i + 1) % 50 == 0) println("Recettes : ${i + 1} / ${entries.size}")
        Thread.sleep(250)
    }
    out.writeText(RecipeCodec.encodeFile(recipes), Charsets.UTF_8)
    println("OK : ${recipes.size} recettes écrites dans $out ($failed échecs)")
}
