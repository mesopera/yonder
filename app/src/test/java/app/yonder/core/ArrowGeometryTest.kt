package app.yonder.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class ArrowGeometryTest {
    private val insets = listOf(0.0, 1.4, 2.6, 14.0, 15.5, 18.0, 22.0)

    @Test
    fun outlineMatchesSpec() {
        val s = ArrowGeometry.shape(0.0)
        // Resampled to "140" by arc length; short corner segments round up to one point each, giving 148.
        assertEquals(148, s.size)
        assertEquals(0.0, s.frac[0].toDouble(), 1e-6)
        // Starts at the tip apex, centred.
        assertEquals(0f, s.x[0], 1e-3f)
        assertTrue(s.y[0] < -110)
        // 214 tall, 168 wide (less what the rounded corners trim).
        assertTrue(s.x.max() in 78f..84f && s.x.min() in -84f..-78f)
        assertTrue(s.y.min() in -118f..-110f && s.y.max() in 90f..96f)
        val (cx, cy) = s.centroid()
        assertEquals(0.0, cx, 0.2)
        assertEquals(8.0, cy, 2.0)
    }

    @Test
    fun insetsNestAndNeverFold() {
        var lastArea = Double.MAX_VALUE
        for (d in insets) {
            val o = ArrowGeometry.shape(d)
            val area = o.signedArea()
            assertTrue("inset $d should be clockwise, area $area", area > 0)
            assertTrue("inset $d should shrink", area < lastArea)
            lastArea = area
            assertFalse("inset $d self-intersects", selfIntersects(o))
        }
    }

    @Test
    fun beadIsACircle() {
        for (d in insets) {
            val o = ArrowGeometry.morphed(d, 1.0)
            val r = ArrowGeometry.BEAD_RADIUS - 0.8 * d
            for (i in 0 until o.size) assertEquals(r, hypot(o.x[i], o.y[i]).toDouble(), 1e-3)
        }
    }

    @Test
    fun glintsFaceTheLight() {
        for (deg in listOf(0.0, 37.0, 90.0, 181.0, 270.0)) {
            val g = ArrowGeometry.glints(0.0, deg)
            assertTrue("no front glint at $deg", g.any { !it.back && it.alpha > 0.5f })
            g.forEach {
                assertTrue(it.radius in 12f..36f)
                assertTrue(it.alpha in 0f..1f)
                if (it.back) assertTrue(it.alpha <= 0.45f)
            }
        }
        // On the bead, the single front glint sits toward the top-left light.
        val bead = ArrowGeometry.glints(1.0, 0.0).filter { !it.back }
        assertEquals(1, bead.size)
        assertTrue(bead[0].x < 0 && bead[0].y < 0)
    }

    private fun selfIntersects(o: Outline): Boolean {
        val n = o.size
        fun cross(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float) =
            (bx - ax) * (cy - ay) - (by - ay) * (cx - ax)
        for (i in 0 until n) {
            val i2 = (i + 1) % n
            for (j in i + 2 until n) {
                val j2 = (j + 1) % n
                if (j2 == i) continue
                val d1 = cross(o.x[j], o.y[j], o.x[j2], o.y[j2], o.x[i], o.y[i])
                val d2 = cross(o.x[j], o.y[j], o.x[j2], o.y[j2], o.x[i2], o.y[i2])
                val d3 = cross(o.x[i], o.y[i], o.x[i2], o.y[i2], o.x[j], o.y[j])
                val d4 = cross(o.x[i], o.y[i], o.x[i2], o.y[i2], o.x[j2], o.y[j2])
                if (d1 * d2 < 0 && d3 * d4 < 0) return true
            }
        }
        return false
    }
}
