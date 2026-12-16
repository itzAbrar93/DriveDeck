# Changelog

## 1.1.0 — Sulley (شلبي)
DriveDeck becomes **Sulley**. *Made for the drive.* Developed by Abrar Kanai.

### Compatibility
- Same `applicationId` (`com.drivedeck.app`), same signing key: installs **over** DriveDeck 1.0.0, no uninstall.
- `versionName` 1.1.0. `versionCode` 110 for local builds and 1000 + run number for CI builds (1.0.0 was 1).
- Settings stay in the `drivedeck` SharedPreferences file and every v1 key keeps working. Sulley adds new keys and a `schema` marker.

### Branding
- Name Sulley / شلبي. Minimal "S" icon drawn from two arcs (adaptive and monochrome). Tagline and developer shown in About.
- Sulley palette: #080D17 background, #162032 cards, #56C7ED, #123F83, #9868CF, #E7EFF8. Space Grotesk for UI text, Doto (dot-matrix) for the large clock and the Cockpit speed.

### Themes (all support English LTR and Arabic RTL)
- **Signature**: music and shortcuts. **Minimal**: clock, music and Google. **Music**: full-screen player.
  **Cockpit**: big GPS speed gauge and a trip widget. **Midnight**: low-brightness night theme (default).
- Optional automatic switch to a chosen night theme at sunset, calculated from the car's position.
- Theme colours are now Compose-provided tokens (`Sulley.colors`) instead of the fixed `object C`.

### Sulley Studio (new screen)
- Live preview of the real dashboard, theme picker, accent swatches (default #E4A257), backgrounds (theme, glow, metallic, solid, photo).
- Show or hide each widget, swap widget positions, put the dock at the bottom, left or right, and pick favourite apps.
- Reset to defaults resets only Studio settings. Locked while the car is moving (> 8 km/h).

### Dashboard widgets
- `ClockWidget`, `WeatherWidget`, `MusicWidget`, `GoogleWidget`, `NavigationWidget`, `SpeedWidget`, `PrayerWidget`, `TripWidget`, `ConnectionStatusWidget`, `AppDock`.
- Google search bar with voice search (falls back to system voice command, then assistant, then browser).
- Bluetooth status (adapter on/off, connected phone name when the system reports it).
- Dock with Home, Maps, Phone, up to 6 favourites (long-press in the drawer to add), volume/brightness controls, Apps, Studio and Settings. A mini player appears in the dock away from the dashboard.
- Volume and brightness panel. Brightness is system-wide once "modify system settings" is allowed; otherwise it applies only while Sulley is open.

### Bluetooth and music
- Source choice: your chosen source, then a playing Bluetooth player, then any player that is playing, then the current one.
- Bluetooth player detection: AOSP and common head-unit packages, plus a setting to pick the head unit's own Bluetooth app.
- Media sessions are cleaned up when notification access is revoked, and the listener asks to be rebound after it disconnects.
- Buttons follow the player's advertised actions. Seeking (tap on the progress bar) only appears when the player supports it.
- Artwork fallback: embedded bitmap, then local art URI (decoded off the main thread, never downloaded), then the player's app icon.
- Placeholder titles such as `<unknown>` are dropped. Nothing is invented or guessed.
- **Bluetooth Diagnostics** screen: notification access, adapter state, and each session's app, state and supported controls. Track titles are not shown.
- Real audio visualizer (`Visualizer` on output mix 0, needs microphone permission). It hides itself when the head unit provides no data.

### Updates
- Optional in-app update check against GitHub Releases, showing installed and available versions. Asks before downloading; Android asks again before installing.
- CI: `main` builds fail if the signing key is missing, so no debug-signed production APK can be published. Pull requests run unit tests and produce a test APK artifact without publishing. Artifacts are named `Sulley-<version>-build<code>.apk`.

### Reliability and performance
- Clock ticks once a minute instead of every second, so the whole screen no longer recomposes every second.
- GPS is released when Sulley is not visible. Cached or stale fixes never show as current speed, and a missing speed shows as "--", not 0.
- The tone generator is released in `onDestroy`. Weather refreshes only while visible. Background photos are downsampled.
- Settings text fields, the app-drawer search and Studio are disabled while moving. Touch targets are at least 56 dp.

## 1.0.0 — DriveDeck
First release: dashboard with media controls, Google Maps shortcuts, GPS speed and alert, prayer times, weather, app drawer, English and Arabic.
