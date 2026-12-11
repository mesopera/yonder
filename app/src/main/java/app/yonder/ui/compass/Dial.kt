package app.yonder.ui.compass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.boundingRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import app.yonder.core.CompassVisual
import app.yonder.ui.theme.BoxShadow
import app.yonder.ui.theme.CssPaint
import app.yonder.ui.theme.Dial
import app.yonder.ui.theme.Neon
import app.yonder.ui.theme.brushing
import app.yonder.ui.theme.circleRoundRect
import app.yonder.ui.theme.cssConicGradient
import app.yonder.ui.theme.cssLinearGradient
import app.yonder.ui.theme.cssRadial
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The brushed-metal dial. Bezel + groove and face + index are recorded into two cached layers and
 * re-recorded only when the sheen has moved more than half a degree; the groove light is drawn live.
 * All drawing is in design units around the dial centre (see [InstrumentGeometry]).
 */
class DialRenderer(
    private val back: GraphicsLayer,
    private val front: GraphicsLayer,
) {
    private val css = CssPaint()
    private val arcs = Path()
    private var recordedSheen = Float.NaN
    private var recordedGeometry: InstrumentGeometry? = null

    /** Draws the whole dial, including the pulse scale and the groove light. */
    fun draw(scope: DrawScope, v: CompassVisual, g: InstrumentGeometry) = with(scope) {
        val sheen = v.bezelSheenDeg
        if (recordedGeometry != g || recordedSheen.isNaN() || abs(sheen - recordedSheen) > Dial.SHEEN_EPSILON_DEG) {
            back.record { g.design(this) { drawBack(sheen) } }
            front.record { g.design(this) { drawFront(v.faceSheenDeg) } }
            recordedSheen = sheen
            recordedGeometry = g
        }
        scale(1f + v.pulse, pivot = g.pivot) {
            drawLayer(back)
            g.design(this) { drawNeon(Neon.core, v) }
            drawLayer(front)
            g.design(this) {
                drawIndexGlow(v.fill)
                drawNeon(Neon.mid, v)
                drawNeon(Neon.halo, v)
            }
        }
    }

    private fun DrawScope.drawBack(sheenDeg: Float) {
        val o = Offset.Zero
        val bezel = circleRoundRect(o, Dial.BEZEL_R)
        with(css) { boxShadows(bezel, Dial.bezelShadows, inset = false) }
        val bezelPath = Path().apply { addOval(bezel.boundingRect) }
        clipPath(bezelPath) {
            val r = Dial.BEZEL_R
            drawCircle(cssConicGradient(sheenDeg, o, Dial.bezelMetal), r, o)
            drawCircle(brushing(o, Dial.bezelBrushLight, Dial.bezelBrushDark, Dial.BRUSH_PERIOD), r, o)
            drawCircle(cssLinearGradient(Dial.BEZEL_WASH_ANGLE, 2 * r, 2 * r, o, Dial.bezelWash), r, o)
        }
        with(css) { boxShadows(bezel, Dial.bezelShadows, inset = true) }

        val groove = circleRoundRect(o, Dial.GROOVE_R)
        with(css) { boxShadows(groove, Dial.grooveShadows, inset = false) }
        // `radial-gradient(circle, …)` defaults to the farthest corner of the 288 box: r·√2.
        drawCircle(cssRadial(o, Dial.GROOVE_R * SQRT2, Dial.grooveFill), Dial.GROOVE_R, o)
        with(css) { boxShadows(groove, Dial.grooveShadows, inset = true) }
    }

    private fun DrawScope.drawFront(faceSheenDeg: Float) {
        val o = Offset.Zero
        val r = Dial.FACE_R
        val face = circleRoundRect(o, r)
        with(css) { boxShadows(face, Dial.faceShadows, inset = false) }
        clipPath(Path().apply { addOval(face.boundingRect) }) {
            drawCircle(cssConicGradient(faceSheenDeg, o, Dial.faceMetal), r, o)
            drawCircle(brushing(o, Dial.faceBrushLight, Dial.faceBrushDark, Dial.BRUSH_PERIOD), r, o)
            // Light at 36 % 26 % of the 272 box; farthest-corner radius from there.
            val lx = -r + 2 * r * Dial.FACE_LIGHT_AT_X
            val ly = -r + 2 * r * Dial.FACE_LIGHT_AT_Y
            val far = hypot(r - lx, r - ly)
            drawCircle(cssRadial(Offset(lx, ly), far, Dial.faceLight), r, o)
        }
        with(css) { boxShadows(face, Dial.faceShadows, inset = true) }

        val index = indexShape()
        with(css) { boxShadows(index, Dial.indexShadows, inset = false) }
        val ip = Path().apply { addRoundRect(index) }
        drawPath(ip, Brush.verticalGradient(*Dial.indexEnamel, startY = index.top, endY = index.bottom))
        with(css) { boxShadows(index, Dial.indexShadows, inset = true) }
    }

    private fun DrawScope.drawIndexGlow(fill: Float) {
        if (fill <= 0.001f) return
        val glow = BoxShadow(0f, 0f, Dial.INDEX_GLOW_BLUR * fill, 0f, Dial.indexGlow.copy(alpha = fill.coerceIn(0f, 1f)))
        with(css) { boxShadows(indexShape(), listOf(glow), inset = false) }
    }

    private fun indexShape(): RoundRect {
        val x = -Dial.INDEX_W / 2
        val y = Dial.INDEX_TOP
        return RoundRect(x, y, x + Dial.INDEX_W, y + Dial.INDEX_H, Dial.INDEX_RADIUS, Dial.INDEX_RADIUS)
    }

    /**
     * One layer of the groove light: the ivory breath (a full ring) and the gold sweep (two arcs from
     * 12 o'clock, `fill × 180°` each way, round caps).
     */
    private fun DrawScope.drawNeon(layer: Neon.Layer, v: CompassVisual) {
        val o = Offset.Zero
        val breath = v.breath
        if (breath > 0.001f) {
            with(css) {
                strokeArcBlurred(o, Dial.NEON_R, 0f, 360f, layer.stroke, layer.ivory, layer.blur, layer.opacity * breath, layer.screen)
            }
        }
        if (v.fill > 0.01f) {
            val sweep = 180f * v.fill.coerceIn(0f, 1f)
            val r = Dial.NEON_R
            val oval = androidx.compose.ui.geometry.Rect(-r, -r, r, r)
            arcs.reset()
            arcs.arcTo(oval, -90f, sweep, forceMoveTo = true)
            arcs.arcTo(oval, -90f, -sweep, forceMoveTo = true)
            with(css) { strokePathBlurred(arcs, layer.stroke, layer.gold, layer.blur, layer.opacity, layer.screen) }
        }
    }

    private companion object {
        const val SQRT2 = 1.4142135f
    }
}

/** Where the instrument sits on screen and how big a design unit is, in pixels. */
data class InstrumentGeometry(val pivot: Offset, val unitPx: Float) {
    /** Runs [block] with origin at the dial centre and one unit = one design dp. */
    inline fun design(scope: DrawScope, crossinline block: DrawScope.() -> Unit) = scope.withTransform({
        // Not `center`: inside this lambda that would be DrawTransform.center, the canvas centre.
        translate(pivot.x, pivot.y)
        scale(unitPx, unitPx, Offset.Zero)
    }) { block() }
}

