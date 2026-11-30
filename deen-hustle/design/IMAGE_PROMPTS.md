# Deen Hustle — Visual Design System & AI Image Prompt Pack (v2.1)

Version 2.1 · 30 Nov 2026 · For ChatGPT Images / Codex → Claude Code
Source of truth for tokens, contrast, iconography and the prayer-time light system. Code mirrors §1 in
`app/src/main/kotlin/com/deenhustle/app/ui/theme/` (`Tokens.kt`, `Theme.kt`, `PrayerSky.kt`) and is
checked by `ThemeContrastTest`.

**What changed from v2 (30 Nov 2026 review)**
- Verified: every ratio in the §1 contrast table matches WCAG 2.1 (recomputed).
- Mockup copy now matches the app: real MUIS times *and* Hijri date for one day (Sun 29 Nov 2026 /
  19 Jumada al-Akhirah 1448), the app's actual labels for Today, Track, Alarm health, onboarding and widgets.
- §1 adds the hero-card scrim rule (text must stay ≥ 4.5:1 on every sky) and two light-theme tokens.
- §6.10–6.13 add prompts for the v2 screens: Ramadan, Plus, Calendar guard, Mosques & musollahs.
- §7.3 swaps Egyptian fanous lanterns for Malay *pelita* lamps (Singapore setting, §1 guardrails).
- §11: steps 1–3 of the Claude Code hand-off are done (tokens, contrast test, font, skies drawn in code).

---

## 0. Workflow (do it in this order)

1. **Anchor:** generate the brand anchor board (§3). Iterate until it feels right. This image becomes the style reference for everything else.
2. **Icon:** app icon concepts → refine → final → layers (§4).
3. **System:** the icon sets (§5). (The sky backgrounds are now drawn in code; §7.1 images are optional, for marketing only.)
4. **Screens:** hi-fi mockups (§6). Attach the anchor board + icon sheet.
5. **Everything else:** illustrations, then marketing (§7–8).
6. **QA** each asset against §10 before saving it. Fix with the edit prompts in §9, not by regenerating from scratch.
7. **Hand-off** to Claude Code (§11).

Rules for working in ChatGPT:
- Use one chat per stage (Anchor, Icons, Screens, Art, Marketing). Start each chat by attaching the anchor board.
- Change one thing per iteration. Say "keep everything identical except …".
- When a result is 80% right, edit it. Don't reroll it.
- Images marked TRANSPARENT: ask for a transparent background, and check for a checkerboard in the download preview.

---

## 1. Brand foundation

### Personality
| Deen Hustle is | Deen Hustle is not |
|---|---|
| Calm, focused, quietly confident | Loud, gamified, hype |
| Premium and precise (like a good watch) | Ornate, kitschy, "Islamic clip art" |
| Warm and encouraging | Guilt-driven, preachy |
| Modern Singapore professional | Generic Middle-East desert imagery |

**Core idea:** *Your day, built around salah.* The visual language is the **sun's journey across one day**: horizon, arc, the light changing. Every surface quietly tells you where you are in the day.

### Colour tokens
| Token | Hex | Role |
|---|---|---|
| `emerald-900` | #0F3D2E | Brand primary; icon base; dark hero surfaces |
| `emerald-600` | #1F7A5A | Primary buttons and fills (light theme) |
| `emerald-bright` | #5FBF95 | Emerald **as text or icons on dark** (accessible) |
| `gold-400` | #D4A853 | Signature accent: next prayer, "Aligned", streak. Max ~10% of any screen |
| `gold-ink` | #8A6A1F | Gold **as text on light backgrounds** (accessible) |
| `ivory-50` | #F7F3EA | Light background |
| `ink-950` | #0E1412 | Dark background |
| `teal-900` | #12343B | Dark cards; night gradients |
| `mist-300` | #A9B8B1 | Secondary text on dark; dividers |
| `slate-600` | #4A5A54 | Secondary text on light (v2.1: was only in the layout block) |
| `mint-50` | #EEF6F0 | Light "current row" highlight (v2.1). As light as ivory so gold-ink and emerald text still pass |

### Contrast (WCAG 2.1, measured and re-verified 30 Nov 2026)
| Pair | Ratio | Use |
|---|---|---|
| ivory on ink-950 | 16.8 | ✅ body text, dark theme |
| ivory on teal-900 | 12.0 | ✅ text on dark cards |
| ivory on emerald-900 | 11.0 | ✅ text on hero |
| mist on ink-950 | 9.0 | ✅ secondary text, dark |
| gold-400 on ink-950 | 8.5 | ✅ accent text, dark |
| emerald-bright on ink-950 | 8.3 | ✅ emerald text/icons, dark |
| mist on teal-900 | 6.4 | ✅ secondary text on dark cards |
| slate-600 on ivory | 6.6 | ✅ secondary text, light |
| gold-400 on emerald-900 | 5.5 | ✅ accent on hero |
| white on emerald-600 | 5.3 | ✅ button labels |
| ivory on emerald-600 | 4.75 | ✅ button labels (AA) |
| gold-ink on ivory | 4.6 | ✅ gold text, light theme (AA) — only on ivory or lighter |
| emerald-600 on ink-950 | 3.5 | ⚠️ large text / icons only, never body |
| gold-400 on ivory | 2.0 | ❌ never text; fills and decoration only |

### Prayer-time light system (the signature)
Each prayer has its own sky, its own sun angle and its own light direction. Illustrations and hero cards for that prayer are lit to match.

