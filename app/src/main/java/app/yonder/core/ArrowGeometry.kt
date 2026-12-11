package app.yonder.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A closed outline in arrow space (origin at the pivot, y down), resampled by arc length.
 * [frac] is each point's perimeter fraction from the tip apex, running clockwise.
 */
class Outline(val x: FloatArray, val y: FloatArray, val frac: FloatArray) {
    val size: Int get() = x.size

    /** Signed area (positive = clockwise on screen, since y points down). */
    fun signedArea(): Double {
        var a = 0.0
        for (i in 0 until size) {
            val j = (i + 1) % size
            a += x[i].toDouble() * y[j] - x[j].toDouble() * y[i]
        }
        return a / 2
    }

    fun centroid(): Pair<Double, Double> {
        var a = 0.0
        var cx = 0.0
        var cy = 0.0
        for (i in 0 until size) {
            val j = (i + 1) % size
            val cross = x[i].toDouble() * y[j] - x[j].toDouble() * y[i]
            a += cross
            cx += (x[i] + x[j]) * cross
            cy += (y[i] + y[j]) * cross
        }
        a /= 2
        return cx / (6 * a) to cy / (6 * a)
    }
}

/** A specular hotspot, in arrow space. [alpha] already includes the 45 % for back glints. */
data class Glint(val x: Float, val y: Float, val radius: Float, val alpha: Float, val back: Boolean)

/**
 * The thick glass arrowhead, ported 1:1 from the prototype (`shape`, `morphed`, `glints`).
 *
 * Inner outlines are not offset point by point: each edge of the *sharp* polygon moves inward by d, neighbouring
 * edges are intersected, and the corners are rounded again (convex r − d, notch r + d), so a thick bevel can't
 * fold over itself.
 */
object ArrowGeometry {
    /** `[x, y, corner radius]`, y down. Tip, right base, notch, left base. */
    val VERTICES: Array<DoubleArray> = arrayOf(
        doubleArrayOf(0.0, -118.0, 12.0),
        doubleArrayOf(84.0, 96.0, 16.0),
        doubleArrayOf(0.0, 46.0, 12.0),
        doubleArrayOf(-84.0, 96.0, 16.0),
    )
    const val SAMPLES = 140
    private const val CORNER_STEPS = 6 // 7 samples per corner

    /** Radius of the glass bead the arrow melts into on arrival (outline; insets use 30 − 0.8·d). */
    const val BEAD_RADIUS = 30.0

    /** Area centroid of the arrowhead, where the gold core glow and bloom sit. */
    const val CENTROID_X = 0f
    const val CENTROID_Y = 8f

    const val INSET_RIM = 2.6
    const val INSET_BEVEL = 14.0
    const val INSET_LINE = 15.5
    const val INSET_CORE = 18.0
    const val INSET_WIDE = 22.0
    const val INSET_GLINT = 1.4

    private val SQRT_HALF = kotlin.math.sqrt(0.5)

    private val shapeCache = HashMap<Double, Outline>()

    @Synchronized
    fun shape(d: Double): Outline = shapeCache.getOrPut(d) { buildShape(d) }

    private fun buildShape(d: Double): Outline {
        val v0 = VERTICES
        val n = v0.size
        // Offset each edge inward by d.
        val px = DoubleArray(n)
        val py = DoubleArray(n)
        val ex = DoubleArray(n)
        val ey = DoubleArray(n)
        for (i in 0 until n) {
            val a = v0[i]
            val b = v0[(i + 1) % n]
            val l = hypot(b[0] - a[0], b[1] - a[1])
            ex[i] = (b[0] - a[0]) / l
            ey[i] = (b[1] - a[1]) / l
            px[i] = a[0] - ey[i] * d
            py[i] = a[1] + ex[i] * d
        }
        // Intersect neighbouring offset edges; re-round the corners.
        val vx = DoubleArray(n)
        val vy = DoubleArray(n)
        val vr = DoubleArray(n)
        for (i in 0 until n) {
            val e1 = (i - 1 + n) % n
            val e2 = i
            val den = ex[e1] * ey[e2] - ey[e1] * ex[e2]
            val t = ((px[e2] - px[e1]) * ey[e2] - (py[e2] - py[e1]) * ex[e2]) / den
            val convex = den > 0
            val r = v0[i][2]
            vx[i] = px[e1] + ex[e1] * t
            vy[i] = py[e1] + ey[e1] * t
            vr[i] = if (convex) max(1.5, r - d) else r + d
        }
        // Quadratic corners, 7 samples each.
        val dense = ArrayList<DoubleArray>(n * (CORNER_STEPS + 1))
        for (i in 0 until n) {
            val p = (i - 1 + n) % n
            val q = (i + 1) % n
            val cx = vx[i]
            val cy = vy[i]
            val d1 = hypot(vx[p] - cx, vy[p] - cy)
            val d2 = hypot(vx[q] - cx, vy[q] - cy)
            val r1 = min(vr[i], d1 / 2)
            val r2 = min(vr[i], d2 / 2)
            val ax = cx + (vx[p] - cx) / d1 * r1
            val ay = cy + (vy[p] - cy) / d1 * r1
            val bx = cx + (vx[q] - cx) / d2 * r2
            val by = cy + (vy[q] - cy) / d2 * r2
            for (k in 0..CORNER_STEPS) {
                val tt = k.toDouble() / CORNER_STEPS
                val u = 1 - tt
                dense += doubleArrayOf(
                    u * u * ax + 2 * u * tt * cx + tt * tt * bx,
                    u * u * ay + 2 * u * tt * cy + tt * tt * by,
                )
            }
        }
        // Start at the tip apex (the middle sample of the tip's corner).
        val rot = dense.subList(3, dense.size) + dense.subList(0, 3)
        return resample(rot, SAMPLES)
    }

