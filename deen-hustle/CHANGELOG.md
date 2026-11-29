# Changelog

All notable changes to Deen Hustle (Android). FR-xx numbers refer to the BRD.

## [Unreleased]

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
