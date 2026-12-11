# Hyperbolic Time Chamber & Le Jardin de Picotine

| Athlete | App | Training |
| --- | --- | --- |
| Tommy | [Hyperbolic Time Chamber](https://github.com/tommysanterre/hyperbolic-chamber/releases/latest), Android (`app/`, English) | [Plan](docs/athletes/tommy/training-plan.md) · [Log](docs/athletes/tommy/training-log.md) |
| Stéphanie | [Le Jardin de Picotine](https://tommysanterre.github.io/hyperbolic-chamber/stephanie/), iPhone PWA (`picotine/`, Québec French) | [Plan](docs/athletes/stephanie/training-plan.md) · [Log](docs/athletes/stephanie/training-log.md) |

Both apps keep training data on the device and work offline after installation. See the [shared equipment inventory](docs/equipment-inventory.md) for owned gear and setup preferences.

## Hyperbolic Time Chamber

- **Snacks** advances through the movement queue whenever you record an amount or tap **0** to skip. The queue carries over across days. The daily count uses a 4 a.m. local boundary and excludes skips. Use **Undo last** to reverse a log or skip.
- **Strength** suggests the next Strength A or B session and guides you through warm-up, three superset pairs, and cooldown. It remembers your settings and shows previous sets. The visual rest timer supports picture-in-picture. Finishing a session plays a transformation and unlocks Super Saiyan art in Strength.
- **Cardio** imports supported activities of at least five minutes after you tap **Connect Health Connect** and grant access. Enable Health Connect sharing in Samsung Health to import workouts synced from the watch. Heart rate, distance, and calories are included when available. You can log a session manually or add treadmill details to an imported session.
- **Movement guides** include pose illustrations and **Watch on YouTube** links. The videos open externally and require a connection.

### Install and update

Download `Hyperbolic-Time-Chamber-v<version>.apk` from the [latest GitHub Release](https://github.com/tommysanterre/hyperbolic-chamber/releases/latest). The app checks for newer releases on launch. **Update** downloads the APK from GitHub over HTTPS and verifies the SHA-256 digest when GitHub provides one. Android may ask you to allow installs from the app. You can open the release page if direct installation is unavailable.

### Private workout sync

Open **Workout sync** in the top bar and enter the private HTTPS origin and Tommy's upload token. The app queues sync on launch and as workout data changes, including notes. The dialog shows sync status, and temporary connection or server failures are retried.

The [receiver](training-archive/receiver.mjs) stores the current revision of each workout in a JSON file on the archive host. [pull-workouts](.agents/skills/pull-workouts/SKILL.md) uses a separate read-only token to reconcile records with the training log. The [receiver workflow](.github/workflows/training-archive.yml) tests and publishes its container independently of the Android APK. The host's [Compose configuration](training-archive/compose.yaml) uses an image pinned by digest.

### Local Android checks

With Java 17 and the Android SDK configured, run the Gradle wrapper from the repository root.

```powershell
.\gradlew.bat testDebugUnitTest
```

On macOS or Linux, use `sh ./gradlew testDebugUnitTest`. To build a signed APK locally, configure the signing properties below and add `assembleRelease` to the command. The APK is written to `app/build/outputs/apk/release/app-release.apk`.

### Publish a release

Publish through the [Android workflow](.github/workflows/android.yml). Eligible pushes to `main` and pushes of `v*` tags can publish releases. See `paths-ignore` for branch pushes that skip the workflow, including changes limited to top-level Markdown, `docs/`, `picotine/`, or the receiver and archive reader. Pull requests run tests. Manual runs produce the `hyperbolic-update` Actions artifact.

On `main`, the workflow reuses a stable version tag already on the pushed commit or increments the patch of the highest stable tag. It runs tests, builds and verifies the signed APK, then tags the commit and publishes the APK using the workflow's built-in GitHub token. Releases queue so each run sees the previous tag. If a run fails after tagging, retry it to publish or replace the asset for that version.

To select a specific version, push an unused stable tag on the release commit with authenticated Git. The following commands tag the latest `main` as `v0.4.0`.

```sh
git switch main
git pull --ff-only origin main
git tag v0.4.0
git push origin v0.4.0
```

The tagged commit must contain the release workflow. If Git access cannot push tags, provide the tag and push commands for the intended commit. Before reporting a release complete, verify the workflow passed and the GitHub Release contains its signed, versioned APK.

#### Signing setup

Use the existing signing key so Android can update installations in place. Keep `signing/snackloop-release.jks` and `signing/keystore.properties` in the ignored `signing/` directory and back them up outside the repository. For local builds, the properties file supplies `storeFile` (relative paths resolve from `app/`), `storePassword`, `keyAlias`, and `keyPassword`.

Configure these repository secrets under **Settings → Secrets and variables → Actions**.

| Secret | Value |
| --- | --- |
| `SNACKLOOP_KEYSTORE_BASE64` | Base64 encoding of `signing/snackloop-release.jks` |
| `SNACKLOOP_STORE_PASSWORD` | `storePassword` |
| `SNACKLOOP_KEY_ALIAS` | `keyAlias` |
| `SNACKLOOP_KEY_PASSWORD` | `keyPassword` |

On Windows, use this command to copy the Base64 value to the clipboard.

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path signing/snackloop-release.jks))) | Set-Clipboard
```

To verify signing, run **Android build** manually on `main` and download the `hyperbolic-update` artifact. CI sets Android's `versionCode` from the workflow run number so newer builds can update installed copies.

## Le Jardin de Picotine

Dans Safari sur l’iPhone, ouvre [Le Jardin de Picotine](https://tommysanterre.github.io/hyperbolic-chamber/stephanie/), puis choisis **Partager → Sur l’écran d’accueil**. Le service worker met l’app et ses illustrations en cache pour les prochaines visites hors ligne. Le journal et les notes sont conservés dans IndexedDB sur l’appareil.

Enregistre une quantité pour passer au prochain mouvement ou touche **0 · Passer**. La journée d’entraînement commence à 4 h, heure locale. La routine reprend là où tu l’as laissée. **Annuler** permet de revenir sur la dernière saisie. **Exporter** copie l’historique pour le partager.

Run both checks from the repository root with Node.js.

```sh
node --test picotine/test/logic.test.mjs
node picotine/test/verify-sw.mjs
```

The [Pages workflow](.github/workflows/picotine-pages.yml) runs these checks on changes to `picotine/` or the workflow itself in pull requests to `main` and on pushes to `main`. It deploys to `/stephanie/` after a passing push or manual run. Set the Pages source to **GitHub Actions** in the repository's **Settings → Pages**.
