package com.deenhustle.app.core.give

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The "Give" card (v2 Prompt 15): a hand-off to a giving page in the phone's browser. The app never
 * fetches it. Lives in `content/give.json`; while [GiveLink.url] is empty the card is hidden.
 * No claims about rewards or rulings here (CLAUDE.md #4): only the partner's own name and description.
 */
@Serializable
data class GiveLink(
    /** Partner name shown on the card, e.g. "Hastras". */
    val name: String = "",
    /** One plain sentence describing what the money does, written or approved by the partner. */
    val description: String = "",
    /** https only. Empty = card hidden. */
    val url: String = "",
) {
    val enabled: Boolean get() = url.isNotBlank()
}

@Serializable
data class GiveContent(val source: String, val hastras: GiveLink = GiveLink()) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): GiveContent = json.decodeFromString<GiveContent>(text).also { validate(it) }

        fun validate(c: GiveContent) {
            require(c.source.isNotBlank()) { "give.json needs a source" }
            val l = c.hastras
            if (l.enabled) {
                require(l.url.startsWith("https://")) { "Give link must be https: ${l.url}" }
                require(l.name.isNotBlank() && l.description.isNotBlank()) { "Give link needs a name and description" }
            }
        }
    }
}

/** "Pay it forward": a Plus member shares the app. Play Store link only; nothing personal is added. */
object PayItForward {
    fun playStoreUrl(packageName: String) = "https://play.google.com/store/apps/details?id=$packageName"
}
