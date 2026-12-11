package app.yonder.core

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class LatLon(val lat: Double, val lon: Double) {
    init {
        require(lat in -90.0..90.0) { "lat out of range: $lat" }
        require(lon in -180.0..180.0) { "lon out of range: $lon" }
    }
}

object Geo {
    /** Mean Earth radius (IUGG), metres. */
    const val EARTH_RADIUS_M = 6_371_008.8

    val NORTH_POLE = LatLon(90.0, 0.0)

    private fun rad(d: Double) = Math.toRadians(d)

    /**
     * Initial great-circle bearing from [a] to [b], degrees clockwise from true north, in [0, 360).
     *
     * With b at the North Pole, φ₂ = 90°, so the numerator vanishes and the denominator is cos φ₁ > 0:
     * the bearing is 0° from anywhere off the poles. No special case is needed.
     */
    fun bearingDeg(a: LatLon, b: LatLon): Double {
        val p1 = rad(a.lat)
        val p2 = rad(b.lat)
        val dl = rad(b.lon - a.lon)
        val y = sin(dl) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
        return Angles.wrap360(Math.toDegrees(atan2(y, x)))
    }

    /** Haversine distance in metres. */
    fun distanceM(a: LatLon, b: LatLon): Double {
        val dp = rad(b.lat - a.lat)
        val dl = rad(b.lon - a.lon)
        val h = sin(dp / 2).let { it * it } + cos(rad(a.lat)) * cos(rad(b.lat)) * sin(dl / 2).let { it * it }
        return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    /** The point [distanceM] metres from [from] along [bearingDeg]. Used for the debug fake target. */
    fun destination(from: LatLon, bearingDeg: Double, distanceM: Double): LatLon {
        val d = distanceM / EARTH_RADIUS_M
        val t = rad(bearingDeg)
        val p1 = rad(from.lat)
        val l1 = rad(from.lon)
        val p2 = asin(sin(p1) * cos(d) + cos(p1) * sin(d) * cos(t))
        val l2 = l1 + atan2(sin(t) * sin(d) * cos(p1), cos(d) - sin(p1) * sin(p2))
        return LatLon(Math.toDegrees(p2), Angles.wrap180(Math.toDegrees(l2)))
    }
}
