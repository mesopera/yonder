package app.yonder.places

import app.yonder.core.LatLon
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.util.Locale

/** Photon (komoot), an OSM-based geocoder: the fallback for free text and for shared places without coordinates. */
class Photon(
    private val http: RateLimitedHttp,
    private val endpoint: String = DEFAULT_ENDPOINT,
) {
    suspend fun search(text: String, near: LatLon?, limit: Int = 10): List<Candidate> {
        val url = endpoint.toHttpUrl().newBuilder()
            .addQueryParameter("q", text)
            .addQueryParameter("limit", limit.toString())
            .apply {
                if (near != null) {
                    addQueryParameter("lat", String.format(Locale.ROOT, "%.6f", near.lat))
                    addQueryParameter("lon", String.format(Locale.ROOT, "%.6f", near.lon))
                }
            }
            .build()
        return PhotonParser.parse(http.fetch(Request.Builder().url(url).get().build()))
    }

    companion object {
        const val DEFAULT_ENDPOINT = "https://photon.komoot.io/api/"
    }
}

object PhotonParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(body: String): List<Candidate> {
        val features = json.parseToJsonElement(body).jsonObject["features"]?.jsonArray ?: return emptyList()
        return features.mapNotNull { f ->
            val o = f.jsonObject
            val coords = o["geometry"]?.jsonObject?.get("coordinates")?.jsonArray ?: return@mapNotNull null
            val lon = coords.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val lat = coords.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val p = o["properties"]?.jsonObject
            fun prop(k: String) = p?.get(k)?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            val street = listOfNotNull(prop("street"), prop("housenumber")).joinToString(" ").ifBlank { null }
            Candidate(prop("name") ?: street ?: prop("city"), lat, lon)
        }
    }
}
