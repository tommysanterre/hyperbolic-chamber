# Hyperbolic Time Chamber

Hyperbolic Time Chamber is a tiny offline-first Android app for moving through a continuous rotation of movement snacks, guided 30-minute strength workouts, and watch-synced cardio sessions, named after the Hyperbolic Time Chamber in Dragon Ball Z.

## Snacks (Rotation)

1. Dead hang — 20–30 seconds
2. Deep squat hold — 20–30 seconds
3. Band pull-aparts — 10–15 reps
4. Three-point bridge — 3–5 reps per side
5. Scapular pull-ups — 3–5 reps
6. Kneeling lunge → hamstring rock-back — 5–6 reps per side
7. 90/90 hip switches — 6–8 reps
8. Bear plank hold — 10–15 seconds

Routine version 6 refines the daily snack loop for active, usable mobility (upgrading the static hip-flexor stretch into a kneeling lunge → hamstring rock-back flow and swapping plain squats for 90/90 hip switches) while keeping low-fatigue, owned-gear posture and joint hygiene paired with the 3 × 30-minute weekly strength and cardio program tracked in [docs/training-plan.md](docs/training-plan.md). See [docs/equipment-inventory.md](docs/equipment-inventory.md) and [docs/training-log.md](docs/training-log.md) for the personal-training inventory and session log.

Spread 1–2 snacks at a time across the day—primarily on non-workout days—and stop well short of failure. Complete the movement shown, record the amount, and Hyperbolic Time Chamber advances to the next movement. The queue persists across days with no daily completion requirement or limit.

A workout day runs from **4 AM to 4 AM in your local time**. The existing daily loop counter counts only after completing all eight exercises in order within that same workout day, returning the queue to the exercise where the loop started. For example, if your day starts at 90/90 hip switches, complete 90/90 hip switches and the following seven exercises to return to 90/90 hip switches and earn a loop. Partial progress toward this daily counter does not carry over at 4 AM; your position in the exercise queue does. Tap **0** to skip any movement, including timed holds. Skips are saved in history as **Skipped**, persist across restarts, and can be reversed with **Undo last**. A skip advances the queue but resets progress toward a completed loop; complete all eight exercises after it to earn the next loop.

`RoutineCatalog.VERSION` (currently 6) tracks the active daily snack routine in exported reports without wiping saved strength sessions, cardio sessions, exercise notes, or historical snack logs. Database versions 6, 7, and 8 add strength session tables (`MIGRATION_5_6`), per-exercise notes (`MIGRATION_6_7`), and cardio sessions (`MIGRATION_7_8`) via non-destructive Room migrations so existing history is preserved.

## Strength (2 × 30 min/week)

Switch to the **Strength** tab to run the owned-gear **Strength A** and **Strength B** sessions from [docs/training-plan.md](docs/training-plan.md):

- **Alternating launcher:** Automatically recommends the next session (`Strength A` ↔ `Strength B`) based on your last finished session, while letting you choose either.
- **Guided superset queue:** Starts with a 4-minute warm-up checklist, steps through all 18 working sets in antagonist superset order (`A1/A2 × 3`, `B1/B2 × 3`, `C1/C2 × 3`), and finishes with a 2-minute cooldown and optional session note.
- **Zero-friction progression:** Remembers your last setup/progression chip per movement (bar height, band color, stance), shows your previous session sets, and flags when all 3 sets hit the top of the target range for double progression.
- **Visual-only rest timer:** Automatically counts down `45s` after #1 in a pair and `60s` after #2 without sound, vibration, or blocking early recording.
- **Super Saiyan transformation splash:** Completing a strength session triggers a full-screen animated Super Saiyan transformation splash (Goku for Strength A, Vegeta for Strength B) and unlocks Super Saiyan artwork across the entire app.

## Cardio (1 × 30 min/week, Health Connect)

Switch to the **Cardio** tab to track the 30-minute ProForm 765i treadmill Zone 2 sessions from [docs/training-plan.md](docs/training-plan.md):

