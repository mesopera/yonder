package app.yonder.places

import app.yonder.core.LatLon
import kotlinx.serialization.Serializable

/** A resolved place the arrow can point at. */
@Serializable
data class Place(val name: String, val lat: Double, val lon: Double) {
    val at: LatLon get() = LatLon(lat, lon)
}

/** The outcome of one "nearest" search. */
sealed interface FindResult {
    data class Found(val place: Place) : FindResult
    /** Nothing within [radiusKm]. */
    data class NotFound(val radiusKm: Int) : FindResult
    /** No network. */
    data object Offline : FindResult
    /** The public instance refused, timed out or failed. */
    data object Busy : FindResult
}

/** A place candidate from any source, before the nearest one wins. */
data class Candidate(val name: String?, val lat: Double, val lon: Double)
