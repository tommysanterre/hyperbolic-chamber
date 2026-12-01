# Design System — Hyperbolic Time Chamber

## Visual World: Limestone Sanctuary & Burnished Ki

Inspired by Kami's Lookout and the Hyperbolic Time Chamber while strictly obeying Android Material Design 3 ergonomics for an **Operate** surface. The visual world contributes exactly four elements—**palette, typography, spatial density, and two quiet signature progress moves**—while navigation, controls, sheets, dialogs, and insets stay 100% native Material 3.

---

## Color System

All roles are defined explicitly for both **Daylight Chamber (Light)** and **Night Chamber (Dark)**—no mechanical inversion and no un-themed purple-grey Material 3 fallback surfaces.

### Light Theme (Daylight Chamber)

| Role | Hex | Purpose |
| --- | --- | --- |
| `background` / `surface` | `#FAF8F2` | Warm alabaster limestone canvas matching the `#F7F5EE` artwork plates |
| `surfaceContainerLowest` | `#FFFFFF` | Highest-contrast recessed inputs |
| `surfaceContainerLow` | `#F3EFE4` | Section cards & protocol panels |
| `surfaceContainer` | `#ECE6D8` | Navigation bar / rail & tonal chips |
| `surfaceContainerHigh` | `#E3DCCB` | Active amount keys & pressed containers |
| `surfaceContainerHighest` | `#D8D0BC` | Subtle tracks & dividers |
| `primary` | `#1B4D7A` | Lookout deep cobalt — primary CTAs, active nav, completed steps (≥ 8.3:1 on ground) |
| `onPrimary` | `#FFFFFF` | Primary button foreground |
| `primaryContainer` | `#D4E6F6` | Tonal buttons, target-zone keys, active chips |
| `onPrimaryContainer` | `#0B2844` | High-contrast ink on primary container |
| `secondary` | `#565A61` | Warm graphite-slate secondary controls |
| `secondaryContainer` | `#E6E2D8` | Neutral pills & secondary badges |
| `onSecondaryContainer` | `#23262B` | Ink on secondary containers |
| `tertiary` (`kiGold`) | `#9A6800` | Burnished Celestial Gold — earned mastery only (SSJ unlock, progression ready, loop milestone; ≥ 4.6:1 on ground) |
| `tertiaryContainer` | `#FCE8A8` | Mastery callouts & progression banners |
| `onTertiaryContainer` | `#332100` | Ink on gold containers |
| `onSurface` | `#181A1E` | Warm obsidian ink (never harsh `#000000`) |
| `onSurfaceVariant` | `#52504A` | Warm stone metadata & cues (≥ 7.2:1 on ground) |
| `outline` | `#837E72` | Interactive outlines & skip key border |
| `outlineVariant` | `#DDD7C8` | Hairline 1 dp card & bar dividers |
| `error` | `#B3261E` | Destructive actions & storage alerts |

### Dark Theme (Night Chamber)

| Role | Hex | Purpose |
| --- | --- | --- |
| `background` / `surface` | `#111317` | Deep warm charcoal-slate ground |
| `surfaceContainerLow` | `#181B21` | Section cards |
| `surfaceContainer` | `#1F232B` | Navigation bar / rail |
| `surfaceContainerHigh` | `#282D37` | Tonal amount keys |
| `primary` | `#88C2F8` | Sky-chamber cobalt (≥ 10.5:1 on ground) |
| `onPrimary` | `#06243E` | Foreground on primary |
| `primaryContainer` | `#173B5E` | Target-zone tonal keys & active chips |
| `onPrimaryContainer` | `#D6EAFC` | Ink on primary container |
| `tertiary` (`kiGold`) | `#F4C44E` | Ascended Ki Gold for mastery signals (≥ 11.4:1 on ground) |
| `tertiaryContainer` | `#3D2E08` | Mastery callout background |
| `onTertiaryContainer` | `#FFE8A3` | Ink on dark gold container |
| `onSurface` | `#F2EFE7` | Warm alabaster text |
| `onSurfaceVariant` | `#B5B0A4` | Warm stone secondary ink (≥ 7.5:1 on ground) |
| `outline` | `#69655B` | Interactive outlines |
| `outlineVariant` | `#2D323B` | Hairline dividers |

