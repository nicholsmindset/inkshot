package com.deenhustle.app

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.LocaleList
import android.app.LocaleManager

/** App shortcuts (FR-13): deenhustle://qibla, deenhustle://log, deenhustle://test-adhan. */
enum class DeepLink { QIBLA, LOG_PRAYER, TEST_ADHAN;

    companion object {
        fun from(intent: Intent?): DeepLink? {
            val uri = intent?.data ?: return null
            if (uri.scheme != "deenhustle") return null
            return when (uri.host) {
                "qibla" -> QIBLA
                "log" -> LOG_PRAYER
                "test-adhan" -> TEST_ADHAN
                else -> null
            }
        }
    }
}

/** Per-app language (FR-13). Android 13+ uses the system per-app language API. */
object AppLanguage {
    const val SYSTEM = ""
    val supported = listOf(SYSTEM, "en", "ms")

    fun isSupported() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun current(context: Context): String =
        if (isSupported()) context.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags() else SYSTEM

    fun set(context: Context, tag: String) {
        if (!isSupported()) return
        context.getSystemService(LocaleManager::class.java).applicationLocales =
            if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
    }
}
