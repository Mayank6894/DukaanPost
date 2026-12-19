package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun LegalInfoLinks() {
    var open by remember { mutableStateOf<String?>(null) }
    val portal = stringResource(R.string.legal_site_url).trimEnd('/')
    val handler = LocalUriHandler.current
    val supportEmail = stringResource(R.string.support_email)
    var linkError by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        TextButton(onClick = { linkError = false; open = "Privacy policy" }) { Text("Privacy policy") }
        TextButton(onClick = { linkError = false; open = "Terms of use" }) { Text("Terms") }
        TextButton(onClick = { linkError = false; open = "Account & support" }) { Text("Help") }
    }
    open?.let { title ->
        val details = when (title) {
            "Privacy policy" -> """DukaanPost uses Google sign-in to identify your account. Your shop details, generated campaigns and submitted content reports are stored in your private cloud account. When you request generation, the non-personal product brief and chosen photo are sent to Google Firebase AI Logic. Saved shop name, phone, location and tagline are not automatically sent. The free Gemini API may use inputs and outputs to improve services, including review by people. Photos saved with campaigns remain on this device. Exports may be shared with other apps only when you choose. Only submit non-personal, non-confidential product information; do not submit names, phone numbers, faces, customer details, identity documents or payment information.

AI Connect prepares prompts and, only at your request, shares selected product information and photos with the external Gemini app or browser. You submit the request under your own Google account. Gemini's separate privacy notice and activity controls apply. DukaanPost cannot read your Gemini chats or subscription. Imported images, raw response history, drafts and extra saved AI content remain on this device; clearing app data or uninstalling can remove them.

We use account data to provide the app, secure access, save campaigns and review AI reports. We do not include an ad SDK or paid purchase flow in the free beta. AI output can contain mistakes; review it before posting.

You can delete saved campaigns individually or request permanent deletion from My Shop. Files already exported outside DukaanPost and posts shared to third parties are under your control. See our published policy for contact, specific retention and processing details."""
            "Terms of use" -> """Use DukaanPost for lawful business promotion. You must have rights to use uploaded photos, trademarks and content. Do not generate misleading, discriminatory, unlawful or harmful material. Verify prices, stock, delivery terms, claims and offers before sharing. Generated material is not guaranteed accurate or exclusive. Posting and any sales remain your responsibility.

The free beta is provided for evaluation and may have usage limits or service interruptions. No subscriptions are charged in the beta. Report unsafe or incorrect AI results using Report AI content."""
            else -> """In My Shop, you can delete your DukaanPost account after verifying your Google account. This removes cloud shop details, campaigns and reports, and local saved photos from this device. Downloaded files and posts already published elsewhere remain outside the app.

If you cannot access the app, email support from your registered email address to request account deletion. Do not send passwords, OTPs or API keys."""
        }
        AlertDialog(onDismissRequest = { open = null }, title = { Text(title) },
            text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(details, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                Text("Contact: $supportEmail", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = {
                    linkError = runCatching { handler.openUri("mailto:$supportEmail?subject=DukaanPost%20support") }.isFailure
                }) { Text("Email support") }
                if (linkError) Text("Could not open the link. Copy the address or try another browser.", color = MaterialTheme.colorScheme.error)
                if (portal.startsWith("https://")) {
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { linkError = runCatching { handler.openUri(portal + when(title) {
                        "Privacy policy" -> "/privacy.html"
                        "Terms of use" -> "/terms.html"
                        else -> "/delete-account.html"
                    }) }.isFailure }) { Text("Open full published information") }
                } else {
                    Spacer(Modifier.height(8.dp))
                    Text("Beta: public support URL is not configured yet.", style = MaterialTheme.typography.bodySmall)
                }
            } }, confirmButton = { TextButton(onClick = { open = null }) { Text("Close") } })
    }
}
