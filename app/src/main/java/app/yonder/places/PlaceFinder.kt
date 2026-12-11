package app.yonder.places

import app.yonder.core.Geo
import app.yonder.core.LatLon
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.util.Locale
import kotlin.math.roundToInt

/** Which public instances to use. Switch here if one goes down. */
data class PlacesConfig(
    val overpassEndpoint: String = Overpass.DEFAULT_ENDPOINT,
    val photonEndpoint: String = Photon.DEFAULT_ENDPOINT,
)

/**
 * Resolves "the nearest X" once, when you pick it: known categories by OSM tags, brands and free text by
 * brand / name, then Photon. Every candidate gets a haversine distance and the minimum wins.
 */
class PlaceFinder(
    private val overpass: Overpass,
    private val photon: Photon,
    private val isOnline: () -> Boolean = { true },
) {
    private data class Key(val query: String, val lat: Int, val lon: Int)

    /** One search per pick: results are cached per query and ~100 m cell. */
    private val cache = object : LinkedHashMap<Key, Place>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Place>?) = size > 32
    }

    suspend fun nearest(query: String, here: LatLon): FindResult {
        val q = Categories.normalize(query)
        if (q.isEmpty()) return FindResult.NotFound(0)
        val key = Key(q, (here.lat * 1000).roundToInt(), (here.lon * 1000).roundToInt())
        synchronized(cache) { cache[key] }?.let { return FindResult.Found(it) }

        val category = Categories.match(q)
        val result = try {
            if (category != null) {
                ladder(CATEGORY_LADDER_M, here) { r -> overpass.run(OverpassQuery.forFilters(category.filters, r, here)) }
                    ?.let { FindResult.Found(it.toPlace(category.label)) }
                    ?: FindResult.NotFound(CATEGORY_LADDER_M.last() / 1000)
            } else {
                val text = query.trim()
                val fromOsm = try {
                    ladder(NAME_LADDER_M, here) { r -> overpass.run(OverpassQuery.forName(text, r, here)) }
                } catch (e: IOException) {
                    null // Overpass is down: Photon may still know it.
                }
                val best = fromOsm ?: nearestOf(photon.search(text, here), here)
                best?.let { FindResult.Found(it.toPlace(title(text))) } ?: FindResult.NotFound(NAME_LADDER_M.last() / 1000)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            if (isOnline()) FindResult.Busy else FindResult.Offline
        } catch (e: RuntimeException) {
            // Malformed answers from a public instance.
            FindResult.Busy
        }
        if (result is FindResult.Found) synchronized(cache) { cache[key] = result.place }
        return result
    }

    private suspend fun ladder(radii: List<Int>, here: LatLon, search: suspend (Int) -> List<Candidate>): Candidate? {
        for (r in radii) {
            nearestOf(search(r), here)?.let { return it }
        }
        return null
    }

    private fun Candidate.toPlace(fallbackName: String) = Place(name ?: fallbackName, lat, lon)

    private fun title(s: String) = s.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }

    companion object {
        val CATEGORY_LADDER_M = listOf(2_000, 5_000, 15_000)
        val NAME_LADDER_M = listOf(2_000, 5_000, 15_000, 30_000)

        fun nearestOf(candidates: List<Candidate>, here: LatLon): Candidate? =
            candidates.minByOrNull { Geo.distanceM(here, LatLon(it.lat, it.lon)) }
    }
}
