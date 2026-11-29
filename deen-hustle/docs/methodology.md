# How Deen Hustle gets its prayer times (methodology)

## Singapore: the official MUIS timetable

In Singapore, Deen Hustle shows the **official prayer timetable published by MUIS** (Majlis Ugama Islam Singapura) on
data.gov.sg, dataset *Muslim Prayer Timetable* (2026: `d_d441e7242e78efc566024dd5b0d9829c`). The timetable is
bundled inside the app, so it works without internet. Each year is checked when it is added: one row for every day
(365 or 366), 24-hour times, and Subuh < Syuruk < Zohor < Asar < Maghrib < Isyak. If MUIS revises a year, a new app
version carries the revision. Today's screen shows "Matches MUIS ✓" and the date MUIS last updated the data.

Deen Hustle never adjusts MUIS times.

## Elsewhere, or dates MUIS hasn't published yet: calculated, and labelled

When you are outside Singapore, or for a date MUIS hasn't published (for example next year, before MUIS releases it),
times are **calculated on your phone** with the open-source adhan-kotlin library and labelled **"Calculated"** in amber.

| Setting | Value |
|---|---|
| Subuh (Fajr) | Sun 20° below the horizon |
| Isyak (Isha) | Sun 18° below the horizon |
| Asar | Shafi'i: when a shadow equals the object's height plus its noon shadow |
| Zohor | Solar noon + 1 minute |
| Rounding | Up to the next minute |
| Safety margin | Subuh, Zohor, Isyak +1 min; Asar, Maghrib +2 min; Syuruk −1 min |

**Why a safety margin?** We compared this calculation with every day of the MUIS timetables for 2024, 2025 and 2026.
The calculation is within about a minute of MUIS, but on some days it is a minute **earlier** (and MUIS's Maghrib is
later during Ramadan). Praying before the time begins is not valid, so calculated start times are moved slightly later
— and Syuruk, which ends the Subuh window, slightly earlier. With the margin, a calculated time was **never earlier
than MUIS** on any of those 1,096 days (calculated times can be up to 2–4 minutes later). This check runs automatically
on every build. The margins are pending review by asatizah.

## Hijri date

The Hijri date uses the **Umm al-Qura** calendar. Singapore's dates for the start of Ramadan, Syawal and other months
are announced by MUIS and **may differ by a day**; the app says so. MUIS-announced dates for Ramadan and Syawal will be
supported in a future Ramadan mode.

## Qibla

The qibla is the great-circle direction from your location to the Kaaba (21.4225° N, 39.8262° E), from true north —
about 293° (west-north-west) in Singapore. The compass corrects magnetic north to true north for your location.

## Sunnah reminders (optional)

Duha: from 20 minutes after Syuruk until 10 minutes before Zohor. Last third of the night: the night is measured from
Maghrib to the next Subuh. These conventions are pending review by asatizah; the app shows times only, with no
religious text.

## Attribution

Contains information from the Muslim Prayer Timetable datasets accessed from data.gov.sg, made available under the
terms of the Singapore Open Data Licence version 1.0. Deen Hustle is independent and not affiliated with or endorsed by MUIS.
