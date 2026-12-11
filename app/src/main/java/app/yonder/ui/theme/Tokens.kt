package app.yonder.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.yonder.R

/*
 * Design tokens, ported 1:1 from the approved prototype (design/prototype/Main.dc.html, palette "Bordeaux").
 * Lengths are in design units: dp in the 390 × 844 reference frame. Where this file and the prototype
 * disagree, the prototype wins.
 */

/** `rgba(r, g, b, a)` as in the prototype's CSS. */
fun rgba(r: Int, g: Int, b: Int, a: Float): Color = Color(r, g, b, (a * 255f + 0.5f).toInt().coerceIn(0, 255))

/** A CSS-style colour stop list: positions 0..1 (or design units for radial stops, see each use). */
typealias Stops = Array<Pair<Float, Color>>

/** A CSS box-shadow, in design units. Blur is the CSS blur radius (σ = blur / 2). */
data class BoxShadow(
    val dx: Float,
    val dy: Float,
    val blur: Float,
    val spread: Float = 0f,
    val color: Color,
    val inset: Boolean = false,
)

private fun inset(dx: Float, dy: Float, blur: Float, color: Color, spread: Float = 0f) =
    BoxShadow(dx, dy, blur, spread, color, inset = true)

private fun drop(dx: Float, dy: Float, blur: Float, color: Color, spread: Float = 0f) =
    BoxShadow(dx, dy, blur, spread, color, inset = false)

/** The four base colours. Ground, metal and type use only tints and shades of these. */
object Palette {
    val Oxblood = Color(0xFF25070A)
    val Gold = Color(0xFFD4AF37)
    val Charcoal = Color(0xFF1A1A1A)
    val Ivory = Color(0xFFE8E3D8)

    val Ink = Ivory
    val Muted = Color(0xFFA3958C)
    val Placeholder = Color(0xFF7E6E68)
    val Caret = Gold

    val GoldHighlight = Color(0xFFF1D98A)
    val GoldPale = Color(0xFFF6E3A1)
    val NeonCore = Color(0xFFFFF1C8)
    val GoldCream = Color(0xFFFFF6D6)
}

/** `radial-gradient(130% 80% at 50% 38%, #3B0D13 0%, #25070A 48%, #170406 100%)`. */
object Ground {
    const val RADIUS_X = 1.30f // × width
    const val RADIUS_Y = 0.80f // × height
    const val CENTER_X = 0.50f
    const val CENTER_Y = 0.38f
    val stops: Stops = arrayOf(0f to Color(0xFF3B0D13), 0.48f to Color(0xFF25070A), 1f to Color(0xFF170406))
}

/** Main-screen layout in the 390 × 844 reference frame. */
object Frame {
    const val WIDTH = 390f
    const val HEIGHT = 844f
    const val DIAL_CENTER_X = 195f
    const val DIAL_CENTER_Y = 368f
    const val LABEL_TOP = 576f
    const val LABEL_GAP = 12f
    const val LABEL_SIDE = 24f
    const val MENU_SIZE = 48f
    const val MENU_RIGHT = 24f // 390 − 318 − 48
    const val MENU_TOP = 20f
    const val SCREEN_RADIUS = 40f
}

/** The dial: brushed gold bezel, carved groove, gunmetal face, enamel index. */
object Dial {
    const val BEZEL_R = 162f
    const val GROOVE_R = 144f
    const val NEON_R = 140f
    const val FACE_R = 136f

    /** Sheen starts: bezel `20 − 0.3·heading`, face `−10 − 0.3·heading`. */
    const val BEZEL_SHEEN_BASE = 20f
    const val FACE_SHEEN_BASE = -10f

    /** Re-record the cached dial only when the sheen has moved this far. */
    const val SHEEN_EPSILON_DEG = 0.5f

