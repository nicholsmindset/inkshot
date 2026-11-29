package com.deenhustle.app.plus

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.deenhustle.app.core.plus.OwnedPurchase
import com.deenhustle.app.core.plus.PlusOption
import com.deenhustle.app.core.plus.PlusProducts
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** A price Play showed us for one [PlusOption], already formatted in the user's currency. */
data class PlusOffer(val option: PlusOption, val formattedPrice: String)

/**
 * The only door to Google Play Billing (v2 Prompt 12). Everything goes through the Play Store app on
 * the phone; Deen Hustle itself never calls a server. Kept small so the rules can be tested with a fake.
 */
interface PlayBillingGateway {
    /** Fires when a purchase finishes or changes while the app is open. */
    val purchaseUpdates: SharedFlow<Unit>

    /** Everything Play says this account owns, or null if Play could not be reached. */
    suspend fun queryOwned(): List<OwnedPurchase>?

    /** Prices for the options Play has; empty if Play is unavailable or the products aren't set up. */
    suspend fun queryOffers(): List<PlusOffer>

    suspend fun acknowledge(purchaseToken: String): Boolean

    /** Opens Play's purchase sheet. False if it could not be opened. */
    suspend fun launch(activity: Activity, option: PlusOption): Boolean
}

@Singleton
class PlayBilling @Inject constructor(@param:ApplicationContext private val context: Context) : PlayBillingGateway {

    private val updates = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    override val purchaseUpdates: SharedFlow<Unit> = updates.asSharedFlow()

    private val client: BillingClient by lazy {
        BillingClient.newBuilder(context)
            .setListener { result, _ -> if (result.responseCode == BillingResponseCode.OK) updates.tryEmit(Unit) }
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build()
    }

    private val connectLock = Mutex()
    private var details: Map<String, ProductDetails> = emptyMap()

    private suspend fun ready(): Boolean = connectLock.withLock {
        if (client.isReady) return@withLock true
        val done = CompletableDeferred<Boolean>()
        try {
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) { done.complete(result.responseCode == BillingResponseCode.OK) }
                override fun onBillingServiceDisconnected() { done.complete(false) }
            })
        } catch (e: Exception) {
            Log.w(TAG, "Billing unavailable", e)
            return@withLock false
        }
        done.await()
    }

    override suspend fun queryOwned(): List<OwnedPurchase>? {
        if (!ready()) return null
        val all = mutableListOf<OwnedPurchase>()
        for (type in listOf(ProductType.SUBS, ProductType.INAPP)) {
            val done = CompletableDeferred<List<Purchase>?>()
            client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(type).build()) { r, list ->
                done.complete(if (r.responseCode == BillingResponseCode.OK) list else null)
            }
            val list = done.await() ?: return null // a partial answer must not wipe the cache
            list.forEach { p ->
                p.products.forEach { id ->
                    all += OwnedPurchase(id, p.purchaseToken, p.purchaseState == Purchase.PurchaseState.PURCHASED, p.isAcknowledged)
                }
            }
        }
        return all
    }

    override suspend fun queryOffers(): List<PlusOffer> {
        if (!ready()) return emptyList()
        val found = mutableMapOf<String, ProductDetails>()
        for ((id, type) in listOf(PlusProducts.SUBSCRIPTION to ProductType.SUBS, PlusProducts.LIFETIME to ProductType.INAPP)) {
            val done = CompletableDeferred<List<ProductDetails>>()
            val params = QueryProductDetailsParams.newBuilder()
                .setProductList(listOf(QueryProductDetailsParams.Product.newBuilder().setProductId(id).setProductType(type).build()))
                .build()
            client.queryProductDetailsAsync(params) { r, result ->
                done.complete(if (r.responseCode == BillingResponseCode.OK) result.productDetailsList else emptyList())
            }
            done.await().forEach { found[it.productId] = it }
        }
        details = found
        return PlusOption.entries.mapNotNull { option -> priceOf(option)?.let { PlusOffer(option, it) } }
    }

    private fun basePlan(option: PlusOption): ProductDetails.SubscriptionOfferDetails? {
        val planId = when (option) {
            PlusOption.MONTHLY -> PlusProducts.BASE_PLAN_MONTHLY
            PlusOption.YEARLY -> PlusProducts.BASE_PLAN_YEARLY
            PlusOption.LIFETIME -> return null
        }
        // The base plan itself (no offer id): no trials or discounts the user didn't ask about.
        return details[PlusProducts.SUBSCRIPTION]?.subscriptionOfferDetails?.firstOrNull { it.basePlanId == planId && it.offerId == null }
    }

    private fun priceOf(option: PlusOption): String? = when (option) {
        PlusOption.LIFETIME -> details[PlusProducts.LIFETIME]?.oneTimePurchaseOfferDetails?.formattedPrice
        else -> basePlan(option)?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice
    }

    override suspend fun acknowledge(purchaseToken: String): Boolean {
        if (!ready()) return false
        val done = CompletableDeferred<Boolean>()
        client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchaseToken).build()) {
            done.complete(it.responseCode == BillingResponseCode.OK)
        }
        return done.await()
    }

    override suspend fun launch(activity: Activity, option: PlusOption): Boolean {
        if (!ready()) return false
        if (details.isEmpty()) queryOffers()
        val params = when (option) {
            PlusOption.LIFETIME -> details[PlusProducts.LIFETIME]?.let { BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(it).build() }
            else -> {
                val product = details[PlusProducts.SUBSCRIPTION]
                val offer = basePlan(option)
                if (product != null && offer != null) {
                    BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product).setOfferToken(offer.offerToken).build()
                } else null
            }
        } ?: return false
        val result = client.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(params)).build())
        return result.responseCode == BillingResponseCode.OK
    }

    private companion object { const val TAG = "PlayBilling" }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BillingModule {
    @Binds abstract fun bindGateway(impl: PlayBilling): PlayBillingGateway
}
