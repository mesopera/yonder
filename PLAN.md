# Yonder — plan

> **The design is locked.** The full spec, screenshots and prototype source are in [`design/`](design/DESIGN.md). Where this plan and `design/DESIGN.md` disagree, `DESIGN.md` wins.

A compass that points at one thing you choose. That can be the North Pole, the nearest place in a category ("ice cream", "Sephora", "metro"), or a place shared from Google Maps. The app has no map, no list and no account, and costs **₹0 / $0 to run** (no paid APIs).

**Design prototype (interactive):** https://claude.ai/artifact/4MjjKLqe6yCbsEiBhXeN9P
On the canvas:
- **Prototype** is the live phone: drag to turn, tap the chevron at the top right.
- **Palettes A and B** shows every state in both palettes.
- **System** holds the materials, type and motion settings.

Tweaks on the prototype switch the palette, arrow head and springs. **Phase 0 is picking these before any Kotlin is written.**

---

## 0. Principles

1. **The arrow is the interface.** No map, no list, no compass rose, no tick marks.
2. **Gold light is earned.** Gold *light* (not gold metal) appears only when you face the target.
3. **Real materials, one light.** The dial is brushed metal and the arrow is glass. One light comes from the top-left, and highlights stay put while the arrow turns, so it reads as a real object.
4. **Everything springs.** The only exception is the searching "breath".
5. **What you approved is what ships.** Geometry, springs, thresholds and gradients are ported 1:1 from the prototype into `Tokens.kt`.

---

## 1. Design

### 1.1 Colour: Bordeaux (chosen)

Base colours: `#25070A` oxblood · `#D4AF37` gold · `#1A1A1A` charcoal · `#E8E3D8` ivory. Ground, metal and type use only tints and shades of these four. The arrow is neutral smoked glass with white highlights and moving specular glints, after the user's reference image (colour reflections were tried and removed).

| Role | Bordeaux |
|---|---|
| Ground | oxblood `#25070A`, soft radial lift |
| Bezel | brushed gold `#D4AF37` |
| Face | gunmetal `#1A1A1A` |
| Arrow glass | thick smoked glass arrowhead, white rim and bevel |
| Text / muted | `#E8E3D8` / `#A3958C` (7:1) |
| Aligned | soft gold neon runs round the groove; a strong gold glow fills the centre of the arrow and blooms past its edges |
| Searching | soft ivory neon breathes in the groove |
| Menu | a soft fat ivory chevron `^`, top right, 62 % opacity, no plate |
| Presets | gold metal pills, oxblood Comic CAT labels |

Porcelain (light) was explored and not chosen.

### 1.2 Type

- **Heming Variable** only (wght 300–700), in `design/fonts/Heming-Variable.ttf`. Comic CAT was tried and set aside.
- Heming's `·`, `•`, `°` and `©` are blank glyphs. The UI draws them as small shapes (`InlineTextContent` in Compose).
- **Licence:** no licence file came with it. Confirm before release.
- Full type scale: `design/DESIGN.md` § 3.

### 1.3 The dial (skeuomorphic, not a real compass)

Centre at about 44% of screen height. From the outside in:

1. **Drop shadow** onto the ground.
2. **Bezel**: outer radius 0.83 × half-width (162 dp @ 390).
   - Conic "brushed" sheen, with fine concentric brushing over it.
   - Bevel: highlight at top-left, shade at bottom-right.
3. **Groove** (8 dp): a dark carved channel. The gold light runs here.
4. **Face**: recessed under the bezel with an inner shadow, brushed metal.
5. **Index**: a small enamel lozenge at 12 o'clock on the bezel. It marks "straight ahead" and glows gold when aligned.
6. **Metal sheen** rotates at 30% of the heading change, so the dial feels alive without competing with the arrow.

### 1.4 The arrow: one thick glass arrowhead

