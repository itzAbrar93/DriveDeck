# Changelog

## 1.4.0 — Sunlight
- New **Shalaby Sunlight** theme for driving in direct sun: white cards on warm paper, near-black text and a deep amber accent. Body text keeps at least 7:1 contrast and the accent at least 5:1 (checked by a unit test).
- While Sunlight is on screen, the window runs at full brightness; switching to another theme hands brightness back to the system.
- Choose it in Shalaby Studio as the day theme; with automatic day/night on, Midnight still takes over at sunset.
- Sunlight keeps its own amber accent: light accent choices would disappear on white.
- The weather card's condition line now follows the theme instead of a fixed brown.

## 1.3.1 — Shalaby
- The English name is now **Shalaby** (Arabic stays شلبي): app name, `shalaby` wordmark, Shalaby Studio and theme names, and release file names (`Shalaby-x.y.z-buildN.apk`).
- Package `com.drivedeck.app`, signing key and saved settings are unchanged, so it installs over Sulley.

## 1.3.0 — Desert Night
The Home and Apps screens rebuilt to match the owner's two-screen design, replacing the 1.2.0 look.

### Look
- **Lighter palette (owner feedback):** day background #1F1B17, cards #2B2620, borders #3D362E; Midnight raised to the original day values with brighter text and accents.
- **Palette:** background #15120F, cards #1F1B17, borders #2E2822, text #EFE6D6 / #A89B87; saffron #F2A93B primary with brick #E0643C and olive #8FA98A. Midnight is the dimmed night version of the same palette.
- **Fonts:** Manrope for text, Big Shoulders Display for numbers (both SIL OFL). Space Grotesk and Doto removed.
- **No gradients:** every card and button is a flat fill; the background is flat or the user's own image.
- **Layout:** sized on a 1280×720 design grid and scaled for 1024×600 and smaller screens.

### Home
- Top bar: `sulley` wordmark, search pill (Google search, mic for voice search), Bluetooth and network status, live time (tap for volume and brightness).
- Clock card with real date and Hijri date; cream weather card with the real city name from the GPS position.
- Now Playing card: source header with menu, artwork (decorative sunset tile when the player sends none), title, artist, album, seekable progress, and controls. Play/pause, previous and next follow what the player supports. Shuffle and repeat appear active only when the player itself offers them as custom actions.
- Next prayer card (real times and countdown, tap for the whole day) and GPS speed card (Parked / Driving, brick above the speed limit, "--" without a fix).

### Apps
- New Apps page with a working category filter: All, Driving, Media, Calls, Daily. Categories come from Android's app category, then the package name.
- Built-in tiles for Prayer times, Weather and Fuel stations, with live subtitles.
- The search pill filters apps on this page. Long-press an app to pin it to the dock.

### Navigation
- The bottom bar switches between Home and Apps; Maps opens Google Maps (long-press for Home, Work and Fuel shortcuts); Music, Phone and Settings open their screens.

## 1.2.0 — New dashboard
A new main dashboard, closer to CarPlay: glass cards, labelled dock, and the music card in the centre.

### Dashboard (Signature and Midnight)
- **Top bar:** `sulley.` wordmark (`شلبي.` in Arabic), Google search pill with voice search, Bluetooth and network status, quick volume and brightness controls, and the time.
- **Clock card:** large clock, short date, Hijri date, and the current weather. Weather only appears once it has really been fetched.
- **Music card:** cyan-to-purple glowing edge; source header with a ⋮ menu to choose the music source; artwork, title, artist and progress with a seek thumb.
  - Without artwork, the tile shows the live spectrum when the visualizer runs, otherwise a plain glyph.
  - Shuffle and repeat are not shown: Android's MediaController offers no way to control them.
- **Prayer and speed tiles:** next prayer with its time and countdown (tap for the whole day); GPS speed, red above the alert limit, "--" without a fix.
- **Dock:** labelled tiles Home, Apps, Maps, Music, Phone, your favourites, then Settings.
  - Long-press Maps for the Home, Work, Fuel and Waze/Food shortcuts.
  - Long-press Settings for Sulley Studio.
- **Background and tagline:** soft light trails in the background, and "Made for the drive." under the dock.
- **Compact sizing:** short screens (1280×720 units) get compact sizing; with a side dock the edge cards get more width.
- **Midnight:** now the dimmed night twin of Signature: same layout, low-brightness colours.

### Defaults
- **Theme and accent:** new installs, and anyone who never changed them in Studio, get Signature by day, Midnight after sunset, and the theme's own accent colour. Choices already saved in Studio are kept.
- **Card order:** prayer now sits above speed by default ("Speed before prayer" in Studio flips it).

### Other
- `ACCESS_NETWORK_STATE` permission for the Wi-Fi/mobile-data icon (a normal permission: nothing to grant).
- Darker Signature palette: deeper navy background and cards, softer glow and background trails.
- Screenshots added: favourites in the dock, no artwork, nothing playing.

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
