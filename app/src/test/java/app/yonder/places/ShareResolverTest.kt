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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ShareResolverTest {
    private val server = MockWebServer()
    private var photonBody = """{"features":[]}"""
    private val hits = mutableListOf<String>()

    @Before fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                synchronized(hits) { hits += request.url.encodedPath }
                return when (request.url.encodedPath) {
                    "/s/short" -> redirect(server.url("/hop").toString())
                    "/hop" -> redirect("/maps/place/Nimbus+Gelato/data=!3d12.9716!4d77.5946")
                    "/s/loop" -> redirect("/s/loop")
                    "/s/page" -> redirect("/maps/place/Somewhere")
                    "/maps/place/Somewhere" -> MockResponse.Builder().code(200)
                        .body("""<meta content="https://maps.google.com/maps/api/staticmap?center=12.98%2C77.61&zoom=15">""").build()
                    "/photon" -> MockResponse.Builder().code(200).body(photonBody).build()
                    else -> MockResponse.Builder().code(404).build()
                }
            }
        }
        server.start()
    }

    @After fun stop() = server.close()

    private fun resolver(): ShareResolver {
        val client = OkHttpClient()
        val photon = Photon(RateLimitedHttp(client, minIntervalMs = 0), server.url("/photon").toString())
        return ShareResolver(client, photon, isShortLink = { it.contains("/s/") }, isMapsPage = { it.contains("/maps/") })
    }

    private fun redirect(to: String) = MockResponse.Builder().code(302).addHeader("Location", to).build()

    @Test fun coordinatesInTheSharedUrlNeedNoNetwork() = runTest {
        val p = resolver().resolve("Nimbus Gelato\nhttps://www.google.com/maps/place/x/data=!3d12.9716!4d77.5946", null)
        assertEquals(Place("Nimbus Gelato", 12.9716, 77.5946), p)
        assertEquals(emptyList<String>(), hits)
    }

    @Test fun shortLinksAreFollowedByHand() = runTest {
        val p = resolver().resolve("Nimbus Gelato, 100 Feet Rd\n${server.url("/s/short")}", null)
        assertEquals(Place("Nimbus Gelato", 12.9716, 77.5946), p)
        assertEquals(listOf("/s/short", "/hop"), hits)
    }

    @Test fun redirectLoopsStopAfterFiveHops() = runTest {
        photonBody = """{"features":[{"geometry":{"coordinates":[77.6,12.9]},"properties":{"name":"Loop Cafe"}}]}"""
        val p = resolver().resolve("Loop Cafe\n${server.url("/s/loop")}", LatLon(12.9, 77.6))
        assertEquals(5, hits.count { it == "/s/loop" })
        assertEquals(Place("Loop Cafe", 12.9, 77.6), p)
    }

    @Test fun pageCentreIsTheLastResortBeforeGeocoding() = runTest {
        val p = resolver().resolve("${server.url("/s/page")}", null)
        assertEquals(Place("Somewhere", 12.98, 77.61), p)
    }

    @Test fun unreadableShareIsNull() = runTest {
        assertNull(resolver().resolve("hello there", null))
    }
}
