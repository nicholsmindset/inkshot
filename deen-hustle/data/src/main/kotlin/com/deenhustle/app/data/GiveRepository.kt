package com.deenhustle.app.data

import android.content.Context
import android.util.Log
import com.deenhustle.app.core.give.GiveContent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** `content/give.json` (v2 Prompt 15). A broken file hides the card rather than crash. */
@Singleton
class GiveRepository @Inject constructor(@param:ApplicationContext private val context: Context) {
    val content: GiveContent by lazy {
        try {
            GiveContent.parse(context.assets.open("give.json").bufferedReader().use { it.readText() })
        } catch (e: Exception) {
            Log.w("GiveRepository", "give.json unreadable", e)
            GiveContent(source = "unavailable")
        }
    }
}
