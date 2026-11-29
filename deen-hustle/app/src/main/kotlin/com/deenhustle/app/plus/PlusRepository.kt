package com.deenhustle.app.plus

import android.app.Activity
import com.deenhustle.app.core.plus.Entitlement
import com.deenhustle.app.core.plus.PlusFeature
import com.deenhustle.app.core.plus.PlusOption
import com.deenhustle.app.core.plus.PlusRules
import com.deenhustle.app.data.PlusStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Clock

/**
 * Deen Hustle Plus state. Plus status is cached on the phone and refreshed from Play on every start
 * and after every purchase; if Play can't be reached the cache stands (see [Entitlement.isActive]).
 */
@Singleton
class PlusRepository internal constructor(
    private val billing: PlayBillingGateway,
    private val store: PlusStore,
    private val clock: Clock,
    /** Debug (sideloaded test) builds only: Play Billing can't work there, so Plus features are unlocked for testing. */
    val testUnlock: Boolean,
) {
    @Inject constructor(billing: PlayBillingGateway, store: PlusStore, clock: Clock) :
        this(billing, store, clock, testUnlock = com.deenhustle.app.BuildConfig.DEBUG)

    val entitlement: Flow<Entitlement> = store.entitlement

    /** Whether Plus is active now. Re-evaluated by callers that tick (the cache can age out). */
    val active: Flow<Boolean> = store.entitlement.map { testUnlock || it.isActive(clock.now()) }

    suspend fun isUnlocked(feature: PlusFeature): Boolean = testUnlock || PlusRules.isUnlocked(feature, store.entitlement.first(), clock.now())

    /** Ask Play what's owned, acknowledge new purchases, update the cache. Returns false if Play was unreachable. */
    suspend fun refresh(): Boolean {
        val owned = billing.queryOwned() ?: return false
        PlusRules.needsAcknowledging(owned).forEach { billing.acknowledge(it.purchaseToken) }
        store.setEntitlement(PlusRules.fromPlay(owned, clock.now()))
        return true
    }

    suspend fun offers(): List<PlusOffer> = billing.queryOffers()

    suspend fun buy(activity: Activity, option: PlusOption): Boolean = billing.launch(activity, option)

    val purchaseUpdates = billing.purchaseUpdates
}
