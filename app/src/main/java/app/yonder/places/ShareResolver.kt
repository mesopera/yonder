package app.yonder.places

import app.yonder.core.LatLon
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * Turns shared text into a [Place]: read coordinates from the link, expanding `maps.app.goo.gl` by following
 * redirects by hand (≤ 5 hops, plain HTTP, no API), and fall back to a Photon name search near you.
 */
class ShareResolver(
    client: OkHttpClient,
    private val photon: Photon,
    private val isShortLink: (String) -> Boolean = MapsShareParser::isShortLink,
    private val isMapsPage: (String) -> Boolean = { it.contains("google.") && it.contains("/maps") },
) {
    private val noRedirects = client.newBuilder().followRedirects(false).followSslRedirects(false).build()

    suspend fun resolve(text: String, near: LatLon?): Place? {
        val shared = MapsShareParser.parse(text)
        val first = shared.url?.let(MapsShareParser::unwrapConsent)
        val url = if (first != null && isShortLink(first)) expand(first) else first
        if (url != null) {
            MapsShareParser.coordinates(url)?.let { return place(shared, url, it) }
            if (isMapsPage(url)) {
                fetchPage(url)?.let(MapsShareParser::coordinatesFromHtml)?.let { return place(shared, url, it) }
            }
        }
        // No coordinates anywhere: geocode the full shared line (name and address), nearest to you.
        val query = shared.name ?: url?.let(MapsShareParser::nameFromUrl) ?: return null
        val hits = try {
            photon.search(query, near)
        } catch (e: IOException) {
            return null
        }
        val best = if (near != null) PlaceFinder.nearestOf(hits, near) else hits.firstOrNull()
        return best?.let { Place(shared.displayName ?: it.name ?: MapsShareParser.shortName(query), it.lat, it.lon) }
    }

    private fun place(shared: MapsShareParser.Shared, url: String, at: LatLon) =
        Place(shared.displayName ?: MapsShareParser.nameFromUrl(url)?.let(MapsShareParser::shortName) ?: "Shared place", at.lat, at.lon)

    /** Follows redirects one hop at a time, stopping as soon as a hop carries coordinates. */
    private suspend fun expand(start: String): String {
        var url = start
        repeat(MAX_HOPS) {
            val next = try {
                noRedirects.newCall(Request.Builder().url(url).get().build()).await().use { r ->
                    if (r.isRedirect) r.header("Location")?.let { loc -> r.request.url.resolve(loc)?.toString() } else null
                }
            } catch (e: IOException) {
                return url
            } ?: return url
            url = MapsShareParser.unwrapConsent(next)
            if (MapsShareParser.coordinates(url) != null) return url
        }
        return url
    }

    private suspend fun fetchPage(url: String): String? = try {
        noRedirects.newCall(Request.Builder().url(url).get().build()).await().use { r ->
            if (r.isSuccessful) r.body.source().let { src -> src.request(MAX_PAGE_BYTES); src.buffer.clone().readUtf8() } else null
        }
    } catch (e: IOException) {
        null
    }

    private companion object {
        const val MAX_HOPS = 5
        const val MAX_PAGE_BYTES = 512L * 1024
    }
}