- **Geometry:** a single arrowhead, no shaft, from the user's reference image. Tip 118 dp above the pivot, base corners at (±84, 96), notch at (0, 46). Corner radii: tip 12, base 16, notch 12.
- **Insets** are computed from the sharp polygon (offset each edge, intersect, then re-round with r − d for convex corners and r + d for the notch), so the thick bevel never folds over itself.
- **Glass layers**, bottom to top:
  1. **Cast shadow**, blurred and offset (9, 17) in *screen* space.
  2. **Caustic**: a smaller blurred core of focused light inside the shadow. It turns gold when aligned.
  3. **Side wall**: two copies of the arrow offset (2, 4) and (4, 8) in screen space, near-black with ivory edges. They give the glass visible thickness.
  4. **Refraction**: the dial behind, blurred and *darkened* (smoked glass), clipped to the arrow.
  5. **Tint**: near-black neutral smoke, slightly lighter toward the light.
  6. **Gold glow** when aligned: a tint through the whole glass, plus a strong radial core at the arrow's centroid (0, 8) that is near-white in the middle, and a soft blurred bloom in `BlendMode.Screen` that spills past the edges.
  7. **Sheen**: a soft highlight fixed in screen space, which slides across the glass as it turns.
  8. **Bevel** (inset 2.6–14 dp): white, strongest on the lit edges, faint on the far side.
  9. **Inner refraction line** (inset 14–15.5 dp): a thin bright line on the far side, as in the reference.
  10. **Outer rim** (0–2.6 dp): white all round, brightest toward the light.
  11. **Specular glints**: each frame, find the runs of the outline whose screen-space normal faces the light (dot > 0.8). Put a small bright white hotspot at the middle of each run, sized by run length (12–36 dp). Add dimmer ones (45 %) where the normal faces directly away, for internal reflection. Glints slide along edges and jump between corners as the arrow turns, and they stay on when aligned.
- **Fixed light:** every gradient is counter-rotated by the arrow angle, which is what makes it read as one 3D object.
- **Arrival:** the outline is resampled to about 140 points by arc length and lerped onto a 30 dp circle (insets onto smaller circles). The arrowhead *melts into a glass bead*.

### 1.5 Main screen

```
                     ^   ← menu: soft fat chevron, top right
            ▪            ← enamel index (glows gold when aligned)
        ╭─────────╮
      ╱   ╭─────╮   ╲     ← gold bezel, dark groove (neon), gunmetal face
     │   │   ▲   │   │
     │   │  ▟▀▙  │   │    ← thick smoked-glass arrowhead
      ╲   ╰─────╯   ╱
        ╰─────────╯

         NIMBUS GELATO    ← 30 sp Comic CAT
          340 M · NE      ← 12 sp caps, Heming, muted
```

### 1.6 Settings sheet

- **Opening:** the 48 dp chevron button at the top right **is** the container. It grows from that corner into the full-screen sheet, with a faint edge and shadow only while it moves. The compass behind scales to 0.95 and fades. Predictive back scrubs it in reverse.
- **Contents:**
  - `YONDER` label and a downward chevron `v` in the same spot as the menu `^`, which closes the sheet
  - **Point to** (title)
  - **North Pole** on a raised plate, showing a gold jewel when active or `RESET` otherwise
  - `NEAREST` field, an engraved well, with a metal → knob
  - `RECENT` chips (raised pills)
  - `PRESETS`: Ice cream · Sephora · Metro (gold or chrome metal pills)
  - Footer: *Share any place from Google Maps to Yonder and the arrow points to it.*
  - **Attribution line: "Nearby places © OpenStreetMap contributors"**. The ODbL licence requires it.

### 1.7 States

| State | Arrow | Dial | Label | Haptic |
|---|---|---|---|---|
| Pointing | follows bearing − heading | at rest | name / `340 M · NE` | — |
| Aligned (≤7° in, ≥10° out) | glass glows gold | soft gold neon sweeps both ways from 12 o'clock round the groove, index glows, dial gives a ~1% "tick" pulse | same | one low tick |
| Searching | holds north | soft ivory neon breathes in the groove (2.8 s) | *Finding ice cream* / `LOCATING` | — |
| Arrived (≤20 m in, ≥35 m out) | melts into glass bead | at rest | name / `YOU'RE HERE` | one confirm click |
| Calibrating (heading accuracy > 30°) | live | at rest | name / `CALIBRATE · FIGURE 8` | — |
| No location | north (magnetic) | at rest | North Pole / `MAGNETIC NORTH` | — |
| No result / offline / server busy | previous target | at rest | *No ice cream nearby* / `WITHIN 15 KM` · `OFFLINE` · `TRY AGAIN` (4 s) | — |

