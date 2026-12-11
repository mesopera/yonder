package app.yonder.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Motion values approved on the prototype ("motion is good"). Every number comes from `Main.dc.html`. */
object MotionSpec {
    val ARROW = SpringSpec(stiffness = 170.0, dampingRatio = 0.70)
    val FILL = SpringSpec(stiffness = 220.0, dampingRatio = 1.0)
    val MORPH = SpringSpec(stiffness = 110.0, dampingRatio = 0.9)
    val SEARCH = SpringSpec(stiffness = 60.0, dampingRatio = 1.0)
    val PULSE = SpringSpec(stiffness = 900.0, dampingRatio = 0.35)
    val SHEET = SpringSpec(stiffness = 240.0, dampingRatio = 0.92)

    const val PULSE_KICK_ALIGNED = 0.45
    const val PULSE_KICK_ARRIVED = 0.8

    const val EURO_MIN_CUTOFF_HZ = 0.9
    const val EURO_BETA = 0.04
    const val EURO_D_CUTOFF_HZ = 1.0

    const val BREATH_PERIOD_S = 2.8
    const val SHEEN_FACTOR = 0.3
    const val SUBSTEP_HZ = 240.0

    const val ALIGN_IN_DEG = 7.0
    const val ALIGN_OUT_DEG = 10.0
    const val ARRIVE_IN_M = 20.0
    const val ARRIVE_OUT_M = 35.0
    const val CALIBRATE_IN_DEG = 30.0
    const val CALIBRATE_OUT_DEG = 25.0
}

/** Everything the instrument needs to draw one frame. */
data class CompassVisual(
    /** Arrow rotation on screen, degrees clockwise, unwrapped (may exceed ±360). */
    val needleDeg: Float = 0f,
    /** Gold light, 0..1. */
    val fill: Float = 0f,
    /** Arrow → bead, 0..1. */
    val morph: Float = 0f,
    /** Searching breath blend, 0..1. */
    val search: Float = 0f,
    /** Dial pulse, added to the dial's scale. */
    val pulse: Float = 0f,
    /** Filtered heading (degrees, unwrapped): drives the metal sheen. */
    val heading: Float = 0f,
    /** Seconds since start: drives the breath and the core-glow shimmer. */
    val time: Float = 0f,
    /** When true, the breath holds still and the glow doesn't shimmer. */
    val reduceMotion: Boolean = false,
) {
    /** Breath pulse, ½ − ½·cos(2πt / 2.8 s); held at its middle when animations are off. */
    val breathPulse: Float
        get() = if (reduceMotion) 0.5f else (0.5 - 0.5 * cos(2 * PI * time / MotionSpec.BREATH_PERIOD_S)).toFloat()

    /** Groove ring opacity while searching: never fully dark, so it breathes instead of blinking. */
    val breath: Float get() = search.coerceIn(0f, 1f) * (0.12f + 0.6f * breathPulse)

    val coreGlowShimmer: Float get() = if (reduceMotion) 1f else (0.92 + 0.08 * sin(time * 3.0)).toFloat()

    /** Conic sheen start angle for the bezel and face: 30 % of the heading. */
    val bezelSheenDeg: Float get() = (20.0 - heading * MotionSpec.SHEEN_FACTOR).toFloat()
    val faceSheenDeg: Float get() = (-10.0 - heading * MotionSpec.SHEEN_FACTOR).toFloat()
}

/** What happened during a step, for haptics and announcements. */
data class SimEvents(val alignedEntered: Boolean, val alignedExited: Boolean, val arrivedEntered: Boolean)

/**
 * The instrument's physics, one frame at a time. A port of the prototype's `step()`:
 * heading → unwrap → One Euro → arrow target (shortest way round) → springs at 240 Hz substeps.
 */
class CompassSim {
    private val unwrap = Unwrapper()
    private val euro = OneEuroFilter(MotionSpec.EURO_MIN_CUTOFF_HZ, MotionSpec.EURO_BETA, MotionSpec.EURO_D_CUTOFF_HZ)
    private val alignment = Hysteresis(MotionSpec.ALIGN_IN_DEG, MotionSpec.ALIGN_OUT_DEG)

    val needle = SpringValue()
    val fill = SpringValue()
    val morph = SpringValue()
    val search = SpringValue()
    val pulse = SpringValue()

    var time = 0.0
        private set
    var filteredHeading = 0.0
        private set
    val aligned: Boolean get() = alignment.on
    private var wasArrived = false
    private var started = false

    /**
     * @param rawHeading latest heading sample, degrees (true north when known), or null before the first sample.
     * @param bearing bearing to the target, degrees, or null when there is nothing to point at.
     * @param searching arrow holds north and the groove breathes.
     * @param arrived arrow melts into the bead.
     */
    fun step(
        dt: Double,
        rawHeading: Double?,
        bearing: Double?,
        searching: Boolean,
        arrived: Boolean,
        reduceMotion: Boolean = false,
    ): SimEvents {
        time += dt
        if (rawHeading != null) {
            filteredHeading = euro.filter(unwrap.next(rawHeading), dt)
        }

        val pointAt = if (searching || bearing == null) 0.0 else bearing
        val goal = Angles.shortestTarget(needle.x, pointAt - filteredHeading)

        val was = alignment.on
        val canAlign = !searching && !arrived && bearing != null && rawHeading != null
        if (canAlign) alignment.update(abs(Angles.wrap180(bearing - filteredHeading))) else alignment.reset(false)
        val now = alignment.on
        val alignedEntered = now && !was
        val arrivedEntered = arrived && !wasArrived && started
        wasArrived = arrived

        if (!started) {
            // First frame: start the arrow pointing up (the splash hand-off) and let it spring to the heading.
            started = true
            search.snap(if (searching) 1.0 else 0.0)
            morph.snap(if (arrived) 1.0 else 0.0)
        }

        if (reduceMotion) {
            needle.snap(goal)
            fill.snap(if (now) 1.0 else 0.0)
            morph.snap(if (arrived) 1.0 else 0.0)
            search.snap(if (searching) 1.0 else 0.0)
            pulse.snap(0.0)
        } else {
            if (alignedEntered) pulse.v += MotionSpec.PULSE_KICK_ALIGNED
            if (arrivedEntered) pulse.v += MotionSpec.PULSE_KICK_ARRIVED
            val n = max(1, ceil(dt * MotionSpec.SUBSTEP_HZ).toInt())
            val h = dt / n
            repeat(n) {
                needle.step(goal, MotionSpec.ARROW, h)
                fill.step(if (now) 1.0 else 0.0, MotionSpec.FILL, h)
                morph.step(if (arrived) 1.0 else 0.0, MotionSpec.MORPH, h)
                search.step(if (searching) 1.0 else 0.0, MotionSpec.SEARCH, h)
                pulse.step(0.0, MotionSpec.PULSE, h)
            }
        }
        return SimEvents(alignedEntered = alignedEntered, alignedExited = was && !now, arrivedEntered = arrivedEntered)
    }

    fun visual(reduceMotion: Boolean = false) = CompassVisual(
        needleDeg = needle.x.toFloat(),
        fill = fill.x.coerceIn(0.0, 1.0).toFloat(),
        morph = morph.x.coerceIn(0.0, 1.0).toFloat(),
        search = search.x.coerceIn(0.0, 1.0).toFloat(),
        pulse = pulse.x.toFloat(),
        heading = filteredHeading.toFloat(),
        time = time.toFloat(),
        reduceMotion = reduceMotion,
    )
}
