package com.deenhustle.app.core

import com.deenhustle.app.core.plus.Entitlement
import com.deenhustle.app.core.plus.OwnedPurchase
import com.deenhustle.app.core.plus.PlusFeature
import com.deenhustle.app.core.plus.PlusKind
import com.deenhustle.app.core.plus.PlusProducts
import com.deenhustle.app.core.plus.PlusRules
import com.deenhustle.app.core.plus.SupporterPromptState
import com.deenhustle.app.core.plus.SupporterPrompts
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class PlusTest {
    private val t0 = Instant.parse("2026-11-29T03:00:00Z")
    private fun p(id: String, purchased: Boolean = true, ack: Boolean = true, token: String = "tok-$id") = OwnedPurchase(id, token, purchased, ack)

    @Test
    fun noPurchasesMeansNoPlus() {
        val e = PlusRules.fromPlay(emptyList(), t0)
        assertEquals(Entitlement.NONE, e)
        assertFalse(e.isActive(t0))
        PlusFeature.entries.forEach { assertFalse(PlusRules.isUnlocked(it, e, t0)) }
    }

    @Test
    fun subscriptionIsCachedForThirtyDaysOffline() {
        val e = PlusRules.fromPlay(listOf(p(PlusProducts.SUBSCRIPTION)), t0)
        assertEquals(PlusKind.SUBSCRIPTION, e.kind)
        assertTrue(e.isActive(t0 + 30.days))
        assertFalse(e.isActive(t0 + 30.days + 1.days))
    }

    @Test
    fun lifetimeNeverExpiresAndWinsOverASubscription() {
        val e = PlusRules.fromPlay(listOf(p(PlusProducts.SUBSCRIPTION), p(PlusProducts.LIFETIME)), t0)
        assertEquals(PlusKind.LIFETIME, e.kind)
        assertEquals("tok-${PlusProducts.LIFETIME}", e.purchaseToken)
        assertTrue(e.isActive(t0 + 3650.days))
    }

    @Test
    fun pendingPurchasesDoNotGrantPlusAndAreNotAcknowledged() {
        val owned = listOf(p(PlusProducts.LIFETIME, purchased = false, ack = false))
        assertFalse(PlusRules.fromPlay(owned, t0).isActive(t0))
        assertTrue(PlusRules.needsAcknowledging(owned).isEmpty())
    }

    @Test
    fun onlyUnacknowledgedPlusPurchasesNeedAcknowledging() {
        val owned = listOf(p(PlusProducts.SUBSCRIPTION, ack = false), p(PlusProducts.LIFETIME), p("something_else", ack = false))
        assertEquals(listOf(PlusProducts.SUBSCRIPTION), PlusRules.needsAcknowledging(owned).map { it.productId })
    }

    @Test
    fun unknownProductsAreIgnored() {
        assertFalse(PlusRules.fromPlay(listOf(p("old_tip_jar")), t0).isActive(t0))
    }

    // --- Supporter prompts ---

    private val installed = SupporterPromptState(firstSeenMillis = t0.toEpochMilliseconds())

    @Test
    fun quietForTheFirstTwoWeeks() {
        assertFalse(SupporterPrompts.shouldShow(installed, false, t0 + 13.days))
        assertTrue(SupporterPrompts.shouldShow(installed, false, t0 + 14.days))
    }

    @Test
    fun neverForPlusMembersOrAfterOptOutOrWithoutAnInstallDate() {
        assertFalse(SupporterPrompts.shouldShow(installed, plusActive = true, now = t0 + 100.days))
        assertFalse(SupporterPrompts.shouldShow(installed.copy(optedOut = true), false, t0 + 100.days))
        assertFalse(SupporterPrompts.shouldShow(SupporterPromptState(), false, t0 + 100.days))
    }

    @Test
    fun atMostThreeInAnyYearAndSixtyDaysApart() {
        var s = installed
        var now = t0 + 14.days
        val shownAt = mutableListOf<Instant>()
        // Walk a day at a time for two years, showing whenever allowed.
        repeat(730) {
            if (SupporterPrompts.shouldShow(s, false, now)) {
                s = SupporterPrompts.recordShown(s, now); shownAt += now
            }
            now += 1.days
        }
        shownAt.zipWithNext().forEach { (a, b) -> assertTrue(b - a >= 60.days) }
        shownAt.forEach { start -> assertTrue(shownAt.count { it >= start && it - start < 365.days } <= 3) }
        assertTrue(shownAt.size >= 3)
    }

    @Test
    fun aYearOfThreeShowingsBlocksTheFourth() {
        val s = installed.copy(shownMillis = listOf(20, 90, 160).map { (t0 + it.days).toEpochMilliseconds() })
        assertFalse(SupporterPrompts.shouldShow(s, false, t0 + 300.days))
        assertTrue(SupporterPrompts.shouldShow(s, false, t0 + 385.days)) // the first fell out of the 365-day window
    }

    @Test
    fun recordShownDropsShowingsOlderThanAYear() {
        val s = installed.copy(shownMillis = listOf(t0.toEpochMilliseconds()))
        assertEquals(listOf((t0 + 400.days).toEpochMilliseconds()), SupporterPrompts.recordShown(s, t0 + 400.days).shownMillis)
    }
}
