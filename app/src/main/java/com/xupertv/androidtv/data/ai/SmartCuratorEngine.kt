package com.xupertv.androidtv.data.ai

import com.xupertv.androidtv.data.model.CatalogSection
import com.xupertv.androidtv.data.model.MediaDetail
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.profile.ProfileData
import java.text.Normalizer
import java.util.Calendar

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

    private val animeSignals = listOf(
        "anime", "shonen", "isekai", "seinen", "shojo", "ova", "manga", "ghibli", "crunchyroll",
        "dragon ball", "goku", "one piece", "naruto", "boruto", "bleach", "jujutsu", "kaisen",
        "demon slayer", "kimetsu", "attack on titan", "shingeki", "hero academia", "boku no",
        "solo leveling", "hunter x hunter", "chainsaw man", "kaiju", "dandadan", "jojo",
        "fairy tail", "black clover", "death note", "berserk", "tokyo ghoul", "tokyo revengers",
        "vinland saga", "parasyte", "evangelion", "fullmetal", "alchemist", "frieren", "overlord",
        "mushoku", "re:zero", "sword art", "slime", "konosuba", "spy x family", "gintama",
        "horimiya", "kaguya", "bocchi", "oshi no ko", "blue lock", "haikyu", "dr. stone",
        "mob psycho", "one punch", "sakamoto", "mashle", "wind breaker", "yu-gi-oh", "digimon",
        "pokemon", "saint seiya", "caballeros del zodiaco", "inuyasha", "sailor moon", "ranma",
        "akira", "suzume", "your name", "totoro", "chihiro", "kuroko", "slam dunk", "captain tsubasa",
        "super campeones", "code geass", "steins", "cowboy bebop", "trigun", "hellsing", "cyberpunk edgerunners",
        "doraemon", "shin chan", "detective conan", "lupin", "beyblade", "bakugan", "gundam", "fate/"
    )

    private val kidsPositiveSignals = listOf(
        "infantil", "kids", "ninos", "familia", "familiar", "animacion", "animada", "caricatura",
        "disney", "pixar", "dreamworks", "illumination", "nickelodeon", "cartoon network",
        "frozen", "toy story", "cars", "shrek", "minions", "mi villano", "moana", "vaiana",
        "encanto", "coco", "intensamente", "inside out", "kung fu panda", "mario bros", "sonic",
        "barbie", "paw patrol", "patrulla canina", "peppa", "bluey", "cocomelon", "mickey",
        "minnie", "donald", "pluto", "goofy", "winnie", "pooh", "stitch", "lilo", "nemo", "dory",
        "ratatouille", "wall-e", "up ", "valiente", "brave", "enredados", "tangled", "rapunzel",
        "cenicienta", "blancanieves", "sirenita", "bella y la bestia", "aladdin", "rey leon",
        "mulan", "tarzan", "hercules", "bambi", "dumbo", "pinocho", "peter pan", "tinker bell",
        "madagascar", "era de hielo", "ice age", "rio ", "ferdinand", "sing ", "trolls",
        "como entrenar a tu dragon", "croods", "jefe en panales", "boss baby", "hotel transylvania",
        "hotel transilvania", "mascotas", "secret life of pets", "zootopia", "ralph", "big hero",
        "grandes heroes", "increibles", "incredibles", "monsters inc", "monsters university",
        "luca", "turning red", "red ", "elemental", "wish", "el gato con botas", "puss in boots",
        "garfield", "bob esponja", "spongebob", "tom y jerry", "tom and jerry", "looney tunes",
        "bugs bunny", "scooby", "picapiedra", "ben 10", "gumball", "hora de aventura",
        "un show mas", "jovenes titanes", "teen titans", "miraculous", "ladybug", "pj masks",
        "masha y el oso", "pocoyo", "plim plim", "granja de zenon", "blanca nieves", "lego ",
        "tortugas ninja", "pitufos", "smurfs", "alvin", "paddington", "clifford", "el lorax",
        "grinch", "polar express", "snoopy", "charlie brown", "totoro", "ponyo", "pokemon",
        "doraemon", "heidi", "candy", "chavo animado", "robot salvaje", "wild robot", "mufasa",
        "paddington", "dog man", "hombre perro", "wallace", "gromit", "chicken run", "pollitos"
    )

    private val kidsBlocklist = listOf(
        "terror", "horror", "miedo", "conjuro", "anabelle", "annabelle", "monja", "exorcista",
        "saw ", "el juego del miedo", "scream", "alien", "depredador", "predator", "zombie",
        "walking dead", "diablo", "infierno", "hell", "pesadilla", "asesino", "killer", "murder",
        "masacre", "matanza", "sangre", "blood", "gore", "slasher", "sinister", "insidious",
        "dracula", "vampiro", "narcos", "cartel", "mafia", "sicario", "crimen", "crime",
        "deadpool", "john wick", "territorio salvaje", "hermanastra fea", "fifty shades",
        "sombras de grey", "365 dias", "erotic", "sexo", "+18", "adulto", "adult", "hentai",
        "ecchi", "berserk", "chainsaw man", "tokyo ghoul", "death note", "attack on titan",
        "shingeki", "jujutsu", "goblin slayer", "hellsing", "parasyte", "vinland", "cyberpunk",
        "breaking bad", "euphoria", "game of thrones", "juego de tronos", "boys", "peaky blinders",
        "sopranos", "el padrino", "scarface", "hannibal", "dexter", "dahmer", "squid game",
        "juego del calamar", "black mirror", "american horror", "evil dead", "chucky", "it ",
        "eso ", "terrifier", "smile", "sonrie", "nosferatu", "longlegs", "hereditary", "midsommar",
        "venganza", "francotirador", "guerra", "war ", "rambo", "gladiador", "sicario", "drogas"
    )

    private val westernNonAnimeBlocklist = listOf(
        "peppa", "paw patrol", "bluey", "cocomelon", "betty", "fea", "novela", "telenovela",
        "narcos", "breaking bad", "stranger things", "game of thrones", "walking dead",
        "john wick", "rapido y furioso", "fast ", "conjuro", "anabelle", "barbie", "simpson",
        "family guy", "friends", "office", "chavo", "caracol", "rcn", "telemundo", "univision",
        "la rosa", "reina del sur", "pasion de gavilanes", "sin senos", "senor de los cielos"
    )

    private val seriesTitleRegex = Regex("""(?i)\b(t\d+|temporada\s*\d+|season\s*\d+|s\d+e\d+|capitulo|episodio)\b""")
    private val trailerJunkRegex = Regex("""(?i)(\(tr[aá]iler\)|^tr[aá]iler\b|\btr[aá]iler\s+oficial\b|\bteaser\b|una mirada extendida|detr[aá]s de c[aá]maras|making of|\bsneak peek\b|\badelanto\b)""")

    fun isLikelyAnime(item: MediaItem, sectionTitle: String = ""): Boolean {
        if (item.contentId.startsWith("mz_animes_") || item.source == "anilist" || item.contentId.startsWith("al_")) return true
        val normTitle = normalize(item.title)
        val normSec = normalize(sectionTitle)
        if (westernNonAnimeBlocklist.any { normTitle.contains(it) }) return false
        if (animeSignals.any { normTitle.contains(it) }) return true
        if (normSec.contains("anime") || normSec.contains("shonen") || normSec.contains("isekai") ||
            normSec.contains("seinen") || normSec.contains("donghua") || normSec.contains("crunchy")) {
            return true
        }
        return false
    }

    fun isSafeForKids(item: MediaItem, sectionTitle: String = ""): Boolean {
        val norm = normalize("${item.title} $sectionTitle")
        if (kidsBlocklist.any { norm.contains(it) }) return false
        val normSec = normalize(sectionTitle)
        if (normSec.contains("infantil") || normSec.contains("kids") || normSec.contains("animac") || normSec.contains("familiar")) {
            return true
        }
        return kidsPositiveSignals.any { norm.contains(it) }
    }

    /**
     * Strictly purifies catalog sections per tab so Movies only has Movies,
     * Series only has Series (no anime), Anime only has Anime, and Kids only has safe Kids content.
     */
    fun enforceTabPurity(rootKey: String, rawSections: List<CatalogSection>): List<CatalogSection> {
        val seenAcrossRows = HashSet<String>()
        val cleaned = rawSections.mapNotNull { sec ->
            val normSec = normalize(sec.title)
            val skipSection = when (rootKey) {
                "movies" -> normSec.contains("anime") || normSec.contains("novela") || normSec.startsWith("series") || normSec.contains("dorama")
                "series" -> normSec.contains("anime") || normSec.contains("pelicula")
                "anime" -> normSec.contains("novela") || normSec.contains("terror") || normSec.contains("infantil") || normSec.contains("cine clasico")
                "kids" -> normSec.contains("terror") || normSec.contains("horror") || normSec.contains("crimen") || normSec.contains("adulto") || normSec.contains("narco")
                else -> false
            }
            if (skipSection) return@mapNotNull null

            val kept = sec.items.filter { item ->
                val normTitle = normalize(item.title)
                if (trailerJunkRegex.containsMatchIn(item.title)) return@filter false
                val matchesTab = when (rootKey) {
                    "movies" -> {
                        val looksLikeSeries = item.isSeries || seriesTitleRegex.containsMatchIn(normTitle)
                        val isAnime = isLikelyAnime(item, sec.title)
                        !looksLikeSeries && !isAnime
                    }
                    "series" -> {
                        val looksLikeSeries = item.isSeries || seriesTitleRegex.containsMatchIn(normTitle) ||
                            normSec.contains("serie") || normSec.contains("novela") || normSec.contains("dorama")
                        val isAnime = isLikelyAnime(item, sec.title)
                        looksLikeSeries && !isAnime
                    }
                    "anime" -> {
                        val isWesternJunk = westernNonAnimeBlocklist.any { normTitle.contains(it) }
                        !isWesternJunk && isLikelyAnime(item, sec.title)
                    }
                    "kids" -> {
                        isSafeForKids(item, sec.title)
                    }
                    else -> true
                }
                matchesTab && seenAcrossRows.add(item.contentId)
            }
            if (kept.isEmpty()) null else CatalogSection(sec.title, kept)
        }
        // Safety fallback: if strict filter emptied everything on a sparse feed, keep non-blocked items
        if (cleaned.isNotEmpty()) return cleaned
        return if (rootKey == "kids") {
            rawSections.mapNotNull { sec ->
                val safe = sec.items.filter { item ->
                    val norm = normalize("${item.title} ${sec.title}")
                    kidsBlocklist.none { norm.contains(it) }
                }
                if (safe.isEmpty()) null else CatalogSection(sec.title, safe)
            }
        } else {
            rawSections
        }
    }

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

    private val genreAffinityBuckets: Map<String, List<String>> = mapOf(
        "action" to listOf("accion", "action", "aventura", "adventure", "guerra", "war", "lucha", "fight", "john wick", "mision", "avengers", "batman", "spider", "deadpool", "marvel", "furiosa", "gladiador"),
        "horror" to listOf("terror", "horror", "suspenso", "thriller", "miedo", "conjuro", "anabelle", "monja", "exorcista", "saw", "scream", "alien", "zombie", "diablo", "asesino", "misterio", "mystery"),
        "comedy" to listOf("comedia", "comedy", "risa", "divert", "simpson", "friends", "office", "chavo", "barbie", "ted", "minions", "shrek", "betty"),
        "scifi" to listOf("sci-fi", "ciencia", "ficcion", "fantasia", "fantasy", "dune", "avatar", "interstellar", "star wars", "harry potter", "anillos", "stranger", "witcher", "fallout", "matrix", "espacio", "futuro"),
        "drama" to listOf("drama", "romance", "amor", "love", "crimen", "crime", "narcos", "breaking", "peaky", "sopranos", "historia", "biografia", "oppenheimer"),
        "anime_shonen" to listOf("shonen", "dragon ball", "one piece", "naruto", "bleach", "jujutsu", "demon slayer", "kimetsu", "attack on titan", "shingeki", "hero academia", "solo leveling", "chainsaw", "kaiju", "dandadan"),
        "anime_isekai" to listOf("isekai", "re:zero", "sword art", "slime", "overlord", "mushoku", "frieren", "konosuba", "magia", "fantasia"),
        "anime_seinen" to listOf("seinen", "death note", "berserk", "tokyo ghoul", "monster", "vinland", "parasyte", "evangelion", "akira", "cyberpunk")
    )

    private fun inferBuckets(text: String): Set<String> {
        val norm = normalize(text)
        return genreAffinityBuckets.entries
            .filter { (_, kws) -> kws.any { norm.contains(it) } }
            .map { it.key }
            .toSet()
    }

    /**
     * Builds an AI-curated "Para ti" section by analyzing the active profile's watch history,
     * favorites, likes/dislikes, genre affinities, and daily rotation so results stay fresh and relevant.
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
        val likedIds = profileData.ratings.filterValues { it > 0 }.keys
        val dislikedIds = profileData.ratings.filterValues { it < 0 }.keys

        val stopWords = setOf("the", "los", "las", "del", "una", "uno", "con", "por", "para", "que", "como", "temporada", "season", "parte", "part")
        val affinityTokens = mutableMapOf<String, Double>()
        val preferredBuckets = mutableMapOf<String, Double>()

        fun addSignals(text: String, weight: Double) {
            val norm = normalize(text)
            norm.split(Regex("[^a-z0-9]+"))
                .filter { it.length >= 3 && !stopWords.contains(it) }
                .forEach { tok -> affinityTokens[tok] = (affinityTokens[tok] ?: 0.0) + weight }
            inferBuckets(norm).forEach { b ->
                preferredBuckets[b] = (preferredBuckets[b] ?: 0.0) + weight
            }
        }
        profileData.favorites.forEach { addSignals(it.title, 3.0) }
        profileData.history.take(12).forEach { addSignals(it.item.title, 2.2) }
        profileData.recentSearches.take(8).forEach { addSignals(it, 2.5) }
        allItems.filter { it.first.contentId in likedIds }.forEach { addSignals("${it.first.title} ${it.second}", 3.2) }
        allItems.filter { it.first.contentId in dislikedIds }.forEach { addSignals("${it.first.title} ${it.second}", -2.5) }

        val prefersSeries = profileData.history.count { it.item.isSeries } + profileData.favorites.count { it.isSeries } >
            profileData.history.count { !it.item.isSeries } + profileData.favorites.count { !it.isSeries }

        val daySeed = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) + profileName.hashCode()

        val scored = allItems
            .filterNot { (item, _) ->
                watchedIds.contains(item.contentId) ||
                    dislikedIds.contains(item.contentId) ||
                    item.source == "archive" ||
                    item.source == "piped" ||
                    trailerJunkRegex.containsMatchIn(item.title)
            }
            .map { (item, secTitle) ->
                var score = (item.score.toDoubleOrNull() ?: 6.5) * 1.3
                val normText = normalize("${item.title} $secTitle")
                for ((tok, w) in affinityTokens) {
                    if (normText.contains(tok)) score += w * 2.2
                }
                for (b in inferBuckets(normText)) {
                    score += (preferredBuckets[b] ?: 0.0) * 3.5
                }
                if (item.isSeries == prefersSeries) score += 1.2
                val yr = item.year.toIntOrNull() ?: 0
                if (yr >= 2024) score += 1.5
                if (favIds.contains(item.contentId)) score += 2.0
                // Gentle deterministic daily jitter so "Para ti" rotates fresh picks every day
                val jitter = (((item.contentId.hashCode() xor daySeed) and 0xFF) / 255.0) * 2.6
                item to (score + jitter)
            }
            .sortedByDescending { it.second }
            .take(14)
            .map { it.first }

        if (scored.isEmpty()) return null
        val title = if (affinityTokens.isNotEmpty() || preferredBuckets.isNotEmpty()) {
            "✨ IA Para ti • $profileName"
        } else {
            "✨ Selección IA Destacada"
        }
        return CatalogSection(title = title, items = scored)
    }

    /**
     * Semantic "También te puede gustar" recommender: matches genre buckets, anime/series type,
     * franchise/cast/synopsis tokens, year proximity, and rating instead of taking the first 10 items.
     */
    fun recommendRelated(
        detail: MediaDetail,
        rawSections: List<CatalogSection>,
        ratings: Map<String, Int> = emptyMap(),
        limit: Int = 12
    ): List<MediaItem> {
        val candidates = rawSections
            .flatMap { sec -> sec.items.map { it to sec.title } }
            .distinctBy { it.first.contentId }
            .filter { it.first.contentId != detail.contentId && ratings[it.first.contentId] != -1 }

        if (candidates.isEmpty()) return emptyList()

        val detailBuckets = inferBuckets("${detail.title} ${detail.genres} ${detail.description}")
        val detailIsAnime = isLikelyAnime(
            MediaItem(detail.contentId, detail.title, detail.posterUrl, isSeries = detail.isSeries, source = detail.source),
            detail.genres
        )
        val stopWords = setOf("the", "los", "las", "del", "una", "uno", "con", "por", "para", "que", "como", "temporada", "season", "pelicula", "serie")
        val titleTokens = normalize(detail.title)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && !stopWords.contains(it) }
            .toSet()
        val detailYear = detail.year.take(4).toIntOrNull() ?: 0

        return candidates
            .map { (item, secTitle) ->
                var score = (item.score.toDoubleOrNull() ?: 6.0) * 1.1
                val normCand = normalize("${item.title} $secTitle")
                val candIsAnime = isLikelyAnime(item, secTitle)

                // Strong format & category alignment
                if (item.isSeries == detail.isSeries) score += 6.0 else score -= 4.0
                if (candIsAnime == detailIsAnime) score += 8.0 else score -= 10.0

                // Genre bucket similarity
                val candBuckets = inferBuckets(normCand)
                val sharedBuckets = detailBuckets.intersect(candBuckets).size
                score += sharedBuckets * 12.0

                // Franchise / title overlap (e.g. John Wick -> John Wick 2, Spider-Man -> Spider-Verse)
                val sharedTokens = titleTokens.count { normCand.contains(it) }
                score += sharedTokens * 14.0

                // Year proximity
                val candYear = item.year.take(4).toIntOrNull() ?: 0
                if (detailYear > 0 && candYear > 0 && kotlin.math.abs(detailYear - candYear) <= 4) {
                    score += 2.5
                }
                if (ratings[item.contentId] == 1) score += 3.0

                item to score
            }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    private val matchStopWords = setOf(
        "el", "la", "los", "las", "un", "una", "de", "del", "en", "y", "a", "al",
        "the", "and", "of", "in", "on", "to", "for", "part", "parte", "movie", "pelicula"
    )

    private fun cleanCoreTitle(raw: String): String {
        return normalize(raw)
            .replace(Regex("""\(\d{4}\)"""), " ")
            .replace(Regex("""\b(lat|sub|esp|cast|hd|1080p|4k|t\d+)\b"""), " ")
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    /**
     * Strict title matcher for resolving TMDB / AniList items against playable providers.
     * Prevents false positives like "Avengers: Doomsday" mapping to "Spidey y los Vengadores".
     */
    fun findBestMatch(
        targetTitle: String,
        targetYear: String,
        targetIsSeries: Boolean,
        candidates: List<MediaItem>
    ): MediaItem? {
        val coreTarget = cleanCoreTitle(targetTitle)
        if (coreTarget.isBlank()) return null
        val tTokens = coreTarget.split(" ").filter { it.length >= 2 && it !in matchStopWords }.toSet()
        val tYear = targetYear.take(4).toIntOrNull() ?: 0

        var best: Pair<MediaItem, Double>? = null
        for (cand in candidates) {
            if (trailerJunkRegex.containsMatchIn(cand.title)) continue
            val coreCand = cleanCoreTitle(cand.title)
            if (coreCand.isBlank()) continue
            val cTokens = coreCand.split(" ").filter { it.length >= 2 && it !in matchStopWords }.toSet()

            val exactMatch = coreCand == coreTarget
            val containsMatch = coreCand.contains(coreTarget) || coreTarget.contains(coreCand)
            val overlap = if (tTokens.isEmpty()) 0 else tTokens.intersect(cTokens).size
            val coverage = if (tTokens.isEmpty()) 0.0 else overlap.toDouble() / tTokens.size.toDouble()
            val precision = if (cTokens.isEmpty()) 0.0 else overlap.toDouble() / cTokens.size.toDouble()

            // Reject weak matches: must be exact/containment OR >= 65% coverage with >= 50% precision
            val isAcceptable = exactMatch ||
                (containsMatch && kotlin.math.min(coreCand.length, coreTarget.length) >= 5 && precision >= 0.5) ||
                (coverage >= 0.65 && precision >= 0.5)
            if (!isAcceptable) continue

            val cYear = cand.year.take(4).toIntOrNull() ?: 0
            if (tYear > 0 && cYear > 0 && kotlin.math.abs(tYear - cYear) > 2 && !exactMatch) {
                continue
            }

            var score = coverage * 60.0 + precision * 30.0
            if (exactMatch) score += 100.0
            if (cand.isSeries == targetIsSeries) score += 15.0
            if (tYear > 0 && cYear == tYear) score += 10.0

            if (best == null || score > best.second) {
                best = cand to score
            }
        }
        return best?.first
    }

    /**
     * Ranks search results semantically: filters out irrelevant noise, prioritizes exact/prefix
     * matches, demotes trailers/clips, and orders playable Movies/Series/Anime cleanly.
     */
    fun rankSearchResults(query: String, items: List<MediaItem>): List<MediaItem> {
        val normQ = cleanCoreTitle(query)
        val qTokens = normQ.split(" ").filter { it.length >= 2 && it !in matchStopWords }
        val allTokens = normQ.split(" ").filter { it.length >= 2 }
        val activeTokens = qTokens.ifEmpty { allTokens }

        return items
            .map { item ->
                val normTitle = cleanCoreTitle(item.title)
                val matched = activeTokens.count { normTitle.contains(it) }
                var s = (item.score.toDoubleOrNull() ?: 5.0)
                if (activeTokens.isNotEmpty() && matched == 0 && !normTitle.contains(normQ)) {
                    s -= 200.0
                }
                if (normTitle == normQ) s += 200.0
                else if (normTitle.startsWith(normQ)) s += 110.0
                else if (normTitle.contains(normQ)) s += 65.0

                val coverage = if (activeTokens.isEmpty()) 0.0 else matched.toDouble() / activeTokens.size.toDouble()
                if (coverage >= 1.0) s += 45.0
                s += matched * 14.0

                if (trailerJunkRegex.containsMatchIn(item.title)) s -= 150.0
                if (item.source == "piped") s -= 30.0
                if (item.source == "archive") s -= 15.0
                if (item.posterUrl.isNotBlank()) s += 4.0
                item to s
            }
            .sortedByDescending { it.second }
            .map { it.first }
    }
}
