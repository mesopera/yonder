package app.yonder.ui.compass

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.yonder.core.CompassVisual
import app.yonder.ui.theme.Frame
import app.yonder.ui.theme.Type
import app.yonder.ui.theme.appendDot
import app.yonder.ui.theme.glyphInlineContent

/** The two label lines under the dial. */
@Immutable
data class LabelState(
    val line1: String,
    val line2: String,
    val line2b: String? = null,
    /** Searching: weight 300 and 72 % opacity. */
    val searching: Boolean = false,
)

/** Main-screen geometry: the 390 × 844 frame scaled to the window, dial centre at 368 / 844 of the height. */
@Immutable
data class MainLayout(val scale: Float, val dialCenterY: Dp, val labelTop: Dp) {
    companion object {
        fun of(width: Dp, height: Dp): MainLayout {
            val scale = minOf(width.value / Frame.WIDTH, height.value / Frame.HEIGHT).takeIf { it.isFinite() && it > 0f } ?: 1f
            val cy = height * (Frame.DIAL_CENTER_Y / Frame.HEIGHT)
            return MainLayout(scale, cy, cy + ((Frame.LABEL_TOP - Frame.DIAL_CENTER_Y) * scale).dp)
        }
    }
}

/**
 * The instrument: dial, groove light and glass arrow. [visual] is read only in the draw phase, so a new
 * frame redraws without recomposing.
 */
@Composable
fun CompassInstrument(visual: () -> CompassVisual, layout: MainLayout, modifier: Modifier = Modifier) {
    Spacer(
        modifier.drawWithCache {
            val dial = DialRenderer(obtainGraphicsLayer(), obtainGraphicsLayer())
            val glass = GlassArrowRenderer(obtainGraphicsLayer())
            val below = obtainGraphicsLayer()
            val g = InstrumentGeometry(
                pivot = Offset(size.width / 2f, layout.dialCenterY.toPx()),
                unitPx = density * layout.scale,
            )
            onDrawBehind {
                val v = visual()
                below.record {
                    dial.draw(this, v, g)
                    glass.drawUnderlay(this, v, g)
                }
                drawLayer(below)
                glass.drawGlass(this, v, g, below)
            }
        },
    )
}

/** Place name and meta line (`340 M · NE`). */
@Composable
fun CompassLabel(state: LabelState, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText(
            text = state.line1,
            style = Type.placeName.copy(
                fontWeight = if (state.searching) FontWeight.Light else FontWeight.Medium,
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.alpha(if (state.searching) 0.72f else 1f),
        )
        Spacer(Modifier.height(Frame.LABEL_GAP.dp))
        val meta = buildAnnotatedString {
            append(state.line2)
            state.line2b?.takeIf { it.isNotEmpty() }?.let {
                appendDot()
                append(it)
            }
        }
        BasicText(
            text = meta,
            style = Type.meta.copy(textAlign = TextAlign.Center),
            maxLines = 1,
            inlineContent = glyphInlineContent(Type.meta),
        )
    }
}

/** The main screen: the instrument and its label. Nothing else. */
@Composable
fun CompassScreen(
    label: LabelState,
    description: String,
    visual: () -> CompassVisual,
    modifier: Modifier = Modifier,
    onLongPress: (() -> Unit)? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val layout = MainLayout.of(maxWidth, maxHeight)
        CompassInstrument(
            visual = visual,
            layout = layout,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (onLongPress != null) {
                        Modifier.pointerInput(onLongPress) { detectTapGestures(onLongPress = { onLongPress() }) }
                    } else {
                        Modifier
                    },
                )
                .clearAndSetSemantics {
                    contentDescription = description
                    liveRegion = LiveRegionMode.Polite
                },
        )
        CompassLabel(
            state = label,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Frame.LABEL_SIDE.dp)
                .offset(y = layout.labelTop)
                .clearAndSetSemantics { },
        )
    }
}
