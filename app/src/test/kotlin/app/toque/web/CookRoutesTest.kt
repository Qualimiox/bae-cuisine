package app.toque.web

import app.toque.core.cook.CookDriver
import app.toque.core.cook.CookEngine
import app.toque.core.json.Json
import app.toque.core.json.obj
import app.toque.core.machine.Accessory
import app.toque.core.machine.JobSpec
import app.toque.core.machine.LinkState
import app.toque.core.machine.Snapshot
import app.toque.core.machine.Verdict
import app.toque.core.recipes.Ingredient
import app.toque.core.recipes.IngredientGroup
import app.toque.core.recipes.Recipe
import app.toque.core.recipes.Step
import app.toque.core.recipes.StepMachine
import app.toque.core.recipes.StepProgram
import app.toque.core.recipes.Weigh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Routes de commande branchées sur le vrai WebService + CookEngine (machine remplacée par un faux pilote). */
class CookRoutesTest {
    private var snap = Snapshot(link = LinkState.READY, hasSample = true, bowlDetected = true, weightG = 0, actualTempC = 23)
    private val ops = ArrayList<String>()
    private var verdict: Verdict = Verdict.OK
    private val driver = object : CookDriver {
        override fun start(spec: JobSpec, done: (Verdict) -> Unit) { ops += "start ${spec.kind} ${spec.totalMs}"; done(verdict) }
        override fun stop() { ops += "stop" }
        override fun turboDown(accessory: Accessory, done: (Verdict) -> Unit) { ops += "turbo"; done(verdict) }
        override fun turboUp() { ops += "up" }
    }
    private val engine = CookEngine(driver)
    private val recipes = HashMap<String, Recipe>()
    private val favs = HashSet<String>()
    private var tares = 0
    private val dir: File = Files.createTempDirectory("toque-web").toFile()
    private val store = RecipeStoreFake()

    inner class RecipeStoreFake : RecipeStore {
        override fun get(id: String) = recipes[id]
        override fun setFavorite(id: String, on: Boolean) { if (on) favs += id else favs -= id }
        override fun saveUser(r: Recipe) { recipes[r.id] = r }
        override fun deleteUser(id: String) { recipes -= id }
    }

    private val service = WebService(engine, store, UserStore(File(dir, "web.json")), { snap }, { tares++ })
    private val backend = object : WebBackend {
        override val journal = FakeJournal()
        override fun info() = mapOf("name" to "Toque")
        override fun recipeList(): WebBackend.CachedJson? = null
        override fun recipeDetail(id: String): Map<String, Any?>? = null
        override fun image(id: String, large: Boolean): WebBackend.Image? = null
        override fun asset(rel: String): ByteArray? = null
        override fun state() = StateJson.state(snap, engine.view(), service.store.rev)
        override fun command(path: String, body: Map<String, Any?>) = service.command(path, body)
        override fun describe(path: String, body: Map<String, Any?>) = service.describe(path, body)
        override fun settings(authed: Boolean) = service.store.settingsJson(authed)
        override fun week() = service.store.weekJson()
        override fun notes() = service.store.notesJson()
        override fun history() = service.store.historyJson()
        override fun reminders() = service.store.remindersJson()
    }
    private val limiter = RateLimiter()
    private val pairing = Pairing(limiter)
    private val router = ApiRouter(backend, pairing, limiter, EventHub())

    init {
        engine.tick(0, snap)
        recipes["soupe"] = Recipe(id = "soupe", title = "Soupe",
            ingredients = listOf(IngredientGroup("", listOf(Ingredient("800", "g", "carottes"), Ingredient("0,5", "l", "eau")))),
            steps = listOf(Step("Mettre 800 g de carottes.", weigh = Weigh("carottes", 800)), Step("Cuire.", StepMachine(StepProgram.MANUAL, 600, 1, 100)), Step("Servir.")))
    }

    private fun post(path: String, body: String, token: String? = null): Response {
        val h = hashMapOf("host" to "192.168.1.20:8080", "content-type" to "application/json")
        if (token != null) h["authorization"] = "Bearer $token"
        return router.handle(Request("POST", path, emptyMap(), h, body.toByteArray(), "10.0.0.7"))
    }
    private fun get(path: String, token: String? = null): Response {
        val h = hashMapOf("host" to "192.168.1.20:8080")
        if (token != null) h["authorization"] = "Bearer $token"
        return router.handle(Request("GET", path, emptyMap(), h, ByteArray(0), "10.0.0.7"))
    }
    private fun json(r: Response) = Json.parse(String(r.body, Charsets.UTF_8)).obj()
    private fun token() = json(post("/api/pair", "{\"code\":\"${pairing.code}\",\"device\":\"test\"}"))["token"] as String

