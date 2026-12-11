# Yonder — design spec (locked 2026-12-11)

This is the approved design for Yonder, the compass that points at one place. Everything needed to rebuild it is in this folder:

| Folder | What's in it |
|---|---|
| `screens/` | Full-resolution renders (2×, 780 × 1688) of every key screen |
| `boards/` | Contact sheets: states, sheet, transform, alignment, arrival, glints, searching, and the System board |
| `prototype/` | The interactive prototype's source (`Main`, `States`, `System` boards plus `canvas.json`) |
| `fonts/` | Heming Variable (the only typeface) |
| `tools/` | The renderer that produced every image here, from the prototype's own code |

- **Live prototype:** https://claude.ai/artifact/4MjjKLqe6yCbsEiBhXeN9P. Drag sideways to turn the phone; tap `^` at the top right to open the sheet.
- **Source of truth:** `prototype/Main.dc.html`. Every number below comes from it. Where they disagree, the prototype wins.

![States](boards/states.png)

---

## 1. Principles

1. **The arrow is the interface.** No map, no list, no compass rose.
2. **Gold light is earned.** Gold glows only when you face the target.
3. **Real materials, one light.** Brushed metal and smoked glass, lit from the top left. Highlights stay fixed while the arrow turns, so it reads as one solid object.
4. **Everything springs.** Nothing runs on a timer except the searching breath.

---

## 2. Colour: Bordeaux

Four base colours. Ground, metal and type use only tints and shades of these.

| Token | Hex | Use |
|---|---|---|
| `oxblood` | `#25070A` | Ground; preset label ink |
| `gold` | `#D4AF37` | Bezel metal, presets, caret, aligned light |
| `charcoal` | `#1A1A1A` | Dial face (gunmetal) |
| `ivory` | `#E8E3D8` | Text, glass highlights, searching light, chevrons |

Derived values:

| Token | Value |
|---|---|
| Ground gradient | `radial-gradient(130% 80% at 50% 38%, #3B0D13 0%, #25070A 48%, #170406 100%)` |
| Text | `#E8E3D8` |
| Muted text | `#A3958C` (7:1 on the ground) |
| Placeholder | `#7E6E68` |
| Caret | `#D4AF37` |
| Gold highlights | `#F1D98A`, `#F6E3A1`, `#FFF1C8` (neon core), `#FFF6D6` |
| Gold shades | `#B8902F`, `#A57F26`, `#8C6B1F`, `#6B5016`, `#5E4612` |

Porcelain (ivory ground, black-chrome bezel, oxblood glass) was explored and not chosen. It is still on the System board, faded.

---

## 3. Type: Heming Variable only

- **File:** `fonts/Heming-Variable.ttf` (Ádám Görzsöny). Axis `wght` 300–700. Latin only.
- **Licence:** download sites list it as free for personal and commercial use, but no licence file came with it. **Confirm before release**, especially since the repo is public.
- **Blank glyphs:** Heming's middle dot `·`, bullet `•`, degree `°` and copyright `©` are empty. The UI draws them as shapes:
  - `·`: a 3 × 3 dp filled circle in `currentColor`, 0.55 em left and 0.7 em right margin, raised 1 dp
  - `°`: a 3 × 3 dp ring with a 1.2 dp stroke, top-aligned
  - `©`: a 1.05 em ring with a 1 dp stroke and a small "c" inside
  - It has no `→` either; the arrow in the text field's button is a vector.
  - In Compose, use `InlineTextContent` or drawn shapes. Don't rely on font fallback: Android won't fall back for a glyph that exists but is empty.

