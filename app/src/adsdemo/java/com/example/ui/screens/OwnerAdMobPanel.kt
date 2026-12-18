package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.auth.findActivity
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.google.firebase.auth.FirebaseAuth

private const val SAMPLE_BANNER = "ca-app-pub-3940256099942544/6300978111"

/** Separate owner-only demo build; no live advertiser, payout, or production ID. */
@Composable
internal fun OwnerAdMobPanel() {
    val context = LocalContext.current
    val activity = context.findActivity() ?: return
    val user = FirebaseAuth.getInstance().currentUser
    if (user?.isEmailVerified != true || !user.email.equals(context.getString(R.string.support_email), ignoreCase = true)) return
    val consent = remember(context) { UserMessagingPlatform.getConsentInformation(context) }
    var status by remember { mutableStateOf("Demo ads are off. No earnings or live ads.") }
    var busy by remember { mutableStateOf(false) }
    var active by remember { mutableStateOf(true) }
    var banner by remember { mutableStateOf<AdView?>(null) }
    var privacyOptions by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        active = true
        onDispose { active = false; banner?.destroy() }
    }
    fun requestDemo() {
        if (!active || busy || banner != null) return
        busy = true; status = "Checking ad privacy choices…"
        consent.requestConsentInfoUpdate(activity, ConsentRequestParameters.Builder().build(), {
            if (!active) return@requestConsentInfoUpdate
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                if (!active) return@loadAndShowConsentFormIfRequired
                privacyOptions = consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                if (error != null || !consent.canRequestAds()) {
                    busy = false; status = "Ad consent is unavailable. No ad requested. Configure AdMob privacy messages before production."
                } else {
                    MobileAds.initialize(activity) {
                        activity.runOnUiThread {
                            if (!active || banner != null) return@runOnUiThread
                            val view = AdView(activity).apply {
                                setAdSize(AdSize.BANNER)
                                adUnitId = SAMPLE_BANNER
                                adListener = object : AdListener() {
                                    override fun onAdLoaded() { if (active) { status = "Google demo banner loaded. No revenue."; busy = false } }
                                    override fun onAdFailedToLoad(error: LoadAdError) { if (active) { status = "Demo ad unavailable (code ${error.code}). Retry later."; busy = false; banner?.destroy(); banner = null } }
                                }
                            }
                            banner = view
                            view.loadAd(AdRequest.Builder().build())
                        }
                    }
                }
            }
        }, {
            if (active) { busy = false; status = "Privacy check failed. No ad requested." }
        })
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Owner AdMob sandbox", style = MaterialTheme.typography.titleMedium)
            Text("Optional Google demo banner only. Google may process device and consent data for this test. No real billing or revenue.")
            Text(status)
            Button(enabled = !busy && banner == null, onClick = ::requestDemo) { Text("Check consent & load demo ad") }
            banner?.let { view ->
                AndroidView(factory = { view })
                OutlinedButton(onClick = { banner?.destroy(); banner = null; busy = false; status = "Demo ad closed." }) { Text("Hide demo ad") }
            }
            if (privacyOptions) OutlinedButton(onClick = {
                banner?.destroy(); banner = null; busy = false
                UserMessagingPlatform.showPrivacyOptionsForm(activity) { status = "Privacy options updated. Request a new demo only if allowed." }
            }) { Text("Ad privacy options") }
        }
    }
}
