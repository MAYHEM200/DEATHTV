package com.xupertv.androidtv.data.ai

import com.xupertv.androidtv.data.model.CatalogSection
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.profile.ProfileData
import java.text.Normalizer

data class SmartGenreChip(
    val id: String,
    val label: String,
    val keywords: List<String> = emptyList(),
    val minScore: Double = 0.0
)

enum class SmartMood(val id: String, val label: String, val keywords: List<String>, val minScore: Double = 0.0) {
    NONE("none", "Todos", emptyList()),
    ADRENALINE(
        "adrenaline",
        "⚡ Adrenalina",
        listOf("accion", "action", "guerra", "war", "lucha", "fight", "rapido", "fast", "john wick", "mision", "combate", "shonen", "dragon ball", "jujutsu", "bleach", "naruto", "solo leveling", "avengers", "batman", "spider", "deadpool", "furiosa", "gladiador")
    ),
    LAUGH(
        "laugh",
        "😂 Reírme",
        listOf("comedia", "comedy", "risa", "divert", "betty", "simpson", "family guy", "friends", "office", "chavo", "spy x family", "gintama", "konosuba", "minions", "shrek", "deadpool", "barbie", "ted", "loco", "crazy")
    ),
    THRILL(
        "thrill",
        "😱 Tensión",
        listOf("terror", "horror", "miedo", "suspenso", "thriller", "crimen", "crime", "misterio", "mystery", "diablo", "conjuro", "alien", "zombie", "walking dead", "death note", "chainsaw", "parasyte", "monster", "silent", "saw", "scream", "dracula", "vampiro", "asesino")
    ),
    TOP_CLASSIC(
        "classic",
        "🏆 Imperdibles 8+",
        emptyList(),
        minScore = 8.0
    )
}

object SmartCuratorEngine {

    fun normalize(text: String): String {
        val nfd = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        return nfd.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").trim()
    }