### Extended Domain Tokens (`LocalChamberColors`)

- `kiGold` / `kiGoldContainer` / `onKiGoldContainer`: earned mastery accents across light & dark themes.
- `readySurface` / `onReadySurface`: `#DCF2E4` / `#0F4026` (light) and `#143324` / `#8EE2B2` (dark) for the completed rest timer state.
- All 42 `movement_*.webp` Saiyan illustrations ship as transparent RGBA WebP assets (preserving translucent golden Super Saiyan ki auras) so figures sit natively on `surfaceContainerLow` in both Light and Dark themes with zero rectangular cutout seams.

---

## Typography

Offline bundled fonts (`app/src/main/res/font/`, SIL OFL 1.1):

- **Display / Headings / Numerals:** **Space Grotesk** (`SemiBold 600`, `Bold 700`) — geometric, architectural precision with tight `-0.02em` tracking on headings and `fontFeatureSettings = "tnum"` on every countdown, rep key, set index, and BPM readout.
- **Body / Controls / Labels:** **Plus Jakarta Sans** (`Regular 400`, `Medium 500`, `SemiBold 600`, `Bold 700`) — high x-height, clear letter differentiation, clean scaling across Android system font-scale settings (`sp` units everywhere).

---

## Layout, Navigation & Density

- **Adaptive Material 3 Shell:**
  - Compact width (`< 600 dp`): Bottom `NavigationBar` with 3 primary destinations (`Snacks`, `Strength`, `Cardio`) in the thumb zone, plus a slim `TopAppBar` carrying screen context and **Copy history**.
  - Expanded width (`≥ 600 dp`): Leading `NavigationRail` paired with a centered max-width content column (`680 dp`) so tablet and landscape layouts never stretch uncomfortably.
- **Spacing scale:** Strict `4 / 8 / 12 / 16 / 20 / 24 dp` rhythm; `20 dp` screen horizontal margin; `48×48 dp` minimum touch targets with `≥ 8 dp` separation.
- **Tonal elevation:** Cards use `surfaceContainerLow` + `1 dp` `outlineVariant` borders instead of stacked Material 3 drop shadows.

---

## Signature Moves

1. **8-Chamber Loop Meter (Snacks):** Eight crisp geometric segments representing the daily snack loop. Completed movements in today's active loop fill with `primary` (or burnished `kiGold` when Super Saiyan is unlocked), with the active chamber slot highlighted and a tabular readout (`3 / 8` · `1 loop today`).
2. **3-Pair Superset Track (Active Strength):** Three grouped segments (`A` · `B` · `C`) with 6 discrete set pips each (18 sets total), showing completed sets and the active superset slot at a single glance.

---

## Accessibility & Refused Anti-Patterns

- **Icons:** Uniform `24 dp`, `1.85 dp` rounded-stroke custom Compose `ImageVector`s (`AppIcons.kt`). Zero Unicode glyphs (`↻`, `•`) standing in for icons.
- **Skip Safety:** The `0` key in `AmountKeyGrid` is styled as a distinct neutral outlined key with a tiny `skip` caption so accidental skips never blend into target rep keys.
- **Reduce Motion:** `isReduceMotionEnabled()` reads `Settings.Global.ANIMATOR_DURATION_SCALE`; when animations are disabled, `TransformationSplash` skips tremor/flicker/flash and screen transitions cut cleanly.
- **System Bars:** Edge-to-edge insets with automatic light/dark status and navigation bar icon contrast synced to `isSystemInDarkTheme()`.
