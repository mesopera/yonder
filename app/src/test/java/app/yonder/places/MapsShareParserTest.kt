package app.yonder.places

import app.yonder.core.LatLon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapsShareParserTest {
    @Test fun splitsNameAndUrl() {
        val s = MapsShareParser.parse("Nimbus Gelato, 12th Main Rd, Indiranagar, Bengaluru\nhttps://maps.app.goo.gl/AbCd123")
        assertEquals("https://maps.app.goo.gl/AbCd123", s.url)
        assertEquals("Nimbus Gelato, 12th Main Rd, Indiranagar, Bengaluru", s.name)
        assertEquals("Nimbus Gelato", s.displayName)
    }

    @Test fun urlOnlyHasNoName() {
        val s = MapsShareParser.parse("https://maps.app.goo.gl/AbCd123")
        assertNull(s.name)
        assertTrue(MapsShareParser.isShortLink(s.url!!))
        assertFalse(MapsShareParser.isShortLink("https://www.google.com/maps/place/x"))
    }

    @Test fun placeDataBeatsViewportCentre() {
        val url = "https://www.google.com/maps/place/Nimbus+Gelato/@12.9700,77.6000,17z/data=!3m1!4b1!4m6!3m5!1s0x0:0x0!8m2!3d12.9716!4d77.5946!16s"
        assertEquals(LatLon(12.9716, 77.5946), MapsShareParser.coordinates(url))
        assertEquals("Nimbus Gelato", MapsShareParser.nameFromUrl(url))
    }

    @Test fun queryParameters() {
        assertEquals(LatLon(12.9716, 77.5946), MapsShareParser.coordinates("https://maps.google.com/?q=12.9716,77.5946"))
        assertEquals(LatLon(-33.8688, 151.2093), MapsShareParser.coordinates("https://www.google.com/maps/search/?api=1&query=-33.8688%2C151.2093"))
        assertEquals(LatLon(51.5, -0.12), MapsShareParser.coordinates("https://www.google.com/maps/dir/?api=1&destination=51.5,-0.12"))
        assertEquals(LatLon(48.85, 2.35), MapsShareParser.coordinates("https://maps.google.com/maps?ll=48.85,2.35&z=12"))
    }

    @Test fun viewportCentreAndGeoUris() {
        assertEquals(LatLon(40.7128, -74.006), MapsShareParser.coordinates("https://www.google.com/maps/@40.7128,-74.0060,15z"))
        assertEquals(LatLon(37.422, -122.084), MapsShareParser.coordinates("geo:37.422,-122.084?q=Googleplex"))
    }

    @Test fun textQueriesHaveNoCoordinatesButAName() {
        val url = "https://www.google.com/maps/search/?api=1&query=Sephora+Orion+Mall"
        assertNull(MapsShareParser.coordinates(url))
        assertEquals("Sephora Orion Mall", MapsShareParser.nameFromUrl(url))
    }

    @Test fun consentPageIsUnwrapped() {
        val wrapped = "https://consent.google.com/ml?continue=https://www.google.com/maps/place/X/@1.5,2.5,17z&gl=IN"
        assertEquals("https://www.google.com/maps/place/X/@1.5,2.5,17z", MapsShareParser.unwrapConsent(wrapped))
    }

    @Test fun rejectsOutOfRangeAndNullIsland() {
        assertNull(MapsShareParser.coordinates("https://maps.google.com/?q=0,0"))
        assertNull(MapsShareParser.coordinates("https://maps.google.com/?q=95.0,10.0"))
        assertNull(MapsShareParser.coordinates("https://example.com/nothing"))
    }

    @Test fun trailingPunctuationIsNotPartOfTheUrl() {
        assertEquals("https://maps.app.goo.gl/AbC", MapsShareParser.parse("See (https://maps.app.goo.gl/AbC).").url)
    }
}
