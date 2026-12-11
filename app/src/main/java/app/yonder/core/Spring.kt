package app.yonder.core

import kotlin.math.sqrt

/** A damped spring, mass 1: stiffness k, damping ratio ζ. Matches the prototype's `spr`. */
data class SpringSpec(val stiffness: Double, val dampingRatio: Double)

class SpringValue(var x: Double = 0.0, var v: Double = 0.0) {
    /** One semi-implicit Euler step of length [h] seconds toward [target]. */
    fun step(target: Double, spec: SpringSpec, h: Double) {
        val c = 2 * spec.dampingRatio * sqrt(spec.stiffness)
        v += (-spec.stiffness * (x - target) - c * v) * h
        x += v * h
    }

    fun snap(target: Double) {
        x = target
        v = 0.0
    }
}
