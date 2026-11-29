package app.toque.core

import app.toque.core.recipes.Cookomix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Recette inventée, au format des pages cookomix.com (schema.org dans un bloc ld+json). */
class CookomixTest {
    private val page = """
        <html><head>
        <script type="application/ld+json">{"@context":"https://schema.org","@graph":[
          {"@type":"WebPage","name":"Page"},
          {"@type":"Recipe","name":"Soupe de test au thermomix","recipeYield":"4","totalTime":"PT1H5M",
           "image":["https://www.cookomix.com/wp-content/uploads/soupe.jpg"],
           "recipeIngredient":["Carottes - 500 grammes","Eau - 75 centilitres","Oeufs - 2 ","Sel"],
           "recipeInstructions":[
             {"@type":"HowToStep","name":"Ajout d'ingrédient","text":"Mettre 500 grammes de carottes dans le bol du Thermomix."},
             {"@type":"HowToStep","name":"Ajout du couvercle","text":"Ajoutez le couvercle avec le gobelet doseur"},
             {"@type":"HowToStep","name":"Programmation","text":"Mixer 10 sec/vitesse 5."},
             {"@type":"HowToStep","name":"Cuisson","text":"Cuire 20 min/100&deg;C/vitesse 1."}
           ]}
        ]}</script></head><body></body></html>
    """.trimIndent()

    @Test fun readsTheRecipe() {
        val r = Cookomix.parse(page, "https://www.cookomix.com/recettes/soupe-test/")
        assertNotNull(r)
        r!!
        assertEquals("Soupe de test", r.title)
        assertEquals(4, r.servings)
        assertEquals(65, r.totalMinutes)
        assertEquals(listOf("500 g Carottes", "75 cl Eau", "2 Oeufs", "Sel"), r.ingredients)
        // l'étape « couvercle + gobelet » est propre au Thermomix : retirée
        assertEquals(listOf("Mettre 500 grammes de carottes dans le bol du robot.", "Mixer 10 sec/vitesse 5.", "Cuire 20 min/100°C/vitesse 1."), r.steps)
        assertEquals("https://www.cookomix.com/wp-content/uploads/soupe.jpg", r.image)
    }

    @Test fun onlyCookomixRecipePages() {
        assertEquals("https://www.cookomix.com/recettes/brownies-thermomix/", Cookomix.normalize("https://cookomix.com/recettes/brownies-thermomix?x=1"))
        assertNull(Cookomix.normalize("https://www.cookomix.com/recettes/categories/soupes/"))
        assertNull(Cookomix.normalize("http://www.cookomix.com/recettes/brownies/"))
        assertNull(Cookomix.normalize("https://evil.example/recettes/x/"))
        assertNull(Cookomix.normalize("https://www.cookomix.com.evil.example/recettes/x/"))
        assertNull(Cookomix.normalize("https://192.168.1.1/recettes/x/"))
    }

    @Test fun noRecipeNoImport() {
        assertNull(Cookomix.parse("<html><body>rien</body></html>", "x"))
    }

    @Test fun robotSettingsFromText() {
        val a = Cookomix.setting("Pulvériser 15 sec/vitesse 10.")!!
        assertEquals(app.toque.core.recipes.StepProgram.MANUAL, a.program); assertEquals(15, a.seconds); assertEquals(10, a.speed); assertEquals(0, a.tempC)
        val b = Cookomix.setting("Chauffer 5 min 30 sec/80°C/vitesse 1.")!!
        assertEquals(330, b.seconds); assertEquals(80, b.tempC); assertEquals(1, b.speed)
        // en chauffant : vitesse 3 au plus
        assertEquals(3, Cookomix.setting("Cuire 10 min/100°C/vitesse 5")!!.speed)
        assertNull(Cookomix.setting("Préchauffer le four à 180°C."))
        assertNull(Cookomix.setting("Verser dans un moule."))
        assertEquals(app.toque.core.recipes.StepProgram.STEAM, Cookomix.setting("Cuire 20 min/Varoma/vitesse 1")!!.program)
    }

    @Test fun durations() {
        assertEquals(80, Cookomix.minutes("PT1H20M"))
        assertEquals(15, Cookomix.minutes("PT15M"))
        assertEquals(0, Cookomix.minutes(""))
    }
}
