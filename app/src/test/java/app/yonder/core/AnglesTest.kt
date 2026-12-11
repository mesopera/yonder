package app.yonder.core

import org.junit.Assert.assertEquals
import org.junit.Test

class AnglesTest {
    @Test
    fun wrap180() {
        assertEquals(0.0, Angles.wrap180(360.0), 1e-12)
        assertEquals(-180.0, Angles.wrap180(180.0), 1e-12)
        assertEquals(179.0, Angles.wrap180(-181.0), 1e-12)
        assertEquals(-2.0, Angles.wrap180(358.0), 1e-12)
        assertEquals(10.0, Angles.wrap180(730.0), 1e-12)
    }

    @Test
    fun shortestTargetNeverTakesTheLongWay() {
        assertEquals(361.0, Angles.shortestTarget(359.0, 1.0), 1e-12)
        assertEquals(-1.0, Angles.shortestTarget(1.0, 359.0), 1e-12)
        assertEquals(720.0 + 5.0, Angles.shortestTarget(720.0, 5.0), 1e-12)
    }

    @Test
    fun unwrapperIsContinuousAcrossNorth() {
        val u = Unwrapper()
        val out = listOf(350.0, 355.0, 359.0, 2.0, 6.0, 358.0).map { u.next(it) }
        assertEquals(listOf(350.0, 355.0, 359.0, 362.0, 366.0, 358.0), out)
    }
}
