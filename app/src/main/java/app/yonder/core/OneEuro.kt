package app.yonder.core

import kotlin.math.PI
import kotlin.math.abs

/**
 * One Euro filter (Casiez et al. 2012), as in the prototype: smooth when still, responsive when turning.
 * Run it on the *unwrapped* heading.
 */
class OneEuroFilter(
    var minCutoffHz: Double,
    var beta: Double,
    var derivativeCutoffHz: Double = 1.0,
) {
    private var x = Double.NaN
    private var dx = 0.0

    val value: Double get() = x

    private fun alpha(cutoffHz: Double, dt: Double): Double {
        val tau = 1.0 / (2 * PI * cutoffHz)
        return 1.0 / (1.0 + tau / dt)
    }

    fun filter(input: Double, dt: Double): Double {
        if (x.isNaN()) {
            x = input
            dx = 0.0
            return x
        }
        val rawDx = (input - x) / dt
        dx += alpha(derivativeCutoffHz, dt) * (rawDx - dx)
        val cutoff = minCutoffHz + beta * abs(dx)
        x += alpha(cutoff, dt) * (input - x)
        return x
    }

    fun reset() {
        x = Double.NaN
        dx = 0.0
    }
}