| Role | Size | Weight | Tracking | Notes |
|---|---|---|---|---|
| Place name (main) | 28 | 500 (300 while searching) | −0.02 em | One line, ellipsis. 72 % opacity while searching |
| Meta line (main) | 12 | 400 | +0.14 em | Caps, muted. `340 M · NE`, `LOCATING`, `YOU'RE HERE` |
| Sheet title "Point to" | 64 | 300 | −0.03 em | Line height 0.95 |
| North Pole row | 22 | 500 | −0.02 em | Sub-label 11 / +0.16 em, muted: `TRUE NORTH · 90°N 0°` |
| Section labels | 11 | 400 | +0.16 em | `NEAREST`, `RECENT`, `PRESETS`, muted |
| `YONDER` label | 11 | 400 | +0.24 em | Muted |
| Text field | 19 | 400 (placeholder 300) | 0 | Placeholder "ice cream, a pharmacy" |
| Recent chips | 14 | 400 | 0 | |
| Presets | 16 | 500 | 0 | Oxblood on gold |
| Footer | 12 | 400 | 0 | Line height 1.6, muted |

Comic CAT was tried as a display face and set aside. `Comic_CAT.otf` stays at the repo root, unused.

---

## 4. Layout (390 × 844 reference frame, dp)

| Element | Position |
|---|---|
| Screen | Corner radius 40 (in the prototype frame) |
| Menu chevron `^` | 48 × 48 touch box at left 318, top 20 (top-right corner) |
| Dial | 324 × 324 at left 33, top 206; centre (195, 368) |
| Arrow layer box | 340 × 340 at left 25, top 198 (same centre) |
| Label block | Top 576, centred, 24 dp side margins, 12 dp gap between the two lines |

Main screen, top to bottom: chevron → index lozenge → dial with arrow → place name → meta line. Nothing else.

---

## 5. The dial: brushed metal, not a real compass

Concentric parts, from the outside in. "Sheen angle" `S` rotates the conic gradients by 30 % of the heading: bezel `20 − 0.3·heading`, face `−10 − 0.3·heading`. This makes the metal catch the light as you turn.

1. **Bezel** (324 ⌀, brushed gold)
   - Layers, top to bottom:
     - Light wash: `linear-gradient(160deg, rgba(255,246,214,.3) 0%, transparent 38%, transparent 62%, rgba(30,15,0,.35) 100%)`
     - Brushing: `repeating-radial-gradient(rgba(255,255,255,.045) 0 1px, rgba(0,0,0,.06) 1px 2px)`
     - Metal: `conic-gradient(from S, #8C6B1F, #F1D98A 8%, #B8902F 17%, #6B5016 29%, #D4AF37 41%, #F6E3A1 50%, #A57F26 60%, #5E4612 73%, #CDAA48 86%, #8C6B1F)`
   - Shadow: `inset 0 2 1 rgba(255,246,214,.75)`, `inset 0 −3 3 rgba(40,22,0,.65)`, `0 30 50 −14 rgba(0,0,0,.75)`, `0 10 18 rgba(0,0,0,.45)`
2. **Groove** (288 ⌀, inset 18)
   - Fill: `radial-gradient(#0A0808, #151111)`
   - Shadow: `inset 0 4 7 rgba(0,0,0,.9)`, `inset 0 −2 2 rgba(255,236,180,.18)`, `0 −1 1 rgba(60,35,0,.6)`, `0 2 1 rgba(255,240,200,.45)`
   - The neon light runs here (§ 7).
3. **Face** (272 ⌀, inset 26, gunmetal)
   - Layers, top to bottom:
     - Light: `radial-gradient(at 36% 26%, rgba(232,227,216,.16), transparent 52%)`
     - Brushing: alpha `.022` / `.04`
     - Metal: `conic-gradient(from S, #1A1A1A, #2F2E2C 9%, #161616 22%, #383532 36%, #131313 50%, #2B2A28 63%, #111111 77%, #302F2C 89%, #1A1A1A)`
   - Shadow: `inset 0 10 18 rgba(0,0,0,.7)`, `inset 0 −2 3 rgba(255,255,255,.07)`, `0 0 0 1 rgba(0,0,0,.5)`
4. **Index lozenge**: 6 × 12, radius 3, at 12 o'clock on the bezel (left 159, top 3).
   - Ivory enamel: `linear-gradient(180deg, #FFF, #E8E3D8 50%, #B9B2A2)`
   - When aligned it glows `0 0 10·fill rgba(241,217,138, fill)`.