### 1.8 Motion settings

| What | Spec |
|---|---|
| Arrow rotation | spring 0.70 damping / 170 stiffness. The target is unwrapped each frame (`current + wrap180(desired − current)`), so the arrow never takes the long way round. |
| Heading filter | One Euro filter on the unwrapped heading (min cutoff 0.9 Hz, β 0.04) |
| Gold fill | spring 220 / 1.0 |
| Alignment pulse | dial scale +≈1% (900 / 0.35) |
| Arrival morph | spring 110 / 0.9 |
| Sheet | spring 240 / 0.92 |
| Searching breath | 2.8 s sine |

### 1.9 Icon, splash, accessibility

- **Icon:** the glass arrow at 45° on a gold disc, plus a monochrome layer for themed icons.
- **Splash:** the glass arrowhead, which rotates to the live heading.
- **Accessibility:**
  - one semantics node ("Nimbus Gelato, 340 metres, 40 degrees to your right"), updated politely, with "Aligned" announced
  - 48 dp+ touch targets
  - respects "remove animations"
  - the sheet scrolls at large font sizes

---

## 2. Rendering the materials in Compose

- **Platform:** `minSdk 31` (Android 12). `RenderEffect` blur is needed for glass refraction, shadows and glow.
- **Dial:**
  - Drawn into a cached `GraphicsLayer` and re-recorded only when the sheen moves by more than 0.5° or the palette changes.
  - Bezel and face are `Brush.sweepGradient` inside `rotate(sheen)`.
  - The concentric brushing is a one-time `ImageBitmap` drawn with low alpha.
  - Bevels are gradient stroked arcs. Inner shadows use `Modifier.innerShadow` (Compose 1.9+) or blurred strokes.
- **Groove neon (soft, never sharp):** two `drawArc`s from −90° (±sweep), drawn three times: a 3 dp hot core (`#FFF1C8`, ~0.8 dp blur), a 7 dp mid glow (blur 4 dp), and a 20 dp halo (blur 14 dp) in `BlendMode.Screen` so the light spills softly onto the bezel and face. The searching breath uses the same three layers in ivory, never fading fully out (12–72 %).
- **Glass arrow**, per frame. Only the angle changes, and paths are cached per morph step:
  1. **Shadow:** arrow `Path` in a layer with `BlurEffect`, translated in screen space before the rotation.
  2. **Refraction:** redraw the cached dial layer, clipped to the arrow path, in a layer with blur + a brightening colour filter. We own everything behind the arrow, so no real backdrop API is needed.
  3. **Tint, rims, sheen:** `drawPath` with `Brush.linearGradient`/`radialGradient`. Their points are the light vector rotated by −θ, so the light stays fixed.
  4. **Rim bands:** `Path.op(outer, inset, Difference)`. Inset paths come from the prototype's per-vertex offset.
- **Performance:** rotation is read only in the draw phase (no recomposition at 60–120 Hz). Target 120 fps on a mid-range phone; check with GPU profiling bars.

---

## 3. Logic

### 3.1 Heading

```
TYPE_ROTATION_VECTOR @ SENSOR_DELAY_GAME → rotation matrix R (device→world: X east, Y north, Z up)
forward = deviceY − deviceZ      // works flat AND upright
heading_mag  = atan2(R[1] − R[2], R[4] − R[5])
heading_true = heading_mag + GeomagneticField(lat, lon, alt, now).declination
→ unwrap → One Euro filter → arrowAngle = bearing(here → target) − heading_true
→ Animatable.animateTo(unwrapped, spring)   // interruptible, keeps velocity
```

- `values[4]` of the rotation-vector event (estimated heading accuracy) drives the calibration state.
- Sensors and location run only while the activity is at least STARTED.

### 3.2 Geo (pure Kotlin, unit-tested)

