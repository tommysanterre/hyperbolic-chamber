# Design System — Hyperbolic Time Chamber

## Limestone Sanctuary & Burnished Ki

Use warm limestone, deep cobalt, and restrained gold to evoke Kami's Lookout and the chamber. Keep standard Material 3 navigation, controls, dialogs, and insets.

- Use `MaterialTheme.colorScheme` from [Theme.kt](app/src/main/java/ca/tommysanterre/snackloop/Theme.kt) in Daylight Chamber and Night Chamber. Reserve `ChamberTheme.extended.kiGold` and its container roles for earned Strength mastery. Use `readySurface` and `onReadySurface` for a completed rest timer.
- Use the bundled Space Grotesk for display and headings and Plus Jakarta Sans for body and controls. Keep `fontFeatureSettings = "tnum"` on counters, timers, numeric keys, set ratios, and BPM readouts.
- Reuse [ChamberComponents.kt](app/src/main/java/ca/tommysanterre/snackloop/ChamberComponents.kt) for section cards, status pills, keypads, the superset track, rest timers, and checklist bullets. Use `surfaceContainerLow` and an `outlineVariant` border for section cards. Use the rounded-stroke vectors in [AppIcons.kt](app/src/main/java/ca/tommysanterre/snackloop/AppIcons.kt).

## Layout and recording

- Keep Snacks, Strength, and Cardio in the adaptive shell in [MainActivity.kt](app/src/main/java/ca/tommysanterre/snackloop/MainActivity.kt). Use a bottom navigation bar at compact widths and a leading rail with a bounded content column at expanded widths.
- Keep touch targets at least 48 × 48 dp and let text reflow at large system font scales. Give the **0** skip key its own outlined treatment and caption.
- In active Strength, group the set indicators by superset and show the current slot at a glance. In Snacks, show the daily count and keep the artwork in base form.
- Use `isReduceMotionEnabled()` for optional transitions and celebrations. Keep the rest timer quiet and preserve system bar contrast in both themes.

## Movement art

Use clear START and END poses with adult-proportioned characters. Whenever adding or changing an exercise in `app/`, always generate matching Base and Super Saiyan `movement_*.webp` artwork (transparent RGBA WebP, 1536 × 1024, split cleanly at center). Keep the artwork itself free of halos and backgrounds so both base and Super Saiyan forms blend into light and dark cards.
