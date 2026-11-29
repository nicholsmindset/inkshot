# Changelog

All notable changes to Deen Hustle (Android). FR-xx numbers refer to the BRD.

## [Unreleased]

### Prompt 1 — MUIS data layer (FR-01)
- `tools/muis_fetch.py` (Python stdlib): finds every "Muslim Prayer Timetable <year>" in data.gov.sg collection 2312, downloads it, converts to `data/src/main/assets/muis/<year>.json`, and writes `manifest.json` (dataset id, last-updated date, row count). Validates 365/366 rows, one per date, HH:MM 24-hour, Subuh < … < Isyak. `--check` validates bundled files offline (runs in CI).
- Bundled `2026.json` (365 rows, dataset `d_d441e7242e78efc566024dd5b0d9829c`, MUIS last updated 2026-04-02). No 2027 dataset published yet (checked 2026-11-29).
- `:core`: `PrayerDay` (six `LocalDateTime`s in Asia/Singapore, `source = MUIS | CALCULATED`, `instantOf(prayer)`) and `MuisTimetable` parser — rejects malformed rows, bad/duplicate dates, non-24-hour or out-of-order times, and (with `expectedYear`) incomplete years.
- `:data`: `PrayerTimesRepository` — `getDay`, `getRange`, `missingDates`, `datasetInfo`, `bundledYears`. Dates outside bundled years return null until the calculated fallback lands (Prompt 2).
- Tests: parsing, missing-date handling, year-end ranges, and the 29 Nov 2026 row = 05:30 / 06:52 / 12:55 / 16:18 / 18:55 / 20:09 (checked in `:core` against the file and in `:data` through Android assets).

### Prompt 0 — Project setup
- New Android project, applicationId / base package `com.deenhustle.app`.
- Modules: `:core` (pure Kotlin/JVM, JUnit 5), `:data` (Room, DataStore, Hilt), `:alarms` (WorkManager, Hilt), `:app` (Compose + Material 3, Hilt, Glance).
- Gradle 9.9.3 wrapper, AGP 9.5.3 (built-in Kotlin), Kotlin 2.4.21, KSP 2.3.14, Hilt 2.60.1, Compose BOM 2026.11.01, version catalog in `gradle/libs.versions.toml`.
- minSdk 26, targetSdk 37; compileSdk 37.2 (required by Compose 1.13).
- Tests: JUnit 5 (Jupiter) in `:core`; Robolectric + JUnit 4 runner for Android modules (Robolectric needs the JUnit 4 runner); Compose UI test for the placeholder screen (Robolectric + instrumented).
- Placeholder "Deen Hustle" Compose screen with deep-emerald theme, light + dark.
- CI: `.github/workflows/deen-hustle-ci.yml` runs unit tests + lint on pushes touching `deen-hustle/**`.
- `.gitignore` excludes keystores, `local.properties`, `.env*`.
- Backup and device-transfer disabled (`allowBackup=false` + data-extraction rules excluding all domains) — on-device data stays on the device.
- Google's Maven Central mirror added for `org.robolectric` only (Maven Central rate-limits its 165 MB native runtime jar).
- Smoke tests in `:data` (DataStore) and `:alarms` (AlarmManager) so every module's test task runs.