    fun genresForTab(rootKey: String): List<SmartGenreChip> = when (rootKey) {
        "anime" -> listOf(
            SmartGenreChip("all", "Todo"),
            SmartGenreChip("shonen", "⚔️ Shonen / Acción", listOf("dragon ball", "one piece", "naruto", "bleach", "jujutsu", "demon slayer", "kimetsu", "attack on titan", "shingeki", "hero academia", "solo leveling", "hunter", "chainsaw", "kaiju", "dandadan", "accion", "action", "lucha", "battle", "shonen", "jojo", "goku", "boruto", "fairy tail", "black clover", "cyberpunk")),
            SmartGenreChip("isekai", "🧙 Isekai / Fantasía", listOf("isekai", "re:zero", "sword art", "slime", "overlord", "mushoku", "frieren", "shield hero", "konosuba", "magia", "magic", "fantasia", "fantasy", "reino", "dungeon", "dragon", "demon", "goblin", "alchemist", "fate")),
            SmartGenreChip("romance_anime", "💘 Romance / Vida", listOf("romance", "amor", "love", "school", "escuela", "kaguya", "horimiya", "spy", "slice", "comedia", "comedy", "bocchi", "oshi", "dress", "toradora", "your name", "suzume", "ghibli", "totoro")),
            SmartGenreChip("seinen", "👻 Oscuro / Seinen", listOf("death note", "berserk", "tokyo ghoul", "monster", "vinland", "parasyte", "hellsing", "psycho", "eva", "evangelion", "akira", "terror", "horror", "seinen", "oscur", "dark", "suspenso")),
            SmartGenreChip("top_anime", "🏆 Top 8.5+", minScore = 8.5)
        )
        "series" -> listOf(
            SmartGenreChip("all", "Todo"),
            SmartGenreChip("drama_crime", "🕵️ Crimen / Drama", listOf("crimen", "crime", "drama", "narcos", "breaking", "peaky", "sopranos", "policia", "detective", "ley", "abogado", "suits", "prison", "cartel", "mafia", "thriller", "suspenso", "fbi", "csi", "ncis", "chicago")),
            SmartGenreChip("scifi_series", "🚀 Sci-Fi / Fantasía", listOf("sci-fi", "ficcion", "fantasia", "fantasy", "stranger", "game of thrones", "dragon", "witcher", "mandalorian", "star wars", "star trek", "fallout", "last of us", "boys", "marvel", "loki", "halo", "futuro", "espacio", "robot", "alien")),
            SmartGenreChip("comedy_novela", "😂 Comedia / Novelas", listOf("comedia", "comedy", "betty", "fea", "novela", "pasion", "amor", "familia", "friends", "office", "simpson", "modern family", "big bang", "brooklyn", "rick", "chavo", "rosa", "reina")),
            SmartGenreChip("horror_series", "😱 Terror / Misterio", listOf("terror", "horror", "misterio", "mystery", "walking dead", "zombie", "vampiro", "diablo", "lucifer", "american horror", "wednesday", "merlina", "supernatural", "from", "evil", "dark")),
            SmartGenreChip("top_series", "🏆 Top 8+", minScore = 8.0)
        )
        "kids" -> listOf(
            SmartGenreChip("all", "Todo"),
            SmartGenreChip("animation", "✨ Animación", listOf("disney", "pixar", "dreamworks", "frozen", "toy story", "cars", "shrek", "minions", "moana", "encanto", "coco", "intensamente", "inside out", "kung fu", "mario", "sonic", "barbie", "paw patrol", "peppa", "bluey", "anim")),
            SmartGenreChip("heroes_kids", "🦸 Súper Héroes", listOf("spider", "batman", "superman", "avengers", "lego", "tortugas", "ninja", "ben 10", "power rangers", "incredibles", "increibles", "hero", "dragon ball", "pokemon")),
            SmartGenreChip("adventure_kids", "🐾 Aventuras", listOf("aventura", "adventure", "magia", "princesa", "rey leon", "jungle", "selva", "dinosaur", "jurassic", "harry potter", "narnia", "aladdin", "tarzan", "madagascar", "ice age", "era de hielo")),
            SmartGenreChip("top_kids", "🏆 Favoritos 7.5+", minScore = 7.5)
        )
        else -> listOf( // movies
            SmartGenreChip("all", "Todo"),
            SmartGenreChip("action", "💥 Acción", listOf("accion", "action", "john wick", "rapido", "fast", "mision", "mission", "avengers", "batman", "spider", "deadpool", "marvel", "dc", "guerra", "war", "soldado", "francotirador", "golpe", "venganza", "furiosa", "gladiador", "rambo", "matrix", "transformers", "kong", "godzilla")),
            SmartGenreChip("horror", "😱 Terror / Suspenso", listOf("terror", "horror", "suspenso", "thriller", "conjuro", "anabelle", "monja", "exorcista", "saw", "scream", "alien", "depredador", "zombie", "diablo", "infierno", "pesadilla", "miedo", "asesino", "silencio", "dracula", "it ", "insidious")),
            SmartGenreChip("comedy", "😂 Comedia", listOf("comedia", "comedy", "risa", "loco", "barbie", "ted", "hangover", "resacon", "son como ninos", "scary", "superbad", "vacaciones", "familia", "divert", "deadpool")),
            SmartGenreChip("scifi", "🚀 Sci-Fi / Fantasía", listOf("sci-fi", "ciencia", "ficcion", "fantasia", "fantasy", "dune", "avatar", "interstellar", "star wars", "harry potter", "anillos", "lord of the rings", "planeta", "espacio", "futuro", "robot", "terminator", "jurassic", "matrix", "inception", "multiverso")),
            SmartGenreChip("romance_drama", "❤️ Romance / Drama", listOf("romance", "romantic", "amor", "love", "drama", "corazon", "boda", "beso", "vida", "historia", "biografia", "oppenheimer", "titanic", "notebook", "culpa", "after", "orgullo")),
            SmartGenreChip("top_movies", "🏆 8+ Estrellas", minScore = 8.0)
        )
    }

    fun matchesGenre(item: MediaItem, sectionTitle: String, chip: SmartGenreChip): Boolean {
        if (chip.id == "all") return true
        val scoreVal = item.score.toDoubleOrNull() ?: 0.0
        if (chip.minScore > 0.0 && chip.keywords.isEmpty()) {
            return scoreVal >= chip.minScore
        }
        val haystack = normalize("${item.title} $sectionTitle")
        return chip.keywords.any { kw -> haystack.contains(kw) }
    }

