package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.android.billingclient.api.*
import com.example.BuildConfig
import com.google.firebase.functions.FirebaseFunctions
import java.security.MessageDigest

private const val PRO_PRODUCT = "dukaanpost_pro_monthly"

@Composable
fun PlansScreen(userId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var status by remember { mutableStateOf("Checking Play test catalog…") }
    var product by remember { mutableStateOf<ProductDetails?>(null) }
    var offer by remember { mutableStateOf<ProductDetails.SubscriptionOfferDetails?>(null) }
    var client by remember { mutableStateOf<BillingClient?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun verify(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) {
            status = "Purchase pending. Restore after payment completes."
            busy = false
            return
        }
        busy = true
        FirebaseFunctions.getInstance("asia-south1").getHttpsCallable("verifyTestSubscription")
            .call(mapOf("purchaseToken" to purchase.purchaseToken))
            .addOnSuccessListener { status = "Test purchase verified. No live Pro access granted."; busy = false }
            .addOnFailureListener { status = "Test verification failed. Check backend configuration or restore."; busy = false }
    }
    DisposableEffect(userId) {
        if (!BuildConfig.BILLING_TEST_ENABLED) {
            onDispose { }
        } else {
            val billing = BillingClient.newBuilder(context)
                .setListener { result, purchases ->
                    busy = false
                    if (result.responseCode == BillingClient.BillingResponseCode.OK && !purchases.isNullOrEmpty()) {
                        purchases.filter { PRO_PRODUCT in it.products }.forEach { verify(it) }
                    } else status = if (result.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) "Purchase cancelled." else "Play purchase unavailable."
                }
                .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
                .enableAutoServiceReconnection()
                .build()
            client = billing
            billing.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode != BillingClient.BillingResponseCode.OK) { status = "Play Billing not ready."; return }
                    val query = QueryProductDetailsParams.newBuilder().setProductList(listOf(
                        QueryProductDetailsParams.Product.newBuilder().setProductId(PRO_PRODUCT)
                            .setProductType(BillingClient.ProductType.SUBS).build()
                    )).build()
                    billing.queryProductDetailsAsync(query) { response, details ->
                        val p = details.productDetailsList.firstOrNull { it.productId == PRO_PRODUCT }
                        val o = p?.subscriptionOfferDetails?.firstOrNull {
                            it.offerId == null && it.pricingPhases.pricingPhaseList.size == 1 &&
                                it.pricingPhases.pricingPhaseList.first().billingPeriod == "P1M" &&
                                it.pricingPhases.pricingPhaseList.first().recurrenceMode == ProductDetails.RecurrenceMode.INFINITE_RECURRING
                        }
                        product = p
                        offer = o
                        status = if (response.responseCode == BillingClient.BillingResponseCode.OK && o != null) "Test catalog ready." else "No eligible monthly test plan configured."
                    }
                }
                override fun onBillingServiceDisconnected() { status = "Play disconnected; try again later." }
            })
            onDispose { billing.endConnection() }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TextButton(onClick = onBack) { Text("Back") }
        Text("Plans & billing", style = MaterialTheme.typography.headlineMedium)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Free beta", style = MaterialTheme.typography.headlineSmall)
                Text("AI campaigns • posters • saved drafts • short-video exports")
                Text("Your current plan. No subscription or ad SDK enabled.")
            }
        }
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("DukaanPost Pro", style = MaterialTheme.typography.titleLarge)
                Text("Planned: higher AI limits, more templates and advanced marketing tools. Pricing and benefits will be confirmed before launch.")
                if (!BuildConfig.BILLING_TEST_ENABLED) {
                    Text("Not yet available for purchase.")
                } else {
                    Text("Developer test only — use a configured Play license tester and a test payment method. Never use a real payment method.")
                    val phase = offer?.pricingPhases?.pricingPhaseList?.firstOrNull()
                    if (phase != null) Text("${phase.formattedPrice} / month (Play test catalog)")
                    Button(enabled = product != null && offer != null && !busy && context is Activity, onClick = {
                        val p = product ?: return@Button
                        val o = offer ?: return@Button
                        val activity = context as? Activity ?: return@Button
                        val account = MessageDigest.getInstance("SHA-256").digest(userId.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
                        val params = BillingFlowParams.newBuilder().setObfuscatedAccountId(account).setProductDetailsParamsList(listOf(
                            BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(p).setOfferToken(o.offerToken).build()
                        )).build()
                        val result = client?.launchBillingFlow(activity, params)
                        status = if (result?.responseCode == BillingClient.BillingResponseCode.OK) "Complete the test purchase in Play." else "Unable to open Play purchase."
                    }) { Text("Test subscription") }
                    OutlinedButton(enabled = !busy && client?.isReady == true, onClick = {
                        client?.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()) { result, purchases ->
                            val matches = purchases.filter { PRO_PRODUCT in it.products }
                            if (result.responseCode == BillingClient.BillingResponseCode.OK && matches.isNotEmpty()) matches.forEach { verify(it) }
                            else status = "No restorable test subscription found."
                        }
                    }) { Text("Restore test purchase") }
                    Text(status)
                }
            }
        }
        PlanCatalogPanel()
        if (!BuildConfig.OFFLINE_PREVIEW) { OwnerAppCheckPanel(); OwnerAdMobPanel() }
        LegalInfoLinks()
    }
}
