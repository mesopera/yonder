package app.yonder.ui.sheet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import app.yonder.ui.theme.BoxShadow
import app.yonder.ui.theme.Chevron
import app.yonder.ui.theme.CssPaint
import app.yonder.ui.theme.Frame
import app.yonder.ui.theme.Palette
import app.yonder.ui.theme.SheetTokens
import app.yonder.ui.theme.Type
import app.yonder.ui.theme.appendCopyright
import app.yonder.ui.theme.appendDegree
import app.yonder.ui.theme.appendDot
import app.yonder.ui.theme.cssConicGradient
import app.yonder.ui.theme.cssRadial
import app.yonder.ui.theme.cssSurface
import app.yonder.ui.theme.cssSurfaceLayers
import app.yonder.ui.theme.drawGround
import app.yonder.ui.theme.glyphInlineContent
import app.yonder.ui.theme.verticalStops
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Immutable
data class Preset(val label: String, val query: String)

val DefaultPresets = listOf(Preset("Ice cream", "ice cream"), Preset("Sephora", "Sephora"), Preset("Metro", "metro"))

@Immutable
data class SheetState(
    val poleActive: Boolean,
    val recents: List<String>,
    val presets: List<Preset> = DefaultPresets,
)

/** Where the menu chevron sits: the top-right corner, below the status bar. */
@Composable
fun chevronTop(): Dp = max(Frame.MENU_TOP.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())

/**
 * The menu chevron *is* the sheet: its 48 dp box grows from the top-right corner into the full-screen sheet.
 * [progress] (0 closed … 1 open) is read in layout and draw only.
 */
@Composable
fun TargetSheet(
    progress: () -> Float,
    open: Boolean,
    state: SheetState,
    query: TextFieldState,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    onPickPole: () -> Unit,
    onPick: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val top = chevronTop()
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val wPx = constraints.maxWidth
        val hPx = constraints.maxHeight
        val box = with(density) { Frame.MENU_SIZE.dp.toPx() }
        val x0 = wPx - with(density) { (Frame.MENU_RIGHT + Frame.MENU_SIZE).dp.toPx() }
        val y0 = with(density) { top.toPx() }

        fun rect(p: Float): FloatArray {
            val q = p.coerceIn(0f, 1f)
            return floatArrayOf(x0 * (1 - q), y0 * (1 - q), box + (wPx - box) * q, box + (hPx - box) * q)
        }

        val contentVisible by remember(progress) { derivedStateOf { progress() > 0.001f } }

        // The moving edge: a soft shadow while it travels (CSS: `0 24 60 rgba(0,0,0,.6·sin πp)`).
        val css = remember { CssPaint() }
        Spacer(
            Modifier.fillMaxSize().drawBehind {
                val p = progress()
                if (p <= 0.002f || p >= 0.998f) return@drawBehind
                val (x, y, w, h) = rect(p)
                val r = (SheetTokens.START_RADIUS + (SheetTokens.END_RADIUS - SheetTokens.START_RADIUS) * p) * density.density
                val a = (SheetTokens.EDGE_SHADOW_ALPHA * sin(PI * p)).toFloat()
                scale(density.density, density.density, Offset.Zero) {
                    val d = density.density
                    val rr = RoundRect(x / d, y / d, (x + w) / d, (y + h) / d, r / d, r / d)
                    with(css) {
                        boxShadows(rr, listOf(BoxShadow(0f, SheetTokens.EDGE_SHADOW_DY, SheetTokens.EDGE_SHADOW_BLUR, 0f, Color.Black.copy(alpha = a))), inset = false)
                    }
                }
            },
        )

        Box(
            Modifier
                .layout { measurable, constraints ->
                    val r = rect(progress())
                    val placeable = measurable.measure(Constraints.fixed(r[2].roundToInt(), r[3].roundToInt()))
                    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(r[0].roundToInt(), r[1].roundToInt()) }
                }
                .graphicsLayer {
                    val p = progress().coerceIn(0f, 1f)
                    shape = RoundedCornerShape((SheetTokens.START_RADIUS + (SheetTokens.END_RADIUS - SheetTokens.START_RADIUS) * p).dp)
                    clip = true
                }
                .drawBehind {
                    // Hairline `inset 0 0 0 1px rgba(232,227,216,.14·sin πp)`, under the children as in CSS.
                    val p = progress()
                    if (p > 0.002f && p < 0.998f) {
                        val a = (SheetTokens.EDGE_HAIRLINE_ALPHA * sin(PI * p)).toFloat()
                        val r = (SheetTokens.START_RADIUS + (SheetTokens.END_RADIUS - SheetTokens.START_RADIUS) * p).dp.toPx()
                        val sw = 1.dp.toPx()
                        drawRoundRect(
                            Palette.Ivory.copy(alpha = a),
                            topLeft = Offset(sw / 2, sw / 2),
                            size = Size(size.width - sw, size.height - sw),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(r - sw / 2),
                            style = Stroke(sw),
                        )
                    }
                },
        ) {
            // Ground fill, fixed to the screen, fading in fast: `min(1, 4p)`.
            FullScreen(progress, ::rect) {
                Spacer(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = (progress() * 4f).coerceIn(0f, 1f) }
                        .drawBehind { drawGround() },
                )
            }
            // The chevron, fading out by `1 − 5p`.
            ChevronButton(
                up = true,
                label = "Choose what to point at",
                onClick = onOpen,
                enabled = !open,
                modifier = Modifier.graphicsLayer { alpha = (1f - progress() * 5f).coerceIn(0f, 1f) },
            )
            // Content, fixed to the screen, fading and sliding in late.
            if (open || contentVisible) {
                FullScreen(progress, ::rect) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val c = ((progress() - 0.35f) / 0.65f).coerceIn(0f, 1f)
                                alpha = c
                                translationY = (1 - c) * SheetTokens.CONTENT_SLIDE.dp.toPx()
                            },
                    ) {
                        SheetContent(
                            state = state,
                            top = top,
                            query = query,
                            onClose = onClose,
                            onPickPole = onPickPole,
                            onPick = onPick,
                            onSubmit = onSubmit,
                            enabled = open,
                        )
                    }
                }
            }
        }
    }
}

