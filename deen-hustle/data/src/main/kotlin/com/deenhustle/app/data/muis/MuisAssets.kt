package com.deenhustle.app.data.muis

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.FileNotFoundException
import javax.inject.Inject
import javax.inject.Singleton

/** `assets/muis/manifest.json`, written by `tools/muis_fetch.py`. */
@Serializable
data class MuisManifest(
    val source: String,
    val collectionId: String,
    val years: Map<String, MuisDatasetInfo>,
)

/** Provenance for one bundled year, shown in the "Matches MUIS" sheet (last-updated date). */
@Serializable
data class MuisDatasetInfo(
    val datasetId: String,
    val name: String? = null,
    val lastUpdatedAt: String? = null,
    val fetchedOn: String,
    val rows: Int,
)

/** Reads the bundled MUIS files. An interface so tests can supply their own tables. */
interface MuisAssetSource {
    fun manifest(): MuisManifest
    /** The raw JSON for [year], or null if that year is not bundled. */
    fun timetableJson(year: Int): String?
}

@Singleton
class AndroidMuisAssetSource @Inject constructor(
    @ApplicationContext private val context: Context,
) : MuisAssetSource {

    private val json = Json { ignoreUnknownKeys = true }

    override fun manifest(): MuisManifest =
        json.decodeFromString(read("muis/manifest.json") ?: error("assets/muis/manifest.json is missing"))

    override fun timetableJson(year: Int): String? = read("muis/$year.json")

    private fun read(path: String): String? = try {
        context.assets.open(path).bufferedReader().use { it.readText() }
    } catch (_: FileNotFoundException) {
        null
    }
}
