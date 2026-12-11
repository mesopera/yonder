package app.yonder.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

class GeoTest {
    @Test
    fun northPoleBearingIsZeroFromEverywhere() {
        var lat = -89.0
        while (lat <= 89.0) {
            var lon = -180.0
            while (lon <= 180.0) {
                val b = Geo.bearingDeg(LatLon(lat, lon), Geo.NORTH_POLE)
                assertTrue("bearing from ($lat, $lon) was $b", abs(Angles.wrap180(b)) < 1e-9)
                lon += 7.5
            }
            lat += 3.7
        }
    }

    @Test
    fun cardinalBearings() {
        val o = LatLon(0.0, 0.0)
        assertEquals(0.0, Geo.bearingDeg(o, LatLon(1.0, 0.0)), 1e-9)
        assertEquals(90.0, Geo.bearingDeg(o, LatLon(0.0, 1.0)), 1e-9)
        assertEquals(180.0, Geo.bearingDeg(o, LatLon(-1.0, 0.0)), 1e-9)
        assertEquals(270.0, Geo.bearingDeg(o, LatLon(0.0, -1.0)), 1e-9)
    }

    @Test
    fun haversineMatchesKnownDistances() {
        // London → Paris, about 343.5 km.
        val d = Geo.distanceM(LatLon(51.5074, -0.1278), LatLon(48.8566, 2.3522))
        assertEquals(343_500.0, d, 1_500.0)
        // To the pole is a quarter meridian minus the latitude.
        val lat = 18.52
        val toPole = Geo.distanceM(LatLon(lat, 73.85), Geo.NORTH_POLE)
        assertEquals(Geo.EARTH_RADIUS_M * (90 - lat) * PI / 180, toPole, 1e-3)
    }

    @Test
    fun destinationRoundTrips() {
        val from = LatLon(18.5204, 73.8567)
        for (b in listOf(0.0, 45.0, 133.0, 271.0)) {
            val to = Geo.destination(from, b, 15.0)
            assertEquals(15.0, Geo.distanceM(from, to), 1e-6)
            assertEquals(0.0, Angles.wrap180(Geo.bearingDeg(from, to) - b), 1e-4)
        }
    }
}
