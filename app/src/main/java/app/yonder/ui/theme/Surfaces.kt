package app.yonder.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp

/**
 * A CSS-styled box: outer shadows (clipped outside), a fill, then inset shadows, all behind the content.
 * [fill] gets the box size in dp; [radius] is the corner radius (use half the height for pills).
 */
fun Modifier.cssSurface(radius: Dp, shadows: List<BoxShadow>, fill: (Size) -> Brush): Modifier =
    cssSurfaceLayers(radius, shadows) { listOf(fill(it)) }

/** As [cssSurface], with several background layers listed bottom to top. */
fun Modifier.cssSurfaceLayers(radius: Dp, shadows: List<BoxShadow>, layers: (Size) -> List<Brush>): Modifier = drawWithCache {
    val css = CssPaint()
    val w = size.width / density
    val h = size.height / density
    val r = radius.value.coerceAtMost(minOf(w, h) / 2)
    val rr = RoundRect(0f, 0f, w, h, r, r)
    val path = Path().apply { addRoundRect(rr) }
    val brushes = layers(Size(w, h))
    onDrawBehind {
        scale(density, density, Offset.Zero) {
            with(css) { boxShadows(rr, shadows, inset = false) }
            brushes.forEach { drawPath(path, it) }
            with(css) { boxShadows(rr, shadows, inset = true) }
        }
    }
}

/** `linear-gradient(180deg, …)` over a box of height [h] (dp). */
fun verticalStops(stops: Stops, h: Float): Brush = Brush.verticalGradient(*stops, startY = 0f, endY = h)
