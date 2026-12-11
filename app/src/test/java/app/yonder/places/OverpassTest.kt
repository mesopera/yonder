package app.yonder.places

import app.yonder.core.LatLon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OverpassTest {
    private val here = LatLon(12.9716, 77.5946)

    @Test fun categoryQueryUsesNwrAroundAndCentres() {
        val q = OverpassQuery.forFilters(listOf("""["amenity"="cafe"]"""), 2000, here)
        assertTrue(q, q.contains("""nwr["amenity"="cafe"](around:2000,12.971600,77.594600);"""))
        assertTrue(q.startsWith("[out:json][timeout:10];"))
        assertTrue(q.endsWith("out center;"))
    }

    @Test fun nameQueryEscapesUserText() {
        val q = OverpassQuery.forName("Café (Main) \"St.\" 1+1", 5000, here)
        assertTrue(q, q.contains("""["brand"~"^Café \\(Main\\) \"St\\.\" 1\\+1$",i]"""))
        assertTrue(q, q.contains("""["name"~"Café \\(Main\\) \"St\\.\" 1\\+1",i]"""))
    }

    @Test fun escapeRegexCoversMetacharacters() {
        assertEquals("""a\.b\*c\?\[d\]\(e\)\{f\}\|g\^h\${'$'}i\\j\+k""", OverpassQuery.escapeRegex("""a.b*c?[d](e){f}|g^h${'$'}i\j+k"""))
    }

    @Test fun parsesNodesAndWayCentres() {
        val body = """
            {"elements":[
              {"type":"node","id":1,"lat":12.97,"lon":77.59,"tags":{"name":"Nimbus Gelato","amenity":"ice_cream"}},
              {"type":"way","id":2,"center":{"lat":12.98,"lon":77.60},"tags":{"brand":"Sephora"}},
              {"type":"relation","id":3,"tags":{"name":"no geometry"}},
              {"type":"node","id":4,"lat":12.99,"lon":77.61}
            ]}
        """.trimIndent()
        val c = OverpassParser.parse(body)
        assertEquals(3, c.size)
        assertEquals(Candidate("Nimbus Gelato", 12.97, 77.59), c[0])
        assertEquals(Candidate("Sephora", 12.98, 77.60), c[1])
        assertEquals(Candidate(null, 12.99, 77.61), c[2])
    }

    @Test fun photonParsesFeatures() {
        val body = """
            {"type":"FeatureCollection","features":[
              {"type":"Feature","geometry":{"type":"Point","coordinates":[77.59,12.97]},"properties":{"name":"Sephora"}},
              {"type":"Feature","geometry":{"type":"Point","coordinates":[77.60,12.98]},"properties":{"street":"MG Road","housenumber":"12"}}
            ]}
        """.trimIndent()
        val c = PhotonParser.parse(body)
        assertEquals(listOf(Candidate("Sephora", 12.97, 77.59), Candidate("MG Road 12", 12.98, 77.60)), c)
    }
}