    // Bezel, top to bottom.
    const val BEZEL_WASH_ANGLE = 160f
    val bezelWash: Stops = arrayOf(
        0f to rgba(255, 246, 214, 0.3f),
        0.38f to rgba(255, 246, 214, 0f),
        0.62f to rgba(30, 15, 0, 0f),
        1f to rgba(30, 15, 0, 0.35f),
    )
    val bezelBrushLight = rgba(255, 255, 255, 0.045f)
    val bezelBrushDark = rgba(0, 0, 0, 0.06f)
    val bezelMetal: Stops = arrayOf(
        0f to Color(0xFF8C6B1F),
        0.08f to Color(0xFFF1D98A),
        0.17f to Color(0xFFB8902F),
        0.29f to Color(0xFF6B5016),
        0.41f to Color(0xFFD4AF37),
        0.50f to Color(0xFFF6E3A1),
        0.60f to Color(0xFFA57F26),
        0.73f to Color(0xFF5E4612),
        0.86f to Color(0xFFCDAA48),
        1f to Color(0xFF8C6B1F),
    )
    val bezelShadows = listOf(
        drop(0f, 30f, 50f, rgba(0, 0, 0, 0.75f), spread = -14f),
        drop(0f, 10f, 18f, rgba(0, 0, 0, 0.45f)),
        inset(0f, 2f, 1f, rgba(255, 246, 214, 0.75f)),
        inset(0f, -3f, 3f, rgba(40, 22, 0, 0.65f)),
    )

    // Groove: `radial-gradient(circle, #0A0808, #151111)` (farthest corner).
    val grooveFill: Stops = arrayOf(0f to Color(0xFF0A0808), 1f to Color(0xFF151111))
    val grooveShadows = listOf(
        drop(0f, -1f, 1f, rgba(60, 35, 0, 0.6f)),
        drop(0f, 2f, 1f, rgba(255, 240, 200, 0.45f)),
        inset(0f, 4f, 7f, rgba(0, 0, 0, 0.9f)),
        inset(0f, -2f, 2f, rgba(255, 236, 180, 0.18f)),
    )

    // Face, top to bottom.
    /** `radial-gradient(circle at 36% 26%, rgba(232,227,216,.16) 0%, transparent 52%)` of the 272 box. */
    const val FACE_LIGHT_AT_X = 0.36f
    const val FACE_LIGHT_AT_Y = 0.26f
    val faceLight: Stops = arrayOf(0f to rgba(232, 227, 216, 0.16f), 0.52f to rgba(232, 227, 216, 0f))
    val faceBrushLight = rgba(255, 255, 255, 0.022f)
    val faceBrushDark = rgba(0, 0, 0, 0.04f)
    val faceMetal: Stops = arrayOf(
        0f to Color(0xFF1A1A1A),
        0.09f to Color(0xFF2F2E2C),
        0.22f to Color(0xFF161616),
        0.36f to Color(0xFF383532),
        0.50f to Color(0xFF131313),
        0.63f to Color(0xFF2B2A28),
        0.77f to Color(0xFF111111),
        0.89f to Color(0xFF302F2C),
        1f to Color(0xFF1A1A1A),
    )
    val faceShadows = listOf(
        drop(0f, 0f, 0f, rgba(0, 0, 0, 0.5f), spread = 1f),
        inset(0f, 10f, 18f, rgba(0, 0, 0, 0.7f)),
        inset(0f, -2f, 3f, rgba(255, 255, 255, 0.07f)),
    )

    /** Brushing: `repeating-radial-gradient(light 0 1px, dark 1px 2px)`. */
    const val BRUSH_PERIOD = 2f

    // Index lozenge: 6 × 12, radius 3, top edge 3 below the bezel's top.
    const val INDEX_W = 6f
    const val INDEX_H = 12f
    const val INDEX_RADIUS = 3f
    const val INDEX_TOP = -159f
    val indexEnamel: Stops = arrayOf(0f to Color.White, 0.5f to Color(0xFFE8E3D8), 1f to Color(0xFFB9B2A2))
    val indexShadows = listOf(
        drop(0f, 1f, 1f, rgba(0, 0, 0, 0.45f)),
        inset(0f, 1f, 1f, rgba(0, 0, 0, 0.25f)),
    )
    /** Aligned glow: `0 0 10·fill rgba(241,217,138, fill)`. */
    const val INDEX_GLOW_BLUR = 10f
    val indexGlow = Color(241, 217, 138)
}

/** The groove light: two arcs from 12 o'clock, each drawn as core, mid glow and halo. */
object Neon {
    data class Layer(
        val stroke: Float,
        val blur: Float,
        val opacity: Float,
        val screen: Boolean,
        val gold: Color,
        val ivory: Color,
    )

    val core = Layer(3f, 0.8f, 1f, screen = false, gold = Color(0xFFFFF1C8), ivory = Color(0xFFF4EFE6))
    val mid = Layer(7f, 4f, 0.85f, screen = true, gold = Color(0xFFF1D98A), ivory = Color(0xFFE8E3D8))
    val halo = Layer(20f, 14f, 0.7f, screen = true, gold = Color(0xFFD4AF37), ivory = Color(0xFFE8E3D8))
}

