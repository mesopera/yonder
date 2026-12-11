package app.yonder.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class FiltersTest {
    @Test
    fun hysteresisLatchesBetweenThresholds() {
        val h = Hysteresis(7.0, 10.0)
        assertFalse(h.update(8.0))
        assertTrue(h.update(6.9))
        assertTrue(h.update(9.9))
        assertFalse(h.update(10.0))
        assertFalse(h.update(7.0))
    }

    @Test
    fun oneEuroHoldsStillAndFollowsTurns() {
        val f = OneEuroFilter(0.9, 0.04, 1.0)
        val rnd = Random(1)
        val dt = 1 / 60.0
        var sumSq = 0.0
        var count = 0
        repeat(600) {
            val y = f.filter(100.0 + (rnd.nextDouble() - 0.5) * 4.2, dt)
            if (it > 120) {
                sumSq += (y - 100.0) * (y - 100.0)
                count++
            }
        }
        // Raw jitter is ±2.1° (RMS 1.2°); filtered should be well under half a degree.
        val rms = kotlin.math.sqrt(sumSq / count)
        assertTrue("jitter not smoothed: rms $rms", rms < 0.45)
        // A quick 90° turn is followed within a second.
        repeat(60) { f.filter(190.0, dt) }
        assertEquals(190.0, f.value, 2.0)
    }

    @Test
    fun springSettles() {
        val s = SpringValue()
        repeat(240 * 3) { s.step(1.0, MotionSpec.ARROW, 1 / 240.0) }
        assertEquals(1.0, s.x, 1e-3)
    }
}
