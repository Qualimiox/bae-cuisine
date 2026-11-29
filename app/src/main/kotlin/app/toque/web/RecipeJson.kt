package app.toque.web

import app.toque.core.recipes.Recipe
import app.toque.core.recipes.RecipeCodec
import app.toque.core.cook.Norm
import app.toque.core.cook.StepAnalysis
import java.util.Locale

/**
 * Recettes au format de l'API du téléphone (même forme que summary()/detail() de tools/web-dev/autonomie.js) :
 * classement thème › cuisine › plat et type d'arrêt de chaque étape (add, hand, auto, end).
 */
object RecipeJson {
    fun norm(s: String?): String = Norm.of(s)

    fun minutesIn(text: String): Int = StepAnalysis.minutesIn(text)

    class Analysis(val steps: List<Map<String, Any?>>, val hotBlend: Boolean, val stops: Int)

    /** Étapes au format JSON + type d'arrêt (analyse dans core : [StepAnalysis], la même que le moteur de cuisson). */
    fun analyze(r: Recipe): Analysis {
        val plan = StepAnalysis.plan(r)
        val encoded = RecipeCodec.toMap(r)["steps"] as List<*>
        val out = plan.steps.mapIndexed { i, s ->
            @Suppress("UNCHECKED_CAST")
            LinkedHashMap(encoded[i] as Map<String, Any?>).apply {
                put("stop", s.stop); put("hot", s.hot); put("timerMinutes", s.timerMinutes)
            }
        }
        return Analysis(out, plan.hotBlend, plan.stops)
    }

    // ------------------------------------------------------------ résumé et fiche
    fun summary(r: Recipe, favorite: Boolean, a: Analysis = analyze(r), c: RecipeClass.Result = RecipeClass.classify(r)): LinkedHashMap<String, Any?> {
        val names = r.allIngredients.map { it.name }
        // liste allégée (~30 % de moins) : pas de « keywords » (= les ingrédients, recalculés sur le téléphone),
        // « favorite » seulement s'il est vrai, pas de calories inconnues
        return linkedMapOf<String, Any?>(
            "id" to r.id, "title" to r.title, "theme" to c.theme, "cuisine" to c.cuisine, "plat" to c.plat,
            "minutes" to r.totalMinutes, "servings" to r.servings, "difficulty" to (if (r.difficulty > 0) r.difficulty else 1),
            "source" to r.source.name.lowercase(Locale.ROOT), "image" to r.image.isNotBlank(),
            "stops" to a.stops, "tags" to r.tags.filter { ':' !in it }, "ing" to names.take(30),
        ).apply { if (favorite) put("favorite", true) }
    }

    fun detail(r: Recipe, favorite: Boolean): Map<String, Any?> {
        val a = analyze(r)
        val enc = RecipeCodec.toMap(r)
        return summary(r, favorite, a).apply {
            put("totalMinutes", r.totalMinutes); put("prepMinutes", r.prepMinutes); put("notes", r.notes); put("author", r.author)
            put("ingredients", enc["ingredients"]); put("steps", a.steps); put("hotBlend", a.hotBlend)
            put("imageCredit", ""); put("nutrition", null)
        }
    }
}
