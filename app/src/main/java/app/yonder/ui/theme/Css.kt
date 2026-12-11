package app.yonder.ui.theme

import android.graphics.BlurMaskFilter
import android.graphics.RectF
import android.graphics.SweepGradient
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.boundingRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * Small CSS-to-Compose helpers, so the prototype's CSS can be ported value for value.
 * All of these work in whatever units the current DrawScope transform uses (design units for the instrument).
 */

/**
 * A CSS Gaussian σ → the radius Android's blur APIs take. Android converts radius r to σ = 0.57735·r + 0.5
 * (Skia's legacy conversion) for both BlurMaskFilter and RenderEffect.
 */
fun blurRadiusForSigma(sigma: Float): Float = max(0f, (sigma - 0.5f) / 0.57735f)

/** A reusable framework paint for blurred / blended draws that DrawScope can't express. */
class CssPaint {
    private val paint = android.graphics.Paint()
    private val masks = HashMap<Int, BlurMaskFilter>()
    private val rect = RectF()

    private fun mask(sigma: Float): BlurMaskFilter? {
        val r = blurRadiusForSigma(sigma)
        if (r < 0.05f) return null
        val key = (r * 20).toInt()
        return masks.getOrPut(key) { BlurMaskFilter(key / 20f, BlurMaskFilter.Blur.NORMAL) }
    }

    private fun prepare(color: Color, sigma: Float, alpha: Float, screen: Boolean, shader: Shader?): android.graphics.Paint {
        paint.reset()
        paint.isAntiAlias = true
        paint.color = color.copy(alpha = (color.alpha * alpha).coerceIn(0f, 1f)).toArgb()
        paint.maskFilter = mask(sigma)
        paint.shader = shader
        if (shader != null) paint.alpha = (alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
        if (screen) paint.blendMode = android.graphics.BlendMode.SCREEN
        return paint
    }

    /** Fills [path] blurred by [sigma] (CSS σ, current units). */
    fun DrawScope.fillBlurred(
        path: Path,
        color: Color,
        sigma: Float,
        alpha: Float = 1f,
        screen: Boolean = false,
        shader: Shader? = null,
    ) {
        if (alpha <= 0.001f) return
        val p = prepare(color, sigma, alpha, screen, shader)
        p.style = android.graphics.Paint.Style.FILL
        drawContext.canvas.nativeCanvas.drawPath(path.asAndroidPath(), p)
    }

    /** A round-capped arc stroke, blurred; angles in degrees clockwise from 3 o'clock. */
    fun DrawScope.strokeArcBlurred(
        center: Offset,
        radius: Float,
        startDeg: Float,
        sweepDeg: Float,
        stroke: Float,
        color: Color,
        sigma: Float,
        alpha: Float,
        screen: Boolean,
    ) {
        if (alpha <= 0.001f) return
        val p = prepare(color, sigma, alpha, screen, null)
        p.style = android.graphics.Paint.Style.STROKE
        p.strokeWidth = stroke
        p.strokeCap = android.graphics.Paint.Cap.ROUND
        rect.set(center.x - radius, center.y - radius, center.x + radius, center.y + radius)
        drawContext.canvas.nativeCanvas.drawArc(rect, startDeg, sweepDeg, false, p)
    }

    /**
     * Stroked, round-capped [path], blurred. One draw for the whole path, so where its parts overlap the light
     * doesn't add up (as in the prototype, where each SVG layer is blurred and blended as a group).
     */
    fun DrawScope.strokePathBlurred(path: Path, stroke: Float, color: Color, sigma: Float, alpha: Float, screen: Boolean) {
        if (alpha <= 0.001f) return
        val p = prepare(color, sigma, alpha, screen, null)
        p.style = android.graphics.Paint.Style.STROKE
        p.strokeWidth = stroke
        p.strokeCap = android.graphics.Paint.Cap.ROUND
        p.strokeJoin = android.graphics.Paint.Join.ROUND
        drawContext.canvas.nativeCanvas.drawPath(path.asAndroidPath(), p)
    }

    /**
     * CSS box-shadows for a rounded rectangle (a circle is a RoundRect with radius = half its size).
     * Outer shadows are clipped to outside the shape, as CSS does; inset shadows are clipped inside it.
     */
    fun DrawScope.boxShadows(shape: RoundRect, shadows: List<BoxShadow>, inset: Boolean, alpha: Float = 1f) {
        val list = shadows.filter { it.inset == inset }
        if (list.isEmpty()) return
        val shapePath = Path().apply { addRoundRect(shape) }
        if (!inset) {
            clipPath(shapePath, ClipOp.Difference) {
                for (s in list) {
                    val p = Path().apply { addRoundRect(shape.grow(s.spread).translate(Offset(s.dx, s.dy))) }
                    fillBlurred(p, s.color, s.blur / 2f, alpha)
                }
            }
        } else {
            clipPath(shapePath) {
                for (s in list) {
                    val margin = s.blur * 2 + abs(s.dx) + abs(s.dy) + abs(s.spread) + 8f
                    val p = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(shape.boundingRect.inflate(margin))
                        addRoundRect(shape.grow(-s.spread).translate(Offset(s.dx, s.dy)))
                    }
                    fillBlurred(p, s.color, s.blur / 2f, alpha)
                }
            }
        }
    }
}

