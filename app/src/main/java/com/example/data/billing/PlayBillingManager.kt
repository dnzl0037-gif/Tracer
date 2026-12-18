package com.example.data.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.example.BuildConfig
import com.example.core.AppConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BillingUiState(
    val isPlayBillingReady: Boolean = false,
    val monthlyPriceLabel: String = AppConfig.PRICE_MONTHLY_FALLBACK,
    val yearlyPriceLabel: String = AppConfig.PRICE_YEARLY_FALLBACK,
    val monthlyHasTrial: Boolean = true,
    val yearlyHasTrial: Boolean = true,
    val liveProductsLoaded: Boolean = false,
)

class PlayBillingManager(
    context: Context,
    private val onEntitlementVerified: (planTier: String) -> Unit,
    private val onBillingNotice: (message: String) -> Unit,
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _billingState = MutableStateFlow(BillingUiState())
    val billingState: StateFlow<BillingUiState> = _billingState.asStateFlow()

    private val productDetailsMap = mutableMapOf<String, ProductDetails>()

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build(),
        )
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            scope.launch {
                querySubscriptions()
                syncExistingPurchases()
            }
            return
        }
        runCatching {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        _billingState.value = _billingState.value.copy(isPlayBillingReady = true)
                        scope.launch {
                            querySubscriptions()
                            syncExistingPurchases()
                        }
                    } else {
                        Log.w(TAG, "Play Billing setup finished with code ${billingResult.responseCode}: ${billingResult.debugMessage}")
                        _billingState.value = _billingState.value.copy(isPlayBillingReady = false)
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _billingState.value = _billingState.value.copy(isPlayBillingReady = false)
                }
            })
        }.onFailure {
            Log.w(TAG, "Play Billing unavailable in this environment: ${it.message}")
        }
    }

    private suspend fun querySubscriptions() {
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(AppConfig.SUB_PRODUCT_MONTHLY)
                .setProductType(BillingClient.ProductType.SUBS)
                .build(),
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(AppConfig.SUB_PRODUCT_YEARLY)
                .setProductType(BillingClient.ProductType.SUBS)
                .build(),
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        val result = withContext(Dispatchers.IO) {
            billingClient.queryProductDetails(params)
        }
        if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            val details = result.productDetailsList.orEmpty()
            productDetailsMap.clear()
            details.forEach { pd -> productDetailsMap[pd.productId] = pd }

            val monthly = productDetailsMap[AppConfig.SUB_PRODUCT_MONTHLY]
            val yearly = productDetailsMap[AppConfig.SUB_PRODUCT_YEARLY]

            _billingState.value = _billingState.value.copy(
                monthlyPriceLabel = extractPaidPrice(monthly) ?: AppConfig.PRICE_MONTHLY_FALLBACK,
                yearlyPriceLabel = extractPaidPrice(yearly) ?: AppConfig.PRICE_YEARLY_FALLBACK,
                monthlyHasTrial = hasFreeTrialPhase(monthly) ?: true,
                yearlyHasTrial = hasFreeTrialPhase(yearly) ?: true,
                liveProductsLoaded = productDetailsMap.isNotEmpty(),
            )
        }
    }

    fun launchSubscriptionPurchase(
        activity: Activity?,
        planId: String,
        onDebugPreviewFallback: (String) -> Unit,
    ) {
        val pd = productDetailsMap[planId]
        val offerToken = pd?.subscriptionOfferDetails
            ?.firstOrNull { offer -> offer.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L } }
            ?.offerToken
            ?: pd?.subscriptionOfferDetails?.firstOrNull()?.offerToken

        if (billingClient.isReady && activity != null && pd != null && offerToken != null) {
            val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(pd)
                .setOfferToken(offerToken)
                .build()
            val flowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(productParams))
                .build()
            val res = billingClient.launchBillingFlow(activity, flowParams)
            if (res.responseCode != BillingClient.BillingResponseCode.OK) {
                onBillingNotice("Unable to open Google Play checkout (${res.debugMessage.ifBlank { res.responseCode.toString() }}).")
            }
            return
        }

        if (BuildConfig.DEBUG) {
            onDebugPreviewFallback(planId)
        } else {
            onBillingNotice("Google Play Store billing is unavailable right now. Check your Google Play account and connection.")
        }
    }

    suspend fun restoreSubscriptions(): String? {
        if (!billingClient.isReady) {
            startConnection()
            return null
        }
        return syncExistingPurchases()
    }

    private suspend fun syncExistingPurchases(): String? {
        if (!billingClient.isReady) return null
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        val result = withContext(Dispatchers.IO) {
            billingClient.queryPurchasesAsync(params)
        }
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            return null
        }
        val activePurchase = result.purchasesList.firstOrNull {
            it.purchaseState == Purchase.PurchaseState.PURCHASED
        } ?: return null

        acknowledgeIfNeeded(activePurchase)
        val matchedPlan = activePurchase.products.firstOrNull {
            it == AppConfig.SUB_PRODUCT_YEARLY || it == AppConfig.SUB_PRODUCT_MONTHLY
        } ?: AppConfig.SUB_PRODUCT_MONTHLY
        onEntitlementVerified(matchedPlan)
        return matchedPlan
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val list = purchases.orEmpty()
                list.forEach { purchase ->
                    when (purchase.purchaseState) {
                        Purchase.PurchaseState.PURCHASED -> {
                            scope.launch {
                                acknowledgeIfNeeded(purchase)
                                val planId = purchase.products.firstOrNull {
                                    it == AppConfig.SUB_PRODUCT_YEARLY || it == AppConfig.SUB_PRODUCT_MONTHLY
                                } ?: AppConfig.SUB_PRODUCT_MONTHLY
                                onEntitlementVerified(planId)
                            }
                        }
                        Purchase.PurchaseState.PENDING -> {
                            onBillingNotice("Payment is pending confirmation in Google Play. Pro unlocks automatically once completed.")
                        }
                        else -> Unit
                    }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                onBillingNotice("Checkout cancelled. Free mode remains active.")
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                scope.launch {
                    val restored = syncExistingPurchases()
                    if (restored != null) {
                        onBillingNotice("Existing Pro subscription restored.")
                    }
                }
            }
            BillingClient.BillingResponseCode.NETWORK_ERROR,
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE -> {
                onBillingNotice("Google Play connection unavailable. Check your internet connection and try again.")
            }
            else -> {
                Log.w(TAG, "Billing error ${billingResult.responseCode}: ${billingResult.debugMessage}")
                onBillingNotice("Google Play checkout failed (${billingResult.debugMessage.ifBlank { billingResult.responseCode.toString() }}).")
            }
        }
    }

    private suspend fun acknowledgeIfNeeded(purchase: Purchase) {
        if (purchase.isAcknowledged) return
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        withContext(Dispatchers.IO) {
            billingClient.acknowledgePurchase(params)
        }
    }

    private fun extractPaidPrice(details: ProductDetails?): String? {
        val phases = details?.subscriptionOfferDetails
            ?.firstOrNull()
            ?.pricingPhases
            ?.pricingPhaseList
            .orEmpty()
        return phases.lastOrNull { it.priceAmountMicros > 0L }?.formattedPrice
            ?: phases.lastOrNull()?.formattedPrice
    }

    private fun hasFreeTrialPhase(details: ProductDetails?): Boolean? {
        val offers = details?.subscriptionOfferDetails ?: return null
        return offers.any { offer ->
            offer.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L }
        }
    }

    fun endConnection() {
        runCatching { billingClient.endConnection() }
    }

    companion object {
        private const val TAG = "PlayBilling"
    }
}
