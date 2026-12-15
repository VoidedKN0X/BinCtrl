# BinCtrl

Waste collection calendar for Belgium (Recycle! data of Fost Plus) with reminders, in the VKNXWorks Ctrl series. The Android port of BinCtrl-Linux (Rust/GTK, `~/BinCtrl-Linux` on the dev PC): same features, strings, API requests and backup file format where Android allows. Kotlin, Jetpack Compose, Material 3, manual DI (`AppContainer`), DataStore for settings, sealed JSON files for addresses and calendars. Template: DocCtrl.

## Layout

- `data/` is pure Kotlin where it can be, tested on the JVM:
  - `model/Model.kt`: port of `model.rs` (Names, Fraction, Collection with moves and cancellations, GuideNode tree, Point with opening hours and exception days, Organisation, AddressData) with forgiving JSON readers (`model/Json.kt`); `model/Parks.kt`: open now / opens next.
  - `api/RecycleApi.kt`: port of `api.rs` on `HttpURLConnection` (no OkHttp): HTTPS only, `x-consumer: recycleapp.be`, answers capped (16 MiB, images 2 MiB), at most 20 pages; `testBase` (127.0.0.1 only) for the unit tests.
  - `guide/Guide.kt` (HTML rules to text, entity decoding, accent folding, search), `remind/Remind.kt` (windows, compose, keys), `Ics.kt` (RFC 5545 export, stable UIDs), `Times.kt`.
  - `addresses/` (Address in Linux's snake_case JSON, list operations, `AddressStore`), `CalendarStore.kt` (port of `store.rs`: per-address cache, refresh after 12 h / guide 7 d / parks 1 d), `SealedJson.kt` (one sealed file), `Assets.kt` (logos and pictures, cache folder).
  - `settings/`: `AppSettings` (Linux prefs plus Android privacy switches), `SettingsBackup` (Linux's `{"app":"BinCtrl","format":1,...}` both ways; privacy only stricter).
- `remind/Reminders.kt`: inexact `setAndAllowWhileIdle` alarms at the two times, `RemindReceiver` (goAsync, refresh within 25 s, notify), `RescheduleReceiver` (boot, update, clock and time zone changes). The schedule follows settings and addresses reactively in `AppContainer`.
- `ui/`: tabs Upcoming, Calendar, Sorting, Parks (`ui/upcoming`, `ui/calendar`, `ui/guide`, `ui/parks`) with the shared `AddressHeader` (`ui/common/Common.kt`); `ui/addresses` (list and the three add steps); `ui/settings` (You, Settings, Backup). Launch targets (reminders, shortcuts) go through `OpenRequests`.

## Hard rules

- Network: only `api.fostplus.be` and `assets.recycleapp.be`, HTTPS only (network security config). Send Recycle! nothing but postcode, street and house number.
- **Google-free**, telemetry-free, no WebView, no exact-alarm permission. arm64-v8a only (`-Pctrl.emulatorAbi=x86_64` exists for local emulator tests only).
- Every user-facing string in `strings.xml` in en/nl/fr/de. New strings: add them to `~/ctrl-android-tools/binctrl-strings.py` and run `android-strings.py` (it takes translations from BinCtrl-Linux's `data/i18n`). Plurals (`kinds`, `weeks`, `addresses_count`) are kept by hand in each strings.xml.
- Settings open only from the profile picture. The backup format stays compatible with BinCtrl-Linux (`data/backup.rs`).

## Tests

`./gradlew testDebugUnitTest`: JUnit 4 tests for `data/` (ports of the Linux unit tests, backups from Linux, the API against a local `HttpServer` with Recycle! answers recorded by BinCtrl-Linux in `app/src/test/resources/fixtures`, and the hostile-answer fuzz test). CI runs them in the build job.

## Build, signing, releasing, changelog

Exactly as DocCtrl: AGP 9.5.1, Gradle 9.9.2, Kotlin 2.4.21, Compose BOM 2026.09.00, compileSdk 37, minSdk 35, targetSdk 36; dependency verification in `gradle/verification-metadata.xml`; `build.yml` with an unsigned build job and a separate sign job checking `EXPECTED_CERT_SHA256` (must match README.md and SECURITY.md); a release only when `versionName` is bumped, with a CHANGELOG section for it.
