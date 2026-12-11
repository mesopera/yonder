package app.yonder.places

import app.yonder.core.LatLon
import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.URLDecoder

class PlaceFinderTest {
    private val server = MockWebServer()
    private val here = LatLon(12.9716, 77.5946)
    private val overpassBodies = mutableListOf<String>()
    private val photonPaths = mutableListOf<String>()

    /** Overpass answers by radius; Photon by a fixed body. */
    private var overpassByRadius: (Int) -> MockResponse = { ok(EMPTY) }
    private var photon: MockResponse = ok("""{"features":[]}""")
    private var online = true

    @Before fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.url.encodedPath) {
                "/overpass" -> {
                    val form = request.body!!.utf8()
                    val q = URLDecoder.decode(form.removePrefix("data="), "UTF-8")
                    synchronized(overpassBodies) { overpassBodies += q }
                    overpassByRadius(Regex("""around:(\d+),""").find(q)!!.groupValues[1].toInt())
                }
                "/photon" -> {
                    synchronized(photonPaths) { photonPaths += request.url.toString() }
                    photon
                }
                else -> MockResponse.Builder().code(404).build()
            }
        }
        server.start()
    }

    @After fun stop() = server.close()

    private fun finder(): PlaceFinder {
        val http = RateLimitedHttp(OkHttpClient(), minIntervalMs = 0)
        return PlaceFinder(
            Overpass(http, server.url("/overpass").toString()),
            Photon(http, server.url("/photon").toString()),
            isOnline = { online },
        )
    }

    @Test fun nearestCandidateWinsNotTheFirst() = runTest {
        overpassByRadius = {
            ok(elements(node("Far", 12.9900, 77.5946), node("Near", 12.9720, 77.5946), node("Mid", 12.9800, 77.5946)))
        }
        val r = finder().nearest("ice cream", here)
        assertEquals("Near", (r as FindResult.Found).place.name)
        assertEquals(1, overpassBodies.size)
        assertTrue(overpassBodies[0].contains("""["amenity"="ice_cream"]"""))
    }

    @Test fun laddersOutUntilSomethingIsFound() = runTest {
        overpassByRadius = { r -> if (r < 15_000) ok(EMPTY) else ok(elements(node(null, 13.05, 77.59))) }
        val r = finder().nearest("pharmacy", here)
        assertEquals(listOf("2000", "5000", "15000"), overpassBodies.map { Regex("""around:(\d+)""").find(it)!!.groupValues[1] })
        // Unnamed: falls back to the category label.
        assertEquals("Pharmacy", (r as FindResult.Found).place.name)
    }

    @Test fun nothingWithinTheLastRungIsNotFound() = runTest {
        val r = finder().nearest("metro", here)
        assertEquals(FindResult.NotFound(15), r)
        assertEquals(3, overpassBodies.size)
        assertTrue(photonPaths.isEmpty())
    }

    @Test fun brandsSearchByNameThenPhoton() = runTest {
        photon = ok("""{"features":[{"geometry":{"coordinates":[77.6,12.98]},"properties":{"name":"Sephora Orion"}}]}""")
        val r = finder().nearest("Sephora", here)
        assertEquals(4, overpassBodies.size) // 2, 5, 15, 30 km
        assertTrue(overpassBodies[0].contains("""["brand"~"^Sephora$",i]"""))
        assertEquals(1, photonPaths.size)
        assertTrue(photonPaths[0], photonPaths[0].contains("q=Sephora") && photonPaths[0].contains("lat=12.971600"))
        assertEquals(Place("Sephora Orion", 12.98, 77.6), (r as FindResult.Found).place)
    }

    @Test fun busyInstanceSaysTryAgain() = runTest {
        overpassByRadius = { MockResponse.Builder().code(429).build() }
        assertEquals(FindResult.Busy, finder().nearest("coffee", here))
    }

    @Test fun offlineIsReportedAsOffline() = runTest {
        online = false
        overpassByRadius = { MockResponse.Builder().code(504).build() }
        assertEquals(FindResult.Offline, finder().nearest("coffee", here))
    }

    @Test fun malformedAnswerIsBusyNotACrash() = runTest {
        overpassByRadius = { ok("<html>rate limited</html>") }
        assertEquals(FindResult.Busy, finder().nearest("coffee", here))
    }

    @Test fun repeatPicksAreCached() = runTest {
        overpassByRadius = { ok(elements(node("Brew", 12.972, 77.595))) }
        val f = finder()
        f.nearest("coffee", here)
        f.nearest("Coffee ", LatLon(12.97162, 77.59458))
        assertEquals(1, overpassBodies.size)
    }

    private companion object {
        const val EMPTY = """{"elements":[]}"""
        fun ok(body: String) = MockResponse.Builder().code(200).body(body).build()
        fun node(name: String?, lat: Double, lon: Double) =
            """{"type":"node","lat":$lat,"lon":$lon${if (name != null) ""","tags":{"name":"$name"}""" else ""}}"""
        fun elements(vararg n: String) = """{"elements":[${n.joinToString(",")}]}"""
    }
}
