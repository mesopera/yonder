package app.yonder.ui.compass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.yonder.core.ArrowGeometry
import app.yonder.core.CompassVisual
import app.yonder.core.Outline
import app.yonder.ui.theme.CssPaint
import app.yonder.ui.theme.Glass
import app.yonder.ui.theme.Stops
import app.yonder.ui.theme.blurRadiusForSigma
import app.yonder.ui.theme.cssLinearGradient
import app.yonder.ui.theme.cssRadialAbsolute
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The arrow's outlines as paths, for one morph step. */
class ArrowPaths(m: Double) {
    private fun Outline.toPath(into: Path = Path()): Path {
        into.moveTo(x[0], y[0])
        for (i in 1 until size) into.lineTo(x[i], y[i])
        into.close()
        return into
    }

    private fun band(a: Outline, b: Outline) = Path().apply {
        fillType = PathFillType.EvenOdd
        a.toPath(this)
        b.toPath(this)
    }

    private val o0 = ArrowGeometry.morphed(0.0, m)
    private val o1 = ArrowGeometry.morphed(ArrowGeometry.INSET_RIM, m)
    private val o2 = ArrowGeometry.morphed(ArrowGeometry.INSET_BEVEL, m)
    private val o3 = ArrowGeometry.morphed(ArrowGeometry.INSET_LINE, m)

    val outer: Path = o0.toPath()
    val inner: Path = o1.toPath()
    val core: Path = ArrowGeometry.morphed(ArrowGeometry.INSET_CORE, m).toPath()
    val rimBand: Path = band(o0, o1)
    val bevelBand: Path = band(o1, o2)
    val lineBand: Path = band(o2, o3)
    val glintOutline: Outline = ArrowGeometry.morphed(ArrowGeometry.INSET_GLINT, m)
}

/**
 * The thick smoked-glass arrowhead. Layers, bottom to top, as in the prototype:
 * shadow, caustic, two side walls ([drawUnderlay]); then refraction, smoke, gold tint, sheen, bevel,
 * refraction line, rim, glints, core glow and bloom ([drawGlass]).
 */
class GlassArrowRenderer(private val refract: GraphicsLayer) {
    private val css = CssPaint()
    private var pathsKey = Int.MIN_VALUE
    private var paths = ArrowPaths(0.0)
    private val pxMatrix = Matrix()
    private val pxClip = Path()

