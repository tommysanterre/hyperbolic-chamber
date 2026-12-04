# Repository instructions

## Multi-athlete coaching & tracking docs

- This repository houses **two independent athletes** and their separate training apps in Québec, Canada:
  - **Tommy** — Android app **Hyperbolic Time Chamber** (`app/`, English, Dragon Ball Z theme); training docs in `docs/athletes/tommy/training-plan.md` and `docs/athletes/tommy/training-log.md`.
  - **Stéphanie** — iPhone offline PWA **Le Jardin de Picotine** (`picotine/`, French `fr-CA`, 1970s Radio-Canada *Picotine* theme); training docs in `docs/athletes/stephanie/training-plan.md` and `docs/athletes/stephanie/training-log.md`.
- **Shared household inventory:** `docs/equipment-inventory.md` lists shared home-gym gear plus personal devices and athlete-specific notes.
- **Mandatory athlete confirmation:** Whenever discussing training plans, exercises, movement snacks, pain/discomfort, exported history, or routine changes—**always confirm whether this is for Tommy or Stéphanie** before giving recommendations or editing files, unless the user has already unambiguously named the athlete or app in the current request.
- Keep both athletes' plans, logs, and apps strictly independent. Never mix one athlete's baselines, constraints, or history into the other's files.
- Both athletes are based in Québec, Canada. For equipment recommendations, use CAD, check availability in Québec, and use Québec sales taxes and shipping when estimating total costs.
- Before recommending, adapting, or reviewing workouts, exercise snacks, or app routines for an athlete, consult:
  - `docs/equipment-inventory.md` (shared owned gear with setup/preference notes, personal devices, plus wishlist gear)
  - `docs/athletes/<tommy|stephanie>/training-plan.md` (goals, constraints, active program/snack loop, and current baselines)
  - `docs/athletes/<tommy|stephanie>/training-log.md` (recent sessions, discomfort notes, exported history reviews, and coaching adjustments)
- Only prescribe active movements using **Owned** gear (or bodyweight/no-equipment when required by the athlete's constraints, such as Stéphanie's zero-setup bodyweight snack loop); keep **Wishlist** items clearly marked as future upgrades, and feel free to recommend new equipment anytime there is a genuinely good reason for a goal, progression bottleneck, or pain-free adaptation. Treat negative setup/preference notes in `docs/equipment-inventory.md` (e.g., disliked, removed, or uninstalled items) as **soft nos**, not hard bans—avoid defaulting to them, but feel free to suggest them again when they are a genuinely strong fit for a specific goal or adaptation (noting the trade-off).
- Whenever an athlete logs a workout, shares an exported history report, buys/retires equipment, reports pain/discomfort, or changes progression targets, update the corresponding files in `docs/equipment-inventory.md` and `docs/athletes/<tommy|stephanie>/` (`training-plan.md` and/or `training-log.md`).

## Releases & deployments

### Tommy — Android (*Hyperbolic Time Chamber*, `app/`)
- Pushes to `main` touching Android/build files automatically release the pushed commit through `.github/workflows/android.yml`: select the next patch version, test, build, verify the signed APK, push its tag, and publish the GitHub Release. Commits touching only `docs/**`, `picotine/**`, or `*.md` are ignored by the Android release workflow.
- Follow `README.md` under "Publish a release" for automatic releases and optional manual version tags.
- Keep release publication in the Android workflow, using the existing signing key. PRs and manual workflow runs must not publish releases.
- For a manual version tag, use a new, unused `v`-prefixed version and push it with authenticated Git. If tools cannot push tags, provide the exact commands.
- Before reporting success, verify that the workflow passed and the published release contains its versioned APK.

### Stéphanie — iPhone PWA (*Le Jardin de Picotine*, `picotine/`)
- Pushes to `main` touching `picotine/**` automatically test and deploy the static offline PWA to GitHub Pages via `.github/workflows/picotine-pages.yml` (independent of Android releases).
- Whenever updating `picotine/` assets or app files, bump the cache version in `picotine/sw.js` so installed iPhones refresh cleanly on their next online launch while keeping local IndexedDB history untouched.

## UI & design systems

### Tommy — Android (*Hyperbolic Time Chamber*)
- Before modifying existing Android screens or adding new UI, movements, or tabs, consult `PRODUCT.md` and `DESIGN.md` (and use the installed `impeccable` skill for design polish, audits, or critiques).
- Follow the committed **Limestone Sanctuary & Burnished Ki** Material 3 design system in `Theme.kt`: use `MaterialTheme.colorScheme` roles and `ChamberTheme.extended` (`kiGold`, `readySurface`) instead of raw hex colors, and keep both Light and Dark themes first-class.
- Reuse shared primitives from `ChamberComponents.kt` (`ChamberSectionCard`, `StatusPill`, `AmountKeyGrid`, `SupersetTrackHeader`, `VisualRestTimerBanner`, `BulletDot`) and stroke vector icons from `AppIcons.kt`—never use Unicode glyphs (`↻`, `•`) as icons or stack default `ElevatedCard`s.
- Keep tabular numerals (`fontFeatureSettings = "tnum"`) on counters, timers, keypads, set ratios, and BPM stats; preserve ≥ `48.dp` touch targets, adaptive `NavigationBar`/`NavigationRail` layout, and `isReduceMotionEnabled()` checks for animations.
- Any new `movement_*.webp` illustration must be a crisp, aura-free transparent RGBA WebP (no baked translucent ki halo on `_ssj` variants) so artwork blends cleanly onto native Light and Dark `surfaceContainerLow` cards with no opaque cutout box or dark-mode fringe.
- When changing Android UI, verify Light Mode, Dark Mode, and large system font scale on an Android emulator or device before finishing.

### Stéphanie — iPhone PWA (*Le Jardin de Picotine*)
- Before modifying *Le Jardin de Picotine*, consult `picotine/PRODUCT.md` and `picotine/DESIGN.md` (and use the installed `impeccable` skill).
- Keep all user-facing copy in natural Québec French (`fr-CA`), compassionate, zero-pressure, and chronic-pain-friendly.
- Follow the **Le jardin du ciel (1970s Radio-Canada storybook)** design system in `picotine/styles.css` with first-class Light (*Matin au jardin*) and Dark (*Soirée dans l'arbre*) themes, self-hosted fonts (`Fraunces` + `Plus Jakarta Sans`), uniform stroke SVG icons, `tabular-nums`, `≥ 48px` one-handed iPhone touch targets, and `prefers-reduced-motion` support.
- Any `picotine/assets/movement_*.webp` illustration must be a crisp transparent RGBA WebP that sits seamlessly on both Light and Dark surfaces without a cutout box or dark-mode fringe.
- When changing `picotine/` UI, verify mobile iPhone viewport (`390×844`) in both Light Mode and Dark Mode and run `node --test picotine/test/logic.test.mjs` before finishing.
