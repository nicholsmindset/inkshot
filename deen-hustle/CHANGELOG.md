# Changelog

All notable changes to Deen Hustle (Android). FR-xx numbers refer to the BRD.

## [Unreleased]

### v2 Prompt 15 — Give card + Pay it forward
- Give card (More tab): the partner's giving page (Hastras) opened in the browser; the app makes no network call and sees no payment. Link, name and description live in `content/give.json` (https only, validated); empty for now, so the card is hidden (owner to add the Hastras page).
- Pay it forward (owner decision: share, no server): Plus members get a card on the Plus screen that shares a short message with the Play Store link through the system share sheet. Nothing personal is added.
- Privacy policy and Data Safety notes updated; en + ms strings (TODO(ms-review)); tests, accessibility audit and lint green.

### Design system v2.1 (code side)
- `design/IMAGE_PROMPTS.md` saved as v2.1: the owner's v2 pack with its contrast table re-verified (all correct), mockup copy matched to the app (real MUIS times and Hijri date for one day, real Track/Alarm health/onboarding/widget labels), pelita instead of fanous lanterns, and prompts for the Ramadan, Plus, Calendar guard and Mosques screens.
- Tokens (`ui/theme/Tokens.kt`) and new light/dark Material 3 schemes from them; `ThemeContrastTest` fails the build if any theme text pair drops below 4.5:1 (outlines 3:1), if hero text is unreadable on any sky, or if gold-400 becomes text on light. It caught one bad token of mine (light surfaceVariant), fixed by the token, not the test.
- Plus Jakarta Sans bundled (variable font, SIL OFL 1.1, `licenses/`); typography per §1 with tabular countdown digits.
- Prayer-time light system drawn in code (`PrayerSky.kt`): the Today hero shows the sky of the current period (Subuh → Isyak) with horizon, sun/crescent/stars and a 4% khatam lattice, under a per-sky scrim sized so text keeps ≥ 4.5:1 even at 200% font. No sky images needed.
- Dev-only `SkyRenderTest` renders Today at six times of day (`-PdhRenderDir=…`); skipped in CI.