    fun matchesMood(item: MediaItem, sectionTitle: String, mood: SmartMood): Boolean {
        if (mood == SmartMood.NONE) return true
        val scoreVal = item.score.toDoubleOrNull() ?: 0.0
        if (mood.minScore > 0.0 && mood.keywords.isEmpty()) {
            return scoreVal >= mood.minScore
        }
        val haystack = normalize("${item.title} $sectionTitle")
        return mood.keywords.any { kw -> haystack.contains(kw) }
    }

    /**
     * Builds an AI-curated "Para ti" section by analyzing the active profile's watch history,
     * favorites, and recent searches against the current catalog.
     */
    fun buildPersonalizedSection(
        profileName: String,
        profileData: ProfileData,
        rawSections: List<CatalogSection>
    ): CatalogSection? {
        val allItems = rawSections.flatMap { sec -> sec.items.map { it to sec.title } }
            .distinctBy { it.first.contentId }
        if (allItems.size < 6) return null

        val watchedIds = profileData.history.map { it.item.contentId }.toSet()
        val favIds = profileData.favorites.map { it.contentId }.toSet()

        // Extract affinity tokens from user's history, favorites & recent searches
        val stopWords = setOf("the", "los", "las", "del", "una", "uno", "con", "por", "para", "que", "como", "temporada", "season", "parte", "part")
        val affinityTokens = mutableMapOf<String, Double>()
        fun addTokens(text: String, weight: Double) {
            normalize(text)
                .split(Regex("[^a-z0-9]+"))
                .filter { it.length >= 3 && !stopWords.contains(it) }
                .forEach { tok -> affinityTokens[tok] = (affinityTokens[tok] ?: 0.0) + weight }
        }
        profileData.favorites.forEach { addTokens(it.title, 3.0) }
        profileData.history.take(12).forEach { addTokens(it.item.title, 2.2) }
        profileData.recentSearches.take(8).forEach { addTokens(it, 2.5) }

        val prefersSeries = profileData.history.count { it.item.isSeries } + profileData.favorites.count { it.isSeries } >
            profileData.history.count { !it.item.isSeries } + profileData.favorites.count { !it.isSeries }

        val scored = allItems
            .filterNot { watchedIds.contains(it.first.contentId) }
            .map { (item, secTitle) ->
                var score = (item.score.toDoubleOrNull() ?: 6.5) * 1.4
                val normText = normalize("${item.title} $secTitle")
                for ((tok, w) in affinityTokens) {
                    if (normText.contains(tok)) score += w * 3.0
                }
                if (item.isSeries == prefersSeries) score += 1.2
                val yr = item.year.toIntOrNull() ?: 0
                if (yr >= 2024) score += 1.5
                if (favIds.contains(item.contentId)) score += 2.0
                item to score
            }
            .sortedByDescending { it.second }
            .take(14)
            .map { it.first }

        if (scored.isEmpty()) return null
        val title = if (affinityTokens.isNotEmpty()) {
            "✨ IA Para ti • $profileName"
        } else {
            "✨ Selección IA Destacada"
        }
        return CatalogSection(title = title, items = scored)
    }

    /**
     * Ranks search results semantically: exact/prefix normalized matches first,
     * followed by fuzzy token overlap and high IMDb/portal ratings.
     */
    fun rankSearchResults(query: String, items: List<MediaItem>): List<MediaItem> {
        val normQ = normalize(query)
        val qTokens = normQ.split(Regex("\\s+")).filter { it.length >= 2 }
        return items.sortedByDescending { item ->
            val normTitle = normalize(item.title)
            var s = (item.score.toDoubleOrNull() ?: 5.0)
            if (normTitle == normQ) s += 100.0
            else if (normTitle.startsWith(normQ)) s += 55.0
            else if (normTitle.contains(normQ)) s += 30.0
            val matchedTokens = qTokens.count { normTitle.contains(it) }
            s += matchedTokens * 12.0
            if (item.posterUrl.isNotBlank()) s += 4.0
            s
        }
    }
}
