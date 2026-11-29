package com.deenhustle.app.core.plus

import kotlinx.serialization.Serializable
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Deen Hustle Plus (v2 Prompt 12). The promise stays free: MUIS times, adhan, qibla, tracker, widgets
 * and Ramadan mode are never behind the paywall. Plus only unlocks the extras listed in [PlusFeature].
 */
enum class PlusFeature(val available: Boolean) {
    /** v2 Prompt 13. */
    CALENDAR_GUARD(available = true),
    /** v2 Prompt 16. */
    HUSTLE_BLOCKS(available = false),
    /** v2 Prompt 17. */
    WEAR_OS(available = false),
}

/** Play Console product IDs. Create exactly these (see docs/plus.md). */
object PlusProducts {
    /** One subscription with two base plans. */
    const val SUBSCRIPTION = "deen_hustle_plus"
    const val BASE_PLAN_MONTHLY = "monthly"
    const val BASE_PLAN_YEARLY = "yearly"
    /** One-time, non-consumable. */
    const val LIFETIME = "deen_hustle_plus_lifetime"
}

/** What the user can buy. Prices always come from Play, never hard-coded. */
enum class PlusOption { MONTHLY, YEARLY, LIFETIME }

@Serializable
enum class PlusKind { SUBSCRIPTION, LIFETIME }

/**
 * What Play last told us, cached on the phone so Plus works offline. [verifiedAt] is when Play last
 * confirmed it. A subscription is trusted for [SUBSCRIPTION_GRACE] after that; lifetime forever,
 * until Play reports it gone (refund/revoke).
 */
@Serializable
data class Entitlement(
    val kind: PlusKind? = null,
    val verifiedAtMillis: Long = 0,
    /** Play's purchase token, only to recognise the same purchase again. Never leaves the device. */
    val purchaseToken: String? = null,
) {
    val verifiedAt: Instant get() = Instant.fromEpochMilliseconds(verifiedAtMillis)

    fun isActive(now: Instant): Boolean = when (kind) {
        null -> false
        PlusKind.LIFETIME -> true
        PlusKind.SUBSCRIPTION -> now - verifiedAt <= SUBSCRIPTION_GRACE
    }

    companion object {
        /** Offline grace: Play is re-asked on every app start, so this only matters with no Play access. */
        val SUBSCRIPTION_GRACE: Duration = 30.days
        val NONE = Entitlement()
    }
}

/** A purchase as Play reports it, reduced to what the rules need. */
data class OwnedPurchase(
    val productId: String,
    val purchaseToken: String,
    /** Only PURCHASED grants Plus; PENDING (e.g. cash at a convenience store) waits. */
    val purchased: Boolean,
    val acknowledged: Boolean,
)

object PlusRules {
    /**
     * The new cache after Play answered with [owned]. Lifetime wins over a subscription. If Play could
     * not be reached, the caller keeps the old cache instead of calling this.
     */
    fun fromPlay(owned: List<OwnedPurchase>, now: Instant): Entitlement {
        val granted = owned.filter { it.purchased }
        val lifetime = granted.firstOrNull { it.productId == PlusProducts.LIFETIME }
        val sub = granted.firstOrNull { it.productId == PlusProducts.SUBSCRIPTION }
        val pick = lifetime?.let { PlusKind.LIFETIME to it } ?: sub?.let { PlusKind.SUBSCRIPTION to it } ?: return Entitlement.NONE
        return Entitlement(pick.first, now.toEpochMilliseconds(), pick.second.purchaseToken)
    }

    /** Purchases Play will refund after 3 days unless acknowledged. */
    fun needsAcknowledging(owned: List<OwnedPurchase>): List<OwnedPurchase> =
        owned.filter { it.purchased && !it.acknowledged && it.productId in setOf(PlusProducts.SUBSCRIPTION, PlusProducts.LIFETIME) }

    fun isUnlocked(@Suppress("UNUSED_PARAMETER") feature: PlusFeature, entitlement: Entitlement, now: Instant): Boolean =
        entitlement.isActive(now)
}

/**
 * The gentle "support Deen Hustle" card. At most [MAX_PER_YEAR] in any 365 days, at least [MIN_GAP]
 * apart, never in the first [QUIET_START] after install, never to Plus members, never once the user
 * said "don't ask again".
 */
@Serializable
data class SupporterPromptState(
    val firstSeenMillis: Long = 0,
    val shownMillis: List<Long> = emptyList(),
    val optedOut: Boolean = false,
)

object SupporterPrompts {
    const val MAX_PER_YEAR = 3
    val MIN_GAP: Duration = 60.days
    val QUIET_START: Duration = 14.days
    private val YEAR: Duration = 365.days

    fun shouldShow(state: SupporterPromptState, plusActive: Boolean, now: Instant): Boolean {
        if (plusActive || state.optedOut || state.firstSeenMillis == 0L) return false
        if (now - Instant.fromEpochMilliseconds(state.firstSeenMillis) < QUIET_START) return false
        val shown = state.shownMillis.map { Instant.fromEpochMilliseconds(it) }
        if (shown.count { now - it < YEAR } >= MAX_PER_YEAR) return false
        val last = shown.maxOrNull() ?: return true
        return now - last >= MIN_GAP
    }

    /** Record a showing; keep only the last year's. */
    fun recordShown(state: SupporterPromptState, now: Instant): SupporterPromptState =
        state.copy(shownMillis = (state.shownMillis + now.toEpochMilliseconds()).filter { now - Instant.fromEpochMilliseconds(it) < YEAR })
}
