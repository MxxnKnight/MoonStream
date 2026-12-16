package com.moon.moonstream.index.match

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Phase 3 metadata matcher — written fresh for MoonStream.
 *
 * Resolution order (learned from NoxMedia / TeleStremio patterns):
 *  1. IMDb id in the filename/caption — exact, trusted over any search.
 *  2. Anime: Kitsu (no key) → Jikan / MyAnimeList (no key).
 *  3. TMDB search — only when the user pasted an API key in Settings.
 *  4. Series: TVmaze (no key) — TV-focused, returns an IMDb id.
 *  5. Cinemeta — free, no key needed.
 *  6. OMDb — last resort, only when the user saved a key (1,000/day cap).
 *  7. Nothing matched → null, and the caller still indexes the entry with
 *     its parsed title/year (title-only entry).
 *
 * Uses only HttpURLConnection + org.json — no extra dependencies.
 * Never throws for network trouble: any failure returns null.
 */
data class EnrichedMeta(
    val title: String,
    val year: String?,
    val overview: String?,
    val posterUrl: String?,
    /** Landscape backdrop (Cinemeta `background` / TMDB backdrop / Kitsu cover). */
    val backdropUrl: String? = null,
    val imdbId: String?,
    val tmdbId: Int?,
    /** Kitsu anime ID, for AniSkip intro lookup. Null for non-anime. */
    val kitsuId: String? = null,
    /** AniList anime ID, for AniSkip API (it needs AniList, not Kitsu). */
    val anilistId: String? = null,
    /** Genre names (e.g. ["Action", "Drama"]), for Watch Stats. Null when
     * the provider did not return any. */
    val genres: List<String>? = null,
    /** Original language ISO code (e.g. "ml", "en", "ko"), for Watch Stats
     * By language and for identifying Asian dramas. Null when the
     * provider did not return one. */
    val originalLanguage: String? = null,
    /** Country ISO code (e.g. "IN", "US", "KR"), for Watch Stats By
     * country. Null when the provider did not return one. */
    val country: String? = null,
    /** Provider adult / erotic flag for the 18+ tag + filter. */
    val isAdult: Boolean? = null,
    /** 0.0–1.0 match confidence. Below 0.75 the file goes to unmatched. */
    val confidence: Double = 1.0,
    /** Library row id when this result came from the local library (the
     * LINK sheet's local search). Null for provider results. Lets the
     * apply step attach to the EXACT entry the user tapped, instead of
     * re-guessing by title — a custom entry and a real show can share
     * a name (moon's 2026-11-16). */
    val mediaId: Long? = null,
)

/**
 * Language → most likely country, for movies: TMDB search returns
 * `original_language` but no country for movies (production countries
 * need a separate details call, which moon's rate limits can't afford
 * per title). For his library this is right — Malayalam/Hindi/Tamil /
 * Telugu are Indian, Korean is South Korea, and so on. English maps
 * to US (Hollywood is the bulk of it). TV uses TMDB `origin_country`
 * directly, which is exact.
 */
private val LANGUAGE_TO_COUNTRY = mapOf(
    "ml" to "IN", "hi" to "IN", "ta" to "IN", "te" to "IN", "kn" to "IN",
    "bn" to "IN", "mr" to "IN", "pa" to "IN", "gu" to "IN", "or" to "IN",
    "en" to "US", "ko" to "KR", "ja" to "JP", "zh" to "CN", "th" to "TH",
    "es" to "ES", "fr" to "FR", "de" to "DE", "it" to "IT", "pt" to "BR",
    "ru" to "RU", "tr" to "TR", "ar" to "EG", "fa" to "IR", "id" to "ID",
    "ms" to "MY", "vi" to "VN", "tl" to "PH",
)

object MetadataMatcher {
    // TMDB genre ids (stable, same for movie and TV) → names. TMDB search
    // returns genre_ids, not names, so the map lives here (moon's 2026-11-10,
    // for Watch Stats Top Genres).
    private val TMDB_GENRES = mapOf(
        28 to "Action", 12 to "Adventure", 16 to "Animation", 35 to "Comedy",
        80 to "Crime", 99 to "Documentary", 18 to "Drama", 10751 to "Family",
        14 to "Fantasy", 36 to "History", 27 to "Horror", 10402 to "Music",
        9648 to "Mystery", 10749 to "Romance", 878 to "Sci-Fi", 10770 to "TV Movie",
        53 to "Thriller", 10752 to "War", 37 to "Western",
    )

    /** Map a TMDB genre_ids array to names (unknown ids dropped). */
    private fun tmdbGenres(obj: JSONObject): List<String>? {
        val arr = obj.optJSONArray("genre_ids") ?: return null
        return (0 until arr.length()).mapNotNull { TMDB_GENRES[arr.optInt(it)] }
            .takeIf { it.isNotEmpty() }
    }

    /** Country for a TMDB search result: TV has `origin_country`
     * (exact); movies don't, so fall back to the language map. */
    private fun tmdbCountry(obj: JSONObject, kind: String): String? {
        if (kind != "movie") {
            obj.optJSONArray("origin_country")?.optString(0)
                ?.takeIf { it.isNotBlank() }?.let { return it }
        }
        val lang = obj.optString("original_language").takeIf { it.isNotBlank() } ?: return null
        return LANGUAGE_TO_COUNTRY[lang]
    }