    @Test fun warmIsFixedAndGuarded() {
        val t = token()
        assertEquals(401, post("/api/warm", "{\"minutes\":20}").status)
        assertEquals(400, post("/api/warm", "{\"minutes\":90}", t).status)          // 60 min au plus
        assertEquals(400, post("/api/warm", "{\"minutes\":2}", t).status)
        assertEquals(409, post("/api/warm", "{\"minutes\":20}", t).status)         // bol vide : pas de chauffe à vide
        snap = snap.copy(weightG = 600, lidOpen = true); engine.tick(0, snap)
        assertEquals(409, post("/api/warm", "{\"minutes\":20}", t).status)         // couvercle ouvert
        snap = snap.copy(lidOpen = false, bowlDetected = false); engine.tick(0, snap)
        assertEquals(409, post("/api/warm", "{\"minutes\":20,\"tempC\":130,\"speed\":10}", t).status)   // pas de bol
        snap = snap.copy(bowlDetected = true); engine.tick(0, snap)
        // le téléphone ne choisit ni la température ni la vitesse : 60 °C, vitesse 1, sens inverse
        assertEquals(200, post("/api/warm", "{\"minutes\":20,\"tempC\":130,\"speed\":10}", t).status)
        val run = json(get("/api/state"))["run"].obj()
        assertEquals("Maintien au chaud · 60 °C", run["title"])
    }

    @Test fun remindersAndHistory() {
        val t = token()
        val now = System.currentTimeMillis()
        assertEquals(400, post("/api/reminders", "{\"at\":${now + 2 * 86_400_000L},\"title\":\"trop loin\"}", t).status)
        assertEquals(400, post("/api/reminders", "{\"at\":${now - 1000},\"title\":\"passé\"}", t).status)          // flot de notifications : pas de rappel dans le passé
        assertEquals(400, post("/api/reminders", "{\"reminders\":[1,2]}", t).status)
        assertEquals(200, post("/api/reminders", "{\"reminders\":[{\"at\":${now + 40_000},\"title\":\"Commence\",\"group\":\"g1\",\"recipeId\":\"soupe\"},{\"at\":${now + 3_600_000},\"title\":\"Plus tard\",\"group\":\"g1\"}]}", t).status)
        assertEquals(401, get("/api/reminders").status)
        assertEquals(2, (json(get("/api/reminders", t))["reminders"] as List<*>).size)
        assertEquals("soupe", service.store.nextReminder(now)?.third)
        assertEquals(listOf("Commence"), service.store.dueReminders(now + 60_000).map { it.first })
        assertTrue(service.store.dueReminders(now + 61_000).isEmpty())              // une seule fois
        assertEquals(200, post("/api/reminders/delete", "{\"group\":\"g1\"}", t).status)
        // le rappel déjà envoyé reste compté (6 h) : supprimer puis recréer ne permet pas d'inonder le téléphone
        assertEquals(1, (json(get("/api/reminders", t))["reminders"] as List<*>).size)
        // historique : une ligne par cuisson, avec la température maximale et l'issue
        service.store.trackHistory(mapOf("recipeId" to "soupe", "title" to "Soupe", "startedAt" to 1L, "steps" to 3, "phase" to "cooking"), 40)
        service.store.trackHistory(mapOf("recipeId" to "soupe", "title" to "Soupe", "startedAt" to 1L, "steps" to 3, "phase" to "cooking"), 98)
        service.store.trackHistory(mapOf("recipeId" to "soupe", "title" to "Soupe", "startedAt" to 1L, "steps" to 3, "phase" to "done"), 90)
        service.store.trackHistory(null, 30)
        val h = (json(get("/api/history", t))["history"] as List<*>).map { it.obj() }
        assertEquals(1, h.size)
        assertEquals(98L, h[0]["maxC"]); assertEquals("terminée", h[0]["outcome"])
        assertEquals(1, (UserStore(File(dir, "web.json")).historyJson()["history"] as List<*>).size)   // gardé sur le disque
    }

