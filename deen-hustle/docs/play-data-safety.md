# Play Data Safety — answers checklist

Basis (verified in the Prompt 10 audit, `docs/release-audit.md`): the release manifest has **no INTERNET permission**,
the app's code makes **no network calls**, and there are **no ads/analytics/crash SDKs**. Play defines "collected" as
transmitted off the device, so on-device-only processing is **not** collection.

## Data collection and security

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **No** |
| Is all of the user data collected by your app encrypted in transit? | Not applicable (no data collected) |
| Do you provide a way for users to request that their data is deleted? | Not applicable — all data is on the device; uninstalling or clearing app data deletes it |

## Data types (all answered "not collected, not shared")

- [ ] Location (approximate / precise) — **not collected**: used on-device once (approximate) at onboarding, once on request to sort the mosque/musollah list (not stored), and, optionally, while the app is open to read the Wi-Fi name (precise); never transmitted.
- [ ] Place suggestions / reports — **not collected by the app**: "Suggest a place" opens the user's own email or share app with text the user wrote; the user sends it. Re-check whether Play treats this as user-initiated sharing when submitting.
- [ ] Personal info (name, email, user IDs, etc.) — **not collected**: no account.
- [ ] Financial info (purchase history) — **not collected by the app**: Deen Hustle Plus is bought through Google Play, which handles payment under Google's own privacy policy. The app only asks the Play Store app on the phone whether Plus is owned and caches a yes/no locally; nothing is sent to ONN Group LLP. (Re-check Google's current Data Safety guidance for Play Billing before submitting.)
- [ ] Health and fitness — **not collected**: step count for the Fajr Rise mission is read live and discarded; prayer log is on-device only.
- [ ] Messages, photos and videos, audio — **not collected**: camera frames for the QR mission are decoded in memory and discarded.
- [ ] Files and docs — **not collected**: CSV export is user-initiated via the share sheet.
- [ ] Calendar events — **not collected**: Calendar guard (Plus, optional) reads events on the phone to find clashes and writes prayer blocks to a calendar the user picks. Nothing is sent by the app; the user's own calendar app syncs that calendar as it does any event they add.
- [ ] Contacts — **not collected** (not accessed). "Share Deen Hustle" uses the system share sheet with a fixed message + Play link; the app never reads contacts.
- [ ] Financial info (donations) — **not collected**: "Give" opens the partner's page in the browser.
- [ ] App activity, web browsing — **not collected**.
- [ ] App info and performance (crash logs, diagnostics) — **not collected**: no crash reporting SDK.
- [ ] Device or other IDs — **not collected**: Wi-Fi names are stored only as salted hashes, on-device.

## Ads

- Contains ads: **No**.

## Re-check before every release

- [ ] `grep android.permission.INTERNET` in the merged release manifest is still empty.
- [ ] No new dependency that makes network calls (CLAUDE.md #3 requires asking first).
- [ ] `NoInternetTest` passes (it fails if any library brings INTERNET back — Play Billing's manifest adds it and the app removes it).
