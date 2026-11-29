package com.deenhustle.app.core

import kotlinx.datetime.TimeZone

/** The six daily times shown in the app. [isFard] is false for Sunrise (Syuruk). */
enum class Prayer(val english: String, val malay: String, val isFard: Boolean) {
    FAJR("Fajr", "Subuh", true),
    SUNRISE("Sunrise", "Syuruk", false),
    DHUHR("Dhuhr", "Zohor", true),
    ASR("Asr", "Asar", true),
    MAGHRIB("Maghrib", "Maghrib", true),
    ISHA("Isha", "Isyak", true),
}

/** All prayer-time maths happens in Singapore time. */
val SingaporeTimeZone: TimeZone = TimeZone.of("Asia/Singapore")
