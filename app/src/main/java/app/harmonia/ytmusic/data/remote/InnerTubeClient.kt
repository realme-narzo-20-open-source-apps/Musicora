package app.harmonia.ytmusic.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.Locale

class InnerTubeClient(
    private val httpClient: OkHttpClient,
    private val json: Json = Json { ignoreUnknownKeys = true }
) {
    private val mediaType = "application/json; charset=utf-8".toMediaType()

    private fun buildClientContext(): JsonObject {
        val locale = Locale.getDefault()
        val hl = locale.language.ifBlank { "en" }
        val gl = locale.country.ifBlank { "IN" }
        return buildJsonObject {
            put("client", buildJsonObject {
                put("clientName", CLIENT_NAME)
                put("clientVersion", CLIENT_VERSION)
                put("hl", hl)
                put("gl", gl)
            })
        }
    }

    suspend fun browse(browseId: String, params: String? = null): JsonObject = post(
        endpoint = "browse",
        payload = buildJsonObject {
            put("context", buildClientContext())
            put("browseId", browseId)
            if (!params.isNullOrBlank()) put("params", params)
        }
    )

    suspend fun search(query: String, params: String? = null, continuation: String? = null): JsonObject = post(
        endpoint = "search",
        payload = buildJsonObject {
            put("context", buildClientContext())
            if (continuation != null) {
                put("continuation", continuation)
            } else {
                put("query", query)
                if (!params.isNullOrBlank()) put("params", params)
            }
        }
    )

    suspend fun getSearchSuggestions(input: String): JsonObject = post(
        endpoint = "music/get_search_suggestions",
        payload = buildJsonObject {
            put("context", buildClientContext())
            put("input", input)
        }
    )

    suspend fun next(videoId: String, playlistId: String? = null): JsonObject = post(
        endpoint = "next",
        payload = buildJsonObject {
            put("context", buildClientContext())
            put("videoId", videoId)
            put("isAudioOnly", true)
            if (!playlistId.isNullOrBlank()) put("playlistId", playlistId)
        }
    )

    private suspend fun post(endpoint: String, payload: JsonObject): JsonObject = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/$endpoint?prettyPrint=false"
        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(mediaType))
            .header("User-Agent", USER_AGENT)
            .header("Origin", ORIGIN)
            .header("Referer", "$ORIGIN/")
            .header("X-YouTube-Client-Name", CLIENT_ID)
            .header("X-YouTube-Client-Version", CLIENT_VERSION)
            .build()

        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("InnerTube $endpoint failed with HTTP ${response.code}")
            }
            val parsed: JsonElement = json.parseToJsonElement(body)
            parsed as? JsonObject ?: throw IOException("Unexpected non-object response from $endpoint")
        }
    }

    companion object {
        private const val BASE_URL = "https://music.youtube.com/youtubei/v1"
        private const val ORIGIN = "https://music.youtube.com"
        private const val CLIENT_NAME = "WEB_REMIX"
        private const val CLIENT_ID = "67"
        private const val CLIENT_VERSION = "1.20250303.01.00"
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