    // ---- Name → ISO code normalizers (moon's 2026-11-18) ----
    // TMDB stores ISO codes ("en", "US") and the stats screen + drama
    // detection expect codes — but Cinemeta/TVmaze/OMDb return full
    // names ("English", "United States"). Normalize at the matcher so
    // every provider stores the same shape. Unknown names pass through
    // as-is (the stats display shows them verbatim).
    private val LANGUAGE_NAME_TO_ISO = mapOf(
        "malayalam" to "ml", "english" to "en", "hindi" to "hi",
        "tamil" to "ta", "telugu" to "te", "kannada" to "kn",
        "bengali" to "bn", "marathi" to "mr", "korean" to "ko",
        "japanese" to "ja", "chinese" to "zh", "mandarin" to "zh",
        "cantonese" to "zh", "thai" to "th", "spanish" to "es",
        "french" to "fr", "german" to "de", "italian" to "it",
        "portuguese" to "pt", "russian" to "ru", "turkish" to "tr",
        "arabic" to "ar", "persian" to "fa", "farsi" to "fa",
        "indonesian" to "id", "malay" to "ms", "vietnamese" to "vi",
        "filipino" to "tl", "punjabi" to "pa", "gujarati" to "gu",
        "dutch" to "nl", "swedish" to "sv", "danish" to "da",
        "norwegian" to "no", "finnish" to "fi", "polish" to "pl",
        "ukrainian" to "uk", "hebrew" to "he", "urdu" to "ur",
    )
    private val COUNTRY_NAME_TO_ISO = mapOf(
        "india" to "IN", "united states" to "US", "usa" to "US",
        "united states of america" to "US", "south korea" to "KR",
        "korea" to "KR", "japan" to "JP", "china" to "CN",
        "united kingdom" to "GB", "uk" to "GB", "great britain" to "GB",
        "england" to "GB", "thailand" to "TH", "spain" to "ES",
        "france" to "FR", "germany" to "DE", "italy" to "IT",
        "brazil" to "BR", "russia" to "RU", "turkey" to "TR",
        "egypt" to "EG", "iran" to "IR", "indonesia" to "ID",
        "malaysia" to "MY", "vietnam" to "VN", "philippines" to "PH",
        "canada" to "CA", "australia" to "AU", "mexico" to "MX",
        "netherlands" to "NL", "sweden" to "SE", "norway" to "NO",
        "denmark" to "DK", "finland" to "FI", "poland" to "PL",
        "ukraine" to "UA", "pakistan" to "PK", "bangladesh" to "BD",
        "sri lanka" to "LK", "nepal" to "NP", "taiwan" to "TW",
        "hong kong" to "HK", "singapore" to "SG", "new zealand" to "NZ",
        "south africa" to "ZA", "nigeria" to "NG", "kenya" to "KE",
        "argentina" to "AR", "chile" to "CL", "colombia" to "CO",
        "peru" to "PE", "portugal" to "PT", "greece" to "GR",
        "israel" to "IL", "iraq" to "IQ", "afghanistan" to "AF",
        "cambodia" to "KH", "laos" to "LA", "myanmar" to "MM",
        "burma" to "MM", "mongolia" to "MN",
    )
    /** Full language name ("English") → ISO 639-1 ("en"); a code or unknown name passes through. */
    private fun isoLanguage(name: String?): String? {
        val n = name?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (n.length == 2) return n.lowercase()
        return LANGUAGE_NAME_TO_ISO[n.lowercase()] ?: n
    }
    /** Full country name ("United States") → ISO 3166-1 ("US"); a code or unknown name passes through. */
    private fun isoCountry(name: String?): String? {
        val n = name?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (n.length == 2) return n.uppercase()
        return COUNTRY_NAME_TO_ISO[n.lowercase()] ?: n
    }
    private fun adultFromGenres(genres: List<String>?): Boolean =
        genres.orEmpty().any {
            it.trim().lowercase() in setOf("erotic", "erotica", "hentai", "adult")
        }

    /** A JSON array of genre name strings → list, or null when empty. */
    private fun jsonGenres(obj: JSONObject, key: String = "genres"): List<String>? {
        val arr = obj.optJSONArray(key) ?: return null
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            .takeIf { it.isNotEmpty() }
    }
    private const val TAG = "MetadataMatcher"
    private const val UA = "MoonStream/1.0"
    /** A title this similar is a clear match — a wrong filename year must not veto it. */
    private const val STRONG_TITLE_SIM = 0.85
    private const val TIMEOUT_MS = 8_000
    private const val TMDB_IMG = "https://image.tmdb.org/t/p/w500"

    /**
     * Best-effort metadata for a parsed title.
     * @param type "movie", "series" or "anime"
     */
    fun match(
        title: String,
        year: String?,
        type: String,
        isAnime: Boolean,
        tmdbKey: String,
        hasEpisode: Boolean = false,
        imdbId: String? = null,
        omdbKey: String = "",
    ): EnrichedMeta? {
        // An IMDb id in the filename/caption is exact — but only if it is
        // the RIGHT id. Cross-check the title it resolves to against the
        // parsed title: a wrong/pasted id must not beat a good title
        // search. If the two titles share almost nothing, ignore the id
        // and fall through to the title search below.
        if (!imdbId.isNullOrBlank()) {
            val first = if (type == "movie") "movie" else "series"
            val second = if (first == "movie") "series" else "movie"
            val byId = lookupByImdb(imdbId, first) ?: lookupByImdb(imdbId, second)
            if (byId != null) {
                if (similarity(title, byId.title) >= 0.30) {
                    com.moon.moonstream.util.AppLog.i("MATCH", "'$title' → IMDb id $imdbId: ${byId.title}")
                    return byId.copy(confidence = 1.0)
                }
                com.moon.moonstream.util.AppLog.w(
                    "MATCH",
                    "IMDb id $imdbId resolved to '${byId.title}' but parsed title is '$title' — ignoring the id, searching by title",
                )
            }
        }
        if (title.isBlank()) return null
        return try {
            // Best provider wins, not the first one: a weak hit from an
            // early provider must not block a strong hit from a later one.
            // Return early only on a strong match (>= 0.75, the indexing
            // bar); otherwise keep the best and try the next provider.
            // This only costs extra calls for titles that would go to
            // unmatched anyway — strong matches still return at once.
            var best: EnrichedMeta? = null
            fun consider(provider: String, candidate: EnrichedMeta?): EnrichedMeta? {
                if (candidate == null) return null
                com.moon.moonstream.util.AppLog.i(
                    "MATCH",
                    "'$title' → $provider: ${candidate.title} (${"%.2f".format(candidate.confidence)})",
                )
                val cur = best
                if (cur == null || candidate.confidence > cur.confidence) best = candidate
                return if (candidate.confidence >= 0.75) candidate else null
            }
            // Anime first: Kitsu needs no key and knows anime best.
            if (isAnime || type == "anime") {
                consider("Kitsu", tryKitsu(title, preferSeries = hasEpisode))?.let { return it }
                // Kitsu missed it — Jikan (MyAnimeList, no key) is the anime fallback.
                consider("Jikan", tryJikan(title))?.let { return it }
            }
            if (tmdbKey.isNotBlank()) {
                consider("TMDB", tryTmdb(title, year, type, tmdbKey))?.let { return it }
            }
            // Series fallback: TVmaze is keyless and TV-focused (episode
            // lists, air dates, and an IMDb id per show).
            if (type == "series") {
                consider("TVmaze", tryTvMaze(title, year))?.let { return it }
            }
            consider("Cinemeta", tryCinemeta(title, type, year))?.let { return it }
            // Last resort: OMDb, only when the user saved a key — the free
            // tier is capped at 1,000 calls/day.
            if (omdbKey.isNotBlank()) {
                consider("OMDb", tryOmdb(title, year, type, omdbKey))?.let { return it }
            }
            // Series prefix fallback (moon's 2026-11-09, guarded): a title
            // with a season subtitle ("YOLO Crystal Fantasy") scores too
            // low against the provider's bare name ("YOLO"). Retry with
            // fewer words, but only a strong, year-checked match wins.
            if ((best == null || best.confidence < 0.75) && type == "series") {
                val prefix = tryPrefixFallback(title, year)
                if (prefix != null && (best == null || prefix.confidence > best.confidence)) {
                    best = prefix
                }
            }
            if (best == null) {
                com.moon.moonstream.util.AppLog.w("MATCH", "No match for '$title'")
            }
            best
        } catch (e: Exception) {
            Log.d(TAG, "match failed for '$title': ${e.message}")
            com.moon.moonstream.util.AppLog.e("MATCH", "'$title' failed: ${e.message}")
            null
        }
    }

