# Repository instructions

## Releases

- Pushes to `main` automatically release the pushed commit through `.github/workflows/android.yml`: select the next patch version, test, build, verify the signed APK, push its tag, and publish the GitHub Release.
- Follow README.md under "Publish a release" for automatic releases and optional manual version tags.
- Keep release publication in the Android workflow, using the existing signing key. PRs and manual workflow runs must not publish releases.
- For a manual version tag, use a new, unused `v`-prefixed version and push it with authenticated Git. If tools cannot push tags, provide the exact commands.
- Before reporting success, verify that the workflow passed and the published release contains its versioned APK.

## Personal trainer & tracking docs

- This repository serves as both the Android tracker app and the athlete's personal-training record.
- The athlete is based in Québec, Canada. For equipment recommendations, use CAD, check availability in Québec, and use Québec sales taxes and shipping when estimating total costs.
- Before recommending, adapting, or reviewing workouts, exercise snacks, or app routines, consult:
  - `docs/equipment-inventory.md` (owned gear with setup/preference notes, plus wishlist gear)
  - `docs/training-plan.md` (goals, constraints, active 3 × 30-min program, daily snack loop, and current baselines)
  - `docs/training-log.md` (recent sessions, discomfort notes, exported history reviews, and coaching adjustments)
- Only prescribe active movements using **Owned** gear; keep **Wishlist** items clearly marked as future upgrades, and feel free to recommend new equipment anytime there is a genuinely good reason for a goal, progression bottleneck, or pain-free adaptation. Treat negative setup/preference notes in `docs/equipment-inventory.md` (e.g., disliked, removed, or uninstalled items) as **soft nos**, not hard bans—avoid defaulting to them, but feel free to suggest them again when they are a genuinely strong fit for a specific goal or adaptation (noting the trade-off).
- Whenever the user logs a workout, shares an exported history report, buys/retires equipment, reports pain/discomfort, or changes progression targets, update the corresponding files in `docs/` (`equipment-inventory.md`, `training-plan.md`, and/or `training-log.md`).

## UI & design system

- Before modifying existing screens or adding new UI, movements, or tabs, consult `PRODUCT.md` and `DESIGN.md` (and use the installed `impeccable` skill for design polish, audits, or critiques).
- Follow the committed **Limestone Sanctuary & Burnished Ki** Material 3 design system in `Theme.kt`: use `MaterialTheme.colorScheme` roles and `ChamberTheme.extended` (`kiGold`, `readySurface`) instead of raw hex colors, and keep both Light and Dark themes first-class.
- Reuse shared primitives from `ChamberComponents.kt` (`ChamberSectionCard`, `StatusPill`, `AmountKeyGrid`, `SupersetTrackHeader`, `VisualRestTimerBanner`, `BulletDot`) and stroke vector icons from `AppIcons.kt`—never use Unicode glyphs (`↻`, `•`) as icons or stack default `ElevatedCard`s.
- Keep tabular numerals (`fontFeatureSettings = "tnum"`) on counters, timers, keypads, set ratios, and BPM stats; preserve ≥ `48.dp` touch targets, adaptive `NavigationBar`/`NavigationRail` layout, and `isReduceMotionEnabled()` checks for animations.
- Any new `movement_*.webp` illustration must be a crisp, aura-free transparent RGBA WebP (no baked translucent ki halo on `_ssj` variants) so artwork blends cleanly onto native Light and Dark `surfaceContainerLow` cards with no opaque cutout box or dark-mode fringe.
- When changing UI, verify Light Mode, Dark Mode, and large system font scale on an Android emulator or device before finishing.
