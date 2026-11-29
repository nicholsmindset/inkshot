# Play Console permission declarations

## 1. Exact alarms — recommendation: keep `SCHEDULE_EXACT_ALARM`, don't declare `USE_EXACT_ALARM` (yet)

| | `SCHEDULE_EXACT_ALARM` (current) | `USE_EXACT_ALARM` |
|---|---|---|
| Granted | User grants under *Alarms & reminders* (denied by default for new installs on Android 14+) | Automatically |
| Play policy | No declaration | Only for apps whose **core functionality** is an alarm clock or calendar; reviewed |
| Risk | Users must allow it (onboarding + Alarm Health deep-link, inexact fallback logged) | Rejection risk: Deen Hustle's core is prayer times + adhan; Fajr Rise is optional and off by default |

Recommendation for closed testing: ship `SCHEDULE_EXACT_ALARM` only (as now). Measure in testing how many users
grant it via onboarding. If you later argue the adhan itself is the alarm-clock core function, this is the text to use:

> **Declaration text (only if switching to USE_EXACT_ALARM):** Deen Hustle is an alarm app for the five daily
> Islamic prayers. Its core function is sounding the call to prayer (adhan) at each prayer's exact start time —
> including the pre-dawn Fajr prayer — and Fajr Rise, a user-configured alarm clock that wakes the user for
> Fajr with snooze and dismiss options. Prayer times are fixed to the minute by the official timetable; an alarm
> that fires minutes late means the user misses the start of the prayer. Alarms are scheduled with
> AlarmManager.setAlarmClock() and shown in the system alarm UI.

## 2. Foreground service type — `mediaPlayback` (Android 14+ declaration)

Services: `AdhanPlaybackService`, `FajrRiseService`.

> **Description:** The app plays the adhan (call to prayer) audio, or the Fajr Rise alarm sound, at the prayer
> time the user enabled. Playback runs as a foreground service with a visible notification and Stop / Snooze
> controls, so it is not cut off while the phone is locked. It stops when the audio ends, when the user taps
> Stop or presses a volume key (adhan), or after at most 7 minutes (adhan) / 10 minutes (Fajr Rise).
>
> **User impact if deferred or interrupted:** the user would miss the start of a prayer.

Video to record (Play asks for one): enable an adhan → lock the phone → "Test adhan in 1 minute" (Alarm Health) →
show the notification with Stop → press Stop.

## 3. Full-screen intent — `USE_FULL_SCREEN_INTENT`

Used only for the **Fajr adhan** and **Fajr Rise** alarm, to show over the lock screen.
Play's policy auto-grants it only to alarm and calling apps; others must ask the user. The app already checks
`NotificationManager.canUseFullScreenIntent()` (Android 14+), falls back to a heads-up notification, and Alarm
Health has a **Fix** button to the setting. In the Play Console full-screen intent declaration, choose the
**alarm** use case and describe: "Shows the pre-dawn Fajr adhan and the user's Fajr wake-up alarm over the lock
screen at the time the user set."

## 4. Other permissions (no Play declaration form, but explain in the listing / privacy policy)

| Permission | Why | Notes |
|---|---|---|
| `ACCESS_COARSE_LOCATION` | One optional fix during onboarding; one fix on request to sort mosques/musollahs by distance | No background location; never stored by the finder |
| `ACCESS_FINE_LOCATION` | Read the Wi-Fi name for sound profiles (Android requires precise location) | Foreground only ("while using the app"); **no `ACCESS_BACKGROUND_LOCATION`**, so no location declaration |
| `CAMERA` | Fajr Rise QR mission | Requested only when chosen |
| `ACTIVITY_RECOGNITION` | Fajr Rise step mission | Requested only when chosen |
| `RECEIVE_BOOT_COMPLETED` | Reschedule adhans after reboot | |
| `POST_NOTIFICATIONS`, `VIBRATE`, `WAKE_LOCK`, `FOREGROUND_SERVICE(_MEDIA_PLAYBACK)` | Adhan playback | |
| `ACCESS_NOTIFICATION_POLICY` | Optional Do Not Disturb access row | User grants in Settings |
| `ACCESS_NETWORK_STATE` | Which Wi-Fi connection is active (sound profiles), WorkManager | Not internet access |
| `com.android.vending.BILLING` | Deen Hustle Plus purchases through Google Play | Added by Play Billing |
| `READ_CALENDAR`, `WRITE_CALENDAR` | Calendar guard (Plus): clash warnings and prayer blocks in a calendar the user picks | Requested only when the user turns it on; read on-device only |

No `INTERNET`, no `QUERY_ALL_PACKAGES`, no `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (the battery fix opens the settings list instead).