    /**
     * Auto-detect: is this title an anime? (moon's 2026-11-07)
     * Checks Kitsu (the anime database). Returns true only on a strong
     * title match (confidence >= 0.75, the same bar as indexing) so a
     * vaguely-similar non-anime title never flips to the Anime tab.
     * Covers anime series AND anime movies — Kitsu lists both.
     * Year check (moon's 2026-11-22): when the filename carries a year,
     * it must be within 1 of the Kitsu entry's year — a movie sharing
     * its title with an anime from another decade ("Who Am I" 1998 vs
     * the 2012 MMD video) is a different work, not anime. No year on
     * either side means no check, as before.
     * Never throws — any failure means "not anime".
     */
    fun isAnimeTitle(
        title: String,
        hasEpisode: Boolean = false,
        year: String? = null,
    ): Boolean {
        if (title.isBlank()) return false
        return try {
            // resolveIds=false: the auto-detect only needs the confidence,
            // so it skips the extra Kitsu→AniList lookup per title.
            val candidate = tryKitsu(title, preferSeries = hasEpisode, resolveIds = false)
            if ((candidate?.confidence ?: 0.0) < 0.75) return false
            val wantYear = year?.take(4)?.toIntOrNull()
            val candYear = candidate?.year?.take(4)?.toIntOrNull()
            if (wantYear != null && candYear != null &&
                kotlin.math.abs(candYear - wantYear) > 1
            ) {
                return false
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    // ---------- TMDB ----------

    private fun tryTmdb(
        title: String,
        year: String?,
        type: String,
        key: String,
    ): EnrichedMeta? {
        val kind = if (type == "movie") "movie" else "tv"
        val q = URLEncoder.encode(title, "UTF-8")
        val yearParam = if (!year.isNullOrBlank()) "&year=$year" else ""
        val url =
            "https://api.themoviedb.org/3/search/$kind?api_key=$key&query=$q$yearParam&language=en-US"
        val root = getJson(url) ?: return null
        val results = root.optJSONArray("results") ?: return null

        var best: JSONObject? = null
        var bestScore = 0.55 // similarity floor
        for (i in 0 until results.length()) {
            val obj = results.optJSONObject(i) ?: continue
            val name = obj.optString(if (kind == "movie") "title" else "name")
            val score = similarity(title, name)
            // Prefer exact-year matches when we know the year.
            // NoxMedia-style year signal: strong boost for exact year,
            // penalty for a clearly different year.
            val adjusted = if (!year.isNullOrBlank()) {
                val d = obj.optString(if (kind == "movie") "release_date" else "first_air_date")
                val candYear = d.take(4).toIntOrNull()
                val wantYear = year.take(4).toIntOrNull()
                when {
                    candYear == null || wantYear == null -> score
                    candYear == wantYear -> score + 0.35
                    // A near-exact title must not be killed by a wrong year:
                    // the filename year is often the upload/re-release year,
                    // not the release year. The year breaks ties between
                    // similar titles; it does not veto a clear match.
                    kotlin.math.abs(candYear - wantYear) > 1 && score < STRONG_TITLE_SIM -> score - 0.35
                    else -> score
                }
            } else score
            if (adjusted > bestScore) {
                bestScore = adjusted
                best = obj
            }
        }
        best ?: return null

        val tmdbId = best.optInt("id", -1).takeIf { it > 0 } ?: return null
        val name = best.optString(if (kind == "movie") "title" else "name")
        val date = best.optString(if (kind == "movie") "release_date" else "first_air_date")
        val poster = best.optString("poster_path").takeIf { it.isNotBlank() }
            ?.let { "$TMDB_IMG$it" }
        val backdrop = best.optString("backdrop_path").takeIf { it.isNotBlank() }
            ?.let { "https://image.tmdb.org/t/p/w780$it" }

        // Resolve the IMDb id for the Cinemeta/Stremio side of the world.
        val imdbId = getJson(
            "https://api.themoviedb.org/3/$kind/$tmdbId/external_ids?api_key=$key",
        )?.optString("imdb_id")?.takeIf { it.startsWith("tt") }

        return EnrichedMeta(
            title = name.ifBlank { title },
            year = Regex("""^(\d{4})""").find(date)?.groupValues?.get(1) ?: year,
            overview = best.optString("overview").takeIf { it.isNotBlank() },
            posterUrl = poster,
            backdropUrl = backdrop,
            imdbId = imdbId,
            tmdbId = tmdbId,
            genres = tmdbGenres(best),
            originalLanguage = best.optString("original_language").takeIf { it.isNotBlank() },
            country = tmdbCountry(best, kind),
            isAdult = best.optBoolean("adult") || adultFromGenres(tmdbGenres(best)),
            confidence = bestScore.coerceIn(0.0, 1.0),
        )
    }

    // ---------- Kitsu (anime, no key) ----------

    /**
     * Search-as-you-type results for the Metadata Fix sheet. Returns up to
     * [limit] candidates with posters; never throws.
     */
    fun searchTitles(
        query: String,
        type: String,
        isAnime: Boolean,
        tmdbKey: String,
        limit: Int = 8,
    ): List<EnrichedMeta> {
        if (query.isBlank()) return emptyList()
        // Direct IMDb ID lookup (like NoxMedia): "tt0320661" → fetch directly.
        val imdbMatch = Regex("^tt\\d+$").find(query.trim())
        if (imdbMatch != null) {
            val direct = try { lookupByImdb(imdbMatch.value, type) } catch (e: Exception) { null }
            if (direct != null) return listOf(direct)
        }
        return try {
            if (isAnime) {
                // Kitsu only knows anime; if it finds nothing (entry flagged
                // anime by mistake, or Kitsu down) fall back to Cinemeta.
                searchKitsu(query, limit).ifEmpty { searchCinemeta(query, "series", limit) }
            } else {
                // Try TMDB first (when key set), ALWAYS fall back to Cinemeta.
                // Both are tried; results merged with TMDB first.
                val tmdb = if (tmdbKey.isNotBlank()) {
                    try { searchTmdb(query, type, tmdbKey, limit) }
                    catch (e: Exception) {
                        Log.d(TAG, "TMDB search failed: ${e.message}")
                        emptyList()
                    }
                } else emptyList()
                val cinemeta = try { searchCinemeta(query, type, limit) }
                    catch (e: Exception) {
                        Log.d(TAG, "Cinemeta search failed: ${e.message}")
                        emptyList()
                    }
                // Merge: TMDB first, then Cinemeta results not already present.
                val seen = tmdb.map { it.title.lowercase() }.toMutableSet()
                val merged = tmdb.toMutableList()
                for (c in cinemeta) {
                    if (c.title.lowercase() !in seen) {
                        merged.add(c)
                        seen.add(c.title.lowercase())
                    }
                    if (merged.size >= limit) break
                }
                merged
            }
        } catch (e: Exception) {
            Log.d(TAG, "search failed for '$query': ${e.message}")
            emptyList()
        }
    }

    /**
     * Direct lookup by IMDb ID via Cinemeta (no key needed).
     * Used when the user pastes "tt1234567" like in NoxMedia.
     */
    private fun lookupByImdb(imdbId: String, type: String): EnrichedMeta? {
        val kind = if (type == "movie") "movie" else "series"
        val root = getJson("https://v3-cinemeta.strem.io/meta/$kind/$imdbId.json")
            ?.optJSONObject("meta") ?: return null
        val name = root.optString("name").takeIf { it.isNotBlank() } ?: return null
        return EnrichedMeta(
            title = name,
            year = Regex("""^(\d{4})""").find(root.optString("releaseInfo"))?.groupValues?.get(1),
            overview = root.optString("description").takeIf { it.isNotBlank() },
            posterUrl = root.optString("poster").takeIf { it.isNotBlank() },
            backdropUrl = root.optString("background").takeIf { it.isNotBlank() },
            imdbId = imdbId,
            tmdbId = null,
            // Stats fields (moon's 2026-11-18): Cinemeta's meta response
            // carries genres + country — the old code never read them, so
            // the play-time refresh "filled" nothing for IMDb-id entries.
            genres = jsonGenres(root),
            country = isoCountry(root.optString("country")),
            isAdult = adultFromGenres(jsonGenres(root)),
            confidence = 1.0, // direct ID lookup = highest confidence
        )
    }

    /**
     * Cinemeta (Stremio's free metadata API) — no API key needed.
     * Search via the catalog endpoint:
     * https://v3-cinemeta.strem.io/catalog/{movie|series}/top/search={query}.json
     */
    private fun searchCinemeta(query: String, type: String, limit: Int): List<EnrichedMeta> {
        val kind = if (type == "movie") "movie" else "series"
        // Path segment, not a query string: a space must be %20 ('+' would be
        // searched literally, so multi-word titles returned nothing).
        val q = URLEncoder.encode(query.trim(), "UTF-8").replace("+", "%20")
        val root = getJson("https://v3-cinemeta.strem.io/catalog/$kind/top/search=$q.json")
            ?: return emptyList()
        val metas = root.optJSONArray("metas") ?: return emptyList()
        return (0 until minOf(metas.length(), limit)).mapNotNull { i ->
            val obj = metas.optJSONObject(i) ?: return@mapNotNull null
            val name = obj.optString("name")
            if (name.isBlank()) return@mapNotNull null
            EnrichedMeta(
                title = name,
                year = Regex("""^(\d{4})""").find(obj.optString("releaseInfo"))
                    ?.groupValues?.get(1),
                overview = obj.optString("description").takeIf { it.isNotBlank() },
                posterUrl = obj.optString("poster").takeIf { it.isNotBlank() },
            backdropUrl = obj.optString("background").takeIf { it.isNotBlank() },
                imdbId = obj.optString("id").takeIf { it.startsWith("tt") },
                tmdbId = null,
                genres = obj.optJSONArray("genres")?.let { arr ->
                    (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
                        .takeIf { it.isNotEmpty() }
                },
                isAdult = adultFromGenres(
                    obj.optJSONArray("genres")?.let { arr ->
                        (0 until arr.length()).map { arr.optString(it) }
                    },
                ),
                // Cinemeta catalog is already ranked by relevance; use title
                // similarity as the confidence.
                confidence = similarity(query, name).coerceIn(0.0, 1.0),
            )
        }
    }

    private fun searchTmdb(
        title: String,
        type: String,
        key: String,
        limit: Int,
    ): List<EnrichedMeta> {
        val kind = if (type == "movie") "movie" else "tv"
        val q = URLEncoder.encode(title, "UTF-8")
        val root =
            getJson("https://api.themoviedb.org/3/search/$kind?api_key=$key&query=$q&language=en-US")
                ?: return emptyList()
        val results = root.optJSONArray("results") ?: return emptyList()
        return (0 until minOf(results.length(), limit)).mapNotNull { i ->
            val obj = results.optJSONObject(i) ?: return@mapNotNull null
            val name = obj.optString(if (kind == "movie") "title" else "name")
            if (name.isBlank()) return@mapNotNull null
            val date = obj.optString(if (kind == "movie") "release_date" else "first_air_date")
            val poster = obj.optString("poster_path").takeIf { it.isNotBlank() }
                ?.let { "$TMDB_IMG$it" }
            EnrichedMeta(
                title = name,
                year = Regex("""^(\d{4})""").find(date)?.groupValues?.get(1),
                overview = obj.optString("overview").takeIf { it.isNotBlank() },
                posterUrl = poster,
                imdbId = null, // resolved on Apply via match(), not per-row
                tmdbId = obj.optInt("id", -1).takeIf { it > 0 },
                genres = tmdbGenres(obj),
                originalLanguage = obj.optString("original_language").takeIf { it.isNotBlank() },
                country = tmdbCountry(obj, kind),
                isAdult = obj.optBoolean("adult") || adultFromGenres(tmdbGenres(obj)),
            )
        }
    }

    private fun searchKitsu(query: String, limit: Int): List<EnrichedMeta> {
        val q = URLEncoder.encode(query, "UTF-8")
        val root = getJson(
            "https://kitsu.io/api/edge/anime?filter[text]=$q&page[limit]=$limit",
            mapOf("Accept" to "application/vnd.api+json"),
        ) ?: return emptyList()
        val data = root.optJSONArray("data") ?: return emptyList()
        return (0 until minOf(data.length(), limit)).mapNotNull { i ->
            val item = data.optJSONObject(i) ?: return@mapNotNull null
            val kitsuId = item.optString("id").takeIf { it.isNotBlank() }
            // Map Kitsu → AniList (AniSkip needs AniList IDs).
            val anilistId = kitsuId?.let { lookupAnilistId(it) }
            val attr = item.optJSONObject("attributes")
                ?: return@mapNotNull null
            // Prefer the English title (moon's 2026-11-15): Kitsu's
            // canonical title is the romanized Japanese name for some
            // anime, while titles.en has the English name. Fall back
            // to the canonical title when there is no English one.
            val titles = attr.optJSONObject("titles")
            val name = titles?.optString("en")?.takeIf { it.isNotBlank() }
                ?: titles?.optString("en_us")?.takeIf { it.isNotBlank() }
                ?: attr.optString("canonicalTitle").takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val poster = attr.optJSONObject("posterImage")?.optString("large")
                ?.takeIf { it.isNotBlank() }
            val cover = attr.optJSONObject("coverImage")?.optString("large")
                ?.takeIf { it.isNotBlank() }
            EnrichedMeta(
                title = name,
                year = Regex("""^(\d{4})""").find(attr.optString("startDate"))
                    ?.groupValues?.get(1),
                overview = attr.optString("synopsis").takeIf { it.isNotBlank() },
                posterUrl = poster,
                backdropUrl = cover,
                imdbId = null,
                tmdbId = null,
                kitsuId = kitsuId,
                anilistId = anilistId,
            )
        }
    }

    /** Maps a Kitsu anime ID → AniList ID via Kitsu's mappings endpoint. */
    private fun lookupAnilistId(kitsuId: String): String? {
        return try {
            val root = getJson(
                "https://kitsu.io/api/edge/anime/$kitsuId/mappings?filter[externalSite]=anilist/anime",
                mapOf("Accept" to "application/vnd.api+json"),
            ) ?: return null
            val data = root.optJSONArray("data") ?: return null
            for (i in 0 until data.length()) {
                val extId = data.optJSONObject(i)?.optString("externalId")
                    ?.takeIf { it.isNotBlank() }
                if (extId != null) return extId
            }
            null
        } catch (e: Exception) {
            com.moon.moonstream.util.AppLog.w("MATCH", "Kitsu→AniList failed: ${e.message}")
            null
        }
    }

    private fun tryCinemeta(title: String, type: String, year: String? = null): EnrichedMeta? {
        // Look at several candidates (not just the first), score them by title
        // similarity AND year, and try a couple of query variants - like
        // Telegram-Stremio's resolver.
        val wantYear = year?.take(4)?.toIntOrNull()
        val variants = linkedSetOf(title.trim())
        title.replace(Regex("(?i)^(the|a|an)\\s+"), "").trim()
            .takeIf { it.isNotBlank() }?.let { variants += it }
        if (wantYear != null) variants += "${title.trim()} $wantYear"

        var best: EnrichedMeta? = null
        var bestScore = 0.0
        val seen = HashSet<String>()
        for (q in variants) {
            for (r in searchCinemeta(q, type, 8)) {
                val id = r.imdbId ?: continue
                if (!seen.add(id)) continue
                val sim = similarity(title, r.title)
                val candYear = r.year?.toIntOrNull()
                val score = if (wantYear == null || candYear == null) {
                    sim
                } else if (type == "movie") {
                    when (val d = kotlin.math.abs(wantYear - candYear)) {
                        0 -> sim + 0.20
                        1 -> sim + 0.07
                        // Same rule as TMDB: a near-exact title is not
                        // dragged down by a wrong year.
                        else -> if (sim >= STRONG_TITLE_SIM) sim else sim - 0.10 * (d - 1)
                    }
                } else {
                    // Series year = premiere year; a file can't predate it.
                    when {
                        // Same rule as TMDB: a near-exact title is not
                        // vetoed by a wrong year.
                        wantYear < candYear - 1 && sim < STRONG_TITLE_SIM -> sim - 0.20
                        wantYear == candYear -> sim + 0.10
                        else -> sim
                    }
                }
                if (score > bestScore) {
                    bestScore = score
                    best = r.copy(confidence = score.coerceIn(0.0, 1.0))
                }
            }
            if (bestScore >= 0.95) break
        }
        return best?.takeIf { bestScore >= 0.55 }
    }

    // ---------- TVmaze (TV only, no key) ----------
    // Keyless TV metadata: episode lists, air dates, cast, and an IMDb id
    // per show. Series fallback when TMDB has no key or no match.
    // Rate limit ~20 calls / 10s per IP; the per-run match cache means
    // one call per distinct title, so a normal scan stays well under it.
    private fun tryTvMaze(title: String, year: String?): EnrichedMeta? {
        val q = URLEncoder.encode(title, "UTF-8")
        val arr = getJsonArray("https://api.tvmaze.com/search/shows?q=$q") ?: return null
        val wantYear = year?.take(4)?.toIntOrNull()
        var best: EnrichedMeta? = null
        var bestScore = 0.55
        for (i in 0 until arr.length()) {
            val show = arr.optJSONObject(i)?.optJSONObject("show") ?: continue
            val name = show.optString("name").takeIf { it.isNotBlank() } ?: continue
            val sim = similarity(title, name)
            val candYear = show.optString("premiered").take(4).toIntOrNull()
            val score = if (wantYear == null || candYear == null) sim
            else if (candYear == wantYear) sim + 0.35
            // Same rule as TMDB: a near-exact title is not vetoed by a wrong year.
            else if (kotlin.math.abs(candYear - wantYear) > 1 && sim < STRONG_TITLE_SIM) sim - 0.35
            else sim
            if (score > bestScore) {
                bestScore = score
                val image = show.optJSONObject("image")
                val poster = image?.optString("medium")?.takeIf { it.isNotBlank() }
                    ?: image?.optString("original")?.takeIf { it.isNotBlank() }
                // TVmaze summaries are HTML (<p>, <b>…) — strip the tags.
                val summary = show.optString("summary").takeIf { it.isNotBlank() }
                    ?.replace(Regex("<[^>]*>"), "")?.trim()?.takeIf { it.isNotBlank() }
                val imdb = show.optJSONObject("externals")?.optString("imdb")
                    ?.takeIf { it.startsWith("tt") }
                // Stats fields (moon's 2026-11-18): TVmaze sends genres,
                // language ("English") and network country — read them so
                // series plays fill the stats breakdowns.
                val tvCountryObj = show.optJSONObject("network")?.optJSONObject("country")
                    ?: show.optJSONObject("webChannel")?.optJSONObject("country")
                val tvCountry = tvCountryObj?.optString("code")?.takeIf { it.isNotBlank() }
                    ?: isoCountry(tvCountryObj?.optString("name"))
                best = EnrichedMeta(
                    title = name,
                    year = candYear?.toString(),
                    overview = summary,
                    posterUrl = poster,
                    backdropUrl = null,
                    imdbId = imdb,
                    tmdbId = null,
                    genres = jsonGenres(show),
                    originalLanguage = isoLanguage(show.optString("language")),
                    country = tvCountry,
                    isAdult = adultFromGenres(jsonGenres(show)),
                    confidence = score.coerceIn(0.0, 1.0),
                )
            }
        }
        return best
    }

    /**
     * Series prefix fallback (moon's 2026-11-09): when the full title scores
     * below the bar, retry with trailing words dropped ("YOLO Crystal
     * Fantasy" -> "YOLO Crystal" -> "YOLO"). Guarded, because a short
     * prefix can match the wrong show: a prefix is accepted only on a
     * strong similarity AND a matching year (when the file has one, within
     * a year), and a single provider's hit needs a very strong similarity
     * while two providers agreeing on the same title is enough at the
     * normal bar. The file's language tag is NOT used here — it describes
     * the audio/dub, not the show, so it can't confirm the title.
     */
    private fun tryPrefixFallback(title: String, year: String?): EnrichedMeta? {
        val words = title.trim().split(Regex("""\s+""")).filter { it.isNotBlank() }
        if (words.size < 2) return null
        val wantYear = year?.take(4)?.toIntOrNull()
        fun yearOk(candYear: String?): Boolean {
            val cy = candYear?.take(4)?.toIntOrNull() ?: return true
            if (wantYear == null) return true
            return kotlin.math.abs(cy - wantYear) <= 1
        }
        for (len in words.size - 1 downTo 1) {
            val prefix = words.take(len).joinToString(" ")
            if (prefix.isBlank()) continue
            val cinemeta = tryCinemeta(prefix, "series", year)
            val tvmaze = tryTvMaze(prefix, year)
            val agree = cinemeta != null && tvmaze != null &&
                normalizeTitle(cinemeta.title) == normalizeTitle(tvmaze.title)
            // Two providers agreeing on the same title: normal bar.
            if (agree && cinemeta != null) {
                if (cinemeta.confidence >= 0.75 && yearOk(cinemeta.year)) {
                    com.moon.moonstream.util.AppLog.i(
                        "MATCH",
                        "'$title' prefix '$prefix' -> ${cinemeta.title} (two providers agree)",
                    )
                    return cinemeta
                }
            }
            // One provider alone: needs a very strong similarity.
            val single = cinemeta ?: tvmaze
            if (single != null && single.confidence >= 0.85 && yearOk(single.year)) {
                com.moon.moonstream.util.AppLog.i(
                    "MATCH",
                    "'$title' prefix '$prefix' -> ${single.title} (single provider, strong)",
                )
                return single
            }
        }
        return null
    }

    // ---------- Jikan (MyAnimeList, anime, no key) ----------
    // Free MyAnimeList API, no key. 3 req/s and 60 req/min; as a
    // fallback (only called when Kitsu finds nothing) and with the
    // per-run match cache, a normal scan stays under it.
    private fun tryJikan(title: String): EnrichedMeta? {
        val q = URLEncoder.encode(title, "UTF-8")
        val root = getJson("https://api.jikan.moe/v4/anime?q=$q&limit=5") ?: return null
        val data = root.optJSONArray("data") ?: return null
        var best: EnrichedMeta? = null
        var bestScore = 0.55
        var bestTitle = ""
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            val candidates = listOfNotNull(
                item.optString("title"),
                item.optString("title_english"),
            ).filter { it.isNotBlank() }
            for (c in candidates) {
                val s = similarity(title, c)
                if (s > bestScore) {
                    bestScore = s
                    // Save the English title when MAL has one (moon's
                    // 2026-11-15): its main title is the romanized
                    // Japanese name. Matching still scores both names;
                    // only the saved name prefers English.
                    bestTitle = item.optString("title_english")
                        .takeIf { it.isNotBlank() } ?: c
                    val images = item.optJSONObject("images")?.optJSONObject("jpg")
                    val poster = images?.optString("large_image_url")?.takeIf { it.isNotBlank() }
                        ?: images?.optString("image_url")?.takeIf { it.isNotBlank() }
                    val y = item.optInt("year", -1).takeIf { it > 0 }?.toString()
                    // Stats fields (moon's 2026-11-18): Jikan sends genres;
                    // anime is Japanese by definition (same as Kitsu).
                    val jikanGenres = listOf("genres", "explicit_genres")
                        .flatMap { key ->
                            item.optJSONArray(key)?.let { arr ->
                                (0 until arr.length()).mapNotNull {
                                    arr.optJSONObject(it)?.optString("name")
                                        ?.takeIf { s -> s.isNotBlank() }
                                }
                            }.orEmpty()
                        }.distinct().takeIf { it.isNotEmpty() }
                    best = EnrichedMeta(
                        title = bestTitle,
                        year = y,
                        overview = item.optString("synopsis").takeIf { it.isNotBlank() },
                        posterUrl = poster,
                        backdropUrl = null,
                        imdbId = null,
                        tmdbId = null,
                        genres = jikanGenres,
                        originalLanguage = "ja",
                        country = "JP",
                        isAdult = item.optString("rating").startsWith("Rx") ||
                            adultFromGenres(jikanGenres),
                        confidence = s.coerceIn(0.0, 1.0),
                    )
                }
            }
        }
        return best
    }

    // ---------- OMDb (last resort, free key, 1,000 calls/day) ----------
    // IMDb + Rotten Tomatoes + Metacritic in one call. Only used as a
    // last resort (after Cinemeta) and only when the user saved a key,
    // because the free tier is capped at 1,000 calls/day. The per-run
    // match cache means one call per distinct title.
    private fun tryOmdb(title: String, year: String?, type: String, apiKey: String): EnrichedMeta? {
        if (apiKey.isBlank()) return null
        val q = URLEncoder.encode(title, "UTF-8")
        val yearParam = if (!year.isNullOrBlank()) "&y=${year.take(4)}" else ""
        val kind = if (type == "movie") "movie" else "series"
        val root = getJson("https://www.omdbapi.com/?apikey=$apiKey&t=$q$yearParam&type=$kind")
            ?: return null
        if (!root.optString("Response").equals("True", ignoreCase = true)) return null
        val name = root.optString("Title").takeIf { it.isNotBlank() && it != "N/A" } ?: return null
        val sim = similarity(title, name)
        if (sim < 0.55) return null
        val imdb = root.optString("imdbID").takeIf { it.startsWith("tt") }
        val poster = root.optString("Poster").takeIf { it.isNotBlank() && it != "N/A" }
        val plot = root.optString("Plot").takeIf { it.isNotBlank() && it != "N/A" }
        // OMDb series years can be a range ("2019–2023") — take the start.
        val y = root.optString("Year").take(4).toIntOrNull()?.toString() ?: year?.take(4)
        // Stats fields (moon's 2026-11-18): OMDb sends Genre/Language/
        // Country as comma lists — genres all of them, language + country
        // the first (primary) one, normalized to ISO codes.
        val omdbGenres = root.optString("Genre").takeIf { it.isNotBlank() && it != "N/A" }
            ?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }?.takeIf { it.isNotEmpty() }
        val omdbLang = isoLanguage(
            root.optString("Language").takeIf { it.isNotBlank() && it != "N/A" }
                ?.split(",")?.firstOrNull(),
        )
        val omdbCountry = isoCountry(
            root.optString("Country").takeIf { it.isNotBlank() && it != "N/A" }
                ?.split(",")?.firstOrNull(),
        )
        return EnrichedMeta(
            title = name,
            year = y,
            overview = plot,
            posterUrl = poster,
            backdropUrl = null,
            imdbId = imdb,
            tmdbId = null,
            genres = omdbGenres,
            originalLanguage = omdbLang,
            country = omdbCountry,
            isAdult = root.optString("Rated").uppercase() in setOf("NC-17", "X") ||
                adultFromGenres(omdbGenres),
            confidence = sim.coerceIn(0.0, 1.0),
        )
    }

    private fun tryKitsu(
        title: String,
        preferSeries: Boolean = false,
        resolveIds: Boolean = true,
    ): EnrichedMeta? {
        val q = URLEncoder.encode(title, "UTF-8")
        val url = "https://kitsu.io/api/edge/anime?filter[text]=$q&page[limit]=5"
        val root = getJson(url, mapOf("Accept" to "application/vnd.api+json")) ?: return null
        val data = root.optJSONArray("data") ?: return null

        var best: JSONObject? = null
        var bestScore = 0.55
        var bestTitle = ""
        // The Kitsu id lives on the search-result item (not in attributes),
        // so track it alongside the best match — the automatic indexer
        // used to drop it, leaving kitsuId/anilistId blank in the DB and
        // AniSkip (which needs the AniList id) never called for anime.
        var bestKitsuId: String? = null
        for (i in 0 until data.length()) {
            val attr = data.optJSONObject(i)?.optJSONObject("attributes") ?: continue
            val candidates = listOfNotNull(
                attr.optString("canonicalTitle"),
                attr.optJSONObject("titles")?.optString("en"),
                attr.optJSONObject("titles")?.optString("en_us"),
                attr.optJSONObject("titles")?.optString("en_jp"),
            ).filter { it.isNotBlank() }
            // When the file has episode info, it's a series episode — never a
            // movie. Boost TV-type results so "Psycho-Pass" (TV) beats
            // "Psycho-Pass: The Movie". (moon's 2026-11-10, big-channel
            // export: 81 "Once Upon a Time" episodes all matched to the
            // anime MOVIE "Windaria" because its alt-title is "Once Upon
            // a Time" and scored 1.0 — the +0.15 TV boost couldn't beat
            // a perfect alt-title match. So a movie result is now skipped
            // outright for episode files, not just un-boosted.)
            val showType = attr.optString("showType", "")
            if (preferSeries && showType.equals("movie", ignoreCase = true)) continue
            val typeBoost = if (preferSeries && showType.equals("TV", ignoreCase = true)) 0.15 else 0.0
            for (c in candidates) {
                val s = similarity(title, c) + typeBoost
                if (s > bestScore) {
                    bestScore = s
                    best = attr
                    // Save the English title when one exists (moon's
                    // 2026-11-15): canonicalTitle is the romanized
                    // Japanese name for some anime ("Ore Dake Level Up
                    // na Ken" for Solo Leveling). Matching still scores
                    // every candidate above; only the saved name
                    // prefers English.
                    val titles = attr.optJSONObject("titles")
                    bestTitle = titles?.optString("en")?.takeIf { it.isNotBlank() }
                        ?: titles?.optString("en_us")?.takeIf { it.isNotBlank() }
                        ?: attr.optString("canonicalTitle").ifBlank { c }
                    bestKitsuId = data.optJSONObject(i)?.optString("id")
                        ?.takeIf { it.isNotBlank() }
                }
            }
        }
        best ?: return null

        val startDate = best.optString("startDate")
        val poster = best.optJSONObject("posterImage")?.optString("large")
            ?.takeIf { it.isNotBlank() }
        val cover = best.optJSONObject("coverImage")?.optString("large")
            ?.takeIf { it.isNotBlank() }
        // Map Kitsu → AniList (same as the manual search) so the DB gets
        // both ids and the player can call AniSkip. Skipped for the
        // auto-detect check (resolveIds=false), which only needs the
        // confidence and shouldn't pay for an extra lookup per title.
        val anilistId = if (resolveIds) bestKitsuId?.let { lookupAnilistId(it) } else null
        return EnrichedMeta(
            title = bestTitle.ifBlank { title },
            year = Regex("""^(\d{4})""").find(startDate)?.groupValues?.get(1),
            overview = best.optString("synopsis").takeIf { it.isNotBlank() },
            posterUrl = poster,
            backdropUrl = cover,
            imdbId = null,
            tmdbId = null,
            kitsuId = bestKitsuId,
            anilistId = anilistId,
            // Anime is Japanese by definition (Kitsu is an anime DB).
            originalLanguage = "ja",
            country = "JP",
            isAdult = best.optBoolean("nsfw") ||
                best.optString("ageRating").uppercase() == "R18",
            confidence = bestScore.coerceIn(0.0, 1.0),
        )
    }

    // ---------- Cinemeta (free IMDb-id enrichment, no key) ----------

    /** Fills poster/overview from Cinemeta when an IMDb id is known. */
    fun enrichFromCinemeta(meta: EnrichedMeta, type: String): EnrichedMeta {
        val imdb = meta.imdbId ?: return meta
        val kind = if (type == "movie") "movie" else "series"
        return try {
            val root = getJson("https://v3-cinemeta.strem.io/meta/$kind/$imdb.json")
                ?.optJSONObject("meta") ?: return meta
            meta.copy(
                posterUrl = meta.posterUrl
                    ?: root.optString("poster").takeIf { it.isNotBlank() },
                backdropUrl = meta.backdropUrl
                    ?: root.optString("background").takeIf { it.isNotBlank() },
                overview = meta.overview
                    ?: root.optString("description").takeIf { it.isNotBlank() },
                genres = meta.genres ?: jsonGenres(root),
                isAdult = meta.isAdult ?: adultFromGenres(jsonGenres(root)),
            )
        } catch (e: Exception) {
            Log.d(TAG, "cinemeta enrich failed: ${e.message}")
            meta
        }
    }

    /** Adult flag from Cinemeta genres by IMDb id (18+ backfill).
     *  Null when Cinemeta has nothing, so the entry retries later. */
    fun fetchAdultFlag(imdbId: String, type: String): Boolean? {
        val kind = if (type == "movie") "movie" else "series"
        return try {
            val root = getJson("https://v3-cinemeta.strem.io/meta/$kind/$imdbId.json")
                ?.optJSONObject("meta") ?: return null
            adultFromGenres(jsonGenres(root))
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Landscape backdrop URL for a title (Cinemeta `background`), or null.
     * Free, no key — one call per entry, cached in the DB by the caller.
     */
    fun fetchBackdrop(imdbId: String, type: String): String? {
        val kind = if (type == "movie") "movie" else "series"
        return try {
            getJson("https://v3-cinemeta.strem.io/meta/$kind/$imdbId.json")
                ?.optJSONObject("meta")
                ?.optString("background")?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            Log.d(TAG, "backdrop fetch failed: ${e.message}")
            null
        }
    }

    // ---------- helpers ----------

    private fun getJson(url: String, headers: Map<String, String> = emptyMap()): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", UA)
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                com.moon.moonstream.util.AppLog.w("MATCH", "HTTP ${conn.responseCode} from ${URL(url).host}")
                return null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            if (body.isBlank()) null else JSONObject(body)
        } catch (e: Exception) {
            Log.d(TAG, "GET failed $url: ${e.message}")
            com.moon.moonstream.util.AppLog.w("MATCH", "Request to ${runCatching { URL(url).host }.getOrDefault("?")} failed: ${e.javaClass.simpleName} ${e.message}")
            null
        } finally {
            conn?.disconnect()
        }
    }

    /** Same as getJson but for endpoints that return a top-level JSON array (TVmaze). */
    private fun getJsonArray(url: String, headers: Map<String, String> = emptyMap()): JSONArray? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", UA)
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                com.moon.moonstream.util.AppLog.w("MATCH", "HTTP ${conn.responseCode} from ${URL(url).host}")
                return null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            if (body.isBlank()) null else JSONArray(body)
        } catch (e: Exception) {
            Log.d(TAG, "GET failed $url: ${e.message}")
            null
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * 0.0–1.0 title similarity: half token-overlap, half edit distance.
     * Forgiving of word order ("Avengers Endgame" vs "Endgame Avengers").
     */
    fun similarity(a: String, b: String): Double {
        val x = normalizeTitle(a)
        val y = normalizeTitle(b)
        if (x.isEmpty() || y.isEmpty()) return 0.0
        if (x == y) return 1.0
        val xt = x.split(" ").toSet()
        val yt = y.split(" ").toSet()
        val jaccard = xt.intersect(yt).size.toDouble() / xt.union(yt).size
        // Sort the words so a reordered title ("Endgame Avengers") scores
        // the same as the original order — the edit distance must judge
        // the words themselves, not their order.
        val xs = x.split(" ").sorted().joinToString(" ")
        val ys = y.split(" ").sorted().joinToString(" ")
        val lev = 1.0 - levenshtein(xs, ys).toDouble() / maxOf(xs.length, ys.length)
        return jaccard * 0.5 + lev * 0.5
    }

    private fun normalizeTitle(t: String): String =
        t.lowercase()
            .replace(Regex("[''']"), "") // "Widow's" -> "widows", not "widow s"
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                curr[j] = minOf(
                    prev[j] + 1,
                    curr[j - 1] + 1,
                    prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1,
                )
            }
            val tmp = prev; prev = curr; curr = tmp
        }
        return prev[b.length]
    }
}
