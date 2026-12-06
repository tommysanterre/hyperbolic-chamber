# Hyperbolic Time Chamber & Le Jardin de Picotine

**Quick access — Le Jardin de Picotine (iPhone PWA):** [tommysanterre.github.io/hyperbolic-chamber/stephanie/](https://tommysanterre.github.io/hyperbolic-chamber/stephanie/)

This repository hosts **two independent athletes** in Québec, Canada, each with their own training plan, training log, and offline-first mobile app, backed by a shared household equipment inventory ([docs/equipment-inventory.md](docs/equipment-inventory.md)):

| Athlete | App | Platform & Language | Theme | Training Docs |
| --- | --- | --- | --- | --- |
| **Tommy** | **Hyperbolic Time Chamber** (`app/`) | Android (Kotlin / Compose), English | Dragon Ball Z | [training-plan.md](docs/athletes/tommy/training-plan.md) · [training-log.md](docs/athletes/tommy/training-log.md) |
| **Stéphanie** | **[Le Jardin de Picotine](https://tommysanterre.github.io/hyperbolic-chamber/stephanie/)** (`picotine/`) | iPhone offline PWA (GitHub Pages), French (`fr-CA`) | *Picotine* (1970s Radio-Canada) | [training-plan.md](docs/athletes/stephanie/training-plan.md) · [training-log.md](docs/athletes/stephanie/training-log.md) |

---

## Stéphanie — Le Jardin de Picotine (iPhone PWA, français)

**Le Jardin de Picotine** (`picotine/`) is a 100% offline-first iPhone web app (PWA) in Québec French, themed around the 1970s Radio-Canada children's television series *Picotine* (*Le jardin du ciel*), designed around chronic-pain-friendly, zero-setup daily movement snacks with zero arm weight-bearing and effortless one-handed operation.

- **Routine v1 (8 gentle bodyweight snacks):** Respiration calme & roulements d'épaules, Assis-debout contrôlé (*Picotine*), Bascules des genoux au sol, Pont fessier doux (*Fantoche*), Bascules du bassin, Montées sur pointes (*Poil de Pluche*), Mobilité douce de la nuque, Glissés de talon au sol (*Jujube*) — each illustrated with paired start and end poses.
- **Zero-pressure logging:** Continuous queue persisting across days, `4 h` local workout-day boundary, 1-tap numeric keypad with distinct `0 · Passer` skip, instant **Annuler**, per-movement notes, and **Exporter** to copy the log for coaching reviews.
- **100% offline on iPhone:** Open [https://tommysanterre.github.io/hyperbolic-chamber/stephanie/](https://tommysanterre.github.io/hyperbolic-chamber/stephanie/) once in iOS Safari and tap **Partager → Sur l'écran d'accueil**. A Service Worker caches the entire app (code, self-hosted fonts, and character illustrations) while all history lives on-device in IndexedDB.
- **Independent CI/CD:** Pushes to `main` touching `picotine/**` run unit tests (`node --test picotine/test/logic.test.mjs`) and deploy to GitHub Pages via `.github/workflows/picotine-pages.yml` without triggering Android APK releases. *(Enable GitHub Pages → Source: **GitHub Actions** once in repository Settings → Pages.)*

---

## Tommy — Hyperbolic Time Chamber (Android)

Hyperbolic Time Chamber is a tiny offline-first Android app for moving through a continuous rotation of movement snacks, guided 30-minute strength workouts, and watch-synced cardio sessions, named after the Hyperbolic Time Chamber in Dragon Ball Z.

### Snacks

1. Dead hang — 20–30 seconds
2. Deep squat hold — 20–30 seconds
3. Band pull-aparts — 10–15 reps
4. Three-point bridge — 3–5 reps per side
5. Scapular pull-ups — 3–5 reps
6. Kneeling lunge → hamstring rock-back — 5–6 reps per side
7. 90/90 hip switches — 6–8 reps
8. Bear plank hold — 10–15 seconds

Routine version 6 refines the daily movement snacks for active, usable mobility (upgrading the static hip-flexor stretch into a kneeling lunge → hamstring rock-back flow and swapping plain squats for 90/90 hip switches) while keeping low-fatigue, owned-gear posture and joint hygiene paired with the 3 × 30-minute weekly strength and cardio program tracked in [docs/athletes/tommy/training-plan.md](docs/athletes/tommy/training-plan.md). See [docs/equipment-inventory.md](docs/equipment-inventory.md) and [docs/athletes/tommy/training-log.md](docs/athletes/tommy/training-log.md) for the personal-training inventory and session log.

Spread 1–2 snacks at a time across the day—primarily on non-workout days—and stop well short of failure. Complete the movement shown, record the amount, and Hyperbolic Time Chamber advances to the next movement so you get natural variety over time. There is no goal to complete a full loop, and no daily completion requirement or limit.

A workout day runs from **4 AM to 4 AM in your local time**. Your position in the exercise queue persists across days, while the lightweight daily snack count in the header resets at 4 AM. Tap **0** to skip any movement, including timed holds. Skips are saved in history as **Skipped**, persist across restarts, advance to the next movement without counting toward today's snack count, and can be reversed with **Undo last**.

`RoutineCatalog.VERSION` (currently 6) tracks the active daily snack routine in exported reports without wiping saved strength sessions, cardio sessions, exercise notes, or historical snack logs. Database versions 6, 7, and 8 add strength session tables (`MIGRATION_5_6`), per-exercise notes (`MIGRATION_6_7`), and cardio sessions (`MIGRATION_7_8`) via non-destructive Room migrations so existing history is preserved.

## Strength (2 × 30 min/week)

Switch to the **Strength** tab to run the owned-gear **Strength A** and **Strength B** sessions from [docs/athletes/tommy/training-plan.md](docs/athletes/tommy/training-plan.md):

- **Alternating launcher:** Automatically recommends the next session (`Strength A` ↔ `Strength B`) based on your last finished session, while letting you choose either.
- **Guided superset queue:** Starts with a 4-minute warm-up checklist, steps through all 18 working sets in antagonist superset order (`A1/A2 × 3`, `B1/B2 × 3`, `C1/C2 × 3`), and finishes with a 2-minute cooldown and optional session note.
- **Zero-friction progression:** Remembers your last setup/progression chip per movement (bar height, band color, stance), shows your previous session sets, and flags when all 3 sets hit the top of the target range for double progression.
- **Visual-only rest timer:** Automatically counts down `45s` after #1 in a pair and `60s` after #2 without sound, vibration, or blocking early recording.
- **Super Saiyan transformation splash:** Completing a strength session triggers a full-screen animated Super Saiyan transformation splash (Goku for Strength A, Vegeta for Strength B) and unlocks Super Saiyan artwork in the **Strength** tab.

## Cardio (1 × 30 min/week, Health Connect)

Switch to the **Cardio** tab to track the 30-minute ProForm 765i treadmill Zone 2 sessions from [docs/athletes/tommy/training-plan.md](docs/athletes/tommy/training-plan.md):

- **Zero-typing Health Connect sync:** Connects on-device to Android Health Connect (such as Samsung Galaxy Watch5 via Samsung Health) to automatically import cardio sessions (≥ 5 min) with duration, average/max BPM, distance, and calories. Importing does not trigger a Super Saiyan transformation splash.
- **Optional treadmill details:** Tap **Add treadmill details** on any imported session to tag incline %, belt speed (`mph` or `km/h`), talk-test effort, or a short note without affecting future syncs.
- **Manual fallback:** Log a session manually whenever you train without your watch.

## Copy history for coaching review

Open **Copy history** and choose **Last 90 days** or **All history** to copy a compact workout log for coaching review. The export works offline and includes:

- A one-line header with routine version, export timestamp, time zone, and session/snack counts.
- `[strength]` — Completed strength sessions (oldest first) with active duration, settings, sets, per-side/second units, inline exercise notes, and session notes.
- `[cardio]` — Synced and manual cardio sessions with duration, source, BPM, distance, calories, treadmill/effort tags, and notes.

- `[notes]` — Standalone exercise notes (e.g., Snacks or retired movements) not already attached to a finished strength session.
- `[snacks]` — Saved snack completions and skips grouped one line per workout day (`4 AM` boundary) with local `HH:mm` timestamps.

Per-side amounts stay per side, undone entries are absent because they were removed from history, and history remains in the app after copying.

### Private workout sync

Open **Copy history → Workout sync** and enter the private HTTPS address and Tommy's upload token to enable automatic export of completed Strength workouts. The app queues a check when you finish a session and when you open the app. Android retries if the archive is unreachable.

The receiver writes one versioned JSON file per workout to the dedicated host's disk. The `pull-workouts` skill uses a separate read-only token to review new or revised records. The Hyperbolic Chamber release workflow builds the receiver and the host pulls the published image. See the [receiver definition](training-archive/compose.yaml) for its settings.

## Movement illustrations

The eight movements use four adult Saiyans, with two movements each:

| Character | Movements |
| --- | --- |
| Goku | Deep squat hold; bear plank hold |
| Vegeta | Kneeling lunge → hamstring rock-back; 90/90 hip switches |
| Gohan | Three-point bridge; scapular pull-ups |
| Trunks | Dead hang; band pull-aparts |

Characters in the **Snacks** tab always appear in base form. Completing a **Strength** session unlocks Super Saiyan artwork for the **Strength** tab. All figures have adult proportions.

## Launcher icon

The app uses a single Kami Tower inspired launcher icon. The package name and signing configuration retain their existing values so installed copies continue to update without losing saved history.

## Installable updates

Download the versioned APK, such as `Hyperbolic-Time-Chamber-v0.3.11.apk`, from the [latest release](https://github.com/tommysanterre/hyperbolic-chamber/releases/latest) for installs and updates; there is no need to open Actions or extract an artifact ZIP. Releases contain a signed APK built from the tagged commit. CI uses the same signing key and assigns an Android `versionCode` based on the workflow run number, so newer builds can update existing installations while keeping saved history. The workflow fails instead of publishing an unsigned update if signing is not configured.

On launch, the app checks the public GitHub Releases API and shows a dismissible prompt only when the latest published release has a newer version than the installed app. Tapping **Update** downloads the signed release APK directly inside the app (verifying its SHA-256 digest and HTTPS GitHub origin) and installs it through Android's `PackageInstaller`—requesting Android's one-time "Install unknown apps" permission the first time, with a browser fallback to the release page if needed. Once installed, the app reopens into the new version and cleans up the cached APK. If the check cannot reach GitHub, the app continues normally and tries again on the next launch.

### Publish a release

Every push to `main` that changes Android app or build files (commits touching only `docs/**`, `picotine/**`, or top-level `*.md` files are skipped), including a merged pull request, automatically publishes a release of the pushed commit. The Android workflow selects the next patch version after the highest stable `vMAJOR.MINOR.PATCH` tag (for example, `v0.3.13` becomes `v0.3.14`), runs unit tests, builds and verifies the signed APK, then pushes the tag and publishes the release. Failed tests or signing checks prevent tagging and publication. Release runs queue sequentially, with room for up to 100 pending runs, so nearby pushes do not compete for the same version.

No extra access token or release secret is needed: the workflow uses its built-in `GITHUB_TOKEN` with write permission only in the release job. A tag pushed with that token does not start another workflow; the same run publishes the APK it already verified. Retrying a run reuses any stable version tag already attached to that commit and replaces that release's APK.

To choose a particular version, you can still push a new, unused `v`-prefixed tag with your authenticated Git connection. After updating your local `main`, choose an unused version (replace `v0.4.0` below if it is already taken):

```sh
git switch main
git pull --ff-only origin main
git tag v0.4.0
git push origin v0.4.0
```

To release a specific commit, use `git tag v0.4.0 <commit-sha>` instead. The tagged commit must contain the release workflow. If the available connection cannot push tags, report that limitation and provide the tag-and-push commands. Manual version tags are optional; merging to `main` already starts an automatic release.

Pushing the tag automatically runs unit tests, builds and verifies the signed APK, and publishes a [GitHub Release](https://github.com/tommysanterre/hyperbolic-chamber/releases) with generated release notes and a versioned APK such as `Hyperbolic-Time-Chamber-v0.3.11.apk` under **Assets**. The Android version name comes from the tag without the leading `v` (for example, `0.3.11`). Actions does the build automatically; downloading happens directly from Releases.

Builds on `main`, pushed version tags, and manual workflow runs also provide the **hyperbolic-update** Actions artifact. Manual workflow runs publish only that artifact; pull requests run tests without publishing an APK or release. Confirm the workflow passed and the release contains its versioned APK before treating a release as complete.

### Signing setup

The signing key and passwords are stored locally in the ignored `signing/` directory. **Back up `signing/snackloop-release.jks` and `signing/keystore.properties` somewhere secure outside this repository.** Losing the key means future APKs cannot update existing installations. Do not commit either file.

To enable the GitHub Actions artifact, add these four repository secrets under **Settings → Secrets and variables → Actions**:

| Secret | Value |
| --- | --- |
| `SNACKLOOP_KEYSTORE_BASE64` | Base64 encoding of `signing/snackloop-release.jks` |
| `SNACKLOOP_STORE_PASSWORD` | `storePassword` from `signing/keystore.properties` |
| `SNACKLOOP_KEY_ALIAS` | `keyAlias` from `signing/keystore.properties` |
| `SNACKLOOP_KEY_PASSWORD` | `keyPassword` from `signing/keystore.properties` |

On Windows, copy the Base64 value to the clipboard with:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path signing/snackloop-release.jks))) | Set-Clipboard
```

Then run the **Android build** workflow on `main` and download `hyperbolic-update`. Extract the versioned APK from the artifact ZIP and install it. On an emulator or USB-connected device that already has a release signed with this key, `adb install -r Hyperbolic-Time-Chamber-v0.3.11.apk` updates it without clearing app data; use the actual downloaded filename for later versions. For local signed builds, run `gradle testDebugUnitTest assembleRelease` and use `app/build/outputs/apk/release/app-release.apk`. The local build uses the ignored signing files automatically. CI assigns a version code based on its run number.
