# Release audit — Prompt 10 (29 Nov 2026, build 0.9.0)

| Check | Result |
|---|---|
| Unit + UI tests (`./gradlew test`) | **209 passed, 0 failed** (core, data, alarms, app; Robolectric + Compose) |
| Lint, debug (all modules) | **No issues** |
| Lint, release (`:app:lintRelease`, incl. lintVital) | **No issues** |
| Release build | R8 minify + resource shrinking on; APK 4.35 MB; signed AAB/APK verified with a throwaway key (APK Signature Scheme v2), key deleted |
| Signing secrets in git | None (`*.jks`, `*.keystore`, `.env*`, `local.properties` ignored; signing only from env vars) |
| `MuisSafetyTest` | Passes on all 1,096 days of MUIS 2024–2026 (calculated never earlier than MUIS) |
| `MuisParityTest` (tracked report) | 58/365 exact for the raw model, as expected (CLAUDE.md #1) |

## Network calls

**None.** The merged release manifest has **no `android.permission.INTERNET`**, so Android blocks every socket from
the app process — including any library. In addition:

- App code: no `http(s)://` strings, no `HttpURLConnection` / `java.net.URL` / `Socket` / OkHttp / Retrofit / Ktor / WebView.
- Runtime libraries checked: `androidx.media3:media3-muxer` (pulled by CameraX; local video muxing only) and `com.squareup.okio` (DataStore file I/O) — neither networks.
- ML Kit was deliberately **not** used (it contacts Google servers); QR uses ZXing (offline).
- Fetching MUIS data happens only in `tools/muis_fetch.py`, a developer script, never in the app.
- v2 Prompt 12: Google Play Billing (`com.android.billingclient:billing`) declares INTERNET for Google's billing diagnostics (`com.google.android.datatransport`). The app removes that permission (`tools:node="remove"`, owner decision 2026-11-29); purchases go through the Play Store app over IPC. `NoInternetTest` guards it. **Before release: make a real test purchase on the internal track to confirm buying, restoring and acknowledging all work without INTERNET.**

## Unused dependencies

Removed: `glance-material3`, `lifecycle-viewmodel-compose` (app), `kotlinx-coroutines-core` (core);
`datastore-preferences` moved to test-only in `:alarms`. Every remaining declared dependency is referenced.

## Accessibility scan (`AccessibilityAuditTest`)

Today, Track, Qibla, Alarm Health, Fajr Rise, Sound profiles, Phone guide and the bottom bar, at **100% and 200%**
font scale: every tappable element has a TalkBack label; nothing is drawn under 32dp (Compose expands touch areas to
48dp); full-width rows are ≥ 48dp tall. **Found and fixed:** six switch rows were 36–42dp tall → now min 48dp.
Also covered earlier: status never by colour alone, the countdown announced once per minute, the dial canvas hidden
behind a text instruction, the source sheet opening fully expanded.

## Still needs a person or a phone

- [ ] **R8 smoke test on a phone**: install the signed release build and open Today, Track, Qibla, Fajr Rise and a widget. Minification is the main runtime risk (kotlinx.serialization ships keep rules; only a device run proves them).
- [ ] TalkBack walkthrough on a real phone (the automated scan covers labels and sizes, not reading order).
- [ ] Contact email in `docs/privacy-policy.md`; host the policy at a public URL.
- [ ] App title ≤ 30 characters (see `docs/store-listing.md`).
- [ ] Exact-alarm decision (`docs/play-declarations.md` recommends staying on `SCHEDULE_EXACT_ALARM`).
- [ ] Licensed adhan recordings replace the placeholder tones (`alarms/AUDIO.md`).
- [ ] Review flags: `TODO(asatizah-review)` (safety margins, displayed window limits, Sunnah timings), `TODO(ms-review)` (15 Malay phrases + store text), `TODO(device-verify)` (OEM guide steps).