/** Lays [content] out at full-screen size, offset so it stays fixed while the container moves. */
@Composable
private fun FullScreen(progress: () -> Float, rect: (Float) -> FloatArray, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier) {
        Box(
            Modifier.layout { measurable, constraints ->
                val r = rect(progress())
                val full = rect(1f)
                val placeable = measurable.measure(Constraints.fixed(full[2].roundToInt(), full[3].roundToInt()))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(-r[0].roundToInt(), -r[1].roundToInt())
                }
            },
        ) { content() }
    }
}

/** The soft fat chevron, `^` to open and `v` to close, in exactly the same spot. */
@Composable
fun ChevronButton(up: Boolean, label: String, onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Canvas(
        modifier
            .size(Frame.MENU_SIZE.dp)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
            .semantics {
                contentDescription = label
                role = Role.Button
            },
    ) {
        val c = Offset(size.width / 2, size.height / 2)
        val s = density
        val dy = if (up) Chevron.HALF_H else -Chevron.HALF_H
        val path = Path().apply {
            moveTo(c.x - Chevron.HALF_W * s, c.y + dy * s)
            lineTo(c.x, c.y - dy * s)
            lineTo(c.x + Chevron.HALF_W * s, c.y + dy * s)
        }
        drawPath(
            path,
            Palette.Ivory.copy(alpha = Chevron.OPACITY),
            style = Stroke(Chevron.STROKE * s, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun SheetContent(
    state: SheetState,
    top: Dp,
    query: TextFieldState,
    onClose: () -> Unit,
    onPickPole: () -> Unit,
    onPick: (String) -> Unit,
    onSubmit: () -> Unit,
    enabled: Boolean,
) {
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val viewport = maxHeight
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.ime)
                .verticalScroll(rememberScrollState()),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = viewport)
                    .padding(start = SheetTokens.PAD_SIDE.dp, end = SheetTokens.PAD_SIDE.dp, top = top, bottom = SheetTokens.PAD_BOTTOM.dp + bottom),
            ) {
                Row(Modifier.fillMaxWidth().height(SheetTokens.HEADER_H.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicText("YONDER", style = Type.wordmark)
                    Spacer(Modifier.weight(1f))
                    ChevronButton(up = false, label = "Close", onClick = onClose, enabled = enabled)
                }
                Spacer(Modifier.height(SheetTokens.TITLE_TOP.dp))
                BasicText("Point to", style = Type.sheetTitle, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(SheetTokens.PLATE_TOP.dp))
                PolePlate(active = state.poleActive, onClick = onPickPole, enabled = enabled)
                Spacer(Modifier.height(SheetTokens.SECTION_TOP.dp))
                NearestField(query, onSubmit, enabled)
                if (state.recents.isNotEmpty()) {
                    Spacer(Modifier.height(SheetTokens.SECTION_TOP_SMALL.dp))
                    SectionLabel("RECENT")
                    Spacer(Modifier.height(SheetTokens.LABEL_GAP.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SheetTokens.CHIP_GAP.dp),
                        verticalArrangement = Arrangement.spacedBy(SheetTokens.CHIP_GAP.dp),
                    ) {
                        state.recents.forEach { r -> Chip(r, { onPick(r) }, enabled) }
                    }
                }
                Spacer(Modifier.height(SheetTokens.SECTION_TOP_SMALL.dp))
                SectionLabel("PRESETS")
                Spacer(Modifier.height(SheetTokens.LABEL_GAP.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(SheetTokens.PRESET_GAP.dp),
                    verticalArrangement = Arrangement.spacedBy(SheetTokens.PRESET_GAP.dp),
                ) {
                    state.presets.forEach { p -> PresetPill(p.label, { onPick(p.query) }, enabled) }
                }
                Spacer(Modifier.weight(1f).heightIn(min = 32.dp))
                Footer()
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) = BasicText(text, style = Type.section, modifier = Modifier.semantics { heading() })

@Composable
private fun PolePlate(active: Boolean, onClick: () -> Unit, enabled: Boolean) {
    val sub = buildAnnotatedString {
        append("TRUE NORTH")
        appendDot()
        append("90")
        appendDegree()
        append("N 0")
        appendDegree()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .cssSurface(SheetTokens.PLATE_RADIUS.dp, SheetTokens.plateShadows) { verticalStops(SheetTokens.plateFill, it.height) }
            .selectable(selected = active, enabled = enabled, role = Role.Button, interactionSource = null, indication = null, onClick = onClick)
            .semantics { contentDescription = if (active) "North Pole, true north, selected" else "Point to the North Pole, true north" }
            .padding(horizontal = SheetTokens.PLATE_PAD_H.dp, vertical = SheetTokens.PLATE_PAD_V.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SheetTokens.PLATE_GAP.dp)) {
            BasicText("North Pole", style = Type.poleName)
            BasicText(sub, style = Type.poleSub, inlineContent = glyphInlineContent(Type.poleSub))
        }
        if (active) {
            Spacer(
                Modifier
                    .size(SheetTokens.JEWEL.dp)
                    .cssSurface((SheetTokens.JEWEL / 2).dp, SheetTokens.jewelShadows) {
                        // `circle at 35% 30%`, farthest corner.
                        val c = Offset(it.width * 0.35f, it.height * 0.30f)
                        cssRadial(c, kotlin.math.hypot(it.width - c.x, it.height - c.y), SheetTokens.jewel)
                    },
            )
        } else {
            BasicText("RESET", style = Type.poleSub)
        }
    }
}

@Composable
private fun NearestField(query: TextFieldState, onSubmit: () -> Unit, enabled: Boolean) {
    Row(verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            SectionLabel("NEAREST")
            Spacer(Modifier.height(SheetTokens.LABEL_GAP.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(SheetTokens.WELL_H.dp)
                    .cssSurface(SheetTokens.WELL_RADIUS.dp, SheetTokens.wellShadows) { SolidColor(SheetTokens.wellFill) }
                    .padding(start = SheetTokens.WELL_PAD_START.dp, end = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    state = query,
                    enabled = enabled,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = Type.field,
                    cursorBrush = SolidColor(Palette.Caret),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Go,
                    ),
                    onKeyboardAction = { onSubmit() },
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Nearest: a category or a name" },
                    decorator = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.text.isEmpty()) BasicText("ice cream, a pharmacy", style = Type.placeholder, maxLines = 1)
                            inner()
                        }
                    },
                )
            }
        }
        Spacer(Modifier.width(SheetTokens.KNOB_GAP.dp))
        Knob(onSubmit, enabled)
    }
}