---

## 6. The arrow: one thick smoked-glass arrowhead

![Glints](boards/glints.png)

**Shape.** A single arrowhead with no shaft, after the user's reference image. Vertices are `[x, y, corner radius]`, centred on the pivot, y pointing down:

```
tip         (  0, −118)  r 12
right base  ( 84,   96)  r 16
notch       (  0,   46)  r 12
left base   (−84,   96)  r 16
```

- Corners are quadratic curves (7 samples each). The outline is resampled to 140 points by arc length, starting at the tip apex and running clockwise.
- Size: 214 tall, 168 wide. Area centroid at (0, 8).
- **Inner outlines:** offset each edge of the *sharp* polygon inward by `d`, intersect neighbouring edges, then re-round. Convex corners use radius `max(1.5, r − d)`; the notch uses `r + d`. The thick bevel can never fold over itself this way.
- Insets used: 2.6 (rim), 14 (bevel), 15.5 (refraction line), 18 (caustic core), 22.

**Light.** One fixed light at the top left. Every linear gradient inside the arrow uses the angle `135° − θ` (θ = arrow rotation), so it stays fixed on screen while the arrow turns. Radial highlights are placed by rotating the light point by −θ into the arrow's own space.

**Layers, bottom to top:**

| # | Layer | Spec |
|---|---|---|
| 1 | Cast shadow | Arrow outline, black, offset (9, 17) on screen, blur 9, 65 % |
| 2 | Caustic | Inset-18 core, offset (6, 11), blur 5. Ivory at 14 %, turning gold `#F1D98A` and +40 % as it aligns |
| 3 | Side wall, back | Outline offset (4, 8). `linear(135−θ, rgba(232,227,216,.3) 4%, rgba(10,9,9,.94) 30%, same 72%, rgba(232,227,216,.22) 98%)`. Opacity `0.95 − 0.35·morph` |
| 4 | Side wall, front | Offset (2, 4). Same gradient, lighter body `rgba(22,20,19,.9)`, edges .4 / .3 |
| 5 | Refraction | Dial behind, `blur(6) brightness(.6) saturate(1.2)`, clipped to the outline (smoked glass) |
| 6 | Smoke tint | `linear(135−θ, rgba(60,56,54,.5) 6%, rgba(16,14,14,.72) 36%, rgba(8,7,7,.82) 64%, rgba(36,32,30,.62) 96%)` |
| 7 | Aligned tint | `linear(135−θ, rgba(246,227,161,.6) 20%, rgba(212,175,55,.34) 58%, rgba(160,120,30,.42) 86%)` × `0.85·fill` |
| 8 | Sheen | Radial at the light point (−58, −76) mapped into arrow space: `rgba(255,255,255,.32) 0, .08 at 38, 0 at 92`, clipped to inset 2.6 |
| 9 | Bevel (2.6–14) | `linear(135−θ, white .5 4%, .2 22%, .04 44%, .02 62%, .16 82%, .34 98%)` |
| 10 | Refraction line (14–15.5) | `linear(135−θ, white .12 10%, .04 45%, .55 92%)`: a thin bright line on the far side |
| 11 | Rim (0–2.6) | `linear(135−θ, white 1 12%, .8 30%, .4 50%, .32 70%, .75 94%)`: white all round, brightest toward the light |
| 12 | Specular glints | See below |
| 13 | Core glow (aligned) | Radial at the centroid: `rgba(255,248,220,1) 0, rgba(255,232,160,.9) 16, rgba(241,217,138,.6) 38, rgba(212,175,55,.22) 72, 0 at 104`. Opacity `fill × (0.92 + 0.08·sin 3t)` |
| 14 | Bloom (aligned) | 120 dp disc at the centroid, `radial(rgba(255,236,170,.9), rgba(212,175,55,.5) 45%, 0 72%)`, blur 14, Screen blend, `0.75·fill`. Spills past the edges |

