package com.example.billing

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object SubscriptionCatalog {
    const val PRODUCT_PRO_MONTHLY = "reversegap_pro_monthly"
    const val PRODUCT_PRO_ANNUAL = "reversegap_pro_annual"
    const val PRODUCT_EDUCATOR_MONTHLY = "reversegap_educator_monthly"

    val allSubscriptionIds = listOf(
        PRODUCT_PRO_MONTHLY,
        PRODUCT_PRO_ANNUAL,
        PRODUCT_EDUCATOR_MONTHLY,
    )
}

data class BillingUiState(
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val isPurchasing: Boolean = false,
    val storePricesByProductId: Map<String, String> = emptyMap(),
    val activeProductIds: Set<String> = emptySet(),
    val statusMessage: String? = null,
    val billingUnavailableReason: String? = null,
) {
    val hasActivePro: Boolean
        get() = activeProductIds.isNotEmpty()
}

class BillingManager(context: Context) {
    private companion object {
        const val TAG = "ReverseGapBilling"
    }

    private val _state = MutableStateFlow(BillingUiState())
    val state: StateFlow<BillingUiState> = _state.asStateFlow()

    private val cachedProducts = mutableMapOf<String, ProductDetails>()

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                _state.value = _state.value.copy(isPurchasing = false, statusMessage = null)
                if (!purchases.isNullOrEmpty()) {
                    handlePurchases(purchases)
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _state.value = _state.value.copy(isPurchasing = false, statusMessage = null)
            }
            else -> {
                Log.w(TAG, "Billing update code=${billingResult.responseCode}: ${billingResult.debugMessage}")
                _state.value = _state.value.copy(
                    isPurchasing = false,
                    statusMessage = billingResult.debugMessage.ifBlank {
                        "Google Play Billing returned code ${billingResult.responseCode}"
                    },
                )
            }
        }
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()
        )
        .build()

    fun startConnectionIfNeeded() {
        if (billingClient.isReady || _state.value.isConnecting) return
        _state.value = _state.value.copy(isConnecting = true, billingUnavailableReason = null)
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    _state.value = _state.value.copy(
                        isConnected = true,
                        isConnecting = false,
                        billingUnavailableReason = null,
                    )
                    querySubscriptionProducts()
                    refreshPurchases()
                } else {
                    Log.w(TAG, "Play Billing setup unavailable (${billingResult.responseCode}): ${billingResult.debugMessage}")
                    _state.value = _state.value.copy(
                        isConnected = false,
                        isConnecting = false,
                        billingUnavailableReason = billingResult.debugMessage.ifBlank {
                            "Billing service unavailable (${billingResult.responseCode})"
                        },
                    )
                }
            }

            override fun onBillingServiceDisconnected() {
                _state.value = _state.value.copy(isConnected = false, isConnecting = false)
            }
        })
    }

    fun querySubscriptionProducts() {
        if (!billingClient.isReady) {
            startConnectionIfNeeded()
            return
        }
        val productList = SubscriptionCatalog.allSubscriptionIds.map { id ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(id)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, queryProductDetailsResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val priceMap = mutableMapOf<String, String>()
                cachedProducts.clear()
                queryProductDetailsResult.productDetailsList.forEach { details ->
                    cachedProducts[details.productId] = details
                    val formatted = details.subscriptionOfferDetails
                        ?.firstOrNull()
                        ?.pricingPhases
                        ?.pricingPhaseList
                        ?.firstOrNull()
                        ?.formattedPrice
                    if (!formatted.isNullOrBlank()) {
                        priceMap[details.productId] = formatted
                    }
                }
                _state.value = _state.value.copy(storePricesByProductId = priceMap)
            } else {
                Log.w(TAG, "Product details query failed: ${billingResult.debugMessage}")
            }
        }
    }

    fun refreshPurchases() {
        if (!billingClient.isReady) {
            startConnectionIfNeeded()
            return
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                handlePurchases(purchases)
            } else {
                _state.value = _state.value.copy(
                    statusMessage = billingResult.debugMessage.ifBlank {
                        "Unable to query purchases (${billingResult.responseCode})"
                    }
                )
            }
        }
    }

    private fun handlePurchases(purchases: List<Purchase>) {
        val active = mutableSetOf<String>()
        purchases.forEach { purchase ->
            if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                active.addAll(purchase.products)
                if (!purchase.isAcknowledged) {
                    val ackParams = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    billingClient.acknowledgePurchase(ackParams) { ackResult ->
                        if (ackResult.responseCode != BillingClient.BillingResponseCode.OK) {
                            Log.w(TAG, "Acknowledge failed: ${ackResult.debugMessage}")
                        }
                    }
                }
            }
        }
        _state.value = _state.value.copy(activeProductIds = active)
    }

    fun launchSubscriptionPurchase(activity: Activity?, productId: String) {
        if (activity == null) {
            _state.value = _state.value.copy(statusMessage = "Unable to launch Google Play Billing outside an Activity.")
            return
        }
        if (!billingClient.isReady) {
            startConnectionIfNeeded()
            _state.value = _state.value.copy(
                statusMessage = "Google Play Billing is not connected on this device yet."
            )
            return
        }
        val details = cachedProducts[productId]
        val offerToken = details?.subscriptionOfferDetails?.firstOrNull()?.offerToken
        if (details == null || offerToken.isNullOrBlank()) {
            _state.value = _state.value.copy(
                statusMessage = "Subscription product '$productId' is not active in Google Play Console yet."
            )
            return
        }

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()

        _state.value = _state.value.copy(isPurchasing = true, statusMessage = null)
        val launchResult = billingClient.launchBillingFlow(activity, flowParams)
        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.value = _state.value.copy(
                isPurchasing = false,
                statusMessage = launchResult.debugMessage.ifBlank {
                    "Could not open Google Play checkout (${launchResult.responseCode})"
                },
            )
        }
    }

    fun clearStatusMessage() {
        _state.value = _state.value.copy(statusMessage = null)
    }

    fun endConnection() {
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }
}