- **Bearing:** `bearing(a, b) = atan2(sin Δλ·cos φ₂, cos φ₁·sin φ₂ − sin φ₁·cos φ₂·cos Δλ)`.
  - With φ₂ = 90° the numerator is 0 and the denominator is cos φ₁ > 0, so the bearing is exactly 0° from anywhere.
  - **The North Pole needs no special case**, and a unit test asserts this over a grid of points.
- **Distance:** haversine, R = 6 371 008.8 m.
- **Formatting:**
  - `<100 m` → `37 M`
  - `<1 km` → `340 M`
  - `<100 km` → `2.4 KM`
  - otherwise `7 952 KM`

### 3.3 Finding the nearest place: free, OpenStreetMap

Resolved **once** when you pick a category, and never re-queried as you walk.

1. **Known categories:** a built-in map from category to OSM tags (about 30 entries). For example:
   - ice cream → `amenity=ice_cream`, `shop=ice_cream`, `cuisine~ice_cream`
   - metro → `station=subway`, `railway=station`+`subway=yes`
   - coffee → `amenity=cafe`
   - pharmacy → `amenity=pharmacy`
   - atm → `amenity=atm`

   These are queried with **Overpass** using `around:R,lat,lon` over a radius ladder of 2 → 5 → 15 km and `out center`.
2. **Brands and free text** (Sephora, "bubble tea"): Overpass `brand~^…$` / `name~…` (case-insensitive), using the same ladder up to 30 km.
3. **Fallback:** **Photon** (komoot, OSM-based geocoder), with `lat/lon` bias.
4. Every candidate gets a haversine distance, and the **minimum** wins.

**Usage rules** for the public instances:
- Send an identifying `User-Agent` (`Yonder/<version>`). Whether to add a contact URL is your call before release.
- Stay at or under 1 request per second, with a 10 s timeout.
- One search per pick, cached.
- These instances have no SLA. If a call fails, the app shows `TRY AGAIN` and keeps the previous target.

**Trade-off:** coverage depends on OSM in your city. Chains are usually tagged well, but small local shops may be missing.

### 3.4 Share target (no UI)

1. `ACTION_SEND` `text/plain` on `MainActivity` (`singleTop`).
2. Take the first URL from the shared text, and use the first non-URL line as the name.
3. If it's a `maps.app.goo.gl` link, expand it by following redirects manually (≤5 hops). This is free: just HTTP, with no API.
4. Read coordinates, in order of preference:
   - `!3d<lat>!4d<lng>`
   - `q=` / `ll=` / `query=` / `destination=`
   - `@lat,lng`
5. If no coordinates are found, search the name with **Photon**, biased to the current location.
6. While this runs, the app shows the Searching state. On failure it shows *Couldn't read that place* and reverts.
7. About 10 real shares from your phone become test fixtures.

### 3.5 State, storage, permissions

- `CompassViewModel` combines heading, location and target into a `StateFlow`. Hysteresis lives here.
- DataStore holds the current target and up to 3 recents.
- The location permission uses only the system dialog. If it's denied, the arrow points to magnetic north with an honest label.
- The screen stays on while the app is visible.

---

## 4. Stack

- Kotlin, Compose (BOM, latest stable at scaffold), **single `:app` module**, `minSdk 31`, `targetSdk` latest.
- **Dependencies:**
  - Compose UI/foundation/animation
  - Activity/Lifecycle Compose
  - `play-services-location`
  - OkHttp + kotlinx-serialization
  - DataStore
  - `core-splashscreen`
- **No:** Maps SDK, Places, Hilt, Retrofit, Room.
- **Size target:** release APK under 6 MB (fonts included).

```
app/src/main/java/app/yonder/
  MainActivity.kt   YonderApp.kt (SharedTransitionLayout: Compass ⇄ TargetSheet)
  ui/theme/Tokens.kt            palettes A/B, type, springs, thresholds   ← from the System board
  ui/compass/Dial.kt            bezel, groove + gold light, face, index (cached layer)
  ui/compass/GlassArrow.kt      geometry, inset, morph, shadow/refraction/rims
  ui/compass/CompassScreen.kt   Label.kt
  ui/sheet/TargetSheet.kt       chevron → sheet, plate, well, chips, metal presets
  core/Geo.kt  Angles.kt  OneEuro.kt  Hysteresis.kt  ArrowGeometry.kt   ← pure, unit-tested
  sensors/HeadingSource.kt  location/LocationSource.kt
  places/Overpass.kt  places/Photon.kt  places/Categories.kt  places/MapsShareParser.kt
  data/TargetStore.kt   CompassViewModel.kt
app/src/main/res/font/heming_variable.ttf  (+ comic_cat.ttf once added)
```

