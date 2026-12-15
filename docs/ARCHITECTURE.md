# Architecture (baseline: DriveDeck v1.0.0, commit 2f6930d)

Snapshot of the app **before** the Sulley redesign, so changes can be reviewed against it.

## Overview
Single-activity Android launcher written in Kotlin + Jetpack Compose (Material 3).
No DI framework, no ViewModels: small singleton repositories expose `StateFlow`s or
Compose `mutableStateOf`, and composables collect them directly.

| | |
|---|---|
| applicationId / namespace | `com.drivedeck.app` (**must not change**: update compatibility) |
| minSdk / target / compile | 26 / 35 / 35 |
| Build | Gradle 8.14.3, AGP 8.11.1, Kotlin 2.1.21, Compose BOM 2025.06.01 |
| Signing | `signingConfigs.release` reads `DRIVEDECK_KEYSTORE*` env vars; falls back to debug key |
| CI | `.github/workflows/build.yml`: push to `main` → decrypt `signing/drivedeck.jks.enc` with secret `DRIVEDECK_KEYSTORE_PASSWORD` → `assembleRelease` → GitHub Release |

## Entry points (`AndroidManifest.xml`)
- `MainActivity` – `MAIN/LAUNCHER` **and** `MAIN/HOME` (can be the head unit's home screen), `singleTask`, landscape.
- `data.MediaListenerService` – empty `NotificationListenerService`; exists only so the user can grant
  notification access, which Android requires for `MediaSessionManager.getActiveSessions()`.
- `DriveDeckApp` (Application) – initialises `AppSettings` and `MediaRepo`.
- `AppLocalesMetadataHolderService` – persists the in-app language on Android < 13.

## Data layer (`data/`)
| File | Responsibility | Platform API |
|---|---|---|
| `AppSettings` | Persisted prefs (addresses, 24h, speed alert, last location) as Compose state | SharedPreferences |
| `MediaRepo` | Picks the active media session (prefers *playing*), exposes `NowPlaying`; transport controls; falls back to media key events when there is no session | `MediaSessionManager`, `MediaController`, `AudioManager.dispatchMediaKeyEvent` |
| `LocationRepo` | GPS speed (km/h, `null` when no fix for 5 s) + last location | `LocationManager` (GPS 1 s, network 60 s) |
| `PrayerTimes` | Umm al-Qura prayer times (pure Kotlin, unit-tested) | `java.time`, `HijrahDate` |
| `WeatherRepo` | Current weather, 30 min cache | open-meteo.com (no key) |
| `AppsRepo` | Launchable apps + icons for the drawer | `PackageManager` |
| `Launchers` | Intents: Google Maps (open / navigate / nearby search), Waze, Bluetooth settings, dialer, notification-access & home settings | Intents |

## UI layer (`ui/`, `MainActivity`)
- `MainActivity.Root`: side **Dock** (Home, Maps, Phone, Bluetooth, Apps, Settings) + `AnimatedContent` switching `Screen.HOME / APPS / SETTINGS`. A 1 s ticker drives the clock. Speed-limit beeps (`ToneGenerator`) and weather refresh run in `lifecycleScope`.
- `HomeScreen`: TopBar (clock, Gregorian + Hijri date, weather, BT button) · MediaCard · NavCard · SpeedCard · PrayerCard (dialog with all times).
- `AppsScreen`: searchable grid. `SettingsScreen`: language, 24h, addresses, speed alert, permissions, about.
- `Theme.kt`: a single hard-coded dark palette in `object C`. `Components.kt`: `DeckCard`, `RoundButton`, `Chip`, `pressable` (spring press-scale).
- Strings: `values/` (en) + `values-ar/` (ar, full RTL; media controls forced LTR).

## Tests
- `PrayerTimesTest` – Riyadh reference times.
- `ScreenshotTest` – Robolectric + Roborazzi renders of Home/Settings (`./gradlew recordRoborazziDebug`).

## Known limitations at baseline
- Bluetooth: only a button to Bluetooth settings; no connection status.
- No volume/brightness, no Google search/voice, dock not customizable, one fixed theme.
- Clock ticker recomposes the whole screen every second.

---

# Architecture after Sulley 1.1.0

```
MainActivity ── permissions, lifecycle (GPS / visualizer / tone), minute ticker, day-night, routing
  └─ SulleyTheme (Sulley.colors tokens via CompositionLocal)
      └─ LauncherFrame ── AppBackground · Dashboard(theme) | Screen · AppDock (bottom/left/right)
          ├─ Dashboards.kt  Signature · Minimal · Midnight · Music · Cockpit
          │    └─ ui/widgets  Clock · Weather · ConnectionStatus · Google · Navigation · Music · Speed · Prayer · Trip · AppDock
          ├─ StudioScreen (LivePreview renders the real LauncherFrame scaled down)
          ├─ SettingsScreen · DiagnosticsScreen · AppsScreen
          └─ QuickControls (volume / brightness overlay)
```

| Layer | New / changed |
|---|---|
| Theme | `Theme.kt`: `SulleyColors` tokens, `SulleyPalettes`, `ThemeState` (sunset switch), `LocalSulleyColors`. `object C` removed. |
| Settings | `AppSettings`: same file/keys + Studio keys, `schema` = 2, `resetStudio()`, `init(SharedPreferences)` for tests. |
| Media | `MediaPolicy` (pure, tested): source choice, Bluetooth detection, text cleanup, `MediaCaps`. `MediaRepo`: teardown on revocation, art-URI fallback, `sessions` for diagnostics, `seekTo` only if supported. `MediaListenerService.requestRebind`. |
| Platform | `BluetoothRepo` (adapter + ACL broadcasts), `SystemControls` (volume, brightness), `VisualizerRepo` (real FFT or nothing), `DayNight`, `UpdateRepo` (GitHub Releases + FileProvider install). |
| Location | Freshness check on fixes, `stop()` from `onStop`, `Trip` accumulation from accurate fixes only. |
| Build | `versionName` 1.1.0, `REQUIRE_RELEASE_SIGNING` guard, `archivesName` Sulley. CI: tests and a test APK on PRs, signed release on `main`. |