/** The thick smoked-glass arrowhead. Linear gradients run at `135° − θ` so the light stays put. */
object Glass {
    const val LIGHT_ANGLE = 135f
    /** The light point for the sheen, in the arrow box (before rotation). */
    const val SHEEN_X = -58f
    const val SHEEN_Y = -76f
    /** The CSS gradient box the arrow's linear gradients are measured against. */
    const val BOX = 340f

    // 1. Cast shadow.
    const val SHADOW_DX = 9f
    const val SHADOW_DY = 17f
    const val SHADOW_BLUR = 9f // filter: blur(9px), σ = 9
    const val SHADOW_OPACITY = 0.65f
    val shadowColor = Color.Black

    // 2. Caustic.
    const val CAUSTIC_DX = 6f
    const val CAUSTIC_DY = 11f
    const val CAUSTIC_BLUR = 5f
    const val CAUSTIC_BASE = 0.14f
    const val CAUSTIC_ALIGNED_EXTRA = 0.4f
    val causticIvory = Color(232, 227, 216)
    val causticGold = Color(241, 217, 138)

    // 3–4. Side walls.
    const val WALL_BACK_DX = 4f
    const val WALL_BACK_DY = 8f
    const val WALL_FRONT_DX = 2f
    const val WALL_FRONT_DY = 4f
    val wallBack: Stops = arrayOf(
        0.04f to rgba(232, 227, 216, 0.3f),
        0.30f to rgba(10, 9, 9, 0.94f),
        0.72f to rgba(10, 9, 9, 0.94f),
        0.98f to rgba(232, 227, 216, 0.22f),
    )
    val wallFront: Stops = arrayOf(
        0.04f to rgba(232, 227, 216, 0.4f),
        0.30f to rgba(22, 20, 19, 0.9f),
        0.72f to rgba(22, 20, 19, 0.9f),
        0.98f to rgba(232, 227, 216, 0.3f),
    )

    // 5. Refraction: `backdrop-filter: blur(6px) brightness(.6) saturate(1.2)`.
    const val REFRACTION_BLUR = 6f
    const val REFRACTION_BRIGHTNESS = 0.6f
    const val REFRACTION_SATURATION = 1.2f

    // 6. Smoke tint.
    val smoke: Stops = arrayOf(
        0.06f to rgba(60, 56, 54, 0.5f),
        0.36f to rgba(16, 14, 14, 0.72f),
        0.64f to rgba(8, 7, 7, 0.82f),
        0.96f to rgba(36, 32, 30, 0.62f),
    )

    // 7. Aligned tint × 0.85·fill.
    val alignedTint: Stops = arrayOf(
        0.20f to rgba(246, 227, 161, 0.6f),
        0.58f to rgba(212, 175, 55, 0.34f),
        0.86f to rgba(160, 120, 30, 0.42f),
    )
    const val ALIGNED_TINT_OPACITY = 0.85f

    // 8. Sheen (radial, design units).
    val sheen: Stops = arrayOf(0f to rgba(255, 255, 255, 0.32f), 38f to rgba(255, 255, 255, 0.08f), 92f to rgba(255, 255, 255, 0f))

    // 9. Bevel (2.6–14).
    val bevel: Stops = arrayOf(
        0.04f to rgba(255, 255, 255, 0.5f),
        0.22f to rgba(255, 255, 255, 0.2f),
        0.44f to rgba(255, 255, 255, 0.04f),
        0.62f to rgba(255, 255, 255, 0.02f),
        0.82f to rgba(255, 255, 255, 0.16f),
        0.98f to rgba(255, 255, 255, 0.34f),
    )

    // 10. Inner refraction line (14–15.5).
    val line: Stops = arrayOf(
        0.10f to rgba(255, 255, 255, 0.12f),
        0.45f to rgba(255, 255, 255, 0.04f),
        0.92f to rgba(255, 255, 255, 0.55f),
    )

    // 11. Rim (0–2.6).
    val rim: Stops = arrayOf(
        0.12f to rgba(255, 255, 255, 1f),
        0.30f to rgba(255, 255, 255, 0.8f),
        0.50f to rgba(255, 255, 255, 0.4f),
        0.70f to rgba(255, 255, 255, 0.32f),
        0.94f to rgba(255, 255, 255, 0.75f),
    )