---

## 5. Building it for free

| Item | Plan |
|---|---|
| Codespace | It's on your personal account at **2 cores / 8 GB**. GitHub's free allowance is currently 120 core-hours a month on Free (180 on Pro): about 60 h a month at 2 cores, or 30 h at 4 cores. With the default $0 spending limit nothing is charged; the Codespace just stops when the allowance runs out. **I can't switch the machine from inside the Codespace (no permission).** To switch: github.com/codespaces → `…` next to this Codespace → *Change machine type* → 4-core, then restart. |
| Heavy builds | **The repo is public, so GitHub Actions is free** and runs on 4-core / 16 GB runners. CI builds the APK on every push and you install it from GitHub. The Codespace only needs to edit code and run quick JVM tests, so 2 cores is workable with tuned Gradle memory (`-Xmx3g`, 2 workers). |
| JDK | The image has JDK 25. Pin **JDK 21** in a devcontainer feature for Gradle/AGP. |
| Android SDK | `.devcontainer/devcontainer.json` + `postCreate.sh` installs cmdline-tools, platform, build-tools and platform-tools, accepts licences and exports `ANDROID_HOME`. |
| Visual checks | **Roborazzi** (Robolectric) renders Compose screens to PNG on the JVM. I can inspect them here and compare them to the canvas, and goldens are committed. |
| Feel and sensors | Real phone only. |
| Secrets | None needed. There are no paid APIs. |

---

## 6. Milestones

| # | Milestone | Done when |
|---|---|---|
| **0** | **Design lock** | Bordeaux, the glass arrowhead and Comic CAT are locked; springs confirmed; `Tokens.kt` is written. |
| 1 | Toolchain | The Codespace builds and tests, a Roborazzi PNG renders, CI produces an APK, and the phone shows the ground colour in Heming. |
| 2 | Dial + arrow | The metal dial and glass arrow match the canvas in Roborazzi goldens and on the phone. Rotation stays smooth at 120 Hz. |
| 3 | The instrument | True north is steady, 359°↔0° never takes the long way, and the motion feels like the prototype. |
| 4 | States | Gold light and tick (with no double ticks), the searching breath, the arrival bead (via a debug "fake target 15 m away"), and the calibration hint. |
| 5 | Sheet | Chevron → sheet transform with predictive back; plate, well, chips, metal presets and recents persisted. |
| 6 | Nearest (OSM) | Ice cream, Sephora and metro resolve from your location. Failures fall back to the label-only states. |
| 7 | Share | 10 real Google Maps shares resolve, and the fixtures are in tests. |
| 8 | Polish | Icon, splash hand-off, TalkBack, OSM attribution, R8 release build. |

---

## 7. Risks

| Risk | Mitigation |
|---|---|
| Glass/blur cost on cheap phones | Cache the dial layer, keep blur radius small, and drop refraction blur under thermal pressure (tint only). |
| OSM coverage gaps | Category tag map + brand/name search + Photon fallback, with an honest "no result" state. |
| Public Overpass/Photon instances go down | Timeouts, `TRY AGAIN`, previous target kept. Switch instances via config. |
| Font licences (Heming, Comic CAT) | Confirm redistribution terms before release. If needed, make the repo private: Actions then uses the 2,000 free minutes a month. |
| Magnetic interference | Calibration state driven by heading accuracy. |
| Google Maps share format drift | Layered parsing, name fallback, real fixtures. |

---

## 8. Decisions needed from you

1. ~~Palette~~: Bordeaux (decided).
2. ~~Arrow~~: one thick glass arrowhead (decided).
3. ~~Motion~~: default springs kept (decided).
4. ~~Font~~: Heming only (decided). Licence still to check.
5. **Codespace:** switch to 4-core yourself (free within your monthly hours, as above), or stay on 2-core and let free CI do the heavy builds?
