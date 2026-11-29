package com.deenhustle.app.core.device

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Where a guide step's "Open settings" button goes. Unknown/unavailable targets fall back to app info. */
@Serializable
enum class SettingsTarget { APP_DETAILS, BATTERY_OPTIMIZATION_LIST, APP_NOTIFICATIONS, COMPONENT, NONE }

@Serializable
data class OemGuideStep(
    val title: String,
    val body: String,
    /** The exact on-screen name of the setting to choose, shown highlighted. */
    val settingName: String? = null,
    val target: SettingsTarget = SettingsTarget.NONE,
    /** For [SettingsTarget.COMPONENT]: "package/activity" of a maker's own settings screen. */
    val component: String? = null,
    /** Malay text (FR-13). [settingName] stays as the phone shows it in English. */
    val titleMs: String? = null,
    val bodyMs: String? = null,
) {
    fun title(malay: Boolean) = if (malay) titleMs ?: title else title
    fun body(malay: Boolean) = if (malay) bodyMs ?: body else body
}

@Serializable
data class OemGuide(
    val oem: Oem,
    val title: String,
    /** e.g. "One UI 5–7". Setting names differ between versions. */
    val appliesTo: String,
    val steps: List<OemGuideStep>,
    val titleMs: String? = null,
    val appliesToMs: String? = null,
) {
    fun title(malay: Boolean) = if (malay) titleMs ?: title else title
    fun appliesTo(malay: Boolean) = if (malay) appliesToMs ?: appliesTo else appliesTo
}

/** `content/oem_guides.json` (FR-14). */
@Serializable
data class OemGuides(
    val source: String,
    val reviewedOn: String,
    val guides: List<OemGuide>,
) {
    fun forOem(oem: Oem): OemGuide = guides.firstOrNull { it.oem == oem } ?: guides.first { it.oem == Oem.OTHER }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): OemGuides = json.decodeFromString<OemGuides>(text).also { g ->
            require(g.source.isNotBlank()) { "oem_guides.json needs a source" }
            require(Oem.entries.all { oem -> g.guides.any { it.oem == oem } }) { "Every Oem needs a guide" }
            g.guides.forEach { guide ->
                require(guide.steps.isNotEmpty()) { "${guide.oem} has no steps" }
                guide.steps.filter { it.target == SettingsTarget.COMPONENT }.forEach {
                    require(it.component?.contains('/') == true) { "${guide.oem} '${it.title}': COMPONENT needs package/activity" }
                }
            }
        }
    }
}
