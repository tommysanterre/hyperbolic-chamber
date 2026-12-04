# Design System — Le Jardin de Picotine

## Visual World: Le jardin du ciel (1970s Radio-Canada Storybook)

Inspired by the warm handmade gouache, felt, wood, and linen studio palette of 1970s Québec children's television (*Picotine*, Radio-Canada 1972–1975), adapted strictly for a calm, one-handed iPhone **Operate** surface.

## Color System

Both **Matin au jardin (Light)** and **Soirée dans l'arbre (Dark)** are designed explicitly via `prefers-color-scheme` with high contrast (≥ 4.5:1 body, ≥ 7:1 primary ink) and zero raw un-themed browser defaults.

### Matin au jardin (Light)

| Token | Hex | Role |
| --- | --- | --- |
| `--bg` | `#FAF6EC` | Warm storybook cream linen canvas |
| `--surface` | `#F3EDE0` | Primary card & panel surface (paired with 1px `--border`) |
| `--surface-raised` | `#FFFDF8` | Text inputs, sheets, neutral rep keys |
| `--surface-press` | `#E8DFCE` | Pressed key & hover fill |
| `--ink` | `#241F1A` | Warm walnut-sepia primary ink |
| `--ink-muted` | `#5E5549` | Warm stone-umber metadata & cues |
| `--primary` | `#2B5942` | Meadow forest green — primary actions & focus |
| `--primary-soft` | `#DCE9DF` | Gentle target-zone numeric keys & calm pills |
| `--primary-soft-ink` | `#193A2A` | Ink on soft green containers |
| `--accent` | `#B8422A` | Picotine terracotta ribbon — warm accents & subtle emphasis |
| `--accent-soft` | `#F7E1DB` | Soft ribbon callout tint |
| `--border` | `#E0D7C5` | 1px hairline card divider |
| `--border-strong` | `#9B907E` | Distinct `0 · Passer` skip key outline |

### Soirée dans l'arbre (Dark)

| Token | Hex | Role |
| --- | --- | --- |
| `--bg` | `#171512` | Deep warm treehouse walnut ground |
| `--surface` | `#211E1A` | Primary card surface |
| `--surface-raised` | `#2A2621` | Inputs, sheets, neutral rep keys |
| `--surface-press` | `#35302A` | Pressed key fill |
| `--ink` | `#F5EFE4` | Lantern-lit warm parchment ink |
| `--ink-muted` | `#BEB3A2` | Warm sandstone secondary ink |
| `--primary` | `#82C49E` | Moonlit meadow sage |
| `--primary-soft` | `#213B2D` | Target-zone numeric keys |
| `--primary-soft-ink` | `#CFEAD9` | Ink on dark target keys |
| `--accent` | `#E98670` | Warm terracotta ribbon glow |
| `--border` | `#332E27` | 1px hairline divider |
| `--border-strong` | `#73685A` | Distinct `0 · Passer` skip key outline |

## Typography

Self-hosted offline variable WOFF2 fonts (`picotine/assets/fonts/`):
- **Display & movement headings:** `Fraunces` (`600` / `700`, `-0.02em` tracking, `text-wrap: balance`)
- **UI copy, cues, & numeric controls:** `Plus Jakarta Sans` (`400` / `500` / `600` / `700`, `font-variant-numeric: tabular-nums` on every counter, keypad digit, and timestamp)

## Character & Set Visual Reference (*Picotine*, Radio-Canada 1972–1975)

When generating or updating `picotine/assets/movement_*.webp` and app icons, stay faithful to the actual 1970s Radio-Canada television costumes and set design:

- **Picotine (Linda Wilscam):** Long wavy **blonde** hair with a thin coral-peach ribbon framing both sides, tiny whimsical cheek freckles, tiered **peach/salmon-pink babydoll dress** with puffed short sleeves, scalloped collar trim, banded waist, horizontal ribbon stripes, and pale pink Mary Jane strap flats.
- **Fantoche (Michel Dumont):** Voluminous 1970s **dark-brown pageboy hair** and a **neat pointed dark-brown goatee/mustache**, theatrical **chocolate-brown jacket** with wide cream-white lapels over a bright **tangerine-orange V-neck**, flared **white-and-orange striped cuffs**, and pale cream-sage trousers.
- **Poil de Pluche (*Poildepluch*):** Shaggy **Saint-Bernard / basset-style puppet dog** with wispy tan-brown and cream fur, a **bright white vertical stripe** down the forehead into a broad white speckled muzzle, big soulful **dark-ringed drooping puppy eyes**, long shaggy floppy ears, and a black button nose.
- **Jujube (Louisette Dussault):** Shaggy **taupe-brown plush bear costume** with big fluffy rounded ears, warm whimsical **1970s theatrical bear face paint** (soft white muzzle/eye mask, dark outlined eyes, black nose tip, rosy cheeks), wearing **retro 1970s orange-yellow-and-white daisy-print suspender straps** over the fur suit.
- **Treehouse Icon (*Le jardin du ciel*):** Oversized **swirling brown-and-cream painted hollow tree trunk** with a wooden ladder, red bow tied on a branch, green swirled studio floor, and giant glossy 1970s **orange and white daisy-like flowers** against a soft sky backdrop.

## Ergonomics & Restraint

- **One-handed iPhone layout:** Single column (`max-width: 480px`), full iOS safe-area insets (`viewport-fit=cover`), `≥ 52px` keypad buttons (`≥ 48px` minimum across all controls) with `8px` spacing.
- **No eyebrows, no nested cards, no Unicode icons:** Headings stand on their own; uniform `1.85px` rounded-stroke SVG icons (`icons.js`); transparent RGBA WebP gouache illustrations sit directly on `--surface` without baked rectangles.
- **No loop pressure:** Calm daily count pill only (`0 pause aujourd'hui`, `1 pause aujourd'hui`, etc.); no streak counter, no loop progress bar, no countdown alarm.
- **Motion:** Subtle, gentle exponential ease-out confirmation & card transition, fully respecting `prefers-reduced-motion: reduce`.