### Mosque data + test build
- Imported 69 mosques from the Humble Halal mosque directory (humblehalal.com/mosques, ONN Group LLP): name, coordinates, address and facilities from each page's structured data. One entry left out (Masjid Haji Mohd Salleh, Geylang: its coordinates are identical to Masjid Haji Muhammad Salleh, Tanjong Pagar). 54 entries have only an area, not a street address, on the site.
- Place cards now show their source ("Source: Humble Halal, 2026-11-29") instead of "Details checked", since imported data isn't checked in person.
- Debug builds unlock Plus for testing (Play Billing can't work in a sideloaded APK), with a notice on the Plus screen; release builds are unaffected.

### v2 Prompt 14 — Mosque & musollah finder (offline)
- Owner decision: offline instead of Supabase — no server, no INTERNET. Places ship in `content/places.json`, each with a `source` and `verifiedOn` date; validated in CI (inside Singapore, unique ids, required fields).
- The bundled list is empty: data.gov.sg has no mosque/musollah location dataset (all 5,611 datasets checked) and places are never invented. The screen says so and invites suggestions; `docs/places.md` explains how to add verified places.
- Finder (More → Mosques & musollahs): search, mosque/musollah filters, "Sort by distance from me" (one on-request location fix, not stored), directions handed to the user's maps app, "Report a change".
- "Suggest a place": a short form the user sends themselves by email (when `submitEmail` is set) or the share sheet.
- Privacy policy, Data Safety and declarations updated. en + ms strings (TODO(ms-review)); tests, accessibility audit and lint green.

### v2 Prompt 13 — Calendar guard (Plus)
- Owner decision: uses the calendars already on the phone (Android's calendar provider) instead of the Google Calendar API — no internet, no sign-in, works with Google, Outlook or Samsung calendars.
- Adds 15-minute prayer blocks (10–30 min) for chosen prayers (default Zohor + Asar), weekdays only by default, to a calendar the user picks; event name "Zohor prayer", "Break" or "Busy". Rolling 7 days, kept up to date on start, on every change and every 12 h (WorkManager).
- Sync is idempotent: each block carries a key on the event, so it's updated in place, never duplicated; past blocks are left alone; switching calendars moves future blocks; turning off, losing Plus or removing the calendar removes future blocks.
- Clash warnings: meetings overlapping a block in the next 7 days (ignoring all-day, "free", declined and the app's own events; touching edges don't count).
- Calendar guard screen under Alarms; Plus screen now marks it available. READ/WRITE_CALENDAR requested only when turned on. Privacy policy, Data Safety and declarations updated. en + ms strings (TODO(ms-review)); tests, accessibility audit and lint green.

### v2 Prompt 12 — Deen Hustle Plus
- Google Play Billing 9.1 (owner-approved): subscription `deen_hustle_plus` (monthly/yearly base plans) and lifetime `deen_hustle_plus_lifetime`. Prices always come from Play. Setup and release checks in `docs/plus.md`.
- Entitlement cache on the phone: refreshed from Play on every start and after each purchase; new purchases acknowledged; pending ones wait; refunds remove Plus. Offline: lifetime stays, a subscription for 30 days.
- Paywall only on Plus features (`PlusLockedCard` for Calendar guard, Hustle blocks, Wear OS — still to build). Core features stay free and the Plus screen says so.
- Plus screen (More → Deen Hustle Plus): what's included, Play prices, buy, restore, manage subscription.
- Supporter card on Today: at most 3 in any 365 days, 60+ days apart, quiet for the first 14 days, never for members or while Alarm Health needs attention, "Don't ask again".
- Privacy: Play Billing adds INTERNET for Google's diagnostics; the app removes it (owner decision), and `NoInternetTest` fails if it ever returns. Privacy policy, Data Safety, declarations and release audit updated. A real test purchase on the internal track is still needed to confirm purchases work this way.
- en + ms strings (TODO(ms-review)); Plus and the supporter card added to the accessibility audit. Tests and lint green.

### v2 Prompt 11 — Ramadan mode
- Ramadan calendar in `:core`: Umm al-Qura by default, overridden by MUIS-announced dates (`content/ramadan.json`, `announced` empty until MUIS announces — never guessed) and by dates the user sets. An override for a Hijri year is authoritative. Mode Auto / Always on / Off.
- Today: Ramadan card with day N and its source, Imsak · Subuh · Iftar from the day's MUIS times, a live Imsak/Iftar countdown, and Fasted / Not fasting chips (tap again to clear). Imsak = Subuh − 10 min (TODO(asatizah-review)).
- Ramadan screen (More → Ramadan): mode, current or next Ramadan dates with source, set/clear announced dates (first day ±3, 29/30 days), Tarawih reminder after Isyak (5-min steps), this Ramadan's fasting summary, and a make-up counter. Every change reschedules.
- Tarawih reminder: a notification-only alarm at Isyak + N min on Ramadan days, in the rolling 7-day schedule.
- Tracker DB v2: `fast_log` and `fast_makeup` tables via a non-destructive 1→2 migration (tested from the exported v1 schema). Personal data, credential-protected, never leaves the phone.
- Strings in en + ms (TODO(ms-review)); Ramadan screens added to the accessibility audit (100% and 200% font). Tests and lint green.

### Prompt 10 — Release prep
- Release build: R8 + resource shrinking; signing config only from environment variables (`DH_KEYSTORE_PATH`, `DH_KEYSTORE_PASSWORD`, `DH_KEY_ALIAS`, `DH_KEY_PASSWORD`; optional `DH_VERSION_CODE` / `DH_VERSION_NAME`), unsigned when absent. Manual GitHub Actions workflow builds a signed AAB from repository secrets after tests + lint. Verified with a throwaway key (deleted).
- In-app attribution (Singapore Open Data Licence v1.0), "not affiliated with or endorsed by MUIS", open-source licences and publisher in More (en + ms).
- Docs: `RELEASING.md`, `privacy-policy.md` (no account, no ads, no data collected or shared), `play-data-safety.md` (answers checklist), `play-declarations.md` (exact alarm recommendation + optional USE_EXACT_ALARM text, mediaPlayback FGS, full-screen intent), `store-listing.md` (EN + MS, screenshot list; flags the 31-character title), `methodology.md` (website text), `release-audit.md`.
- Audit: 209 tests green; lint (debug + release) clean; no network calls (no INTERNET permission, none in code or libraries); removed 3 unused dependencies (+1 moved to test); new `AccessibilityAuditTest` across 8 screens at 100% and 200% font — fixed six switch rows that were under 48dp tall.

### Prompt 9 — Widgets, Quick Settings tile, shortcuts, Malay (FR-12, FR-13)
- Glance widget A "Next prayer": name, time and a live countdown (a RemoteViews Chronometer counting down on its own — no polling).
- Glance widget B "Today + log": today's five prayers with tap-to-log checkboxes (On time; tap again to clear).
- Widgets update without opening the app: one alarm at the next prayer boundary or midnight (whichever is first), on boot / time / zone / app update, when a widget is added, and whenever the user logs a prayer or changes settings (anywhere in the app, including the notification's "I've prayed").
- Quick Settings tile "Prayed": logs the current prayer as On time; active once logged, unavailable between Syuruk and Zohor; subtitle shows the next prayer (Android 10+).
- `PrayerClock.loggableNow`: the open window's prayer, dated by when the window started — Isyak logged at 01:00 belongs to yesterday (tile, widget and Today list all use it).
- App shortcuts: Qibla, Log prayer (opens Today with the picker for the current prayer), Test adhan (schedules it and opens Alarm Health); they wait until onboarding is done.
- Malay: every app and alarm string has a `values-ms` translation (test-enforced key parity), OEM guide cards now carry Malay titles and bodies (`titleMs`/`bodyMs`; setting names stay as English phones show them). 14 phrases flagged `TODO(ms-review)`.
- Language switch in More > Settings: Phone's language / English / Bahasa Melayu via the per-app language API on Android 13+ (`locales_config.xml`); older Android follows the phone's language, with a button to its language settings.
- Tests: loggable-now (after-midnight Isyak), Malay rendering of Today, Track, bottom bar and the phone guide, en↔ms key parity for both modules, every guide step has Malay, shortcut deep-link parsing and targets.

### Prompt 8 — Fajr Rise alarm + smart sound profiles (FR-08, FR-09)
- Owner decisions: QR mission uses **ZXing** (offline) instead of ML Kit (which contacts Google servers); Wi-Fi profiles use **no background location**.
- Fajr Rise: a real alarm clock at Subuh −10…+20 min, scheduled with `setAlarmClock` on the rolling 7-day plan (off by default). `FajrRiseService` loops the Fajr sound with volume rising from 5% to full over 60 s plus vibration; volume keys don't stop it; snooze limit 0–3 (snooze = one-off alarm clock carrying its count); after 10 min it snoozes itself if allowed, otherwise goes quiet. Full-screen `FajrRiseActivity` over the lock screen.
- Dismiss missions: walk N steps (TYPE_STEP_COUNTER, ACTIVITY_RECOGNITION) or scan the user's private QR (CameraX + ZXing on the camera's Y plane; QR generated in-app from a random per-install token). With a mission there is no Dismiss action and Back is blocked; if the chosen mission can't run at ring time (sensor missing, permission revoked) the other is used, else a plain tap — never locked out.
- Sound profiles: tag the current Wi-Fi as Home or Work while the app is open (precise location "while using the app" only; Android requires it to reveal Wi-Fi names). SSIDs stored only as SHA-256(salt‖ssid) with a per-install salt. On every app resume the current connection's profile is remembered by its network handle; at adhan time (background, no location) the same connection → its profile, else an optional work-hours schedule → Work, else Unknown. Home = full adhan, Work = vibrate + short chime, Unknown = per-prayer mode; Silent always stays silent. Limitation explained in-app.
- New permissions: CAMERA, ACTIVITY_RECOGNITION (each requested only when that mission is chosen), ACCESS_FINE_LOCATION (foreground, profiles only), ACCESS_NETWORK_STATE. Still no INTERNET and no background location.
- Generated placeholder `chime_short.wav` (CC0) for the Work profile.
- Tests: core (settings validation, step mission, QR match/token, mission fallback, planner Subuh+offset, SSID hashing/normalising, resolver incl. same/different connection + schedule, profile → playback), Robolectric (Fajr Rise scheduled as alarm clock at 05:20 for −10, snooze count round-trip, profile store never writes the SSID in plain text, retag, observe, forget), Compose UI (Fajr Rise settings, QR card, snooze chips, profile permission explanation, tagging, work hours, disabled state).

### Prompt 7 — Tracker, streaks, Sunnah reminders (FR-10)
- Room `tracker.db` (credential-protected; personal data): `prayer_log(date, prayer, status: ON_TIME | LATE | MOSQUE | QADA | MISSED, loggedAt)`, one row per prayer per day (re-logging replaces), plus a qada counter that never goes below zero. Schema exported.
- Logging from: the Today list (tap a prayer → status picker, or Clear; the logged status shows on the row) and the adhan notification's "I've prayed" action (logs On time unless the user already chose a status, stops the adhan, clears the notification). Widget/tile come in Prompt 9.
- Streak rules in `:core` (unit-tested): a day counts when all 5 fard are logged with any status except MISSED (QADA counts); one grace day per rolling 7 days bridges a non-counting day but doesn't add to the count; an unfinished today never breaks the streak; month and year boundaries don't matter.
- Track tab: current/best streak with encouraging copy ("Every prayer is a fresh start", grace-day notes), 7-day week grid (glyph + colour + TalkBack label per cell), month heatmap (Monday-first, intensity by prayers logged, labelled cells, previous/next month), qada counter (+/−), export.
- Optional Sunnah reminders (off by default, Reminders channel): Duha (Syuruk + 20 min → Zohor − 10 min) and the last third of the night (Maghrib → Subuh), parameters in `content/sunnah_times.json` with a source and TODO(asatizah-review); a test keeps code defaults equal to the file. Neutral copy, no hadith or ruling text.
- CSV export of all tracker data (`date,prayer,status,logged_at_utc` + qada outstanding) written to app-private cache and opened in the share sheet via FileProvider. No cloud.
- Tests: 20 streak/Sunnah (grace day, second miss within 7 days, grace refresh after exactly 7 days, two misses in a row, grace can't start a streak, month and year boundaries, QADA days, Duha/last-third times, planner integration), CSV format, tracker repository (replace/clear, notification never overwrites a user choice, qada floor), 10 Compose UI (streak copy, grace, labelled grid cells, heatmap, qada ± and floor, toggles, export, 200% font, Today picker).

### Prompt 6 — Qibla 2.0 (FR-11)
- `:core` `QiblaCalculator`: great-circle initial bearing to the Kaaba (21.4225, 39.8262) from TRUE north, and distance. Singapore = 293° (west-north-west), 7,268 km; checked against KL, Jakarta, Sydney, London and New York reference bearings (±0.6°).
- `CircularLowPass` (sin/cos averaging, so 359° → 1° never swings through 180°), `AlignmentTracker` (aligned within ±3°, leaves at 4.5° to avoid flicker; one haptic tick on entry), 16-point cardinal names, and a NOAA `SolarPosition` (checked at MUIS Zohor — sun high in the south — and MUIS Syuruk — on the horizon at ~112°).
- `HeadingSensor`: TYPE_ROTATION_VECTOR, falling back to accelerometer + magnetometer (low-passed); remapped for display rotation; magnetometer accuracy reports drive calibration. Sensors run only while Qibla is on screen (lifecycle-aware collection).
- Magnetic → true north with `GeomagneticField` declination for the user's location.
- Qibla screen: rotating dial with the qibla marker and a fixed "top of phone" pointer; "Turn right 23°" / "Turn left 10°"; "Aligned ✓ Facing the qibla" in colour AND text with a haptic confirm; accuracy band (High ±3°, Medium ±10°, Low ±30°+); animated figure-8 calibration guide when accuracy is low; "hold flat, away from metal" hint.
- Fallback card when the compass is low/unreliable or missing: degrees from true north in words, and a sun hint ("The sun is now at 245° (west-south-west). Face the sun, then turn 48° to the right.") or "sun too low" at night.
- Accessibility: the dial canvas is hidden from TalkBack; the instruction text is the accessible description and a polite live region; works at 200% font.
- Tests: 13 core (bearings, distance, angle maths, smoothing, alignment hysteresis, sun position) + 8 Compose UI (turn right/left, aligned, calibration guide, no-sensor fallback, sun hint/below horizon, 200% font).

### Prompt 5 — Today screen + navigation (FR-03)
- Bottom navigation with icon AND text label: Today, Track, Qibla, Alarms, More. In-house line icons (no icon library, no mosque-silhouette clichés). Track and Qibla are "coming next" placeholders (Prompts 7 and 6).
- Today: next prayer name (Malay or English per setting), big H:MM:SS countdown, prayer-window progress bar ("Asar ends in 1 hr 12 min"), full day list with the current window highlighted and per-prayer alert icons (tap cycles Sound → Vibrate → Silent), Gregorian + Hijri dates, Alarm Health banner when anything is red.
- "Matches MUIS ✓" chip (or amber "Calculated" off-table) opens a sheet: data source, MUIS last-updated date, method (Subuh 20°, Isyak 18°), Shafi'i Asr rule, calculated-time safety margin, Hijri caveat.
- `:core` `PrayerClock` (current window, next prayer, progress, next boundary; windows end at the next prayer, Subuh at Syuruk — TODO(asatizah-review) on displayed limits), `HijriCalendar` (Umm al-Qura via java.time; may differ by a day from MUIS), `NameStyle`.
- Display settings (device-protected): prayer-name style (default Malay — Subuh, Zohor…; alarm notifications follow it too) and an optional ongoing low-priority "prayer window" notification (Silent channel, countdown chronometer, refreshed by one inexact alarm per boundary).
- Alarms tab: per-prayer adhan on/off (reschedules) and Sound/Vibrate/Silent; More tab: name style, window notification toggle, Alarm Health, phone guide, about.
- Theme: deep emerald on warm off-white / near-black, amber for "Calculated"; light + dark.
- Accessibility: the countdown card is announced once at minute precision (not every second); mode buttons announce "Asr alert: Sound" with a "Change alert" action; status never by colour alone; the source sheet opens fully expanded so nothing hides at 200% font.
- Tests: PrayerClock (Asar window, Syuruk gap, after-midnight Isyak, rollover, boundaries, progress), Umm al-Qura dates (1 Ramadan / 1 Syawal 1447), window notification (Robolectric), Compose UI for Today (countdown, window text, Malay names, six times, mode buttons only on fard, dates, MUIS / Calculated chip + sheet, banner, 200% font) and the bottom bar.
- Known: two deprecation warnings (Material 3 `rememberModalBottomSheetState`, a Robolectric test accessor) — no behaviour impact.

### Prompt 4 — Alarm health + OEM wizard + onboarding (FR-07, FR-14)
- `AlarmHealthChecker` (`:alarms`): live green/red rows — notifications (incl. a blocked adhan channel), exact alarms (`canScheduleExactAlarms`), full-screen intent (Android 14 `canUseFullScreenIntent`), battery optimisation ignored, DND access (optional, never red), next 7 days of scheduled adhans checked against `AlarmManager.nextAlarmClock` (and whether it is ours), last fired adhan from `alarm_log`.
- Alarm Health screen: every red row has a labelled "Fix" button that deep-links to the right setting (notification permission → app/channel settings, exact-alarm, full-screen, battery-optimisation list, DND access; dropped alarms → OEM guide). "Test adhan in 1 minute". Re-checked on every app resume; if a permission was just granted, inexact/missing alarms are rescheduled immediately. Battery uses the settings list, not `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (Play-restricted).
- OEM wizard: maker detection in `:core` (Samsung; Xiaomi/Redmi/POCO; Oppo/Realme/OnePlus; Vivo/iQOO; Huawei/Honor; other) and step cards with exact setting names from `content/oem_guides.json` (bundled as an asset, with `source`; TODO(device-verify) on the test phones). "Open settings" falls back to app info when a maker screen is missing.
- Onboarding (4 screens, no account): location (Singapore/MUIS default, or one coarse location fix — `SingaporeArea` outline decides MUIS vs calculated; Johor Bahru is outside), notifications, alarms & battery, done. Location is stored on-device in device-protected storage.
- Home placeholder shows a banner when anything required is red (Today arrives in Prompt 5). The temporary Prompt 3 test panel is removed.
- Added `ACCESS_COARSE_LOCATION` (one-time, optional) and `ACCESS_NOTIFICATION_POLICY` (optional DND row). Still no INTERNET permission.
- Tests: maker detection (11 cases), Singapore outline (9 inside / 6 outside incl. JB CIQ), guide JSON validation, location settings, health checker (6 states), Compose UI (labelled Fix buttons, text-not-colour status, 7-day list, 200% font scale, banner, OEM wizard from the bundled asset).

### Prompt 3 — Adhan alarm engine (FR-04, FR-05, FR-06)
- `:core` `AlarmPlanner` (pure): every enabled adhan, pre-prayer reminder (5–30 min) and iqamah reminder (1–60 min, per prayer) in (now, now + 7 days], sorted; stable request codes per (kind, prayer, date). `AlarmSettings` / `PrayerAlarm` / `AlertMode` (SOUND / VIBRATE / SILENT). Syuruk never alarms.
- `:data` device-protected storage (works after LOCKED_BOOT_COMPLETED): `AlarmSettingsStore` (DataStore, JSON; corrupt → defaults), Room `alarms.db` with `alarm_log` (SCHEDULED / FIRED / SKIPPED_STALE / CANCELLED / VERIFIED / ERROR, 30-day retention) and `scheduled_alarm` (current plan). Schema exported to `data/schemas/`.
- `:alarms` `AdhanScheduler`: idempotent reschedule — computes the plan, cancels alarms no longer in it, sets the rest. Adhans via `setAlarmClock()` (showIntent opens the app); reminders/iqamah via exact-while-idle. Without the exact-alarm permission: inexact fallback, `exact = false`, ERROR logged.
- Receivers: BOOT_COMPLETED, LOCKED_BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED, MY_PACKAGE_REPLACED, exact-alarm permission granted → reschedule. Fired alarms reschedule to keep the window rolling. WorkManager job every 6 h verifies + reschedules. Adhans more than 10 min late (phone was off) are not played; a quiet "time has started" notification is shown instead.
- `AdhanPlaybackService` (foreground, mediaPlayback): SOUND plays on the alarm stream; VIBRATE vibrates; SILENT posts a quiet notification only. Stops on the Stop action, swipe, full-screen Stop button, any volume key (remote-volume MediaSession), end of audio, or a 7-minute safety timeout. Fajr shows a full-screen lock-screen activity when `canUseFullScreenIntent()` allows (Android 14 check), otherwise a heads-up.
- Channels: one per adhan sound (`adhan_<id>_v1`, never edited), `reminders_v1`, `silent_v1`. If the service cannot start, the adhan channel itself plays the sound.
- Two placeholder sounds: original generated bell tones (CC0, `tools/gen_placeholder_audio.py`) — replace with licensed adhan recordings (see `alarms/AUDIO.md`).
- TEMPORARY test panel on the placeholder screen (permissions, "Test adhan in 1 minute", next adhans, last fired) for the device gate; replaced by Alarm Health in Prompt 4.
- Tests: scheduling math (35 adhans / 7 days, rollover after Isyak, brute-force equality across 2026, no DST — +08:00 every day, reminders/iqamah offsets, request-code stability) and Robolectric scheduler tests (setAlarmClock, idempotency, cancellation, rolling window, no-permission fallback, test adhan).

### Prompt 2 — Fallback calculation + parity (FR-02)
- Added batoulapps adhan-kotlin (`com.batoulapps.adhan:adhan2:0.0.7`, pure Kotlin, no network) to `:core`.
- `PrayerTimesCalculator`: `CalculationMethod.SINGAPORE` (Fajr 20°, Isha 18°), Shafi'i Asr, rounding UP. adhan2 0.0.7 already adds Dhuhr +1 min for this method, so no extra methodAdjustments. Days are `source = CALCULATED` in the location's own time zone (`PrayerDay.timeZone`).
- Parity finding: the raw model matches MUIS 2026 exactly on 58/365 days. Every mismatch is ±1 min (Asar +2 on 5 days), in both directions, with a seasonal pattern (largest Dec–Jan) that no minute or seconds adjustment removes (best case 70/365). It is sometimes EARLIER than MUIS.
- Owner decision (2026-11-29, CLAUDE.md #1 updated): MUIS stays the only source in Singapore; the calculated fallback gets a precaution margin — +1 min on Subuh/Zohor/Isyak, +2 on Asar/Maghrib, −1 on Syuruk (TODO(asatizah-review)). MUIS 2025 showed MUIS Maghrib later during Ramadan, which is why Maghrib needs +2.
- `MuisSafetyTest` (CI gate): on every day of MUIS 2024, 2025 and 2026, calculated start times are never earlier than MUIS (≤ +2 min late; Maghrib ≤ +3, Asar ≤ +4) and Syuruk is never later (≤ 2 min early). 2024–2025 tables are test fixtures in `core/src/test/resources/muis-history/`.
- `MuisParityTest` kept exact and strict, now a non-blocking report: `./gradlew :core:muisParityReport` → `core/build/reports/muis-parity.md`; CI uploads it.
- Repository rule: `PrayerLocation.Singapore` + date in MUIS table → MUIS; otherwise calculated. `getDay`/`getRange` now always return days.
- `tools/muis_fetch.py --out-dir` for fetching past years as fixtures.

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
