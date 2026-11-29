package com.deenhustle.app.data

import android.content.Context
import android.util.Log
import com.deenhustle.app.core.places.PlacesContent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** `content/places.json`, bundled (v2 Prompt 14). Offline: new places arrive with app updates. */
@Singleton
class PlacesRepository @Inject constructor(@param:ApplicationContext private val context: Context) {
    val content: PlacesContent by lazy {
        try {
            PlacesContent.parse(context.assets.open("places.json").bufferedReader().use { it.readText() })
        } catch (e: Exception) {
            Log.w("PlacesRepository", "places.json unreadable", e)
            PlacesContent(source = "unavailable")
        }
    }
}