    // 12. Glints: a at 0, .85a at 0.12 r, .22a at 0.32 r, 0 at r.
    val glintProfile = floatArrayOf(0f, 0.12f, 0.32f, 1f)
    val glintAlpha = floatArrayOf(1f, 0.85f, 0.22f, 0f)

    // 13. Core glow (radial at the centroid, design units).
    val coreGlow: Stops = arrayOf(
        0f to rgba(255, 248, 220, 1f),
        16f to rgba(255, 232, 160, 0.9f),
        38f to rgba(241, 217, 138, 0.6f),
        72f to rgba(212, 175, 55, 0.22f),
        104f to rgba(212, 175, 55, 0f),
    )

    // 14. Bloom: a 120 disc, `radial(.9, .5 at 45%, 0 at 72%)` of its farthest corner, blur 14, Screen, 0.75·fill.
    const val BLOOM_RADIUS = 60f
    const val BLOOM_GRADIENT_RADIUS = 84.85281f // 60·√2, CSS farthest-corner
    const val BLOOM_BLUR = 14f
    const val BLOOM_OPACITY = 0.75f
    val bloom: Stops = arrayOf(
        0f to rgba(255, 236, 170, 0.9f),
        0.45f to rgba(212, 175, 55, 0.5f),
        0.72f to rgba(212, 175, 55, 0f),
    )
}

/** The menu chevron and its container transform into the sheet. */
object Chevron {
    const val STROKE = 5f
    const val HALF_W = 9f
    const val HALF_H = 4.5f
    const val OPACITY = 0.62f
}

object SheetTokens {
    const val PAD_TOP = 20f
    const val PAD_SIDE = 24f
    const val PAD_BOTTOM = 36f
    const val HEADER_H = 48f
    const val TITLE_TOP = 32f
    const val PLATE_TOP = 36f
    const val PLATE_RADIUS = 20f
    const val PLATE_PAD_V = 18f
    const val PLATE_PAD_H = 20f
    const val PLATE_GAP = 10f
    const val SECTION_TOP = 32f
    const val SECTION_TOP_SMALL = 28f
    const val LABEL_GAP = 12f
    const val WELL_H = 56f
    const val WELL_RADIUS = 18f
    const val WELL_PAD_START = 18f
    const val KNOB = 56f
    const val KNOB_GAP = 10f
    const val CHIP_H = 44f
    const val CHIP_PAD_H = 16f
    const val CHIP_GAP = 8f
    const val PRESET_H = 56f
    const val PRESET_PAD_H = 18f
    const val PRESET_GAP = 10f
    const val JEWEL = 12f

    const val END_RADIUS = 40f
    const val START_RADIUS = 24f
    const val CONTENT_SLIDE = 14f
    const val MAIN_SCALE = 0.05f
    const val MAIN_FADE = 0.85f
    const val EDGE_SHADOW_BLUR = 60f
    const val EDGE_SHADOW_DY = 24f
    const val EDGE_SHADOW_ALPHA = 0.6f
    const val EDGE_HAIRLINE_ALPHA = 0.14f

    val plateFill: Stops = arrayOf(0f to rgba(232, 227, 216, 0.07f), 1f to rgba(232, 227, 216, 0.025f))
    val plateShadows = listOf(
        drop(0f, 8f, 18f, rgba(0, 0, 0, 0.35f)),
        inset(0f, 1f, 0f, rgba(255, 255, 255, 0.08f)),
        inset(0f, -1f, 0f, rgba(0, 0, 0, 0.4f)),
    )
    val wellFill = rgba(0, 0, 0, 0.32f)
    val wellShadows = listOf(
        drop(0f, 1f, 0f, rgba(255, 255, 255, 0.05f)),
        inset(0f, 3f, 6f, rgba(0, 0, 0, 0.6f)),
        inset(0f, -1f, 0f, rgba(255, 255, 255, 0.06f)),
    )
    /** `conic-gradient(from 20deg, …)` plus `radial-gradient(circle at 35% 28%, rgba(255,246,214,.6), transparent 45%)`. */
    const val KNOB_CONIC_FROM = 20f
    val knobMetal: Stops = arrayOf(
        0f to Color(0xFF8C6B1F),
        0.10f to Color(0xFFF1D98A),
        0.22f to Color(0xFFB8902F),
        0.36f to Color(0xFF6B5016),
        0.52f to Color(0xFFE3C566),
        0.66f to Color(0xFFA57F26),
        0.80f to Color(0xFF5E4612),
        0.92f to Color(0xFFCDAA48),
        1f to Color(0xFF8C6B1F),
    )
    val knobHighlight: Stops = arrayOf(0f to rgba(255, 246, 214, 0.6f), 0.45f to rgba(255, 246, 214, 0f))
    val knobShadows = listOf(
        drop(0f, 6f, 12f, rgba(0, 0, 0, 0.45f)),
        inset(0f, 1f, 1f, rgba(255, 246, 214, 0.8f)),
        inset(0f, -2f, 2f, rgba(40, 22, 0, 0.6f)),
    )
    val knobGlyph = Palette.Oxblood