**Specular glints**, recomputed every frame:

- Take the outline at inset 1.4. For each point, find the outward normal, rotate it to screen space, and dot it with the light direction (−0.707, −0.707).
- **Front glints:** for each contiguous run with a dot above 0.8, put a white radial hotspot at the run's middle point.
  - Radius `clamp(10 + 0.3·runLength, 12, 36)`
  - Strength `smoothstep((max − 0.8) / 0.2)`
  - Profile: `a` at 0, `.85a` at 0.12 r, `.22a` at 0.32 r, 0 at r
- **Back glints:** runs with a dot below −0.86 get the same treatment at 45 %, for light bouncing inside the glass.
- Glints slide along straight edges and jump between corners as the arrow turns. They stay on when aligned.

**Arrival morph.** Each outline lerps, point by point using its perimeter fraction, onto a circle of radius `30 − 0.8·d`. The arrowhead melts into a 60 dp smoked-glass bead.

![Arrival](boards/arrival.png)

---

## 7. Groove light: soft neon

Two arcs start at 12 o'clock and sweep both ways round the groove (r 140). Together they cover `fill × 360°`, with round caps. Each is drawn as three layers:

| Layer | Stroke | Blur | Opacity | Gold (aligned) | Ivory (searching) |
|---|---|---|---|---|---|
| Core | 3 | 0.8 | 1 | `#FFF1C8` | `#F4EFE6` |
| Mid glow | 7 | 4 | 0.85, Screen blend | `#F1D98A` | `#E8E3D8` |
| Halo | 20 | 14 | 0.7, Screen blend | `#D4AF37` | `#E8E3D8` |

- The mid glow and halo sit *above* the face, so the light spills softly onto the bezel and face.
- **Searching breath:** a full ivory ring at opacity `search × (0.12 + 0.6·pulse)`, where `pulse = ½ − ½·cos(2πt / 2.8 s)`. It never goes fully dark, so it breathes instead of blinking.

![Alignment](boards/alignment.png)
![Searching](boards/searching.png)

---

## 8. States

| State | Arrow | Dial | Label | Haptic |
|---|---|---|---|---|
| Pointing | Points at bearing − heading | At rest | Name / `340 M · NE` | — |
| Aligned (≤ 7° in, ≥ 10° out) | Gold core glow and bloom | Gold neon sweeps both ways from 12 o'clock; index glows; the dial pulses ~1 % | Same | One low tick |
| Searching | Holds north | Ivory neon breathes (2.8 s) | *Finding ice cream* (300, 72 %) / `LOCATING` | — |
| Arrived (≤ 20 m in, ≥ 35 m out) | Melts into a glass bead | At rest; a small pulse on arrival | Name / `YOU'RE HERE` | One confirm click |
| Calibrating (accuracy > 30°) | Live | At rest | Name / `CALIBRATE · FIGURE 8` | — |

The gaps between the "in" and "out" thresholds stop the gold and the arrival bead from flickering at the edges.

![North Pole](screens/05-north-pole.png)

---

## 9. Motion (approved: "motion is good")

| What | Spring / filter |
|---|---|
| Arrow angle | Stiffness 170, damping ratio 0.70, mass 1. Target = `current + wrap180(desired − current)`, so it always takes the short way round |
| Heading | One Euro filter on the unwrapped heading: min cutoff 0.9 Hz, β 0.04, derivative cutoff 1 Hz |
| Aligned fill | Stiffness 220, damping 1.0 |
| Arrival morph | Stiffness 110, damping 0.9 |
| Searching blend | Stiffness 60, damping 1.0 |
| Dial pulse | Stiffness 900, damping 0.35. Kick +0.45 on aligning, +0.8 on arrival |
| Sheet transform | Stiffness 240, damping 0.92 |
| Metal sheen | 30 % of heading, no spring |

The prototype integrates at 240 Hz substeps.

---

## 10. Menu and sheet

