package app.toque.recipes

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Handler
import android.os.Looper
import app.toque.core.json.Json
import app.toque.core.recipes.Recipe
import app.toque.core.recipes.RecipeCleaner
import app.toque.core.recipes.RecipeCodec
import app.toque.core.recipes.RecipeSource
import app.toque.core.recipes.SearchIndex
import app.toque.web.RecipeClass
import app.toque.web.RecipeJson
import java.io.File
import java.util.concurrent.Executors

/**
 * Recettes Lidl copiées localement (SQLite), recettes Bae embarquées dans l'APK (assets/recettes/) et recettes
 * créées sur le téléphone (fichier JSON), + index de recherche en mémoire. Au chargement, tout passe par
 * [RecipeCleaner] (erreurs d'import corrigées, recettes hors limites du Connect écartées, doublons retirés).
 * L'appli fonctionne entièrement hors ligne ; seule la synchro passe par le réseau.
 */
class RecipeRepo(private val context: Context) {
    private val helper = object : SQLiteOpenHelper(context, "recettes.db", null, 5) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE recipes (id TEXT PRIMARY KEY, title TEXT NOT NULL, json TEXT NOT NULL, updated INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE favorites (id TEXT PRIMARY KEY)")
            prepared(db)
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 2) prepared(db) else if (oldVersion < 3) {
                // classement du téléphone, repris des résumés déjà calculés (rien à préparer à nouveau)
                for (col in listOf("theme TEXT NOT NULL DEFAULT ''", "cuisine TEXT NOT NULL DEFAULT ''", "plat TEXT NOT NULL DEFAULT ''", "stops INTEGER NOT NULL DEFAULT 0"))
                    db.execSQL("ALTER TABLE prepared ADD COLUMN $col")
                val rows = ArrayList<Pair<String, Map<*, *>>>()
                db.rawQuery("SELECT id, summary FROM prepared", null).use { c ->
                    while (c.moveToNext()) (Json.parse(c.getString(1)) as? Map<*, *>)?.let { rows += c.getString(0) to it }
                }
                for ((id, m) in rows) db.execSQL("UPDATE prepared SET theme = ?, cuisine = ?, plat = ?, stops = ? WHERE id = ?",
                    arrayOf<Any>(m["theme"]?.toString() ?: "", m["cuisine"]?.toString() ?: "", m["plat"]?.toString() ?: "", (m["stops"] as? Number)?.toInt() ?: 0, id))
            }
            // remplies à la prochaine préparation (PREPARE_VERSION a changé)
            if (oldVersion in 2..3) for (col in listOf("kw TEXT NOT NULL DEFAULT ''", "diets INTEGER NOT NULL DEFAULT 0", "difficulty INTEGER NOT NULL DEFAULT 1", "kcal INTEGER NOT NULL DEFAULT 0"))
                db.execSQL("ALTER TABLE prepared ADD COLUMN $col")
            if (oldVersion in 2..4) db.execSQL("ALTER TABLE prepared ADD COLUMN ings TEXT NOT NULL DEFAULT ''")
        }

        /** Catalogue nettoyé, prêt à chercher et à envoyer : calculé une fois, relu en quelques secondes au démarrage. */
        private fun prepared(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS prepared (ord INTEGER PRIMARY KEY, id TEXT NOT NULL UNIQUE, json TEXT NOT NULL, summary TEXT NOT NULL, " +
                "title TEXT NOT NULL, category TEXT NOT NULL, tags TEXT NOT NULL, source TEXT NOT NULL, minutes INTEGER NOT NULL, image TEXT NOT NULL, " +
                "machine INTEGER NOT NULL, norm TEXT NOT NULL, rating REAL NOT NULL, ratings INTEGER NOT NULL, terms TEXT NOT NULL, " +
                "theme TEXT NOT NULL DEFAULT '', cuisine TEXT NOT NULL DEFAULT '', plat TEXT NOT NULL DEFAULT '', stops INTEGER NOT NULL DEFAULT 0, " +
                "kw TEXT NOT NULL DEFAULT '', diets INTEGER NOT NULL DEFAULT 0, difficulty INTEGER NOT NULL DEFAULT 1, kcal INTEGER NOT NULL DEFAULT 0, ings TEXT NOT NULL DEFAULT '')")
            db.execSQL("CREATE TABLE IF NOT EXISTS meta (name TEXT PRIMARY KEY, value TEXT NOT NULL)")
        }
    }
    private val exec = Executors.newSingleThreadExecutor { r -> Thread(r, "toque-recettes").apply { priority = Thread.NORM_PRIORITY - 1 } }
    private val main = Handler(Looper.getMainLooper())
    private val listeners = ArrayList<() -> Unit>()

    @Volatile var index: SearchIndex = SearchIndex(emptyList())
        private set
    @Volatile var loaded = false
        private set
    private val favorites = HashSet<String>()
    /** Recettes créées sur le téléphone, gardées en mémoire. */
    @Volatile private var memory: Map<String, Recipe> = emptyMap()
    /** Identifiants proposés (après nettoyage et dédoublonnage) ; null avant le premier chargement. */
    @Volatile private var visible: Set<String>? = null
    private val userFile: File get() = File(context.filesDir, "recettes-creees.json")
    private val userLock = Any()
    private var userRecipes: List<Recipe>? = null

    /** Régimes et saisons (mêmes règles que le téléphone). */
    val regimes: Regimes by lazy { Regimes(context.assets.open("robot/regimes.json").use { it.readBytes().toString(Charsets.UTF_8) }) }

    private val nutritionTable: Map<String, IntArray> by lazy {
        try {
            (Json.parse(context.assets.open("robot/nutrition.json").use { it.readBytes().toString(Charsets.UTF_8) }) as Map<*, *>).entries
                .associate { (k, v) -> k.toString() to (v as List<*>).map { (it as Number).toInt() }.toIntArray() }
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    /** Par portion : calories, glucides, lipides, protéines (données Lidl) ; null si inconnu. */
    fun nutrition(id: String): IntArray? = nutritionTable[id]

    // ------------------------------------------------------------------ profil : régime, allergies, mode enfant

    @Volatile private var profileRule: ((SearchIndex.Entry) -> Boolean)? = null

    /** À rappeler quand le profil change (écran du robot ou téléphone). */
    fun applyProfile(dietIds: List<String>, excluded: List<String>, kid: Boolean) {
        val bits = regimes.bits(dietIds)
        val words = excluded.mapNotNull { regimes.excluded(it) }
        val kidRe = Regex("piment|harissa|\\bvin\\b|rhum|alcool|cayenne")
        profileRule = if (bits == 0 && words.isEmpty() && !kid) null else { e ->
            // recette pas encore analysée (catalogue en préparation) : cachée, par prudence
            (bits == 0 || (e.kw.isNotEmpty() && e.diets and bits == bits)) &&
                (words.isEmpty() || (e.kw.isNotEmpty() && words.none { it.containsMatchIn(" " + e.kw + " ") })) &&
                (!kid || (e.difficulty <= 1 && !kidRe.containsMatchIn(e.kw)))
        }
        shownFor = null
        notifyChanged()
    }

    fun allowed(e: SearchIndex.Entry): Boolean = profileRule?.invoke(e) ?: true

    @Volatile private var shownFor: SearchIndex? = null
    private var shownList: List<SearchIndex.Entry> = emptyList()

    /** Recettes montrées à l'écran : le catalogue moins ce que le profil écarte. */
    fun shown(): List<SearchIndex.Entry> = synchronized(shownLock) {
        val i = index
        if (i !== shownFor) {
            val rule = profileRule
            shownList = if (rule == null) i.entries else i.entries.filter(rule)
            shownFor = i
        }
        shownList
    }

    private val shownLock = Any()

    val imagesDir: File get() = File(context.filesDir, "images").apply { mkdirs() }

    fun onChange(l: () -> Unit): () -> Unit {
        listeners += l
        return { listeners -= l }
    }

    private fun notifyChanged() = main.post { for (l in ArrayList(listeners)) l() }

    fun load() = exec.execute {
        // l'ancien catalogue préparé s'affiche tout de suite ; s'il a changé, il est refait derrière
        publish()
        if (signature() != storedSignature()) {
            prepare()
            publish()
        }
    }

    /** Recettes Bae embarquées : perso puis monde (ordre de préférence en cas de doublon). */
    private val bae: List<Recipe> by lazy {
        val out = ArrayList<Recipe>()
        for (name in listOf("toque-recettes-perso.json", "toque-recettes-monde.json")) {
            try {
                val text = context.assets.open("recettes/$name").use { it.readBytes().toString(Charsets.UTF_8) }
                out += RecipeCodec.decodeFile(text, RecipeSource.IMPORTED).first
            } catch (_: Exception) {
            }
        }
        out
    }

    private fun users(): List<Recipe> = synchronized(userLock) {
        userRecipes ?: (try {
            if (userFile.isFile) RecipeCodec.decodeFile(userFile.readText(Charsets.UTF_8), RecipeSource.USER).first else emptyList()
        } catch (_: Exception) {
            emptyList()
        }).also { userRecipes = it }
    }

    private fun log(m: String) = (context.applicationContext as? app.toque.ToqueApp)?.log?.write("recettes", m)

    /** Change quand le catalogue, les recettes embarquées ou les règles de nettoyage changent. */
    private fun signature(): String {
        val db = helper.readableDatabase
        val rows = db.rawQuery("SELECT count(*), coalesce(max(updated), 0), coalesce(sum(length(json)), 0) FROM recipes", null).use { c ->
            c.moveToFirst(); "${c.getLong(0)}.${c.getLong(1)}.${c.getLong(2)}"
        }
        val embedded = listOf("toque-recettes-perso.json", "toque-recettes-monde.json").joinToString(".") {
            try { context.assets.open("recettes/$it").use { i -> i.available() }.toString() } catch (_: Exception) { "0" }
        }
        return "$PREPARE_VERSION|$rows|$embedded"
    }

    private fun storedSignature(): String? =
        helper.readableDatabase.rawQuery("SELECT value FROM meta WHERE name = 'signature'", null).use { c -> if (c.moveToFirst()) c.getString(0) else null }

    /** Nettoie tout le catalogue et l'enregistre prêt à l'emploi (long : environ une minute, une seule fois). */
    private fun prepare() {
        val t0 = System.currentTimeMillis()
        val sign = signature()
        val lidl = ArrayList<Recipe>()
        helper.readableDatabase.rawQuery("SELECT json FROM recipes", null).use { c ->
            while (c.moveToNext()) {
                lidl += try {
                    RecipeCodec.decode(c.getString(0), RecipeSource.IMPORTED)
                } catch (_: Exception) {
                    null
                } ?: continue
            }
        }
        // nettoyage + filtre + doublons (Bae d'abord, puis Lidl)
        val ready = try {
            RecipeCleaner.prepareAll(bae + lidl)
        } catch (e: Throwable) {
            // jamais d'appli bloquée par le nettoyage : catalogue brut (les limites restent vérifiées par Safety.kt)
            (context.applicationContext as? app.toque.ToqueApp)?.log?.error("recettes", "nettoyage impossible : $e")
            (bae + lidl).distinctBy { it.id }
        }
        lidl.clear()
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.delete("prepared", null, null)
            for ((i, r) in ready.withIndex()) {
                val d = SearchIndex.docOf(r)
                val v = ContentValues()
                v.put("ord", i)
                v.put("id", r.id)
                v.put("json", RecipeCodec.encode(r.copy(favorite = false)))
                val sum = RecipeJson.summary(r, false)
                v.put("summary", Json.write(sum))
                v.put("theme", sum["theme"]?.toString() ?: "")
                v.put("cuisine", sum["cuisine"]?.toString() ?: "")
                v.put("plat", sum["plat"]?.toString() ?: "")
                v.put("stops", (sum["stops"] as? Number)?.toInt() ?: 0)
                val kw = regimes.keywords(r.allIngredients.map { it.name }, r.title)
                v.put("kw", kw)
                v.put("ings", r.allIngredients.joinToString("|") { it.name.substringBefore(',').substringBefore('(').replace('|', ' ').trim() })
                v.put("diets", regimes.mask(kw, r.tags))
                v.put("difficulty", r.difficulty)
                val kcal = nutrition(r.id)?.getOrNull(0) ?: 0
                v.put("kcal", if (Regimes.batchKcal(kcal, r.servings, sum["plat"]?.toString() ?: "")) 0 else kcal)
                v.put("title", r.title)
                v.put("category", r.category)
                v.put("tags", r.tags.joinToString(TAG_SEP))
                v.put("source", r.source.name)
                v.put("minutes", r.totalMinutes)
                v.put("image", r.image)
                v.put("machine", r.machineSteps)
                v.put("norm", d.entry.normTitle)
                v.put("rating", r.rating)
                v.put("ratings", r.ratingCount)
                v.put("terms", d.terms)
                db.insertWithOnConflict("prepared", null, v, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.execSQL("INSERT OR REPLACE INTO meta (name, value) VALUES ('signature', ?)", arrayOf(sign))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        log("${ready.size} recettes préparées en ${System.currentTimeMillis() - t0} ms")
    }

    /** Charge le catalogue préparé et les recettes créées. */
    private fun publish() {
        val t0 = System.currentTimeMillis()
        val db = helper.readableDatabase
        val favs = HashSet<String>()
        db.rawQuery("SELECT id FROM favorites", null).use { c -> while (c.moveToNext()) favs += c.getString(0) }
        val docs = ArrayList<SearchIndex.Doc>(2100)
        db.rawQuery("SELECT id, title, category, tags, source, minutes, image, machine, norm, rating, ratings, terms, theme, cuisine, plat, stops, kw, diets, difficulty, kcal FROM prepared ORDER BY ord", null).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                val source = try { RecipeSource.valueOf(c.getString(4)) } catch (_: Exception) { RecipeSource.IMPORTED }
                docs += SearchIndex.Doc(SearchIndex.Entry(id, c.getString(1), c.getString(2), c.getString(3).split(TAG_SEP).filter { it.isNotEmpty() },
                    id in favs, source, c.getInt(5), c.getString(6), c.getInt(7), c.getString(8), c.getDouble(9), c.getInt(10),
                    c.getString(12), c.getString(13), c.getString(14), c.getInt(15),
                    c.getString(16), c.getInt(17), c.getInt(18), c.getInt(19)), c.getString(11))
            }
        }
        // jamais préparé (premier lancement) : on attend la préparation plutôt que d'afficher un catalogue vide
        if (docs.isEmpty() && storedSignature() == null) return
        val ids = docs.mapTo(HashSet()) { it.entry.id }
        val created = users().filter { ids.add(it.id) }
        for (r in created) {
            val d = SearchIndex.docOf(r.copy(favorite = r.id in favs))
            val k = RecipeClass.classify(r)
            val kw = regimes.keywords(r.allIngredients.map { it.name }, r.title)
            val e = d.entry
            docs += SearchIndex.Doc(SearchIndex.Entry(e.id, e.title, e.category, e.tags, e.favorite, e.source, e.totalMinutes, e.image, e.machineSteps, e.normTitle,
                e.rating, e.ratingCount, k.theme, k.cuisine, k.plat, RecipeJson.analyze(r).stops, kw, regimes.mask(kw, r.tags), r.difficulty), d.terms)
        }
        memory = created.associateBy { it.id }
        visible = ids
        synchronized(favorites) {
            favorites.clear()
            favorites += favs
        }
        index = SearchIndex(SearchIndex.Docs(docs))
        loaded = true
        log("${docs.size} recettes chargées en ${System.currentTimeMillis() - t0} ms")
        notifyChanged()
    }

    private fun rebuild() {
        if (signature() != storedSignature()) prepare()
        publish()
    }

    /** Liste JSON des résumés (téléphones), sans relire chaque recette. */
    fun summariesJson(index: SearchIndex): String {
        val fav = HashSet<String>()
        for (en in index.entries) if (en.favorite) fav += en.id
        val sb = StringBuilder(1_000_000).append("{\"recipes\":[")
        var first = true
        fun add(id: String, summary: String) {
            if (!first) sb.append(',')
            first = false
            if (id in fav) sb.append(summary, 0, summary.length - 1).append(",\"favorite\":true}") else sb.append(summary)
        }
        helper.readableDatabase.rawQuery("SELECT id, summary FROM prepared ORDER BY ord", null).use { c ->
            while (c.moveToNext()) add(c.getString(0), c.getString(1))
        }
        for (r in memory.values) add(r.id, Json.write(RecipeJson.summary(r, false)))
        return sb.append("]}").toString()
    }

    val count: Int get() = index.entries.size

    /** Lecture d'une recette (rapide : une seule ligne). */
    fun get(id: String): Recipe? {
        memory[id]?.let { return it.copy(favorite = isFavorite(id)) }
        val v = visible
        if (v != null && id !in v) return null   // écartée au nettoyage (hors limites, doublon…)
        helper.readableDatabase.rawQuery("SELECT json FROM prepared WHERE id = ?", arrayOf(id)).use { c ->
            if (!c.moveToFirst()) return null
            val r = try {
                RecipeCodec.decode(c.getString(0), RecipeSource.IMPORTED)
            } catch (_: Exception) {
                null
            } ?: return null
            return r.copy(favorite = isFavorite(id))
        }
    }

    /** Recette créée sur le téléphone (déjà validée) : enregistrée dans un fichier, puis l'index est refait. */
    fun userIds(): List<String> = users().map { it.id }

    fun saveUser(r: Recipe) = editUsers { list -> list.filter { it.id != r.id } + r }

    fun deleteUser(id: String) = editUsers { list -> list.filter { it.id != id } }

    private fun editUsers(change: (List<Recipe>) -> List<Recipe>) {
        exec.submit {
            synchronized(userLock) {
                val next = change(users())
                userRecipes = next
                val tmp = File(context.filesDir, userFile.name + ".tmp")
                tmp.writeText(RecipeCodec.encodeFile(next), Charsets.UTF_8)
                if (!tmp.renameTo(userFile)) { userFile.delete(); tmp.renameTo(userFile) }
            }
            rebuild()
        }.get()
    }

    fun isFavorite(id: String): Boolean = synchronized(favorites) { id in favorites }

    fun setFavorite(id: String, favorite: Boolean) {
        favoritesRev++
        synchronized(favorites) { if (favorite) favorites += id else favorites -= id }
        exec.execute {
            val db = helper.writableDatabase
            if (favorite) db.execSQL("INSERT OR IGNORE INTO favorites (id) VALUES (?)", arrayOf(id))
            else db.execSQL("DELETE FROM favorites WHERE id = ?", arrayOf(id))
            index = index.withFavorites(synchronized(favorites) { HashSet(favorites) })
            notifyChanged()
        }
    }

    /** Ajoute ou met à jour des recettes (favoris conservés). [rebuild] : recharger l'index tout de suite. */
    fun upsertAll(recipes: List<Recipe>, rebuild: Boolean = true) {
        exec.submit {
            val db = helper.writableDatabase
            db.beginTransaction()
            try {
                val now = System.currentTimeMillis()
                for (r in recipes) {
                    val json = RecipeCodec.encode(r.copy(favorite = false))
                    // inchangée : rien à écrire, donc pas de catalogue à préparer à nouveau (2 min de calcul)
                    val same = db.rawQuery("SELECT 1 FROM recipes WHERE id = ? AND json = ?", arrayOf(r.id, json)).use { it.moveToFirst() }
                    if (same) continue
                    val v = ContentValues()
                    v.put("id", r.id)
                    v.put("title", r.title)
                    v.put("json", json)
                    v.put("updated", now)
                    db.insertWithOnConflict("recipes", null, v, SQLiteDatabase.CONFLICT_REPLACE)
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            if (rebuild) rebuild()
        }.get()
    }

    /** Identifiants de toutes les recettes enregistrées. */
    fun ids(): Set<String> = exec.submit<Set<String>> {
        val out = HashSet<String>()
        helper.readableDatabase.rawQuery("SELECT id FROM recipes", null).use { c -> while (c.moveToNext()) out += c.getString(0) }
        out
    }.get()

    /** Supprime les recettes absentes de [keep] (catalogue miroir de la source). */
    fun removeAllExcept(keep: Set<String>, rebuild: Boolean = true) {
        exec.submit {
            val db = helper.writableDatabase
            val gone = ArrayList<String>()
            db.rawQuery("SELECT id FROM recipes", null).use { c -> while (c.moveToNext()) c.getString(0).let { if (it !in keep) gone += it } }
            db.beginTransaction()
            try {
                for (id in gone) db.delete("recipes", "id = ?", arrayOf(id))
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            if (rebuild) rebuild()
        }.get()
    }

    /** Recharge l'index de recherche (après des mises à jour sans [rebuild]). */
    fun refresh() {
        exec.submit { rebuild() }.get()
    }

    /** Noms d'ingrédients de chaque recette (Mon frigo). Hors du fil principal. */
    fun ingredientNames(): Map<String, List<String>> {
        val m = HashMap<String, List<String>>(2048)
        helper.readableDatabase.rawQuery("SELECT id, ings FROM prepared", null).use { c ->
            while (c.moveToNext()) m[c.getString(0)] = c.getString(1).split('|')
        }
        for (r in memory.values) if (r.id !in m) m[r.id] = r.allIngredients.map { it.name.substringBefore(',').substringBefore('(').trim() }
        return m
    }

    /** Change à chaque favori ajouté ou retiré. */
    @Volatile var favoritesRev = 0
        private set

    private val filesSeen = java.util.concurrent.ConcurrentHashMap<String, File>()

    fun imageFile(name: String): File? = if (name.isBlank()) null else filesSeen["i$name"] ?: findImage(name)?.also { filesSeen["i$name"] = it }

    private fun findImage(name: String): File? {
        val clean = photoName(name)
        for (candidate in listOf("large-$clean", clean, "small-$clean")) {
            val f = File(imagesDir, candidate)
            if (f.exists() && f.length() > 0) return f
        }
        return null
    }

    /** Petite photo d'abord (listes), sinon la grande. */
    fun thumbFile(name: String): File? = if (name.isBlank()) null else filesSeen["t$name"] ?: findThumb(name)?.also { filesSeen["t$name"] = it }

    private fun findThumb(name: String): File? {
        val f = File(imagesDir, "small-" + photoName(name))
        return if (f.exists() && f.length() > 0) f else imageFile(name)
    }

    fun runInBackground(block: () -> Unit) = exec.execute(block)

    /** Photos en ligne des recettes Bae embarquées : téléchargées une fois sur le robot, puis servies sans internet. */
    fun baePhotoUrls(): List<String> = bae.mapNotNull { r -> r.image.takeIf { it.startsWith("https://") || it.startsWith("http://") } }.distinct()

    companion object {
        /** Nom du fichier local d'une photo : dernier segment de l'adresse, sans « ?… » (paramètres de Wikimedia). */
        /** À augmenter quand RecipeCleaner, le résumé ou l'index changent : le catalogue est alors préparé à nouveau. */
        private const val PREPARE_VERSION = 4
        private const val TAG_SEP = "\u0001"

        fun photoName(url: String): String = url.substringAfterLast('/').substringBefore('?')
    }
}
