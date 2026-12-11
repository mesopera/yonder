package app.yonder.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

/**
 * Heming's `·`, `°` and `©` are blank glyphs, and Android won't fall back for a glyph that exists but is
 * empty, so the UI draws them as small shapes in [InlineTextContent], sized as in the prototype's CSS.
 */
object Glyph {
    const val DOT = "yonder.dot"
    const val DEGREE = "yonder.degree"
    const val COPYRIGHT = "yonder.copyright"
}

fun AnnotatedString.Builder.appendDot() = appendInlineContent(Glyph.DOT, "·")
fun AnnotatedString.Builder.appendDegree() = appendInlineContent(Glyph.DEGREE, "°")
fun AnnotatedString.Builder.appendCopyright() = appendInlineContent(Glyph.COPYRIGHT, "©")

@Composable
fun glyphInlineContent(style: TextStyle, color: Color = style.color): Map<String, InlineTextContent> {
    val density = LocalDensity.current
    val fontPx = with(density) { style.fontSize.toPx() }
    // CSS adds letter-spacing after every character; Android splits it half before, half after. Shift the
    // margins by half the spacing so the shapes land where the prototype puts them.
    val ls = if (style.letterSpacing.isEm) style.letterSpacing.value else 0f
    return remember(fontPx, density.density, color, ls) {
        fun dpToEm(dp: Float) = dp * density.density / fontPx

        // `·`: a 3 dp dot, 0.55 em before and 0.7 em after, raised 1 dp.
        val dotDp = 3f
        val before = 0.55f + ls / 2
        val after = 0.7f - ls / 2
        val dot = InlineTextContent(
            Placeholder((before + dpToEm(dotDp) + after).em, 1.em, PlaceholderVerticalAlign.TextCenter),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = dotDp / 2 * density.density
                drawCircle(color, r, Offset(before * fontPx + r, size.height / 2 - density.density))
            }
        }

        // `°`: a 3 dp content box with a 1.2 dp border (5.4 dp outside), top-aligned; 0.05 em before, 0.15 em after.
        val ringOuter = 3f + 2 * 1.2f
        val degBefore = 0.05f + ls / 2
        val degAfter = 0.15f - ls / 2
        val degree = InlineTextContent(
            Placeholder((degBefore + dpToEm(ringOuter) + degAfter).em, 0.72.em, PlaceholderVerticalAlign.AboveBaseline),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 1.2f * density.density
                val r = (ringOuter * density.density - stroke) / 2
                drawCircle(color, r, Offset(degBefore * fontPx + r + stroke / 2, r + stroke / 2), style = Stroke(stroke))
            }
        }

        // `©`: a 1.05 em ring with a 1 dp stroke and a small "c" inside; 0.15 em after.
        val copyright = InlineTextContent(
            Placeholder(1.2.em, 1.05.em, PlaceholderVerticalAlign.TextCenter),
        ) {
            Box(Modifier.fillMaxSize()) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = density.density
                    val d = 1.05f * fontPx
                    drawCircle(color, (d - stroke) / 2, Offset(d / 2, size.height / 2), style = Stroke(stroke))
                }
                // Centre the "c" in the ring, not in the ring plus its right margin.
                val margin = (0.15f * fontPx / density.density).dp
                Box(Modifier.fillMaxSize().padding(end = margin), contentAlignment = Alignment.Center) {
                    BasicText("c", style = style.copy(fontSize = style.fontSize * 0.85f, color = color, letterSpacing = 0.em, lineHeight = 0.95.em))
                }
            }
        }
        mapOf(Glyph.DOT to dot, Glyph.DEGREE to degree, Glyph.COPYRIGHT to copyright)
    }
}