![Sheet](boards/sheet.png)
![Transform](boards/transform.png)

- **Menu:** a soft fat chevron `^` in the top-right corner.
  - Path `M −9 4.5 L 0 −4.5 L 9 4.5`, stroke 5, round caps and joins, ivory at 62 %. No plate and no metal.
- **Container transform:** the 48 dp box *is* the container. Using sheet progress `p`:
  - Box: `x = 318(1−p)`, `y = 20(1−p)`, `w = 48 + 342p`, `h = 48 + 796p`, corner radius `24 + 16p`.
  - Ground fill: `min(1, 4p)`.
  - Edge while moving: shadow `0 24 60 rgba(0,0,0, .6·sin πp)` plus a hairline `rgba(232,227,216, .14·sin πp)`.
  - Chevron fades by `1 − 5p`.
  - Content opacity `clamp((p − .35)/.65)`, sliding up 14 → 0.
  - The main screen scales to `1 − .05p` (origin 50 % 44 %) and fades to `1 − .85p`.
- **Close:** a downward chevron `v` in exactly the same spot. Predictive back scrubs `p` in reverse.
- **Sheet contents** (padding 20 / 24 / 36):
  - Header: `YONDER` label and the close chevron, 48 tall
  - **Point to:** the title, 32 below the header
  - **North Pole plate**, 36 below the title
    - Radius 20, padding 18 / 20
    - Fill `linear(180, rgba(232,227,216,.07), .025)`; shadow `inset 0 1 0 rgba(255,255,255,.08)`, `inset 0 −1 0 rgba(0,0,0,.4)`, `0 8 18 rgba(0,0,0,.35)`
    - Right side: a 12 dp gold jewel when active, `RESET` otherwise
  - **`NEAREST`**
    - Engraved well, 56 tall, radius 18. Fill `rgba(0,0,0,.32)`; shadow `inset 0 3 6 rgba(0,0,0,.6)`, `inset 0 −1 0 rgba(255,255,255,.06)`
    - A 56 dp gold metal → button beside it: `conic-gradient(from 20deg, #8C6B1F, #F1D98A 10%, #B8902F 22%, #6B5016 36%, #E3C566 52%, #A57F26 66%, #5E4612 80%, #CDAA48 92%, #8C6B1F)` with a radial highlight
  - **`RECENT` chips**
    - 44 tall, radius 22, padding 0 16
    - Fill `linear(180, rgba(232,227,216,.09), .03)`
    - The last three custom searches
  - **`PRESETS`:** Ice cream · Sephora · Metro
    - 56 tall, radius 28, padding 0 18
    - Gold `linear(180, #F6E3A1, #D4AF37 45%, #A57F26)`, oxblood ink
  - **Footer:** "Share any place from Google Maps to Yonder and the arrow points to it." / "Nearby places © OpenStreetMap contributors." The attribution is required by ODbL.

---

## 11. Assets and notes

- **Reference image:** `3d-glass-arrow-icons-set-…png` at the repo root inspired the glass. It is a watermarked stock preview: keep it out of the public repo and don't ship it.
- **Icon (to do in the build):** the glass arrowhead on a gold disc, plus a monochrome layer.
- **Splash:** the glass arrowhead turning to the live heading.
- **Screen readers:** the main screen announces "Nimbus Gelato, 340 metres north-east" and "Aligned" on alignment.

## 12. Regenerating the images

```bash
cd design/tools
npm install && npx playwright install --with-deps chromium
node render.js ../prototype/Main.dc.html "$(python3 jobs.py)" /tmp/frames   # 30 frames
python3 sheets.py /tmp/frames ../boards                                     # contact sheets (needs Pillow)
node render.js ../prototype/System.dc.html '{"w":1440,"h":1240,"scale":1,"list":[{"name":"system-board"}]}' ../boards
```

`render.js` runs each board's own template and logic in headless Chromium. It uses no canvas runtime, so the renders match the prototype exactly. Random sensor noise is seeded, so the output is repeatable.