| Prayer | Sky gradient (top → horizon) | Sun / moon | Light direction |
|---|---|---|---|
| Subuh | #0E1412 → #12343B → #2E4A45, thin #D4A853 glow at horizon | Sun below horizon, centre-left | Faint, from low left |
| Syuruk | #12343B → #3E6B5E → #E9C98A | Half sun on horizon, left | Warm, low from left |
| Zohor | #F7F3EA → #DCEBE2 | Small sun high, centre | Bright, from top, short shadows |
| Asar | #F7F3EA → #E8D9B5 → #9CCBB4 | Sun at 35°, right | Warm, from upper right, long shadows |
| Maghrib | #1F7A5A → #B8863A → #D4A853 | Half sun setting, right | Low golden, from right |
| Isyak | #0E1412 → #0F3D2E | Thin crescent outline + 3 stars | Cool, soft, no cast shadows |

(Subuh begins when the sun is about 20° below the horizon in MUIS's method; the horizon glow is artistic licence for "first light".)

**Hero-card rule (v2.1, enforced in code).** Text over a sky must stay ≥ 4.5:1 wherever it lands, including at
200% font size. So the sun, moon and stars are drawn *under* a scrim: an ivory scrim with ink text at Zohor and
Asar (light skies), an ink scrim with ivory/mist/gold text otherwise. Scrim strengths (minimum + margin):
Subuh 0.82 · Syuruk 0.80 · Zohor 0.48 · Asar 0.48 · Maghrib 0.75 · Isyak 0.82. Mockups should show the
sky clearly dimmed behind text, not full-strength.

### Geometry and texture
- **Khatam (8-point star):** two squares overlaid at 45°. Use it only as a lattice texture at **≤ 6% opacity**, or as a tiny detail. Never as a big centrepiece, except possibly the app icon.
- **Horizon line:** a single 1-unit line at the lower third (72% of height in skies). It appears in icons, skies and illustrations, and ties the system together.
- **Sun-path arc:** a thin dashed or solid arc. Use it for progress (the prayer window) and decoration.
- **Corners:** cards 16 dp · hero cards 24 dp · chips 999 (pill) · buttons 14 dp · icon tiles 12 dp.
- **Elevation:** almost flat. Dark theme uses tonal layers (ink → teal), not shadows. Light theme uses one soft shadow (0 2 12, 6% black).

### Iconography spec
- 24 × 24 grid, 2 px live area padding (content 20 × 20)
- 1.75 px stroke, round caps, round joins, corner radius 2 px
- Outlined by default. **Selected = filled emerald + one gold detail**
- Only one gold detail per icon, if any. No gradients in icons.

### Illustration spec
- Flat vector with soft, grain-free gradients. Two-tone shapes (base + 15% darker shade). No outlines on illustrations; outlines are for icons.
- Lit according to the prayer-time light system.
- No people. Where human presence helps, use objects instead (a prayer mat, a coffee cup, a laptop, sandals at a door).

### Cultural and quality guardrails
- No mosque silhouettes, no generic crescent-and-star. A **thin elegant crescent** is allowed only in Isyak and Ramadan art.
- No AI-generated Arabic calligraphy and no Kaaba renderings (AI distorts both). The app draws the qibla marker as a clean vector, and real Arabic text comes from fonts.
- No faces, no people in prayer, no hands in du'a.
- No desert, camels, onion domes or Middle-East tourism clichés. The setting is modern Singapore: skyline lines, HDB windows, MRT, office desks.
- No lens flare, bokeh, glossy 3D, neon, chrome, glitter.

### Typography (implemented in code, referenced in mockups)
Plus Jakarta Sans (bundled, OFL — `licenses/PlusJakartaSans-OFL.txt`): Display 40/48 SemiBold · Title 22/28 SemiBold · Body 16/24 Regular · Label 13/16 Medium · Countdown numerals use tabular figures.
Noto Naskh Arabic for Arabic (not bundled yet: the app shows no Arabic text today).

---

## 2. Prompt formula

Every prompt below follows this format. GPT-image models follow labelled specs better than flowing prose.

```
ASSET: <what it is + where it's used>
CANVAS: <size, orientation, background>
COMPOSITION: <layout, positions, safe zones, what is where>
SUBJECT DETAILS: <each element, precisely>
STYLE: <rendering style>
PALETTE: <exact hex values, with roles>
LIGHT: <direction + quality, from the prayer-time light system>
TEXT: <"NONE" or the exact strings in quotes, with font feel>
REFERENCE: <which attached images to match, and how>
AVOID: <negatives>
```

### Global AVOID line (append to every prompt)
```
AVOID: mosque silhouettes, crescent-and-star clip art, Arabic calligraphy, Kaaba, people, faces, hands,
desert, camels, domes, lens flare, bokeh, glossy 3D, chrome, neon, glitter, noise/grain, drop-shadow
clutter, watermarks, signatures, any text not listed under TEXT.
```

### Reference line (use from §4 onward)
```
REFERENCE: The attached "Deen Hustle anchor board" defines the style. Match its palette, line weight,
gradient softness, horizon motif and level of detail exactly. Do not copy its layout.
```

---

## 3. Brand anchor board (generate first)

```
ASSET: Brand style anchor board for "Deen Hustle", a premium prayer-time and productivity app for working
Muslims in Singapore. It will be used as the visual reference for all future assets.
CANVAS: 1536x1024, landscape, ivory #F7F3EA background, clean grid of tiles with 24px gutters.
COMPOSITION: A 4x2 grid of tiles:
 1) Colour swatches as rounded squares in a row: #0F3D2E, #1F7A5A, #5FBF95, #D4A853, #8A6A1F, #F7F3EA, #0E1412, #12343B, #A9B8B1 (no labels).
 2) Six small sky gradient chips showing one day: pre-dawn, sunrise, midday, afternoon, sunset, night, each with a thin horizon line and the sun/moon at the correct height.
 3) Five outlined UI icons on a 24-unit grid, 1.75px round stroke, deep emerald: sun over horizon, check in rounded square, compass, bell, three dots.
 4) A subtle 8-point star (two squares at 45°) lattice texture tile at low contrast, emerald on deep emerald.
 5) A small flat vector illustration: a prayer mat rolled beside a laptop and a cup of coffee on a desk by a window with a soft sunrise outside, lit warm from the left.
 6) A dark UI card on #0E1412 showing a large thin sun-path arc with a gold dot two-thirds along it.
 7) A minimal app icon idea: gold rising sun on a horizon line, on deep emerald, inside a rounded square.
 8) A light UI card on ivory with a thin emerald progress arc and one gold detail.
STYLE: Refined flat vector, soft grain-free gradients, generous negative space, precise geometry, premium
and calm, like a design system page by a top product studio.
PALETTE: only the swatch colours above. Gold is used sparingly as the single accent.
LIGHT: soft, natural, with the sun position consistent with each time of day.
TEXT: NONE.
AVOID: [global AVOID line]
```
**Approve when:** the gold feels precious rather than everywhere, the icons look like one family, and nothing looks like clip art. Save as `design/anchor/anchor_board.png`.

---

## 4. App icon (`design/icon/`)

**Specs:** Android adaptive icon is 108 dp with a 72 dp safe zone, so keep the symbol inside the **central 66%**. The launcher masks the shape (circle, squircle and so on), so the art must work as a circle. The Play Store icon is 512×512 PNG, full-bleed square (Google rounds the corners).

### 4.1 Concept exploration
```
ASSET: Six app icon concepts for "Deen Hustle", for comparison.
CANVAS: 1536x1024, ivory background, 3x2 grid, each icon a 360px rounded square with generous spacing.
COMPOSITION: Each concept centred in its tile, symbol within the central 66%.
SUBJECT DETAILS:
 A) Rising sun: a gold half-disc on a single horizon line, a thin arc above it tracing the sun's path.
 B) Sun-path dial: a thin gold arc from left to right horizon with a solid gold dot at the top, like a clock hand for the day.
 C) Compass sun: a minimal compass needle pointing up-right whose head is a small gold sun.
 D) Khatam sun: a thin-line 8-point star (two squares at 45°) with a solid gold sun disc in the centre.
 E) Abstract "D": a geometric letterform D made from a horizon line and a half-sun arc, monoline gold.
 F) Dawn window: a tall arched window (simple rounded-top rectangle) with a horizon and rising sun inside.
STYLE: bold, flat, minimal vector. Must read clearly at 48px. Max 2 colours plus one tint.
PALETTE: background #0F3D2E, symbol #D4A853, optional detail #F7F3EA at low opacity.
LIGHT: flat; a very soft radial glow (#1F7A5A) behind each symbol.
TEXT: NONE.
REFERENCE: [reference line]
AVOID: [global AVOID line], thin hairlines that vanish at small sizes, more than 3 elements per icon.
```
**Judge it:** shrink the image to 48 px wide on your phone. The concept you can still read wins. (A and B usually test best.)

### 4.2 Final icon (full)
```
ASSET: Final production app icon for "Deen Hustle", based on concept [LETTER] in the attached image.
CANVAS: 1024x1024, full-bleed square, no rounded corners, no border.
COMPOSITION: Symbol perfectly centred, its bounding box no larger than 600x600 (central 66% safe zone);
optically balanced (nudge slightly upward if the symbol is bottom-heavy).
SUBJECT DETAILS: [describe the chosen concept precisely]. Stroke weights no thinner than 28px at this size.
STYLE: crisp flat vector, geometric precision, perfectly symmetric where intended.
PALETTE: background #0F3D2E with a very subtle radial lift to #1F7A5A at 25% behind the symbol; symbol #D4A853; optional highlight #F7F3EA at 30%.
LIGHT: flat.
TEXT: NONE.
REFERENCE: [reference line] + match concept [LETTER] exactly in shape.
AVOID: [global AVOID line], gradients on the symbol, shadows, bevels.
```
Save as `icon_full.png`. Also downscale a copy to 512×512 → `play_icon_512.png`.

### 4.3 Foreground layer (TRANSPARENT)
```
Edit the attached final icon: remove the background completely so only the gold symbol remains on a
TRANSPARENT background. Keep the symbol's exact size and position (centred, within the central 66%).
Canvas 1024x1024. Nothing else changes.
```
→ `icon_foreground.png`

### 4.4 Monochrome themed icon (TRANSPARENT)
```
Edit the attached foreground icon: render the symbol as one solid flat white (#FFFFFF) shape, no
gradients or highlights, on a TRANSPARENT background, same size and position. Canvas 1024x1024.
```
→ `icon_monochrome.png` (Android 13+ themed icons; Android recolours it)

### 4.5 Notification small icon
```
Edit the attached monochrome icon: simplify the symbol to its most essential silhouette for display at
24px in the Android status bar. Remove thin details, thicken strokes to at least 80px at this canvas,
solid white on TRANSPARENT. Canvas 1024x1024.
```
→ `notif_icon.png` (Claude Code converts it to a vector)

---

## 5. Icon system (`design/icons/`)

AI raster sheets are **drawing references**. Claude Code redraws every icon as a vector. Ask for keylines so the redraw is exact.

### 5.1 Navigation icons
```
ASSET: Bottom navigation icon set (5 icons, 2 states) for the Deen Hustle Android app — reference sheet for vector redraw.
CANVAS: 1536x1024, ivory #F7F3EA background.
COMPOSITION: Two rows of 5 icons. Top row = default (outlined). Bottom row = selected (filled). Each icon
drawn large (220px) on a visible faint 24x24 keyline grid in #A9B8B1 at 30% with a 2-unit padding square,
evenly spaced.
SUBJECT DETAILS:
 1) Today — a half sun sitting on a horizon line, 3 short rays.
 2) Track — a rounded square containing a checkmark, with a small flame at the top-right corner.
 3) Qibla — a circle with a diamond needle pointing up-right (about 30° from vertical), small centre dot.
 4) Alarms — a bell with two short curved sound waves on the right.
 5) More — a rounded square containing three dots in a row.
 Selected state: same silhouette filled #1F7A5A, with exactly one detail in #D4A853 (sun disc / flame / needle tip / clapper / middle dot).
STYLE: precise UI icons: 1.75-unit stroke, round caps and joins, 2-unit corner radius, consistent optical
size (circles slightly larger than squares), pixel-snapped.
PALETTE: outlines #0F3D2E; selected fill #1F7A5A; accent #D4A853.
TEXT: NONE.
REFERENCE: [reference line]
AVOID: [global AVOID line], mixed stroke weights, perspective, shading.
```

### 5.2 Prayer-time icons (sun's journey)
```
ASSET: Six prayer-time icons showing the sun's position through one day — reference sheet for vector redraw.
CANVAS: 1536x1024, ivory background.
COMPOSITION: One row of 6 icons, each 200px on a faint 24-unit keyline grid. The horizon line sits at the
exact same height (unit 17) in all six so they animate into each other.
SUBJECT DETAILS:
 1) Subuh — sun disc just below the horizon (only a thin arc of glow visible above it) + two tiny 4-point stars top-left.
 2) Syuruk — half sun on the horizon, left of centre, 3 short rays.
 3) Zohor — full small sun at top centre, 8 short rays.
 4) Asar — full sun at upper right, 45° from the top, 5 rays.
 5) Maghrib — half sun on the horizon, right of centre, no rays, 2 short horizontal lines below the horizon (reflection).
 6) Isyak — thin crescent outline top-right + three tiny 4-point stars; no sun.
STYLE: 1.75-unit outlined stroke, round caps; the sun/crescent in #D4A853, everything else #0F3D2E.
PALETTE: #0F3D2E, #D4A853 on #F7F3EA.
TEXT: NONE.
REFERENCE: [reference line] + match the attached navigation icon sheet's line weight exactly.
AVOID: [global AVOID line]
```

### 5.3 Feature icons
```
ASSET: 12 feature icons for Deen Hustle — reference sheet for vector redraw.
CANVAS: 1536x1024, ivory background, 4 columns x 3 rows, each 180px on a faint 24-unit keyline grid.
SUBJECT DETAILS (left→right, top→bottom):
 alarm health (shield with a heartbeat line), test adhan (speaker with a small play triangle),
 battery OK (battery outline with a check), work profile (briefcase + one small sound wave),
 home profile (house + one small sound wave), Fajr Rise (alarm clock with a half sun inside the face),
 steps mission (two footprints), QR mission (QR-style square with 3 corner markers), calendar guard
 (calendar with a small sun in one cell), musollah finder (map pin containing a small rectangular mat
 with a fringe), streak (soft rounded flame), qada (circular arrow around a small check).
 Each has at most ONE detail in #D4A853.
STYLE / PALETTE / TEXT / REFERENCE / AVOID: same as 5.1 (outlined state only).
```
(v2.1: add a 13th, **Ramadan** — a thin crescent over a horizon with a small date-palm-free lantern detail; and a 14th, **Plus** — a small sun with a plus sign. Same rules.)

---

## 6. Screen mockups (`design/screens/`)

These are **layout targets** for Claude Code, which rebuilds them in Jetpack Compose. Text is allowed here, but keep strings short and exact in quotes. **All strings below are the app's real strings** (en); for Malay use §6.9.

**Reference day (v2.1):** Sunday 29 Nov 2026 · 19 Jumada al-Akhirah 1448 · MUIS: Subuh 05:30 · Syuruk 06:52 · Zohor 12:55 · Asar 16:18 · Maghrib 18:55 · Isyak 20:09. (v2 mixed Monday 30 Nov with 29 Nov's times; 30 Nov is 06:53/16:19/18:56/20:10 and 20 Jumada al-Akhirah.)

### Common layout block (paste into every screen prompt)
```
LAYOUT SYSTEM: Android phone screen 1080x2400 px (412x915 dp), no device frame, flat render like a
Figma hi-fi export. Status bar at top (time "9:41", standard icons). 16dp side margins, 8dp spacing grid,
cards 16dp corner radius (hero card 24dp), bottom navigation 80dp tall with 5 items, each icon AND a text label
("Today", "Track", "Qibla", "Alarms", "More"). Typography: Plus Jakarta Sans; countdown digits tabular.
Material 3 conventions, but restrained and premium.
DARK THEME: background #0E1412, cards #12343B, primary text #F7F3EA, secondary text #A9B8B1, emerald
text/icons #5FBF95, accent #D4A853 (max 10% of the screen).
LIGHT THEME: background #F7F3EA, cards #FFFFFF with one soft shadow, primary text #0E1412, secondary #4A5A54,
buttons #1F7A5A with white labels, gold text #8A6A1F, gold fills #D4A853, current-row highlight #EEF6F0.
HERO CARD: the sky of the current period, dimmed by a scrim (§1 hero-card rule); light skies (Zohor, Asar)
carry dark text, all others light text, in BOTH app themes.
```

### 6.1 Today (dark), Asar time
```
ASSET: "Today" home screen, dark theme, during Asar.
CANVAS: 1024x1536 portrait (renders the 1080x2400 layout scaled).
[COMMON LAYOUT BLOCK]
COMPOSITION, top to bottom:
 - Two lines: "Sunday, November 29, 2026" (primary) and "19 Jumada al-Akhirah 1448 AH" (secondary), then a small pill chip "Matches MUIS ✓".
 - HERO CARD (full width, 220dp tall, 24dp radius) with the ASAR sky (#F7F3EA→#E8D9B5→#9CCBB4) under a 48% ivory scrim, a thin horizon line and a small sun at upper right. Dark text on it: label "Next prayer" small (#4A5A54), "Maghrib" large (#0E1412), countdown "2:14:08" very large thin tabular (#0F3D2E), "at 18:55"; a progress bar (#0F3D2E on 20% ink) and "Asar ends in 2 hr 14 min".
 - "Today's times" title, then 6 rows (56dp each): name with "Tap to log" under it, time right, sound/vibrate icon far right:
   Subuh 05:30 · Syuruk 06:52 (no alert icon: Syuruk never alarms) · Zohor 12:55 · Asar 16:18 (current: row tinted #12343B, "Now" in #5FBF95) · Maghrib 18:55 · Isyak 20:09.
 - Bottom nav, "Today" selected.
STYLE: premium, calm, generous spacing, hierarchy obvious at a glance.
TEXT: exactly the strings above.
REFERENCE: [reference line] + use the icon style of the attached icon sheets.
AVOID: [global AVOID line], ads, banners, extra text.
```

### 6.2 Today (light), morning
```
Same structure as the attached Today dark mockup, LIGHT THEME per the common layout block, at 09:13 (after
Syuruk, before Zohor): hero card uses the SYURUK sky (#12343B→#3E6B5E→#E9C98A) under an 80% ink scrim with the
half sun at the left horizon, light text: "Next prayer", "Zohor", countdown "3:41:22", "at 12:55", and instead
of the progress bar the line "No prayer window right now." No row is current.
Keep every position and size identical; change only theme, sky and strings.
```

### 6.3 Qibla (aligned state)
```
ASSET: Qibla compass screen, dark theme, the moment the phone is aligned.
CANVAS: 1024x1536.
[COMMON LAYOUT BLOCK]
COMPOSITION: Title "Qibla" top-left. A large compass dial centred (300dp): outer thin ring #A9B8B1 with
tick marks every 15°, N E S W in small caps, a faint 8-point star lattice inside at 5% opacity; a gold
#D4A853 needle-wedge marker at the qibla bearing; a soft gold glow ring around the dial (aligned state).
Above the dial: a pill "Aligned" with a small check, gold text on #0F3D2E.
Below: "293°" large, "from true north" small, then a row: accuracy "High" with 3 filled bars, and a
text button "Calibrate". Bottom nav, "Qibla" selected.
TEXT: exactly the strings above.
REFERENCE: [reference line]
AVOID: [global AVOID line], Kaaba drawings, mosque icons.
```

### 6.4 Track
```
ASSET: Prayer tracker screen, dark theme.
CANVAS: 1024x1536.
[COMMON LAYOUT BLOCK]
COMPOSITION:
 - Title "Track". Streak card: soft gold flame icon, "12-day streak", secondary line "One grace day is ready if you need it this week."
 - "This week": a 7x5 grid of 28dp rounded squares, columns "M T W T F S S", rows = 5 prayers. Six states
   (the app's real ones): On time = #5FBF95 fill; At the mosque = #5FBF95 fill with a #D4A853 ring;
   Late = #5FBF95 at 45%; Made up (qada) = #5FBF95 outline with a small circular arrow; Missed = #A9B8B1
   outline with a short dash (never red); Not logged = #12343B outline.
 - Small legend row with the 6 states: "On time", "At the mosque", "Late", "Made up (qada)", "Missed", "Not logged".
 - "November": a month heatmap (5 rows x 7) in emerald tints.
 - Card "Qada to make up" with the number "4" and two round buttons "−" "+".
 - Bottom nav, "Track" selected.
STYLE: encouraging and calm. No red anywhere, no warning colours.
TEXT: exactly the strings above.
REFERENCE / AVOID: as 6.3.
```

### 6.5 Alarm Health
```
ASSET: "Alarm health" screen, dark theme, with one issue found.
CANVAS: 1024x1536.
[COMMON LAYOUT BLOCK]
COMPOSITION:
 - Back arrow + title "Alarm health".
 - Status card: large shield icon with a check in #5FBF95, headline "Adhan is set", line "1 setting can make it more reliable".
 - Check rows (64dp each) with icon, label, right-side status (the app's real rows, in order):
   "Notifications" ✓ · "Exact alarms" ✓ · "Full-screen Fajr" ✓ · "Battery optimisation off" amber dot + small "Fix" button ·
   "Do Not Disturb access" "Optional" · "Adhans scheduled" "35" · "Last adhan" "Asar 16:18 ✓".
   ✓ = #5FBF95 check; amber = #D4A853 dot.
 - Full-width outlined button at the bottom: "Test adhan in 1 minute".
STYLE: trustworthy, like a well-designed system settings page.
TEXT: exactly the strings above. ("Adhan is set" / "1 setting can make it more reliable" are new copy:
add them to strings.xml if you keep them.)
REFERENCE / AVOID: as 6.3.
```

### 6.6 Fajr Rise alarm (lock screen)
```
ASSET: Full-screen Fajr Rise alarm on the lock screen.
CANVAS: 1024x1536.
COMPOSITION: Full-bleed SUBUH sky (#0E1412 → #12343B → #2E4A45, a thin #D4A853 glow on the horizon at
the bottom third, two tiny stars). Centre: "05:20" very large thin numerals in #F7F3EA, below it "Fajr Rise"
and "Subuh at 05:30" in #A9B8B1. Lower: a card on #12343B at 80% opacity: footprints icon, "Walk 30 steps
to dismiss", a circular progress ring at 40% in #D4A853 with "12 / 30" inside. Bottom: text button
"Snooze · 5 min" (with "2 left" small).
STYLE: peaceful, gently urgent, not aggressive. No alarm-red.
TEXT: exactly the strings above.
LIGHT: pre-dawn, faint glow from the low horizon.
REFERENCE / AVOID: as 6.3.
```

### 6.7 Onboarding (4 frames) — the app's real flow
```
ASSET: 4 onboarding screens side by side, light theme.
CANVAS: 1536x1024 (4 portrait frames in a row, 24px gaps).
COMPOSITION: each frame: small "Step N of 4" at top, illustration in the top 45%, then a heading, one short
paragraph, and a full-width button ("Next"; last frame "Start"); "Back" and "Skip" as text buttons.
 1) Illustration: a clean timetable card with 5 rows and a gold check seal over a small Singapore skyline line.
    "Where do you pray?" / "In Singapore we use the official MUIS timetable. Elsewhere, times are calculated and labelled “Calculated”."
 2) Illustration: a bell over a horizon with soft sound waves, sunrise light from the left.
    "Allow notifications" / "The adhan plays through a notification. Without this permission Android blocks it."
 3) Illustration: a phone with a shield and a battery with a check.
    "Alarms and battery" / "So the adhan fires on time, even when your phone is asleep."
 4) Illustration: the sun-path arc over a minimal Singapore skyline line (simple flat towers, no landmarks), prayer mat and laptop in the foreground.
    "You're set" / button "Start"
STYLE: illustration spec in the brand foundation; flat, two-tone, lit by the sun's position.
TEXT: exactly the strings above.
REFERENCE / AVOID: as 6.3.
```
(v2's frame copy — "Official MUIS times", "Pray on time. Hustle with barakah." — makes good store-listing or
marketing lines; the app's onboarding asks for location, notifications and battery settings, so it uses these.)

### 6.8 Widgets — the app's two widgets
```
ASSET: Android home-screen widgets on a wallpaper.
CANVAS: 1536x1024.
COMPOSITION: An abstract blurred emerald-teal wallpaper. Widget A "Next prayer" (4x1, 28dp radius,
#0F3D2E at 92%): small Asar icon, "Maghrib 18:55", live countdown "2:14:08" in #D4A853. Widget B "Today's
prayers" (4x2): row of 5 prayer columns "Subuh Zohor Asar Maghrib Isyak", each with a small icon and a check
circle below; first 3 checked (#5FBF95), Maghrib highlighted with a thin gold outline as next.
TEXT: exactly the strings above.
REFERENCE / AVOID: as 6.3.
```
(v2's widget C, a 2×2 sun-path dial, doesn't exist yet — add it as a feature first if you want it.)

### 6.9 Malay variant (for any screen)
```
Recreate the attached mockup exactly, changing only the language to Malay, using the app's strings:
"Solat seterusnya" for "Next prayer", "Sama dengan MUIS ✓" for "Matches MUIS ✓", nav labels "Hari Ini", "Jejak", "Kiblat", "Penggera", "Lagi",
Hijri date "19 Jamadilakhir 1448 H". Keep all positions, sizes and colours identical. Make sure longer words
still fit without truncation.
```
(Malay copy is still TODO(ms-review) in the app: have a native speaker confirm before release.)

### 6.10 Ramadan card on Today (v2.1)
```
ASSET: Today screen during Ramadan, dark theme, mid-afternoon.
CANVAS: 1024x1536.
[COMMON LAYOUT BLOCK]
COMPOSITION: Above the hero card, a card on #12343B: "Ramadan, day 5" (title), "Dates announced by MUIS"
(secondary), "Iftar in 2 hr 14 min (18:55)" large, "Imsak 05:20 · Subuh 05:30 · Iftar 18:55" small; two
pill chips "Fasted" (selected: #5FBF95 outline + check) and "Not fasting". Then the hero and times as in 6.1.
TEXT: exactly the strings above.
REFERENCE / AVOID: as 6.3 (a thin crescent is allowed on this card).
```

### 6.11 Deen Hustle Plus (v2.1)
```
ASSET: "Deen Hustle Plus" screen, light theme, not yet a member.
CANVAS: 1024x1536.
[COMMON LAYOUT BLOCK]
COMPOSITION: Title "Deen Hustle Plus". Paragraph: "Everything you rely on stays free: MUIS times, adhan,
qibla, the prayer tracker, widgets and Ramadan mode. No ads, ever." Heading "Plus includes", three rows with
feature icons: "Calendar guard: prayer blocks in your work calendar"; "Hustle blocks: focus timer between
prayers" + "Coming in a future update"; "Wear OS tile and watch-face complication" + "Coming in a future update".
Three full-width buttons: "Monthly · S$2.98", "Yearly · S$24.98", "Lifetime, one payment · S$59.98"
(placeholder prices: real prices come from Play). Outlined button "Restore purchases". Small print at the bottom.
STYLE: calm and generous, never pushy; gold only on the selected/featured price.
TEXT: exactly the strings above.
REFERENCE / AVOID: as 6.3.
```

### 6.12 Calendar guard (v2.1)
```
ASSET: "Calendar guard" screen, dark theme, Plus member, one clash this week.
CANVAS: 1024x1536.
[COMMON LAYOUT BLOCK]
COMPOSITION: Title "Calendar guard"; intro paragraph "Adds short prayer blocks to your work calendar so
meetings aren't booked over them, and warns you about meetings that already clash."; a switch row "Add prayer
blocks" (on); "Blocks are kept up to date for the next 7 days."; section "Add blocks to" with two radio rows
"Work" (selected) and "Personal"; section "Prayers to block" with chips "Subuh Zohor Asar Maghrib Isyak"
(Zohor and Asar selected); a stepper "15 minutes each"; switch "Weekdays only (Mon–Fri)"; section "What
colleagues see" with radios "Zohor prayer", "Break", "Busy"; section "Clashes this week" with one item:
"Tue 1 Dec · Zohor at 12:56" / "Clashes with "Quarterly review" (12:30–13:30)".
TEXT: exactly the strings above.
REFERENCE / AVOID: as 6.3.
```

### 6.13 Mosques & musollahs (v2.1)
```
ASSET: "Mosques & musollahs" finder, light theme.
CANVAS: 1024x1536.
[COMMON LAYOUT BLOCK]
COMPOSITION: Title; a search field "Search by name or place"; chips "Mosques" "Musollahs"; outlined button
"Update my location"; three result cards (16dp radius, white): name, "Mosque · 650 m away", address,
"Wudu area · Women's section" small, "Source: Humble Halal, 2026-11-29" small; buttons "Directions" and
"Report a change". Full-width outlined button "Suggest a place" at the bottom. No map (directions open the
user's maps app).
TEXT: use real mosque names from content/places.json.
REFERENCE / AVOID: as 6.3.
```

---

## 7. Illustration & art (`design/art/`)

### 7.1 Six prayer skies (optional: marketing only)
The app now draws these skies in code (`PrayerSky.kt`), so the app needs no sky images. Generate them only for
marketing, using the §1 table.
```
ASSET: Sky background for the "[PRAYER]" period; one of a set of 6 that crossfade into each other.
CANVAS: 1536x1024.
COMPOSITION: Horizon line exactly at 72% of the height, full width, 2px, colour slightly lighter than the
sky below it. Nothing else except the sun/moon/stars specified. Keep the top-left 60% calm and empty
(text sits there).
SUBJECT DETAILS: [paste the row for this prayer from the prayer-time light system table: gradient + sun/moon position].
Add the 8-point star lattice texture over the whole sky at 4% opacity.
STYLE: smooth, banding-free gradients, flat, premium.
TEXT: NONE.
REFERENCE: [reference line]
AVOID: [global AVOID line], clouds, birds, landscapes, buildings.
```
Files: `sky_subuh.png` … `sky_isyak.png`. **QA:** horizon lines up perfectly; the sun travels left to right.

### 7.2 Empty states (3)
```
ASSET: 3 empty-state spot illustrations.
CANVAS: 1536x1024, ivory background, 3 equal tiles.
SUBJECT DETAILS:
 1) No reminders: a small bell resting on a horizon line, a tiny sun rising behind it.
 2) Start your streak: a seedling with two leaves growing from the horizon, a small gold sun above.
 3) No musollah nearby: a map pin over a horizon with a dotted search circle around it.
STYLE: illustration spec; 2-tone flat; lit from the left (morning).
PALETTE: #0F3D2E, #1F7A5A, #5FBF95, #D4A853, on #F7F3EA.
TEXT: NONE.
REFERENCE / AVOID: [reference line] / [global AVOID line]
```

### 7.3 Ramadan mode hero
```
ASSET: Ramadan mode hero banner, shown at the top of the Ramadan screen during the iftar countdown.
CANVAS: 1536x1024.
COMPOSITION: The MAGHRIB sky (#1F7A5A → #B8863A → #D4A853), horizon at 72%, the sun half set at the
right. Along the lower edge: a row of 5 small Malay *pelita* oil lamps (simple flat vessel shapes with a soft
flame), glowing softly gold. A slim elegant crescent drawn as a single thin gold line at the top right.
The left 55% stays calm for text.
STYLE: refined flat vector, premium, festive but restrained.
TEXT: NONE.
REFERENCE / AVOID: [reference line] / [global AVOID line] (the crescent IS allowed here).
```
(v2.1: pelita, which Singapore Malay homes use around Ramadan and Hari Raya, replace Egyptian fanous lanterns
per the "modern Singapore, no Middle-East clichés" guardrail. Confirm with the asatizah/marketing review.)

### 7.4 Splash
```
ASSET: Splash screen artwork.
CANVAS: 1024x1536.
COMPOSITION: full deep emerald #0F3D2E; the attached app icon symbol centred at 22% of the width; a very
faint (8%) sun-path arc behind it spanning 80% of the width.
TEXT: NONE.
REFERENCE: attached final icon + anchor board.
```
(The Android 12+ splash API uses only the icon on a solid colour. This art is for the in-app intro and marketing.)

---

## 8. Marketing (`design/marketing/`)

### 8.1 Google Play feature graphic: exactly 1024×500
```
ASSET: Google Play feature graphic background for Deen Hustle (headline added later in Figma/Canva).
CANVAS: 1536x1024; all important content inside a centred 1536x750 band (will be cropped to 1024x500 ratio).
COMPOSITION: Left 50%: calm deep emerald with a very soft SYURUK dawn glow at the bottom (headline zone,
keep empty). Right 50%: two phone screens floating at a slight angle, showing the dark Today screen
(gold countdown) and the Qibla screen (attached mockups), with a thin gold sun-path arc sweeping behind
them from bottom-left to top-right.
TEXT: NONE.
REFERENCE: anchor board + attached Today and Qibla mockups.
AVOID: [global AVOID line], device brand logos.
```

### 8.2 Store screenshot frames (1080×1920 each)
```
ASSET: 6 matching app-store screenshot backgrounds.
CANVAS: 1536x1024 showing 6 portrait panels side by side (each will be rebuilt at 1080x1920).
COMPOSITION: Each panel: the top 28% left empty for a headline; below it, a soft rounded phone-shaped
placeholder area (no device, just a subtle rounded rectangle glow). Each panel uses a different prayer
sky in day order: Subuh, Syuruk, Zohor, Asar, Maghrib, Isyak, so the set reads as one day when swiped.
TEXT: NONE.
REFERENCE / AVOID: [reference line] / [global AVOID line]
```
Suggested headlines (add in Canva):
1. "Official MUIS times, in Singapore." (v2.1: outside Singapore times are calculated, so don't promise MUIS everywhere)
2. "An adhan that actually fires."
3. "Qibla that tells you when you're aligned."
4. "Build the habit, gently."
5. "Fajr, without the snooze war."
6. "No ads. No account. Ever."

### 8.3 Launch social post (1080×1080)
```
ASSET: Launch announcement image for Instagram/LinkedIn.
CANVAS: 1024x1024.
COMPOSITION: Top 28% empty for a headline. Centre: one phone showing the attached Today dark mockup,
slightly angled, resting on a subtle horizon line; behind it the six prayer skies arranged as a smooth
left-to-right gradient strip (pre-dawn to night) with the sun's arc above.
TEXT: NONE.
REFERENCE: anchor board + Today mockup.
AVOID: [global AVOID line]
```

---

## 9. Fix-up prompts (edit, don't reroll)

- **Colour drift:** "Keep everything identical, but remap the colours strictly to this palette: [hex list]. Any colour not in the list → nearest palette colour."
- **Too much gold:** "Keep everything identical, but reduce gold #D4A853 to only [element]. Everything else gold becomes #1F7A5A or #A9B8B1."
- **Stray text or garbled letters:** "Remove all text, letters and numbers from the image. Fill those areas with the surrounding background. Nothing else changes."
- **Wrong text:** "Change the text '[wrong]' to exactly '[right]', same font, size and position. Nothing else changes."
- **Line weight inconsistent:** "Redraw all icons with an identical 1.75-unit stroke, round caps and joins, matching icon 1 exactly. Shapes unchanged."
- **Too busy:** "Simplify: remove [elements], increase negative space by about 30%, keep the composition."
- **Horizon misaligned (skies):** "Move the horizon line to exactly 72% of the image height, full width, straight. Nothing else changes."
- **Transparent bg failed:** "Output the same image as a PNG with a fully transparent background (alpha), no white or checkerboard pixels."

---

## 10. QA checklist (every asset)

- [ ] Only palette colours (spot-check with an eyedropper; drift under 5% is fine because Claude Code snaps to tokens)
- [ ] Gold is under 10% of the area and marks the single most important thing
- [ ] No banned items (§1 guardrails), no stray or garbled text
- [ ] Light direction matches the prayer time
- [ ] Icons: same stroke and optical size; readable at 24 px (icons) and 48 px (app icon)
- [ ] App icon symbol is inside the central 66% and works inside a circle mask
- [ ] Skies: horizon at 72%, sun moves left to right across the set
- [ ] Screens: strings exactly as specified (they're the app's strings); 16 dp margins look consistent; labelled nav
- [ ] Text-on-colour pairs used are ✅ in the contrast table; hero text sits on a dimmed sky
- [ ] Cultural check: nothing a Singapore asatizah or a Muslim user would find careless

---

## 11. Files and hand-off

```
design/
  IMAGE_PROMPTS.md
  anchor/     anchor_board.png
  icon/       icon_full.png  play_icon_512.png  icon_foreground.png  icon_monochrome.png  notif_icon.png
  icons/      nav_icons_sheet.png  prayer_icons_sheet.png  feature_icons_sheet.png
  screens/    today_dark.png  today_light.png  qibla.png  track.png  alarm_health.png
              fajr_rise.png  onboarding.png  widgets.png  ramadan.png  plus.png  calendar_guard.png  places.png
              (+ *_ms.png Malay variants)
  art/        empty_states.png  ramadan_hero.png  splash_art.png  (sky_*.png optional, marketing only)
  marketing/  feature_graphic_raw.png  screenshot_bgs.png  social_launch.png
```
Naming: lowercase, underscores, no spaces. Keep the originals; Claude Code makes optimised copies.

### Claude Code prompt — "Prompt 5b: Deen Hustle design system"

**Status (30 Nov 2026):** steps 1–3 are done in code — `Tokens.kt` (all §1 tokens), light/dark Material 3
schemes in `Theme.kt`, `ThemeContrastTest` (every theme text pair ≥ 4.5:1, outlines ≥ 3:1, hero text on every
sky, gold never text on light), Plus Jakarta Sans bundled with its OFL licence, §1 typography with tabular
countdown digits, and the prayer-time skies drawn in code on the Today hero (`PrayerSky.kt`). Remaining steps
need the generated images:

```
Read CLAUDE.md and design/IMAGE_PROMPTS.md (§1 is the source of truth). Inspect every image under design/.
Steps 1-3 (tokens, contrast test, type, prayer light system) are already implemented; keep ThemeContrastTest green.

4. APP ICON: adaptive icon (background #0F3D2E, foreground from icon_foreground.png converted to a
   VectorDrawable if it traces cleanly, else 432px WebP), monochrome layer, round icon, Play 512 icon.
   Notification icon as a vector from notif_icon.png.
5. ICONS: redraw every icon on the three sheets as Compose ImageVectors on a 24dp grid, 1.75dp stroke,
   round caps/joins, using the keylines in the sheets. Build an IconCatalog Preview that puts each
   vector next to its crop from the sheet for comparison.
6. SCREENS: use design/screens/*.png as layout targets for the matching screens. Match hierarchy,
   spacing (16dp margins, 8dp grid) and colour; ALL text from strings.xml (en + ms), never from images.
   Add Roborazzi screenshot tests for Today (light/dark), Qibla, Track and Alarm Health, in English and
   Malay, at 100% and 200% font scale.
7. ART: convert empty states, the Ramadan hero and onboarding illustrations to WebP (≤1080px wide,
   quality 85). Report the total size added to the APK; target under 1.5 MB for all images.
8. SPLASH: Android 12+ SplashScreen API, icon symbol on #0F3D2E.
Commit with a CHANGELOG entry. List anything in the mockups you could not match and why.
```