/** The gold metal → button. */
@Composable
private fun Knob(onClick: () -> Unit, enabled: Boolean) {
    Canvas(
        Modifier
            .size(SheetTokens.KNOB.dp)
            .cssSurfaceLayers((SheetTokens.KNOB / 2).dp, SheetTokens.knobShadows) { s ->
                val c = Offset(s.width / 2, s.height / 2)
                val metal = cssConicGradient(SheetTokens.KNOB_CONIC_FROM, c, SheetTokens.knobMetal)
                val hl = Offset(s.width * 0.35f, s.height * 0.28f)
                val hlBrush = cssRadial(hl, kotlin.math.hypot(s.width - hl.x, s.height - hl.y), SheetTokens.knobHighlight)
                listOf(metal, hlBrush)
            }
            .clickable(interactionSource = null, indication = null, enabled = enabled, onClick = onClick)
            .semantics {
                contentDescription = "Point to it"
                role = Role.Button
            },
    ) {
        // `M2 9 H16 M10.5 3.5 L16 9 L10.5 14.5` in an 18 × 18 box, centred.
        val s = density
        val o = Offset(size.width / 2 - 9 * s, size.height / 2 - 9 * s)
        val p = Path().apply {
            moveTo(o.x + 2 * s, o.y + 9 * s)
            lineTo(o.x + 16 * s, o.y + 9 * s)
            moveTo(o.x + 10.5f * s, o.y + 3.5f * s)
            lineTo(o.x + 16 * s, o.y + 9 * s)
            lineTo(o.x + 10.5f * s, o.y + 14.5f * s)
        }
        drawPath(p, SheetTokens.knobGlyph, style = Stroke(1.8f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun Chip(label: String, onClick: () -> Unit, enabled: Boolean) {
    Box(
        Modifier
            .height(SheetTokens.CHIP_H.dp)
            .cssSurface((SheetTokens.CHIP_H / 2).dp, SheetTokens.chipShadows) { verticalStops(SheetTokens.chipFill, it.height) }
            .clickable(interactionSource = null, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = SheetTokens.CHIP_PAD_H.dp),
        contentAlignment = Alignment.Center,
    ) { BasicText(label, style = Type.chip, maxLines = 1) }
}

@Composable
private fun PresetPill(label: String, onClick: () -> Unit, enabled: Boolean) {
    Box(
        Modifier
            .height(SheetTokens.PRESET_H.dp)
            .cssSurface((SheetTokens.PRESET_H / 2).dp, SheetTokens.presetShadows) { verticalStops(SheetTokens.presetFill, it.height) }
            .clickable(interactionSource = null, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = SheetTokens.PRESET_PAD_H.dp),
        contentAlignment = Alignment.Center,
    ) { BasicText(label, style = Type.preset, maxLines = 1) }
}

@Composable
private fun Footer() {
    val text = buildAnnotatedString {
        append("Share any place from Google Maps to Yonder and the arrow points to it.\nNearby places ")
        appendCopyright()
        append("OpenStreetMap contributors.")
    }
    BasicText(text, style = Type.footer, inlineContent = glyphInlineContent(Type.footer))
}