- **Zero-typing Health Connect sync:** Connects on-device to Android Health Connect (such as Samsung Galaxy Watch5 via Samsung Health) to automatically import cardio sessions (≥ 5 min) with duration, average/max BPM, distance, and calories. Importing does not trigger a Super Saiyan transformation splash.
- **Optional treadmill details:** Tap **Add treadmill details** on any imported session to tag incline %, belt speed (`mph` or `km/h`), talk-test effort, or a short note without affecting future syncs.
- **Manual fallback:** Log a session manually whenever you train without your watch.

## Copy history for a difficulty review

Tap **Copy history** in the top bar to copy a Markdown report directly to your clipboard so you can paste it into a chat. Copying works offline and includes completed strength sessions (with sets, setup/progression, duration, per-exercise and session notes, and double-progression readiness), synced and manual cardio sessions (duration, avg/max BPM, distance, calories, and optional treadmill details), saved exercise notes (from both Snacks and Strength, tagged with the exercise name and timestamp), the current snack routine, targets, available recording amounts and movement cues; a summary of the last 28 workout days; and the complete saved snack log with timestamps, amounts and skips. Recent averages exclude skips. Per-side amounts stay per side. Undone entries are absent because they were removed from history.

When sharing the report to adjust difficulty, also describe how hard each exercise felt, roughly how many more clean reps or seconds you could have done, any assistance or setup changes, and any discomfort. The app does not record those details, and reaching a target or recording limit alone does not establish readiness to progress. Workout dates use the export device's current time zone and the app's 4 AM boundary. History remains in the app after copying.

## Movement illustrations

The eight movements use four adult Saiyans, with two movements each:

| Character | Movements |
| --- | --- |
| Goku | Deep squat hold; bear plank hold |
| Vegeta | Kneeling lunge → hamstring rock-back; 90/90 hip switches |
| Gohan | Three-point bridge; scapular pull-ups |
| Trunks | Dead hang; band pull-aparts |

Every movement has base-form and Super Saiyan artwork. Completing one full loop within a single workout day unlocks Super Saiyan artwork for all eight movements. All figures have adult proportions.

## Launcher icon

The app uses a single Kami Tower inspired launcher icon. The package name and signing configuration retain their existing values so installed copies continue to update without losing saved history.

## Installable updates

Download the versioned APK, such as `Hyperbolic-Time-Chamber-v0.3.11.apk`, from the [latest release](https://github.com/tommysanterre/hyperbolic-chamber/releases/latest) for installs and updates; there is no need to open Actions or extract an artifact ZIP. Releases contain a signed APK built from the tagged commit. CI uses the same signing key and assigns an Android `versionCode` based on the workflow run number, so newer builds can update existing installations while keeping saved history. The workflow fails instead of publishing an unsigned update if signing is not configured.

On launch, the app checks the public GitHub Releases API and shows a dismissible prompt only when the latest published release has a newer version than the installed app. Tapping **Update** downloads the signed release APK directly inside the app (verifying its SHA-256 digest and HTTPS GitHub origin) and installs it through Android's `PackageInstaller`—requesting Android's one-time "Install unknown apps" permission the first time, with a browser fallback to the release page if needed. Once installed, the app reopens into the new version and cleans up the cached APK. If the check cannot reach GitHub, the app continues normally and tries again on the next launch.

### Publish a release

Every push to `main` that changes app or build files (commits touching only `docs/**` or top-level `*.md` files are skipped), including a merged pull request, automatically publishes a release of the pushed commit. The Android workflow selects the next patch version after the highest stable `vMAJOR.MINOR.PATCH` tag (for example, `v0.3.13` becomes `v0.3.14`), runs unit tests, builds and verifies the signed APK, then pushes the tag and publishes the release. Failed tests or signing checks prevent tagging and publication. Release runs queue sequentially, with room for up to 100 pending runs, so nearby pushes do not compete for the same version.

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