    private val refractFilter = ColorFilter.colorMatrix(
        ColorMatrix().apply {
            setToSaturation(Glass.REFRACTION_SATURATION)
            val b = Glass.REFRACTION_BRIGHTNESS
            timesAssign(ColorMatrix(floatArrayOf(b, 0f, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
        },
    )

    private fun pathsFor(morph: Float): ArrowPaths {
        // Cache by morph to 3 decimals, as the prototype does.
        val key = (morph * 1000f).roundToInt()
        if (key != pathsKey) {
            paths = ArrowPaths(key / 1000.0)
            pathsKey = key
        }
        return paths
    }

    /** The linear gradients' angle: `135° − θ`, so the light stays fixed on screen. */
    private fun lightBrush(deg: Float, stops: Stops): Brush =
        cssLinearGradient(Glass.LIGHT_ANGLE - deg, Glass.BOX, Glass.BOX, Offset.Zero, stops)

    /** Shadow, caustic and side walls: everything beneath the glass, which the refraction then sees. */
    fun drawUnderlay(scope: DrawScope, v: CompassVisual, g: InstrumentGeometry) = with(scope) {
        val p = pathsFor(v.morph)
        val deg = v.needleDeg
        g.design(this) {
            // 1. Cast shadow, offset in screen space.
            withTransform({ translate(Glass.SHADOW_DX, Glass.SHADOW_DY); rotate(deg, Offset.Zero) }) {
                with(css) { fillBlurred(p.outer, Glass.shadowColor, Glass.SHADOW_BLUR, Glass.SHADOW_OPACITY) }
            }
            // 2. Caustic: focused light inside the shadow, turning gold as it aligns.
            val c = lerp(Glass.causticIvory, Glass.causticGold, v.fill)
            withTransform({ translate(Glass.CAUSTIC_DX, Glass.CAUSTIC_DY); rotate(deg, Offset.Zero) }) {
                with(css) {
                    fillBlurred(p.core, c, Glass.CAUSTIC_BLUR, Glass.CAUSTIC_BASE + Glass.CAUSTIC_ALIGNED_EXTRA * v.fill)
                }
            }
            // 3–4. Side walls: the glass's visible thickness.
            val wallAlpha = 0.95f - 0.35f * v.morph
            withTransform({ translate(Glass.WALL_BACK_DX, Glass.WALL_BACK_DY); rotate(deg, Offset.Zero) }) {
                drawPath(p.outer, lightBrush(deg, Glass.wallBack), alpha = wallAlpha)
            }
            withTransform({ translate(Glass.WALL_FRONT_DX, Glass.WALL_FRONT_DY); rotate(deg, Offset.Zero) }) {
                drawPath(p.outer, lightBrush(deg, Glass.wallFront), alpha = wallAlpha)
            }
        }
    }

    /**
     * The glass itself. [below] holds the dial and the underlay; the refraction redraws it blurred and darkened,
     * clipped to the arrow (we own everything behind the glass, so no backdrop API is needed).
     */
    fun drawGlass(scope: DrawScope, v: CompassVisual, g: InstrumentGeometry, below: GraphicsLayer) = with(scope) {
        val p = pathsFor(v.morph)
        val deg = v.needleDeg

        // 5. Refraction: a small square around the pivot is enough (arrow reach 118 + 3σ of blur).
        val half = (REFRACT_HALF * g.unitPx).roundToInt()
        val topLeft = IntOffset((g.pivot.x).roundToInt() - half, (g.pivot.y).roundToInt() - half)
        refract.renderEffect = BlurEffect(
            blurRadiusForSigma(Glass.REFRACTION_BLUR * g.unitPx),
            blurRadiusForSigma(Glass.REFRACTION_BLUR * g.unitPx),
            TileMode.Clamp,
        )
        refract.colorFilter = refractFilter
        refract.topLeft = topLeft
        refract.record(size = IntSize(half * 2, half * 2)) {
            withTransform({ translate(-topLeft.x.toFloat(), -topLeft.y.toFloat()) }) { drawLayer(below) }
        }
        pxMatrix.reset()
        pxMatrix.translate(g.pivot.x, g.pivot.y)
        pxMatrix.scale(g.unitPx, g.unitPx)
        pxMatrix.rotateZ(deg)
        pxClip.reset()
        pxClip.addPath(p.outer)
        pxClip.transform(pxMatrix)
        clipPath(pxClip) { drawLayer(refract) }

        g.design(this) {
            rotate(deg, Offset.Zero) {
                // 6. Smoke tint.
                drawPath(p.outer, lightBrush(deg, Glass.smoke))
                // 7. Gold through the whole glass when aligned.
                if (v.fill > 0.001f) {
                    drawPath(p.outer, lightBrush(deg, Glass.alignedTint), alpha = Glass.ALIGNED_TINT_OPACITY * v.fill)
                }
                // 8. Sheen: a highlight fixed in screen space, sliding across the glass as it turns.
                val th = Math.toRadians(deg.toDouble())
                val lx = (Glass.SHEEN_X * cos(th) + Glass.SHEEN_Y * sin(th)).toFloat()
                val ly = (-Glass.SHEEN_X * sin(th) + Glass.SHEEN_Y * cos(th)).toFloat()
                drawPath(p.inner, cssRadialAbsolute(Offset(lx, ly), Glass.sheen))
                // 9–11. Bevel, inner refraction line, rim.
                drawPath(p.bevelBand, lightBrush(deg, Glass.bevel))
                drawPath(p.lineBand, lightBrush(deg, Glass.line))
                drawPath(p.rimBand, lightBrush(deg, Glass.rim))

                clipPath(p.outer) {
                    // 12. Specular glints.
                    for (gl in ArrowGeometry.glints(v.morph.toDouble(), deg.toDouble(), p.glintOutline)) {
                        val c = Offset(gl.x, gl.y)
                        val stops = Array(Glass.glintProfile.size) { i ->
                            Glass.glintProfile[i] to Color.White.copy(alpha = (gl.alpha * Glass.glintAlpha[i]).coerceIn(0f, 1f))
                        }
                        drawCircle(Brush.radialGradient(*stops, center = c, radius = gl.radius), gl.radius, c)
                    }
                    // 13. Core glow at the centroid.
                    if (v.fill > 0.001f) {
                        val c = Offset(ArrowGeometry.CENTROID_X, ArrowGeometry.CENTROID_Y)
                        drawCircle(
                            cssRadialAbsolute(c, Glass.coreGlow, alpha = (v.fill * v.coreGlowShimmer).coerceIn(0f, 1f)),
                            Glass.coreGlow.last().first,
                            c,
                        )
                    }
                }
                // 14. Bloom, spilling past the edges.
                if (v.fill > 0.001f) {
                    val c = Offset(ArrowGeometry.CENTROID_X, ArrowGeometry.CENTROID_Y)
                    val shader = RadialGradientShader(
                        center = c,
                        radius = Glass.BLOOM_GRADIENT_RADIUS,
                        colors = Glass.bloom.map { it.second },
                        colorStops = Glass.bloom.map { it.first },
                    )
                    val bloomPath = Path().apply {
                        addOval(androidx.compose.ui.geometry.Rect(c, Glass.BLOOM_RADIUS))
                    }
                    with(css) {
                        fillBlurred(
                            bloomPath, Color.White, Glass.BLOOM_BLUR,
                            alpha = Glass.BLOOM_OPACITY * v.fill, screen = true, shader = shader,
                        )
                    }
                }
            }
        }
    }

    private fun lerp(a: Color, b: Color, t: Float): Color {
        val u = t.coerceIn(0f, 1f)
        return Color(
            a.red + (b.red - a.red) * u,
            a.green + (b.green - a.green) * u,
            a.blue + (b.blue - a.blue) * u,
            1f,
        )
    }

    private companion object {
        const val REFRACT_HALF = 150f
    }
}