    @Test fun commandsNeedPairing() {
        for (p in listOf("/api/cook", "/api/control", "/api/manual", "/api/tare", "/api/favorite", "/api/week", "/api/notes", "/api/settings", "/api/recipes")) {
            assertEquals(p, 401, post(p, "{\"id\":\"soupe\",\"action\":\"stop\",\"program\":\"manuel\",\"seconds\":5,\"speed\":2}").status)
        }
        assertTrue(ops.isEmpty())
        assertNull(engine.view())
        assertEquals(0, tares)
    }

    @Test fun cookStartsTheEngineAndStateCarriesTheRun() {
        val t = token()
        assertEquals(404, post("/api/cook", "{\"id\":\"rien\"}", t).status)
        assertEquals(200, post("/api/cook", "{\"id\":\"soupe\"}", t).status)
        val run = json(get("/api/state"))["run"].obj()
        assertEquals("soupe", run["recipeId"]); assertEquals("add", run["phase"]); assertEquals("téléphone", run["from"])
        assertEquals(false, json(get("/api/state"))["machine"].obj()["ready"])
        val again = post("/api/cook", "{\"id\":\"soupe\"}", t)
        assertEquals(409, again.status)
        assertEquals("Une cuisson est déjà en cours.", json(again)["error"])
        assertEquals(409, post("/api/control", "{\"action\":\"danse\"}", t).status)
        assertEquals(200, post("/api/control", "{\"action\":\"stop\"}", t).status)
        assertEquals("stopped", json(get("/api/state"))["run"].obj()["phase"])
        assertEquals(200, post("/api/control", "{\"action\":\"clear\"}", t).status)
        assertNull(json(get("/api/state"))["run"])
        val lines = backend.journal.lines.map { "${it.level} ${it.tag} ${it.msg}" }
        assertTrue(lines.toString(), lines.any { it == "I commande lancer « Soupe »" })
        assertTrue(lines.toString(), lines.any { it.startsWith("A refus lancer « Soupe » → Une cuisson est déjà en cours.") })
        assertTrue(lines.toString(), lines.any { it.startsWith("A refus commande « danse » → Action inconnue.") })
    }

    @Test fun bowlLimitWithScaleIs409() {
        val t = token()
        val r = post("/api/cook", "{\"id\":\"soupe\",\"scale\":2}", t)
        assertEquals(409, r.status)
        assertTrue(json(r)["error"].toString().startsWith("Trop pour le bol : environ 2,6 kg"))
        assertNull(engine.view())
        assertEquals(200, post("/api/cook", "{\"id\":\"soupe\",\"scale\":1.5}", t).status)
        val run = json(get("/api/state"))["run"].obj()
        assertEquals("Soupe (×1,5)", run["title"])
        assertEquals(1200L, run["add"].obj()["grams"])
    }

    @Test fun manualIsValidatedThenRunsThroughTheEngine() {
        val t = token()
        assertEquals("Vitesse de 1 à 10.", json(post("/api/manual", "{\"program\":\"manuel\",\"seconds\":10,\"speed\":11}", t))["error"])
        assertEquals("Durée manquante.", json(post("/api/manual", "{\"program\":\"manuel\",\"speed\":2}", t))["error"])
        assertEquals("Température non proposée par le robot.", json(post("/api/manual", "{\"program\":\"manuel\",\"seconds\":10,\"speed\":2,\"tempC\":42}", t))["error"])
        assertEquals("Turbo : de 1 à 10 impulsions.", json(post("/api/manual", "{\"program\":\"turbo\",\"pulses\":12}", t))["error"])
        assertEquals("Pas de Turbo avec le fouet.", json(post("/api/manual", "{\"program\":\"turbo\",\"pulses\":2,\"accessory\":\"whisk\"}", t))["error"])
        assertEquals("Vitesse de 1 à 10.", json(post("/api/manual", "{\"program\":\"manuel\",\"seconds\":10,\"speed\":[5]}", t))["error"])
        // limites croisées (Safety) : vitesse 3 maximum en chauffe
        val hot = post("/api/manual", "{\"program\":\"manuel\",\"seconds\":10,\"speed\":5,\"tempC\":100}", t)
        assertEquals(400, hot.status)
        snap = snap.copy(lidOpen = true); engine.tick(100, snap)
        assertEquals(409, post("/api/manual", "{\"program\":\"manuel\",\"seconds\":10,\"speed\":2}", t).status)
        snap = snap.copy(lidOpen = false, actualTempC = 75); engine.tick(200, snap)
        assertTrue(json(post("/api/manual", "{\"program\":\"turbo\",\"pulses\":2}", t))["error"].toString().startsWith("Turbo refusé"))
        // chaud + vitesse 5 sans accord : refus du moteur de cuisson ; avec accord : lancé
        assertEquals("Autorise le mixage chaud pour lancer cette recette.", json(post("/api/manual", "{\"program\":\"manuel\",\"seconds\":10,\"speed\":5}", t))["error"])
        assertEquals(200, post("/api/manual", "{\"program\":\"manuel\",\"seconds\":10,\"speed\":5,\"hotBlendOk\":true,\"label\":\"Mixer\"}", t).status)
        var now = 200L
        repeat(60) { now += 100; engine.tick(now, snap) }
        assertEquals("cooking", engine.phase)
        assertEquals(listOf("start MANUAL 10000"), ops)
        assertTrue(backend.journal.lines.any { it.msg.startsWith("mode manuel « Mixer » : manuel, 10 s, vitesse 5") })
    }

