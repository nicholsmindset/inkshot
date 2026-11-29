# Deen Hustle — Android (CLAUDE.md)

## What this is
Deen Hustle is a privacy-first prayer companion for working Muslims in Singapore. Promise: official MUIS times, adhan that always fires, prayer built into the workday. No ads, no account. Full requirements: see BRD (Claude Docs) — FR-01..FR-14 referenced in commits and PRs.

## Non-negotiables
1. ACCURACY: MUIS data.gov.sg table is the source of truth for Singapore — whenever it has the date, the app shows MUIS times, never calculated ones. `adhan-kotlin` is fallback only, labelled "Calculated", with a precaution margin (`PrayerTimesCalculator.PRECAUTION`, TODO(asatizah-review)). The CI gate `MuisSafetyTest` must pass on every MUIS row we hold (2024–2026): calculated start times are NEVER earlier than MUIS (and Syuruk never later), within the stated late limits. `MuisParityTest` (exact raw-model parity, 58/365 as of 2026-11-29) is a tracked report run by `./gradlew :core:muisParityReport`, not a gate — owner decision 2026-11-29, because the raw model differs from MUIS by a seasonal ±1 min that no configuration removes. Never "fix" either test by loosening it (no tolerances, skipped dates or widened bounds); fix the calculator instead.
2. RELIABILITY: every adhan is scheduled with `AlarmManager.setAlarmClock()`. Reschedule on BOOT_COMPLETED, LOCKED_BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED, MY_PACKAGE_REPLACED, and from a WorkManager job every 6 h. Keep a rolling 7-day schedule.
3. PRIVACY: no ads SDK, no Firebase Analytics, no tracking SDKs, no INTERNET-dependent core feature. Location, Wi-Fi SSIDs and tracker data never leave the device. Ask before adding ANY dependency that makes network calls. The app has no INTERNET permission; Play Billing's is removed in the manifest (owner decision 2026-11-29) and `NoInternetTest` guards it.
4. ISLAMIC CONTENT: never invent hadith, du'a, rulings or references. Content lives in `content/` JSON with a `source` field; leave TODO(asatizah-review) where unsure.
5. ACCESSIBILITY: every interactive element has a contentDescription / semantics label; support 200% font scale.

## Identity
applicationId / base package: `com.deenhustle.app` (final — never change). Publisher: ONN Group LLP.

## Stack
Kotlin 2.x, Jetpack Compose + Material 3, Hilt, Room, DataStore, WorkManager, Glance (widgets), kotlinx.serialization, kotlinx-datetime, batoulapps adhan-kotlin. JUnit5 + Robolectric + Compose UI tests. minSdk 26, targetSdk latest stable. Gradle version catalog (libs.versions.toml).

## Modules
- `:core` — pure Kotlin (KMP-ready, no Android imports): prayer times, MUIS table parsing, Hijri, qibla math, streak rules. 100% unit-tested.
- `:data` — Room DB, DataStore, bundled assets (`assets/muis/2026.json`, `2027.json`).
- `:alarms` — scheduler, receivers, adhan foreground service, notification channels.
- `:app` — Compose UI, navigation, onboarding, widgets, Quick Settings tile.

## Conventions
- Times are handled as `kotlinx.datetime` in Asia/Singapore; never use `java.util.Date`.
- Prayer names: English (Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha) and Malay (Subuh, Syuruk, Zohor, Asar, Maghrib, Isyak). All UI strings in `strings.xml` (en) + `values-ms/strings.xml`.
- One notification channel per adhan sound (channel sound is immutable after creation).
- Each prompt ends with: tests green, `./gradlew lint` clean, a short CHANGELOG entry, and a commit.

## Test devices
Samsung (One UI), Xiaomi (HyperOS/MIUI), Oppo/Realme (ColorOS) + a Pixel emulator.

## Repo layout note
This project currently lives in the `deen-hustle/` subfolder of `nicholsmindset/inkshot` (an unrelated web app). Run all Gradle commands from `deen-hustle/`. CI: `.github/workflows/deen-hustle-ci.yml` at the repo root, filtered to `deen-hustle/**`. The folder is self-contained so it can be moved to its own repo later.
