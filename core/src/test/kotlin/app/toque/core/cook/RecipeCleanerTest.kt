package app.toque.core.cook

import app.toque.core.machine.Accessory
import app.toque.core.recipes.Ingredient
import app.toque.core.recipes.IngredientGroup
import app.toque.core.recipes.Recipe
import app.toque.core.recipes.RecipeCleaner
import app.toque.core.recipes.Step
import app.toque.core.recipes.StepMachine
import app.toque.core.recipes.StepProgram
import app.toque.core.recipes.Weigh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeCleanerTest {
    private fun m(sec: Int, speed: Int, tempC: Int = 0, reverse: Boolean = false, acc: Accessory = Accessory.BLADE) =
        StepMachine(StepProgram.MANUAL, seconds = sec, speed = speed, tempC = tempC, reverse = reverse, accessory = acc)

    private fun r(vararg steps: Step, title: String = "Recette", ing: List<Ingredient> = emptyList()) =
        Recipe(id = "x", title = title, steps = steps.toList(), ingredients = listOf(IngredientGroup("", ing)))

    private fun clean(vararg steps: Step) = RecipeCleaner.clean(r(*steps)).steps

    @Test fun modeStepsGetTheirSettingOrGo() {
        val s = clean(Step("Mode"), Step("Mode", m(120, 1, 100)), Step("Étape", weigh = Weigh("sucre", 50)))
        assertEquals(listOf("2 min · 100 °C · vitesse 1", "Peser"), s.map { it.text })
    }

    @Test fun weighingsOverTheBowlLimitAreDropped() {
        val s = clean(Step("Couper 2,5 kg de viande", weigh = Weigh("viande", 2500)))
        assertNull(s[0].weigh)
        assertEquals("Couper 2,5 kg de viande", s[0].text)
    }

    @Test fun whiskAnnouncedOrMountedBecomesTheWhisk() {
        val s = clean(Step("Installer le fouet."), Step("Battre.", m(60, 3)), Step("Battre encore.", m(30, 4)),
            Step("Retirer le fouet."), Step("Mixer.", m(10, 3)))
        assertEquals(listOf(null, Accessory.WHISK, Accessory.WHISK, null, Accessory.BLADE), s.map { it.machine?.accessory })
        // vitesse > 4 : forcément la lame, même « avec le fouet »
        assertEquals(Accessory.BLADE, clean(Step("Mixer avec le fouet.", m(10, 6)))[0].machine!!.accessory)
        // « batteur » : nom Lidl du fouet
        assertEquals(Accessory.WHISK, clean(Step("Mettre en place le batteur."), Step("Fouetter.", m(60, 4)))[1].machine!!.accessory)
    }

    @Test fun compositeDurationsAndReverse() {
        val s = clean(Step("2 minutes 30 secondes/vitesse 4", m(30, 4)), Step("programme Sens inverse/10 secondes/vitesse 2", m(10, 2)))
        assertEquals(150, s[0].machine!!.seconds)
        assertTrue(s[1].machine!!.reverse)
    }

    @Test fun truncatedWeighLabelTakesTheIngredientName() {
        val s = clean(Step("Mettre 50 g de cacahuètes salées dans le bol mixeur.", weigh = Weigh("Mettre 50 g de cacahuètes salées dans le", 50)))
        assertEquals("cacahuètes salées", s[0].weigh!!.label)
    }

    @Test fun quantitiesInNamesAndFractions() {
        val c = RecipeCleaner.clean(r(Step("Mixer.", m(10, 4)), ing = listOf(
            Ingredient("", "", "250 g de beurre mou"), Ingredient("1 000", "g", "farine"), Ingredient("½", "", "citron"),
            Ingredient("1 ½", "", "oignon"), Ingredient("1 1/2", "c. à s.", "huile"),
        )))
        val i = c.allIngredients
        assertEquals(Triple("250", "g", "beurre mou"), Triple(i[0].qty, i[0].unit, i[0].name))
        assertEquals(listOf("250", "1000", "0.5", "1.5", "1.5"), i.map { it.qty })
    }

    @Test fun turboWrittenWithoutSettingBecomesPulses() {
        val s = clean(Step("Appuyer 5 secondes sur la touche Turbo."))
        assertEquals(StepProgram.TURBO, s[0].machine!!.program)
        assertEquals(5, s[0].machine!!.pulses)
        assertNull(clean(Step("Appuyer 30 secondes sur la touche Turbo."))[0].machine)
    }

    @Test fun duplicatesAreRemoved() {
        val s = clean(Step("Racler."), Step("Racler.", m(10, 3)), Step("Peser", weigh = Weigh("a", 10)), Step("Peser", weigh = Weigh("a", 10)),
            Step("Mixer.", m(5, 4)), Step("Mixer.", weigh = Weigh("b", 20)), Step("Remixer.", m(5, 4)), Step("Remixer.", m(5, 4)))
        assertEquals(listOf("Racler.", "Peser", "Mixer.", "Peser 20 g", "Remixer.", "Remixer."), s.map { it.text })
        assertTrue(s[0].machine != null)
    }

    @Test fun titleAndSpaces() {
        val c = RecipeCleaner.clean(r(Step("  Mixer \n  2 secondes  ", m(2, 4)), title = "MONSIEUR CUISINE ÉDITION PLUS  Confiture  de fraises"))
        assertEquals("Confiture de fraises", c.title)
        assertEquals("Mixer 2 secondes", c.steps[0].text)
    }

    @Test fun safeFollowsTheConnectLimits() {
        assertTrue(RecipeCleaner.safe(r(Step("a", m(60, 3, 100)))))
        assertFalse(RecipeCleaner.safe(r(Step("a", m(60, 4, 100)))))            // chauffe : vitesse 3 max
        assertFalse(RecipeCleaner.safe(r(Step("a", m(60, 4, reverse = true))))) // sens inverse : vitesse 3 max
        assertFalse(RecipeCleaner.safe(r(Step("a", m(60, 5, acc = Accessory.WHISK)))))
        assertFalse(RecipeCleaner.safe(r(Step("a", m(16 * 60, 7)))))            // > 6 : 15 min max
        assertFalse(RecipeCleaner.safe(r(Step("a", m(60, 2, 42)))))             // 42 °C : absent de la machine
        assertFalse(RecipeCleaner.safe(r(Step("a", StepMachine(StepProgram.KNEAD, seconds = 180)))))
        val turbo = Step("Turbo", StepMachine(StepProgram.TURBO, pulses = 3))
        assertFalse(RecipeCleaner.safe(r(Step("Cuire", m(300, 1, 100)), turbo)))   // Turbo sur contenu chaud
        assertTrue(RecipeCleaner.safe(r(Step("Cuire", m(300, 1, 100)), Step("Vider le bol et le rincer à l'eau froide."), turbo)))
    }

    @Test fun exclusionFilterAndDuplicates() {
        val ok = r(Step("Mixer.", m(10, 4)), title = "Velouté")
        assertTrue(RecipeCleaner.keep(ok))
        assertFalse(RecipeCleaner.keep(ok.copy(title = "*Rinçage")))
        assertFalse(RecipeCleaner.keep(ok.copy(title = "Rinçage du bol")))
        assertFalse(RecipeCleaner.keep(r(Step("Servir."))))
        assertFalse(RecipeCleaner.keep(r(Step("Mixer.", m(10, 4)), Step("Programme Saisir non pris en charge"))))
        assertFalse(RecipeCleaner.keep(r(Step("Mixer.", m(10, 4)), Step("Cuire avec le programme Cuisson vapeur."))))
        assertFalse(RecipeCleaner.keep(r(Step("Cuire le temps indiqué sur le paquet + 5 min.", m(300, 1, 100)))))
        val all = RecipeCleaner.prepareAll(listOf(
            ok.copy(id = "perso-1", title = "Sauce tomate"),
            ok.copy(id = "web-2", title = "Sauce tomate maison", image = "x.jpg"),
            ok.copy(id = "perso-1", title = "Autre"),
            ok.copy(id = "web-3", title = "*Rinçage"),
        ))
        assertEquals(listOf("web-2"), all.map { it.id })   // même plat : la version Lidl (« web-… ») avec photo
    }

    @Test fun bowlLimitWithScale() {
        val big = r(Step("Mixer.", m(10, 4)), ing = listOf(Ingredient("800", "g", "farine"), Ingredient("0,5", "l", "lait"), Ingredient("2", "", "oeufs")))
        assertEquals(1300.0, BowlLoad.grams(big), 0.01)
        assertNull(BowlLoad.check(big, 1.0))
        assertNull(BowlLoad.check(big, 1.5))
        assertEquals("Trop pour le bol : environ 2,6 kg d'ingrédients (2,2 kg maximum). Fais-le en deux fois.", BowlLoad.check(big, 2.0))
        assertEquals(4.0, BowlLoad.factor(9), 0.0)
        assertEquals(1.0, BowlLoad.factor("abc"), 0.0)
        val s = BowlLoad.scaled(r(Step("Peser", weigh = Weigh("farine", 300))), 1.5)
        assertEquals("Recette (×1,5)", s.title)
        assertEquals(450, s.steps[0].weigh!!.grams)
    }
}
