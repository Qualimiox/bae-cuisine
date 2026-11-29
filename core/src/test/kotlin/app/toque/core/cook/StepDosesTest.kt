package app.toque.core.cook

import app.toque.core.recipes.Ingredient
import app.toque.core.recipes.IngredientGroup
import app.toque.core.recipes.Recipe
import app.toque.core.recipes.Step
import org.junit.Assert.assertEquals
import org.junit.Test

class StepDosesTest {
    private fun recipe(ings: List<Ingredient>, vararg steps: String) = Recipe(id = "x", title = "x", ingredients = listOf(IngredientGroup("", ings)), steps = steps.map { Step(it) })
    private fun doses(r: Recipe, i: Int, scale: Double = 1.0) = StepDoses.of(r, i, scale).map { it.text }

    private val massaman = recipe(
        listOf(Ingredient("1", "", "oignon"), Ingredient("15", "g", "huile"), Ingredient("3", "c. à soupe", "pâte de curry massaman"), Ingredient("600", "g", "hauts de cuisse de poulet, en morceaux"),
            Ingredient("400", "ml", "lait de coco"), Ingredient("150", "ml", "eau"), Ingredient("400", "g", "pommes de terre", "en cubes"), Ingredient("50", "g", "cacahuètes"),
            Ingredient("2", "c. à soupe", "sauce poisson"), Ingredient("1", "c. à soupe", "pâte de tamarin"), Ingredient("", "", "sel")),
        "Mettre l'oignon dans le bol, hacher.", "Ajouter l'huile et la pâte de curry, faire revenir.", "Ajouter le poulet, le lait de coco et l'eau.", "Ajouter les pommes de terre et les cacahuètes, cuire.",
        "Incorporer la sauce poisson et la pâte de tamarin, saler.",
    )

    @Test fun eachStepTellsTheDose() {
        assertEquals(listOf("1 oignon"), doses(massaman, 0))
        assertEquals(listOf("15 g huile", "3 c. à soupe pâte de curry massaman"), doses(massaman, 1))
        assertEquals(listOf("600 g hauts de cuisse de poulet", "400 ml lait de coco", "150 ml eau"), doses(massaman, 2))
        assertEquals(listOf("400 g pommes de terre", "50 g cacahuètes"), doses(massaman, 3))
        assertEquals(listOf("2 c. à soupe sauce poisson", "1 c. à soupe pâte de tamarin"), doses(massaman, 4))
    }

    @Test fun alreadyStatedIsNotRepeated() {
        val r = recipe(listOf(Ingredient("150", "g", "sucre"), Ingredient("300", "g", "eau-de-vie")), "Ajouter 100 g de sucre.", "Ajouter 50 g de sucre.", "Ajouter l'eau-de-vie.")
        assertEquals(emptyList<String>(), doses(r, 0))
        assertEquals(emptyList<String>(), doses(r, 1))
        assertEquals(listOf("300 g eau-de-vie"), doses(r, 2))
    }

    @Test fun usedTwiceSaysInTotal() {
        val r = recipe(listOf(Ingredient("100", "g", "beurre")), "Mettre une partie du beurre.", "Mélanger le tout.", "Ajouter le reste du beurre.")
        assertEquals(listOf("100 g beurre (en tout)"), doses(r, 0))
        assertEquals(listOf("100 g beurre (en tout)"), doses(r, 2))
    }

    @Test fun onlyWhenAdding() {
        val r = recipe(listOf(Ingredient("500", "g", "carottes")), "Mettre les carottes dans le bol.", "Mixer les carottes finement.")
        assertEquals(listOf("500 g carottes"), doses(r, 0))
        assertEquals(emptyList<String>(), doses(r, 1))
    }

    @Test fun allOthersAndScale() {
        val r = recipe(listOf(Ingredient("200", "g", "farine"), Ingredient("2", "", "œufs"), Ingredient("1", "pincée", "sel")), "Mettre la farine.", "Ajouter tous les autres ingrédients.")
        assertEquals(listOf("2 œufs", "1 pincée sel"), doses(r, 1))
        assertEquals(listOf("300 g farine"), doses(r, 0, 1.5))
        assertEquals(listOf("200 g farine", "2 œufs", "1 pincée sel"), doses(recipe(r.allIngredients, "Mettre tous les ingrédients dans le bol."), 0))
    }
}
