# Tally

Single-user, GBP-based Android personal expense tracker. Manual entry + opt-in SMS ingestion + 22:00 daily reminder + deterministic insights. Local-first, biometric-locked, no telemetry, observational voice.

> **Status:** core complete (`v0.5.0`). Manual capture (with editable date, edit/delete/duplicate), deterministic auto-categorisation, monthly limits, an interactive Insights dashboard, recurring payments typed by hand (see [ADR-0015](docs/DECISIONS/0015-recurring-payments.md)), and the 22:00 reminder all ship and run on-device. Export, import and an encrypted automatic backup are in Settings (see [ADR-0012](docs/DECISIONS/0012-export-and-import.md) and [ADR-0016](docs/DECISIONS/0016-automatic-backup.md)). SMS import, CSV import, and biometric lock are deferred (see [ADR-0008](docs/DECISIONS/0008-ship-core-defer-rest.md)). See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for the shape and [`docs/DECISIONS/`](docs/DECISIONS/) for ADRs.

## Quick start (local dev)

You need:

- **JDK 17** (Temurin preferred). Verify with `java -version`.
- **Android Studio** (Ladybug or newer) — bundles the Android SDK and a JDK 17.
- A device or emulator on Android 8.0+ (API 26+).

```bash
git clone https://github.com/Jenil1320/Tally.git
cd Tally

# One-time: bootstrap the Gradle wrapper if missing.
# (Android Studio's Sync will also do this.)
gradle wrapper --gradle-version 8.10.2 --distribution-type bin

# Build a debug APK.
./gradlew :app:assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. Drag-drop to your device or use Android Studio's Run.

## Project layout

```
tally/
├── app/                         # the only application module in v1.0
│   └── src/main/kotlin/com/tally/
│       ├── core/                # money (Pence), time, id, crypto primitives
│       ├── data/                # Room, repositories, SMS parser, importer
│       ├── domain/              # pure-Kotlin model + use cases
│       ├── ui/                  # theme, components (T-prefixed), screens
│       └── work/                # WorkManager workers (22:00 reminder etc.)
├── build-logic/                 # Gradle convention plugins (tally.android.*)
├── docs/                        # ARCHITECTURE, PRIVACY, DECISIONS/
├── licences/                    # the licences of the bundled font and icons
└── gradle/libs.versions.toml    # all pinned versions
```

## The constitution

Read [`docs/PRIVACY.md`](docs/PRIVACY.md) and §2 of the PM Handoff before contributing.

- Light and dark themes (ADR-0013). GBP is the only home currency; a captured foreign payment also keeps its own amount (ADR-0011). Integer pence (no `Float`).
- No analytics SDKs. CI fails the build if one appears.
- No chart libraries. Charts hand-rolled in Compose Canvas.
- SMS body never leaves the device. `smsRaw` is encrypted at rest and excluded from any future cloud-sync payload.
- 44 dp minimum hit target.
- Biometric prompt on cold start.
- Observational voice. No emoji rewards, no exclamation marks, no streak gamification.

## Milestones

| Tag | Scope | Status |
|---|---|---|
| `v0.1-m1` | Foundation: skeleton, theme, atoms, nav, Room v1, seed transaction. | ✅ done |
| `v0.2-m2` | Capture: Add sheet, keypad, 22:00 reminder. (Splits dropped — see ADR-0006.) | ✅ done |
| `v0.3-m3` | Insights: categories, trend, rhythm, forecast. | ✅ done |
| `v0.4.0` | Auto-categoriser (merchant→category, learns from corrections). | ✅ done |
| `v0.4.1` | Edit / delete / duplicate transactions. | ✅ done |
| `v0.5.0` | Rent + Subscriptions categories, editable transaction dates, interactive Insights category filter. | ✅ done |
| `m4/pr2` | Auto-capture spending from Google Pay notifications (opt-in, best-effort). | ✅ done (ADR-0009) |
| `m4/pr3` | Capture payments in every currency, with a GBP amount. | ✅ done (ADR-0011) |
| `m4/pr4` | New design: four tabs, light and dark themes, a corrected month-end estimate. | ✅ done (ADR-0013) |
| `v0.4-m4` | SMS & CSV import. | ⏸ deferred (ADR-0008) |
| `v0.5-m5` | Polish: outliers, monthly report, biometric, export. | ⏸ deferred (ADR-0008), except export (ADR-0012) |
| `v0.6-m6` | Hardening: cold-start budget, internal Play track. | ⏸ deferred (ADR-0008) |

## Licence

Source: TBD. Bundled [Figtree](https://github.com/erikdkennedy/figtree) font: SIL Open Font Licence 1.1. Icons from [Lucide](https://lucide.dev): ISC licence. Both texts are in [`licences/`](licences/).