    val chipFill: Stops = arrayOf(0f to rgba(232, 227, 216, 0.09f), 1f to rgba(232, 227, 216, 0.03f))
    val chipShadows = listOf(
        drop(0f, 3f, 8f, rgba(0, 0, 0, 0.35f)),
        inset(0f, 1f, 0f, rgba(255, 255, 255, 0.1f)),
    )

    val presetFill: Stops = arrayOf(0f to Color(0xFFF6E3A1), 0.45f to Color(0xFFD4AF37), 1f to Color(0xFFA57F26))
    val presetShadows = listOf(
        drop(0f, 6f, 14f, rgba(0, 0, 0, 0.45f)),
        inset(0f, 1f, 0f, rgba(255, 255, 255, 0.7f)),
        inset(0f, -2f, 2f, rgba(60, 35, 0, 0.45f)),
    )
    val presetInk = Palette.Oxblood

    /** `radial-gradient(circle at 35% 30%, #FFF6D6, #E9CC72 35%, #B8902F 70%, #6B5016)`. */
    val jewel: Stops = arrayOf(
        0f to Color(0xFFFFF6D6),
        0.35f to Color(0xFFE9CC72),
        0.70f to Color(0xFFB8902F),
        1f to Color(0xFF6B5016),
    )
    val jewelShadows = listOf(
        drop(0f, 0f, 10f, rgba(241, 217, 138, 0.7f)),
        drop(0f, 1f, 2f, rgba(0, 0, 0, 0.4f)),
    )
}

/** Heming Variable, the only typeface. Its `·`, `°` and `©` are blank, so the UI draws those as shapes. */
val Heming = FontFamily(
    Font(R.font.heming_variable, FontWeight.Light, variationSettings = FontVariation.Settings(FontVariation.weight(300))),
    Font(R.font.heming_variable, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.heming_variable, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
)

object Type {
    /**
     * CSS line boxes: half-leading split evenly above and below, nothing trimmed. Compose's default trims the
     * extra space above the first line and below the last, which made every block shorter than the prototype.
     */
    private val cssLines = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.None)

    /** CSS `line-height: normal` for Heming: hhea ascent 730 + descent 190 + line gap 100, per 1000 units. */
    private val normal = 1.02.em

    /*
     * Linear (unhinted, subpixel-positioned) glyph metrics, as Chrome lays text out. The default
     * TextMotion.Static rounds each advance to whole pixels, which made lines measurably wider than the design.
     */
    private val base = TextStyle(
        fontFamily = Heming,
        color = Palette.Ink,
        lineHeight = normal,
        lineHeightStyle = cssLines,
        textMotion = TextMotion.Animated,
    )

    /** Place name: 28 / 500 (300 while searching), −0.02 em, one line. */
    val placeName = base.copy(fontSize = 28.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.02).em, lineHeight = 1.1.em)
    /** Meta line: 12 / 400, +0.14 em, caps, muted. */
    val meta = base.copy(fontSize = 12.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.14.em, lineHeight = 1.em, color = Palette.Muted)
    val sheetTitle = base.copy(fontSize = 64.sp, fontWeight = FontWeight.Light, letterSpacing = (-0.03).em, lineHeight = 0.95.em)
    val poleName = base.copy(fontSize = 22.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.02).em, lineHeight = 1.1.em)
    val poleSub = base.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.16.em, color = Palette.Muted)
    val section = poleSub
    val wordmark = base.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.24.em, color = Palette.Muted)
    val field = base.copy(fontSize = 19.sp, fontWeight = FontWeight.Normal)
    val placeholder = field.copy(fontWeight = FontWeight.Light, color = Palette.Placeholder)
    val chip = base.copy(fontSize = 14.sp, fontWeight = FontWeight.Normal)
    val preset = base.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Palette.Oxblood)
    val footer = base.copy(fontSize = 12.sp, fontWeight = FontWeight.Normal, lineHeight = 1.6.em, color = Palette.Muted)
}
