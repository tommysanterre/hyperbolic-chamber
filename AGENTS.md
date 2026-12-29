# Repository instructions

## Coaching and workout records

- Confirm the athlete before giving training recommendations or editing athlete records if the request does not already identify Tommy (Hyperbolic Time Chamber, `app/`) or Stéphanie (Le Jardin de Picotine, `picotine/`).
- Before reviewing workouts or advising on snacks, discomfort, or routines, read the athlete's `training-plan.md` and `training-log.md` in [docs/athletes](docs/athletes/) and the shared [equipment inventory](docs/equipment-inventory.md). Use that athlete's constraints and baselines.
- Prescribe active routines with owned gear or bodyweight. Treat setup dislikes as preferences and explain the trade-off if suggesting a strong fit. Record future gear in the wishlist. Check Québec availability and include shipping and Québec sales taxes when estimating costs in CAD.
- Record reported workouts and discomfort in the athlete's log, progression changes in the plan, and gear or setup changes in the inventory. For new or revised private archive exports, use [pull-workouts](.agents/skills/pull-workouts/SKILL.md).

## App changes

- Before changing Android screens, tabs, or movements, read [PRODUCT.md](PRODUCT.md) and [DESIGN.md](DESIGN.md). Whenever adding or changing movements in `app/`, always generate matching Base and Super Saiyan transparent RGBA WebP artwork per [DESIGN.md](DESIGN.md#movement-art). Verify UI changes on an Android device or emulator in both themes and at large system font scale.
- Before changing Picotine, read [picotine/PRODUCT.md](picotine/PRODUCT.md) and [picotine/DESIGN.md](picotine/DESIGN.md). When changing shipped app files or assets, update the precache list as needed and bump the cache name in [sw.js](picotine/sw.js). For UI changes, verify both themes at the 390 × 844 iPhone viewport and run the [Picotine checks](README.md#le-jardin-de-picotine).
- For frontend design work, use the installed `impeccable` skill for the app being changed.

## Releases

- For triggers, signing, manual tags, and release verification, follow [Publish a release](README.md#publish-a-release). For Picotine deployment, follow [Le Jardin de Picotine](README.md#le-jardin-de-picotine).
