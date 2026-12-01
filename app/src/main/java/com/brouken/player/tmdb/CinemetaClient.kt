package com.brouken.player.tmdb

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Normalizes a title string for comparison purposes.
 * Removes non-alphanumeric characters, normalizes case, and collapses whitespace.
 */
private fun normalizeTitle(title: String): String {
    return title.lowercase()
        .replace(Regex("""[^a-z0-9]"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
}

/**
 * Client for Stremio Cinemeta addon API
 * 
 * Cinemeta provides IMDB IDs for movies and series without requiring an API key.
 * 
 * API Endpoints:
 * - Search: /catalog/{type}/top/search={query}.json
 * - Meta: /meta/{type}/{imdbId}.json
 */
class CinemetaClient {
    enum class MediaType { MOVIE, SERIES }

    data class Identification(val imdbId: String, val mediaType: MediaType)
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
    private val json = Json { ignoreUnknownKeys = true }
    
    /**
     * Search for a show/movie and return its IMDB ID
     * 
     * @param baseUrl Cinemeta addon URL (e.g., "https://v3-cinemeta.strem.io")
     * @param type Content type ("movie" or "series")
     * @param query Search query (show name)
     * @return IMDB ID (e.g., "tt0903747") or null if not found
     */
    /**
     * Search for a show/movie and return its IMDB ID
     * 
     * @param baseUrl Cinemeta addon URL (e.g., "https://v3-cinemeta.strem.io")
     * @param type Content type ("movie" or "series")
     * @param query Search query (show name)
     * @param year Optional release year for verification
     * @return IMDB ID (e.g., "tt0903747") of best match or null
     */
    fun searchImdbId(baseUrl: String, type: String, query: String, year: Int? = null): String? {
        return try {
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val url = "${baseUrl.trimEnd('/')}/catalog/$type/top/search=$encodedQuery.json"
            
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Just-Player/1.0")
                .build()
            
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return null
                    val element = json.parseToJsonElement(body)
                    
                    if (element is JsonObject) {
                        val metas = element["metas"] as? JsonArray
                        if (metas != null && metas.isNotEmpty()) {
                            
                            var bestId: String? = null
                            var bestScore = -1
                            
                            for (item in metas) {
                                if (item !is JsonObject) continue
                                
                                val id = item["imdb_id"]?.jsonPrimitive?.contentOrNull
                                    ?: item["id"]?.jsonPrimitive?.contentOrNull
                                    ?: continue
                                
                                val title = item["name"]?.jsonPrimitive?.contentOrNull ?: ""
                                val releaseInfo = item["releaseInfo"]?.jsonPrimitive?.contentOrNull ?: ""
                                
                                // Extract year from releaseInfo (e.g. "2008-2013" -> 2008, "2023" -> 2023)
                                val metaYear = releaseInfo.take(4).toIntOrNull()
                                
                                val normTitle = normalizeTitle(title)
                                val normQuery = normalizeTitle(query)

                                // Identification fallback must match the complete title. A year
                                // alone is insufficient (for example, many unrelated 2026 titles).
                                if (normTitle != normQuery) continue

                                // When a year is available, require it too. Do not silently select
                                // another adaptation with the same title from a different year.
                                if (year != null && metaYear != year) continue

                                var score = 100
                                if (year != null) score += 100

                                if (score > bestScore) {
                                    bestScore = score
                                    bestId = id
                                }
                            }
                            
                            return bestId
                        }
                    }
                }
            }
            null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    
    /**
     * Get full metadata for a specific IMDB ID
     * Useful for getting episode lists, etc.
     * 
     * @param baseUrl Cinemeta addon URL
     * @param type Content type ("movie" or "series")
     * @param imdbId IMDB ID (e.g., "tt0903747")
     * @return JsonObject with metadata or null
     */
    fun getMeta(baseUrl: String, type: String, imdbId: String): JsonObject? {
        return try {
            val url = "${baseUrl.trimEnd('/')}/meta/$type/$imdbId.json"
            
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Just-Player/1.0")
                .build()
            
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return null
                    val element = json.parseToJsonElement(body)
                    
                    if (element is JsonObject) {
                        return element["meta"]?.jsonObject
                    }
                }
            }
            null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Validate media type and IMDb ID via Cinemeta metadata endpoint.
     * If expected title/year are supplied, metadata must match them. This rejects
     * Cinemeta's empty placeholder records for unknown or stale IMDb IDs.
     */
    fun validateImdbId(
        baseUrl: String,
        imdbId: String,
        expectedTitle: String? = null,
        expectedYear: Int? = null
    ): Identification? {
        return try {
            val movieMeta = getMeta(baseUrl, "movie", imdbId)
            if (matchesExpectedMetadata(movieMeta, expectedTitle, expectedYear)) {
                return Identification(imdbId, MediaType.MOVIE)
            }

            val seriesMeta = getMeta(baseUrl, "series", imdbId)
            if (matchesExpectedMetadata(seriesMeta, expectedTitle, expectedYear)) {
                return Identification(imdbId, MediaType.SERIES)
            }

            null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun matchesExpectedMetadata(
        meta: JsonObject?,
        expectedTitle: String?,
        expectedYear: Int?
    ): Boolean {
        if (meta == null) return false
        if (expectedTitle == null && expectedYear == null) return true

        val metaTitle = meta["name"]?.jsonPrimitive?.contentOrNull
            ?: meta["title"]?.jsonPrimitive?.contentOrNull
            ?: return false
        if (expectedTitle != null && normalizeTitle(metaTitle) != normalizeTitle(expectedTitle)) {
            return false
        }

        if (expectedYear != null) {
            val metaYear = meta["year"]?.jsonPrimitive?.contentOrNull?.take(4)?.toIntOrNull()
                ?: meta["releaseInfo"]?.jsonPrimitive?.contentOrNull?.take(4)?.toIntOrNull()
                ?: meta["released"]?.jsonPrimitive?.contentOrNull?.take(4)?.toIntOrNull()
                ?: return false
            if (metaYear != expectedYear) return false
        }

        return true
    }
}