    @Test fun safetyRefusalIsReportedInTheRun() {
        val t = token()
        verdict = Verdict.refuse("lid", "Fermez et verrouillez le couvercle")
        assertEquals(200, post("/api/manual", "{\"program\":\"manuel\",\"seconds\":10,\"speed\":2}", t).status)
        var now = 0L
        repeat(60) { now += 100; engine.tick(now, snap) }
        val run = json(get("/api/state"))["run"].obj()
        assertEquals("paused", run["phase"])
        assertEquals("Refusé par la sécurité du robot : Fermez et verrouillez le couvercle.", run["message"])
    }

    @Test fun tareAndSharedData() {
        val t = token()
        assertEquals(200, post("/api/tare", "{}", t).status)
        assertEquals(1, tares)
        assertEquals(404, post("/api/favorite", "{\"id\":\"rien\",\"on\":true}", t).status)
        assertEquals(200, post("/api/favorite", "{\"id\":\"soupe\",\"on\":true}", t).status)
        assertTrue("soupe" in favs)
        assertEquals(200, post("/api/notes", "{\"id\":\"soupe\",\"rating\":9,\"note\":\"Bon\"}", t).status)
        assertEquals(401, get("/api/notes").status)                                 // notes personnelles : jeton exigé
        assertEquals(5L, json(get("/api/notes", t))["notes"].obj()["soupe"].obj()["rating"])
        val s = json(post("/api/settings", "{\"settings\":{\"nutrition\":{\"kcal\":99999},\"kid\":true}}", t))["settings"].obj()
        assertEquals(5000L, s["nutrition"].obj()["kcal"]); assertEquals(true, s["kid"])
        assertEquals("", json(get("/api/settings"))["settings"].obj()["ntfy"].obj()["topic"])
        assertTrue((json(get("/api/settings", t))["settings"].obj()["ntfy"].obj()["topic"] as String).startsWith("bae-"))
        assertEquals(409, post("/api/ntfy-test", "{}", t).status)
        assertEquals(200, post("/api/week", "{\"week\":{\"n\":9,\"ids\":[\"soupe\",\"rien\"],\"extra\":\"pas un tableau\"}}", t).status)
        val w = json(get("/api/week"))["week"].obj()
        assertEquals(7L, w["n"]); assertEquals(listOf("soupe"), w["ids"]); assertEquals(emptyList<Any>(), w["extra"])
        // recette créée : mêmes limites que les autres
        val bad = post("/api/recipes", "{\"recipe\":{\"title\":\"Trop vite\",\"steps\":[{\"text\":\"Cuire\",\"machine\":{\"program\":\"manuel\",\"seconds\":60,\"speed\":6,\"tempC\":100}}]}}", t)
        assertEquals(400, bad.status)
        val ok = json(post("/api/recipes", "{\"recipe\":{\"title\":\"Purée\",\"steps\":[{\"text\":\"Mixer\",\"machine\":{\"program\":\"manuel\",\"seconds\":20,\"speed\":5}}]}}", t))
        val id = ok["id"] as String
        assertTrue(id.startsWith("user-"))
        assertNotNull(recipes[id])
        assertEquals(400, post("/api/recipes/delete", "{\"id\":\"soupe\"}", t).status)
        assertEquals(200, post("/api/recipes/delete", "{\"id\":\"$id\"}", t).status)
        assertNull(recipes[id])
        // persistance : relu au redémarrage
        val again = UserStore(File(dir, "web.json"))
        assertEquals("Bon", again.notesJson()["notes"].obj()["soupe"].obj()["note"])
        assertTrue(again.rev > 1)
    }
}
