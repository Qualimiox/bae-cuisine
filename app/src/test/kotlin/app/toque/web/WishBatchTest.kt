package app.toque.web

import app.toque.core.json.Json
import app.toque.core.json.list
import app.toque.core.json.obj
import app.toque.core.recipes.RecipeCodec
import app.toque.core.recipes.RecipeSource
import app.toque.core.recipes.SearchIndex
import app.toque.recipes.Batch
import app.toque.recipes.Wish
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** « J'ai envie de » et batch cooking : mêmes réponses que guide.js et batch.js (envie-attendue.json). */
class WishBatchTest {
    private fun asset(p: String): File = listOf(File("src/main/assets/$p"), File("app/src/main/assets/$p")).first { it.isFile }
    private val data = Json.parse(javaClass.classLoader!!.getResource("envie-attendue.json")!!.readText()).obj()

    private fun n(v: Any?) = (v as? Number)?.toInt() ?: 0

    @Test fun sameIdeasAsThePhone() {
        val entries = data["entries"].list().map { x ->
            val e = x.obj()
            SearchIndex.Entry(e["id"].toString(), e["title"].toString(), "", e["tags"].list().map { it.toString() }, false, RecipeSource.IMPORTED, n(e["minutes"]),
                e["image"].toString(), 1, e["title"].toString(), 0.0, 0, e["theme"].toString(), e["cuisine"].toString(), e["plat"].toString(), n(e["stops"]),
                e["kw"].toString(), 0, n(e["difficulty"]), 0)
        }
        val wish = Wish(asset("robot/envie.json").readText())
        for (x in data["queries"].list()) {
            val q = x.obj()
            val r = wish.search(entries, q["q"].toString())
            val name = q["q"].toString()
            assertEquals(name, q["understood"], r.parsed.understood)
            assertEquals(name, q["ings"], r.parsed.ings.map { it.word })
            assertEquals("$name : tout", q["full"].list().toSet(), r.list.filter { it.full }.map { it.entry.id }.toSet())
            assertEquals("$name : partie", q["part"].list().toSet(), r.list.filter { !it.full }.map { it.entry.id }.toSet())
        }
        assertTrue(data["queries"].list().size >= 15)
    }

    @Test fun samePotsAsThePhone() {
        val pots = app.toque.recipes.Pots(asset("robot/petits-pots.json").readText())
        val lines = Json.parse(javaClass.classLoader!!.getResource("petits-pots-attendus.json")!!.readText()).list()
        var some = 0
        for (x in lines) {
            val l = x.obj()
            val i = app.toque.core.recipes.Ingredient(l["qty"].toString(), l["unit"].toString(), l["name"].toString())
            val out = pots.alternatives(i).map { it.pot.name + " : " + it.text }
            assertEquals("${i.qty} ${i.unit} ${i.name}", l["out"], out)
            if (out.isNotEmpty()) some++
        }
        assertTrue("trop peu ($some)", some > 100)
        assertEquals("≈ ½ c. à café d'ail en poudre", pots.alternatives(app.toque.core.recipes.Ingredient("2", "gousses", "ail"), listOf("Ail en poudre")).single().text)
    }

    @Test fun sameBatchAsThePhone() {
        val expected = data["batch"].obj()
        var seen = 0
        for (f in listOf("toque-recettes-perso.json", "toque-recettes-monde.json"))
            for (r in RecipeCodec.decodeFile(asset("recettes/$f").readText(), RecipeSource.IMPORTED).first) {
                val e = expected[r.id]?.obj() ?: continue
                seen++
                val p = Batch.profile(r, e["theme"].toString(), e["plat"].toString(), 0)
                assertEquals("${r.id} groupe", n(e["group"]), p.group)
                assertEquals("${r.id} robot", n(e["robotMin"]), p.robotMin)
                assertEquals("${r.id} garde", "${n(e["fridge"])}/${n(e["freezer"])}", "${p.keep.fridge}/${p.keep.freezer}")
                assertEquals("${r.id} profil", e["flags"].toString(), listOf(p.sweet, p.hot, p.dry, p.fish, p.meat, p.odor, p.coldStart).joinToString("") { if (it) "1" else "0" })
            }
        assertTrue("trop peu ($seen)", seen > 150)
    }
}