    /** Resamples a closed polyline so points are spread evenly by arc length. */
    internal fun resample(poly: List<DoubleArray>, count: Int): Outline {
        data class Seg(val ax: Double, val ay: Double, val bx: Double, val by: Double, val len: Double)

        val segs = ArrayList<Seg>()
        var total = 0.0
        for (i in poly.indices) {
            val a = poly[i]
            val b = poly[(i + 1) % poly.size]
            val len = hypot(b[0] - a[0], b[1] - a[1])
            if (len > 1e-6) {
                segs += Seg(a[0], a[1], b[0], b[1], len)
                total += len
            }
        }
        val xs = ArrayList<Float>()
        val ys = ArrayList<Float>()
        val fs = ArrayList<Float>()
        var acc = 0.0
        for (s in segs) {
            val k = max(1, (count * s.len / total).roundToInt())
            for (j in 0 until k) {
                val u = j.toDouble() / k
                xs += (s.ax + (s.bx - s.ax) * u).toFloat()
                ys += (s.ay + (s.by - s.ay) * u).toFloat()
                fs += ((acc + s.len * u) / total).toFloat()
            }
            acc += s.len
        }
        return Outline(xs.toFloatArray(), ys.toFloatArray(), fs.toFloatArray())
    }

    /**
     * The outline at inset [d], melted toward a circle of radius `30 − 0.8·d` by [m] (0 = arrow, 1 = bead).
     * Each point lerps onto the circle at its own perimeter fraction, so the morph never tangles.
     */
    fun morphed(d: Double, m: Double): Outline {
        val s = shape(d)
        if (m <= 0.0) return s
        val r = BEAD_RADIUS - d * 0.8
        val n = s.size
        val xs = FloatArray(n)
        val ys = FloatArray(n)
        for (i in 0 until n) {
            val th = -PI / 2 + 2 * PI * s.frac[i]
            xs[i] = (s.x[i] + (r * cos(th) - s.x[i]) * m).toFloat()
            ys[i] = (s.y[i] + (r * sin(th) - s.y[i]) * m).toFloat()
        }
        return Outline(xs, ys, s.frac)
    }

    /**
     * Specular glints for an arrow rotated [deg] degrees on screen, at morph [m].
     * Front glints sit mid-run where the screen-space normal faces the top-left light (dot > 0.8);
     * back glints (45 %) where it faces directly away (dot < −0.86), for light bouncing inside the glass.
     */
    fun glints(m: Double, deg: Double, outline: Outline = morphed(INSET_GLINT, m)): List<Glint> {
        val pts = outline
        val n = pts.size
        val th = Math.toRadians(deg)
        val ct = cos(th)
        val st = sin(th)
        val lx = -SQRT_HALF
        val ly = -SQRT_HALF
        val sc = DoubleArray(n)
        for (i in 0 until n) {
            val a = (i - 2 + n) % n
            val b = (i + 2) % n
            var tx = (pts.x[b] - pts.x[a]).toDouble()
            var ty = (pts.y[b] - pts.y[a]).toDouble()
            val l = hypot(tx, ty).takeIf { it > 0 } ?: 1.0
            tx /= l
            ty /= l
            val nx = ty
            val ny = -tx
            val sx = nx * ct - ny * st
            val sy = nx * st + ny * ct
            sc[i] = sx * lx + sy * ly
        }
        val out = ArrayList<Glint>(4)
        fun runs(sign: Int, thr: Double) {
            val on = BooleanArray(n) { sign * sc[it] > thr }
            if (on.all { it }) return
            val start = on.indexOfFirst { !it }
            for (k in 1..n) {
                val i = (start + k) % n
                if (on[i] && !on[(i - 1 + n) % n]) {
                    var j = i
                    var len = 0
                    var best = -2.0
                    while (on[j % n] && len < n) {
                        best = max(best, sign * sc[j % n])
                        j++
                        len++
                    }
                    val mid = (i + floor(len / 2.0).toInt()) % n
                    val first = i
                    val last = (i + len - 1) % n
                    val span = hypot(
                        (pts.x[last] - pts.x[first]).toDouble(),
                        (pts.y[last] - pts.y[first]).toDouble(),
                    )
                    val w = min(1.0, (best - thr) / (1 - thr))
                    val strength = w * w * (3 - 2 * w)
                    val back = sign < 0
                    out += Glint(
                        x = pts.x[mid],
                        y = pts.y[mid],
                        radius = (10 + span * 0.3).coerceIn(12.0, 36.0).toFloat(),
                        alpha = (strength * if (back) 0.45 else 1.0).toFloat(),
                        back = back,
                    )
                }
            }
        }
        runs(1, 0.8)
        runs(-1, 0.86)
        return out
    }
}