fun circleRoundRect(center: Offset, r: Float) =
    RoundRect(center.x - r, center.y - r, center.x + r, center.y + r, r, r)

fun RoundRect.grow(by: Float): RoundRect {
    if (by == 0f) return this
    val rad = max(0f, topLeftCornerRadius.x + by)
    return RoundRect(left - by, top - by, right + by, bottom + by, rad, rad)
}

fun RoundRect.translate(o: Offset): RoundRect =
    RoundRect(left + o.x, top + o.y, right + o.x, bottom + o.y, topLeftCornerRadius, topRightCornerRadius, bottomRightCornerRadius, bottomLeftCornerRadius)

fun Rect.inflate(by: Float) = Rect(left - by, top - by, right + by, bottom + by)

/**
 * `linear-gradient(<angle>deg, …)` over a [w] × [h] box centred on [center]: 0° points up, 90° right, and the
 * gradient line is long enough that the box's corners land on 0 % and 100 %.
 */
fun cssLinearGradient(angleDeg: Float, w: Float, h: Float, center: Offset, stops: Stops): Brush {
    val a = Math.toRadians(angleDeg.toDouble())
    val dx = sin(a).toFloat()
    val dy = -cos(a).toFloat()
    val len = abs(w * sin(a)).toFloat() + abs(h * cos(a)).toFloat()
    val half = Offset(dx * len / 2f, dy * len / 2f)
    return Brush.linearGradient(*stops, start = center - half, end = center + half)
}

/** `radial-gradient(circle at <center>, …)` with stops in absolute units; the last stop sets the radius. */
fun cssRadialAbsolute(center: Offset, stops: Stops, alpha: Float = 1f): Brush {
    val r = stops.last().first
    val norm = Array(stops.size) { i ->
        val (pos, c) = stops[i]
        (pos / r) to c.copy(alpha = c.alpha * alpha)
    }
    return Brush.radialGradient(*norm, center = center, radius = r)
}

/** A radial gradient with fractional stops over [radius]. */
fun cssRadial(center: Offset, radius: Float, stops: Stops, alpha: Float = 1f): Brush {
    val s = Array(stops.size) { i -> stops[i].first to stops[i].second.copy(alpha = stops[i].second.alpha * alpha) }
    return Brush.radialGradient(*s, center = center, radius = radius)
}

/** `conic-gradient(from <fromDeg>, …)`: 0° is 12 o'clock, clockwise. */
fun cssConicGradient(fromDeg: Float, center: Offset, stops: Stops): Brush = object : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val colors = IntArray(stops.size) { stops[it].second.toArgb() }
        val positions = FloatArray(stops.size) { stops[it].first }
        return SweepGradient(center.x, center.y, colors, positions).apply {
            setLocalMatrix(android.graphics.Matrix().apply { setRotate(fromDeg - 90f, center.x, center.y) })
        }
    }

    override fun equals(other: Any?) = this === other
    override fun hashCode() = System.identityHashCode(this)
}

/** `repeating-radial-gradient(light 0 1px, dark 1px 2px)`: fine concentric brushing. */
fun brushing(center: Offset, light: Color, dark: Color, period: Float): Brush = Brush.radialGradient(
    0f to light, 0.5f to light, 0.5f to dark, 1f to dark,
    center = center,
    radius = period,
    tileMode = TileMode.Repeated,
)

/** The page ground: an elliptical `radial-gradient(130% 80% at 50% 38%, …)` filling the whole size. */
fun DrawScope.drawGround() {
    val w = size.width
    val h = size.height
    val rx = w * Ground.RADIUS_X
    val ry = h * Ground.RADIUS_Y
    val c = Offset(w * Ground.CENTER_X, h * Ground.CENTER_Y)
    val sy = ry / rx
    // Draw a circle-gradient of radius rx, squashed vertically to an ellipse about the centre.
    scale(1f, sy, pivot = c) {
        drawRect(
            brush = Brush.radialGradient(*Ground.stops, center = c, radius = rx),
            topLeft = Offset(0f, c.y - c.y / sy),
            size = Size(w, h / sy),
        )
    }
}
