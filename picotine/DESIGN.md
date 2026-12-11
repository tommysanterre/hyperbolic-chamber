# Design System — Le Jardin de Picotine

## Le jardin du ciel

Use the handmade gouache, felt, wood, and linen palette of the 1970s Radio-Canada show *Picotine* for a calm, one-handed iPhone experience.

## Color System

Use the roles in [styles.css](styles.css) in both **Matin au jardin** (linen and meadow green) and **Soirée dans l’arbre** (walnut and moonlit sage). Use `--surface` and `--border` for cards, `--surface-raised` for inputs and neutral keys, and `--primary-soft` for keys in the suggested range. Keep **0 · Passer** distinct with `--border-strong`. Terracotta is the ribbon accent. Maintain at least 4.5:1 contrast for body text and aim for 7:1 for primary ink.

## Typography

Use the [self-hosted fonts](assets/fonts/) offline. Set display and movement headings in Fraunces, and use Plus Jakarta Sans for copy and controls. Keep `tabular-nums` on counts, digits, and timestamps.

## Character & Set Visual Reference (*Picotine*, Radio-Canada 1972–1975)

When generating or updating `picotine/assets/movement_*.webp` and app icons, stay faithful to the actual 1970s Radio-Canada television costumes and set design:

- **Picotine (Linda Wilscam):** Long wavy **blonde** hair with a thin coral-peach ribbon framing both sides, tiny whimsical cheek freckles, tiered **peach/salmon-pink babydoll dress** with puffed short sleeves, scalloped collar trim, banded waist, horizontal ribbon stripes, and pale pink Mary Jane strap flats.
- **Fantoche (Michel Dumont):** Voluminous 1970s **dark-brown pageboy hair** and a **neat pointed dark-brown goatee/mustache**, theatrical **chocolate-brown jacket** with wide cream-white lapels over a bright **tangerine-orange V-neck**, flared **white-and-orange striped cuffs**, and pale cream-sage trousers.
- **Poil de Pluche (*Poildepluch*):** Shaggy **Saint-Bernard / basset-style puppet dog** with wispy tan-brown and cream fur, a **bright white vertical stripe** down the forehead into a broad white speckled muzzle, big soulful **dark-ringed drooping puppy eyes**, long shaggy floppy ears, and a black button nose.
- **Jujube (Louisette Dussault):** Shaggy **taupe-brown plush bear costume** with big fluffy rounded ears, warm whimsical **1970s theatrical bear face paint** (soft white muzzle/eye mask, dark outlined eyes, black nose tip, rosy cheeks), wearing **retro 1970s orange-yellow-and-white daisy-print suspender straps** over the fur suit.
- **Treehouse Icon (*Le jardin du ciel*):** Oversized **swirling brown-and-cream painted hollow tree trunk** with a wooden ladder, red bow tied on a branch, green swirled studio floor, and giant glossy 1970s **orange and white daisy-like flowers** against a soft sky backdrop.

## Ergonomics & Restraint

- Keep the layout single-column and respect iOS safe-area insets. Use at least 48 × 48 px touch targets and give the keypad extra height.
- Let headings stand on their own and keep cards flat. Use rounded-stroke SVG icons from [icons.js](js/icons.js). Use transparent RGBA WebP movement illustrations without baked backgrounds or dark-mode fringes.
- Use gentle confirmation and card transitions that respect `prefers-reduced-motion`.
