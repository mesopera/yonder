package app.yonder.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class CompassSimTest {
    private val dt = 1 / 120.0

    @Test
    fun arrowTakesTheShortWayAcrossNorth() {
        val sim = CompassSim()
        repeat(600) { sim.step(dt, rawHeading = 10.0, bearing = 350.0, searching = false, arrived = false) }
        // 350 − 10 = 340 on screen, which is −20 the short way.
        assertEquals(-20.0, sim.needle.x, 0.5)
    }

    @Test
    fun headingCrossing359To0DoesNotSpin() {
        val sim = CompassSim()
        repeat(600) { sim.step(dt, 358.0, 90.0, false, false) }
        val before = sim.needle.x
        var maxTravel = 0.0
        // Turn the phone slowly from 358° through north to 4°.
        for (i in 0..600) {
            val h = Angles.wrap360(358.0 + i * 0.01)
            sim.step(dt, h, 90.0, false, false)
            maxTravel = maxOf(maxTravel, abs(sim.needle.x - before))
        }
        assertTrue("needle travelled $maxTravel°", maxTravel < 10)
    }

    @Test
    fun alignmentTicksOnceDespiteJitter() {
        val sim = CompassSim()
        val rnd = Random(7)
        var ticks = 0
        for (i in 0 until 1200) {
            // Hover around 6° off, with sensor jitter.
            val h = 84.0 + (rnd.nextDouble() - 0.5) * 4.2
            val e = sim.step(dt, h, 90.0, false, false)
            if (e.alignedEntered) ticks++
        }
        assertEquals(1, ticks)
        assertTrue(sim.aligned)
        assertTrue(sim.fill.x > 0.99)
    }

    @Test
    fun searchingHoldsNorthAndNeverAligns() {
        val sim = CompassSim()
        repeat(600) { sim.step(dt, rawHeading = 30.0, bearing = 30.0, searching = true, arrived = false) }
        assertEquals(-30.0, sim.needle.x, 0.5)
        assertTrue(!sim.aligned)
        assertTrue(sim.search.x > 0.99)
    }

    @Test
    fun arrivalMeltsAndKicksTheDialOnce() {
        val sim = CompassSim()
        repeat(120) { sim.step(dt, 0.0, 0.0, false, false) }
        var kicks = 0
        repeat(600) { if (sim.step(dt, 0.0, 0.0, false, arrived = true).arrivedEntered) kicks++ }
        assertEquals(1, kicks)
        assertEquals(1.0, sim.morph.x, 1e-3)
        assertTrue("arrival cancels the gold", sim.fill.x < 0.01)
    }

    @Test
    fun reduceMotionSnaps() {
        val sim = CompassSim()
        sim.step(dt, 0.0, 90.0, false, false, reduceMotion = true)
        assertEquals(90.0, sim.needle.x, 1e-9)
    }
}
