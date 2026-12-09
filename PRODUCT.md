# Product Brief — Hyperbolic Time Chamber

## Overview

**Hyperbolic Time Chamber** is a personal, offline-first Android training companion for one athlete moving through three complementary practices:

1. **Snacks** — An 8-movement daily mobility & posture queue (dead hang, deep squat hold, band pull-aparts, three-point bridge, scapular pull-ups, kneeling lunge → hamstring rock-back, 90/90 hip switches, bear plank hold) spread across the day in 1–2 minute breaks with no loop-completion goal and calm base-form illustrations.
2. **Strength** — Guided 30-minute full-body superset sessions (**Strength A** ↔ **Strength B**, 2×/week, 18 working sets across Pairs A, B, and C) with visual-only rest timers, remembered setup progressions, double-progression readiness flags, and a Super Saiyan transformation celebration on completion.
3. **Cardio** — Weekly 30-minute treadmill Zone 2 sessions synced automatically from the watch via Android Health Connect with optional treadmill incline/speed/effort tagging and manual fallback.

## Surface Mode

**Operate** — The user opens this app mid-day between work blocks or mid-workout between sets with sweaty or chalky hands, often one-handed. Speed, legibility, state clarity, and zero accidental taps outrank ornament.

## Audience & Use Scene

- **Who:** Single athlete training at home in Québec, Canada with owned minimalist gear (85 lb adjustable dumbbells and stand, pull-up bar, parallel bars, low parallettes, resistance bands, ab wheel, treadmill).
- **Equipment wording:** Use equipment types in workout instructions. Include setup details such as band color or bar height when they help the athlete select the right setup. Record exact models in the equipment inventory.
- **Where:** Home office (for movement snacks) and home gym space (for 30-minute strength and treadmill cardio), across bright daylight and dim evening lighting.
- **Interaction constraints:**
  - Offline-first with local Room persistence and optional **Workout sync** for Strength, Cardio, and Snack workouts.
  - Visual-only rest timers (no audio alarms or vibration interruptions).
  - One-tap numeric logging with explicit `0` skip support and instant undo.
  - Picture-in-Picture support while a strength rest timer is running.
  - Preserves existing Room schema, migrations, package ID (`ca.tommysanterre.snackloop`), and signing setup.

## Tone & Identity

Calm, disciplined athletic sanctuary with understated Dragon Ball Z spirit: sunlit stone and burnished gold inspired by Kami's Lookout and the Hyperbolic Time Chamber, paired with custom Saiyan START / END form illustrations. Movement snacks stay calm and grounded in base form with no loop-completion pressure; Super Saiyan gold is earned strictly by completing a Strength session and lives exclusively in the Strength tab.
