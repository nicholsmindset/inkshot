package com.deenhustle.app

import android.app.Activity
import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.deenhustle.app.core.plus.Entitlement
import com.deenhustle.app.core.plus.OwnedPurchase
import com.deenhustle.app.core.plus.PlusFeature
import com.deenhustle.app.core.plus.PlusKind
import com.deenhustle.app.core.plus.PlusOption
import com.deenhustle.app.core.plus.PlusProducts
import com.deenhustle.app.data.PlusStore
import com.deenhustle.app.plus.PlayBillingGateway
import com.deenhustle.app.plus.PlusContent
import com.deenhustle.app.plus.PlusLockedCard
import com.deenhustle.app.plus.PlusMessage
import com.deenhustle.app.plus.PlusOffer
import com.deenhustle.app.plus.PlusRepository
import com.deenhustle.app.plus.PlusUi
import com.deenhustle.app.plus.SupporterCard
import com.deenhustle.app.ui.theme.DeenHustleTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

private class FakePlay : PlayBillingGateway {
    var owned: List<OwnedPurchase>? = emptyList()
    val acknowledged = mutableListOf<String>()
    override val purchaseUpdates = MutableSharedFlow<Unit>()
    override suspend fun queryOwned() = owned
    override suspend fun queryOffers() = listOf(PlusOffer(PlusOption.YEARLY, "S$24.98"))
    override suspend fun acknowledge(purchaseToken: String): Boolean { acknowledged += purchaseToken; return true }
    override suspend fun launch(activity: Activity, option: PlusOption) = true
}

private class TestClock(var now: Instant) : Clock { override fun now() = now }

/** The Plus rules wired to a real on-device cache and a fake Google Play. */
class PlusRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val clock = TestClock(Instant.parse("2026-11-29T03:00:00Z"))
    private val play = FakePlay()
    private val store by lazy { PlusStore(PreferenceDataStoreFactory.create(scope = scope) { tmp.root.resolve("plus.preferences_pb") }, clock) }
    private val repo by lazy { PlusRepository(play, store, clock, testUnlock = false) }

    @After fun tearDown() = scope.cancel()

    @Test
    fun aNewPurchaseIsAcknowledgedAndUnlocksPlus() = runBlocking {
        play.owned = listOf(OwnedPurchase(PlusProducts.SUBSCRIPTION, "t1", purchased = true, acknowledged = false))
        assertTrue(repo.refresh())
        assertEquals(listOf("t1"), play.acknowledged)
        assertEquals(PlusKind.SUBSCRIPTION, store.entitlement.first().kind)
        assertTrue(repo.isUnlocked(PlusFeature.CALENDAR_GUARD))
    }

    @Test
    fun withoutPlayTheCacheStandsForThirtyDays() = runBlocking {
        play.owned = listOf(OwnedPurchase(PlusProducts.SUBSCRIPTION, "t1", purchased = true, acknowledged = true))
        repo.refresh()
        play.owned = null // offline / no Play Store
        clock.now += 29.days
        assertFalse(repo.refresh())
        assertTrue(repo.active.first())
        clock.now += 2.days
        assertFalse(repo.active.first())
    }

    @Test
    fun aRefundOrCancellationReportedByPlayRemovesPlus() = runBlocking {
        play.owned = listOf(OwnedPurchase(PlusProducts.LIFETIME, "t2", purchased = true, acknowledged = true))
        repo.refresh()
        assertTrue(repo.active.first())
        play.owned = emptyList()
        repo.refresh()
        assertEquals(Entitlement.NONE, store.entitlement.first())
        assertFalse(repo.active.first())
    }

    @Test
    fun firstSeenIsRecordedOnce() = runBlocking {
        store.markFirstSeen()
        val first = store.prompts.first().firstSeenMillis
        clock.now += 5.days
        store.markFirstSeen()
        assertEquals(first, store.prompts.first().firstSeenMillis)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PlusUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun nonMembersSeePlayPricesAndCanBuy() {
        var bought: PlusOption? = null
        val offers = listOf(PlusOffer(PlusOption.MONTHLY, "S$2.98"), PlusOffer(PlusOption.YEARLY, "S$24.98"), PlusOffer(PlusOption.LIFETIME, "S$59.98"))
        compose.setContent { DeenHustleTheme { PlusContent(PlusUi(offers = offers, loading = false), onBuy = { bought = it }) } }
        compose.onNodeWithText("Everything you rely on stays free", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Yearly · S$24.98").performScrollTo().performClick()
        assertEquals(PlusOption.YEARLY, bought)
        compose.onNodeWithText("Lifetime, one payment · S$59.98").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun withoutPlayTheScreenSaysSoInsteadOfShowingPrices() {
        compose.setContent { DeenHustleTheme { PlusContent(PlusUi(loading = false)) } }
        compose.onNodeWithText("Google Play isn't available right now", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun membersSeeThanksAndCanManageTheirSubscription() {
        var managed = false
        compose.setContent { DeenHustleTheme { PlusContent(PlusUi(active = true, kind = PlusKind.SUBSCRIPTION, loading = false, message = PlusMessage.RESTORED), onManage = { managed = true }) } }
        compose.onNodeWithText("You're a Plus member").assertIsDisplayed()
        compose.onNodeWithText("Plus restored.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Manage subscription").performScrollTo().performClick()
        assertTrue(managed)
    }

    @Test
    fun lockedCardAndSupporterCardOfferPlusWithoutBlocking() {
        var opened = 0
        var optedOut = false
        compose.setContent {
            DeenHustleTheme {
                androidx.compose.foundation.layout.Column {
                    PlusLockedCard(PlusFeature.CALENDAR_GUARD) { opened++ }
                    SupporterCard(onOpenPlus = { opened++ }, onDismiss = {}, onOptOut = { optedOut = true })
                }
            }
        }
        compose.onNodeWithText("Calendar guard", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Don't ask again").performClick()
        assertTrue(optedOut)
        compose.onNodeWithText("It has no ads and no tracking", substring = true).assertIsDisplayed()
        assertEquals(0, opened)
    }
}
