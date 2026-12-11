package app.yonder.places

import app.yonder.core.LatLon
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.FormBody
import okhttp3.Request
import java.util.Locale

/** Overpass QL for "everything matching these filters within R metres of here", with centres for ways. */
object OverpassQuery {
    private fun around(radiusM: Int, at: LatLon) =
        String.format(Locale.ROOT, "(around:%d,%.6f,%.6f)", radiusM, at.lat, at.lon)

    fun forFilters(filters: List<String>, radiusM: Int, at: LatLon): String {
        val a = around(radiusM, at)
        val body = filters.joinToString("\n") { "nwr$it$a;" }
        return "[out:json][timeout:10];\n(\n$body\n);\nout center;"
    }

    /** Brands and free text: an exact (case-insensitive) brand, or a name containing the text. */
    fun forName(text: String, radiusM: Int, at: LatLon): String {
        val re = quote(escapeRegex(text.trim()))
        return forFilters(listOf("[\"brand\"~\"^$re$\",i]", "[\"name\"~\"$re\",i]"), radiusM, at)
    }

    /** Escapes POSIX extended-regex metacharacters so user text matches literally. */
    fun escapeRegex(s: String): String = buildString {
        for (ch in s) {
            if (ch in "\\^$.|?*+()[]{}") append('\\')
            append(ch)
        }
    }

    /** Escapes for inclusion inside an Overpass "double-quoted" string. */
    private fun quote(s: String): String = s.replace("\\", "\\\\").replace("\"", "\\\"")
}

object OverpassParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(body: String): List<Candidate> {
        val root = json.parseToJsonElement(body).jsonObject
        val elements = root["elements"]?.jsonArray ?: return emptyList()
        return elements.mapNotNull { el ->
            val o = el.jsonObject
            val center = o["center"]?.jsonObject
            val lat = (o["lat"] ?: center?.get("lat"))?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val lon = (o["lon"] ?: center?.get("lon"))?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val tags = o["tags"] as? JsonObject
            fun tag(k: String) = tags?.get(k)?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            Candidate(tag("name") ?: tag("brand") ?: tag("operator"), lat, lon)
        }
    }
}

class Overpass(
    private val http: RateLimitedHttp,
    private val endpoint: String = DEFAULT_ENDPOINT,
) {
    suspend fun run(query: String): List<Candidate> {
        val request = Request.Builder()
            .url(endpoint)
            .post(FormBody.Builder().add("data", query).build())
            .build()
        return OverpassParser.parse(http.fetch(request))
    }

    companion object {
        /** Public instance; switch via [PlacesConfig] if it goes down. */
        const val DEFAULT_ENDPOINT = "https://overpass-api.de/api/interpreter"
    }
}
