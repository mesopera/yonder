package app.yonder.core

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test
    fun distances() {
        assertEquals("0 M", Format.distance(0.0))
        assertEquals("37 M", Format.distance(37.2))
        assertEquals("100 M", Format.distance(99.6))
        assertEquals("340 M", Format.distance(344.0))
        assertEquals("990 M", Format.distance(994.0))
        assertEquals("1.0 KM", Format.distance(999.6))
        assertEquals("2.4 KM", Format.distance(2_420.0))
        assertEquals("99.9 KM", Format.distance(99_940.0))
        assertEquals("100 KM", Format.distance(99_960.0))
        assertEquals("7\u2009952 KM", Format.distance(7_952_000.0))
        assertEquals("12\u2009345 KM", Format.distance(12_345_400.0))
    }

    @Test
    fun spoken() {
        assertEquals("340 metres", Format.spokenDistance(344.0))
        assertEquals("1 metre", Format.spokenDistance(1.0))
        assertEquals("2.4 kilometres", Format.spokenDistance(2_420.0))
        assertEquals("7952 kilometres", Format.spokenDistance(7_952_000.0))
        assertEquals("north-east", Format.spokenCardinal(40.0))
    }

    @Test
    fun cardinals() {
        assertEquals("N", Format.cardinal(0.0))
        assertEquals("N", Format.cardinal(22.4))
        assertEquals("NE", Format.cardinal(62.0))
        assertEquals("SW", Format.cardinal(221.0))
        assertEquals("NW", Format.cardinal(304.0))
        assertEquals("N", Format.cardinal(359.0))
        assertEquals("N", Format.cardinal(-10.0))
    }
}
