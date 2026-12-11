package app.yonder.core

/** Angle helpers. Degrees throughout; screen convention (clockwise positive, 0 = up / north). */
object Angles {
    /** Wraps any angle into [-180, 180). Same as the prototype's `wrap`. */
    fun wrap180(a: Double): Double = ((a + 180.0) % 360.0 + 360.0) % 360.0 - 180.0

    /** Wraps any angle into [0, 360). */
    fun wrap360(a: Double): Double = (a % 360.0 + 360.0) % 360.0

    /**
     * The target for a spring that must never take the long way round:
     * `current + wrap180(desired − current)`.
     */
    fun shortestTarget(current: Double, desired: Double): Double = current + wrap180(desired - current)
}

/**
 * Turns a stream of wrapped headings (0..360) into a continuous one, so 359° → 1° is +2°, not −358°.
 * This is what the One Euro filter runs on.
 */
class Unwrapper {
    private var prev: Double = Double.NaN
    var value: Double = 0.0
        private set

    fun next(raw: Double): Double {
        if (prev.isNaN()) {
            prev = raw
            value = raw
        } else {
            value += Angles.wrap180(raw - prev)
            prev = raw
        }
        return value
    }

    fun reset() {
        prev = Double.NaN
    }
}
