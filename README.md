# Shalaby · شلبي

*Made for the drive.* A launcher for Android car head units, designed around Bluetooth music and quick access to Google.
Developed by Abrar Kanai.

واجهة رئيسية لشاشات السيارات بنظام أندرويد، مصممة حول موسيقى البلوتوث والوصول السريع لـ Google.

Formerly DriveDeck: same app ID and signing key, so it installs as an update. See [CHANGELOG](CHANGELOG.md),
[architecture](docs/ARCHITECTURE.md) and [known limitations](docs/COMPATIBILITY.md).

## Features / المزايا
- Now playing from Bluetooth / Spotify / any player, with controls — التحكم بالصوت من البلوتوث وأي مشغل
- Google Maps shortcuts: search, Home, Work, fuel, food, Waze — اختصارات خرائط قوقل
- GPS speedometer with speed-limit beep — عداد سرعة مع تنبيه
- Prayer times (Umm al-Qura) + Hijri date — أوقات الصلاة والتاريخ الهجري
- Weather (open-meteo, no key) — الطقس
- App drawer with search — قائمة التطبيقات
- English / العربية (full RTL)

## Themes / الثيمات
Signature · Minimal · Music · Cockpit · Midnight, customised in **Shalaby Studio** (screenshots in `screenshots/`).

## Install / التثبيت
1. Copy `Shalaby-x.y.z.apk` to a USB stick, open it on the head unit and install
   (allow "unknown sources" if asked).
2. Open Shalaby → Settings:
   - **Media access** → enable Shalaby (needed to show the song).
   - **Location** → allow.
   - **Set as default home screen** → choose Shalaby.
3. Settings → Saved places: enter home and work addresses.

## Build
`./gradlew assembleRelease` (JDK 17+, Android SDK 35).
Screenshot tests: `./gradlew recordRoborazziDebug` → `screenshots/`.

## Signing / التوقيع
GitHub Actions builds a signed APK when the encrypted key `signing/drivedeck.jks.enc`
is in the repo and the secret `DRIVEDECK_KEYSTORE_PASSWORD` is set
(Settings → Secrets and variables → Actions). Signed builds are published under **Releases**.
