package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.credentials.ClearCredentialStateRequest
import com.example.auth.reauthenticateCurrentGoogleUser
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.signOut
import com.example.model.BrandTone
import com.example.model.PostLanguage
import com.example.model.ShopProfile
import com.example.model.UiState
import com.example.viewmodel.DukaanViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

private val SUGGESTED_CATEGORIES = listOf(
    "Bakery & Cafe",
    "Clothing Boutique",
    "Kirana & Grocery",
    "Salon & Wellness",
    "Electronics",
    "Home & Decor",
    "Restaurant"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShopProfileScreen(
    viewModel: DukaanViewModel,
    onSaved: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val user = if (com.example.BuildConfig.OFFLINE_PREVIEW) null else Firebase.auth.currentUser
    var confirmAccountDelete by rememberSaveable { mutableStateOf(false) }
    var deletingAccount by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    if (confirmAccountDelete || deletingAccount) {
        AlertDialog(
            onDismissRequest = { if (!deletingAccount) confirmAccountDelete = false },
            title = { Text(if (deletingAccount) "Deleting account…" else "Permanently delete account?") },
            text = {
                Text(if (deletingAccount) "Keep the app open. Your Google account confirmation and network connection are required."
                    else "Your saved campaigns, shop profile, submitted reports and app account will be deleted. Exports you already shared or downloaded are not removed. This cannot be undone.")
            },
            confirmButton = {
                if (!deletingAccount) TextButton(onClick = {
                    deletingAccount = true
                    deleteError = null
                    scope.launch {
                        try {
                            val deletingUser = Firebase.auth.currentUser ?: error("Sign in first.")
                            reauthenticateCurrentGoogleUser(context, credentialManager)
                            viewModel.deleteOwnedAccountData()
                            runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
                            deletingUser.delete().await()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            deleteError = "Account deletion did not finish. Some data may have been removed. Sign in and retry."
                        } finally {
                            deletingAccount = false
                            confirmAccountDelete = false
                        }
                    }
                }) { Text("Verify and delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                if (!deletingAccount) TextButton(onClick = { confirmAccountDelete = false }) { Text("Cancel") }
            }
        )
    }

    val shopState by viewModel.shopProfileState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSavingProfile.collectAsStateWithLifecycle()

    var shopName by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var city by rememberSaveable { mutableStateOf("") }
    var tagline by rememberSaveable { mutableStateOf("") }
    var contactPhone by rememberSaveable { mutableStateOf("") }
    var preferredLanguage by rememberSaveable { mutableStateOf(PostLanguage.ENGLISH) }
    var brandTone by rememberSaveable { mutableStateOf(BrandTone.WARM_LOCAL) }
    var hydrated by rememberSaveable { mutableStateOf(false) }

    val loadedProfile = (shopState as? UiState.Success)?.data
    LaunchedEffect(loadedProfile) {
        if (!hydrated && loadedProfile != null) {
            shopName = loadedProfile.shopName
            category = loadedProfile.category
            city = loadedProfile.city
            tagline = loadedProfile.tagline
            contactPhone = loadedProfile.contactPhone
            preferredLanguage = PostLanguage.fromLabel(loadedProfile.preferredLanguage)
            brandTone = BrandTone.fromLabel(loadedProfile.brandTone)
            hydrated = true
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ElevatedCard(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "My Dukaan Brand Kit",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    Text(
                        text = "Your shop details personalize every AI-generated post and appear on your shareable posters.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (shopState is UiState.Error) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = (shopState as UiState.Error).message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = shopName,
                        onValueChange = { shopName = it.take(60) },
                        label = { Text("Shop / Business Name *") },
                        placeholder = { Text("e.g., Asha Sweets & Bakery") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shop_name_input")
                    )

                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it.take(40) },
                        label = { Text("Business Category (optional)") },
                        placeholder = { Text("e.g., Bakery & Cafe") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shop_category_input")
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SUGGESTED_CATEGORIES.forEach { preset ->
                            FilterChip(
                                selected = category.equals(preset, ignoreCase = true),
                                onClick = { category = preset },
                                label = { Text(preset) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it.take(60) },
                        label = { Text("Neighborhood / City") },
                        placeholder = { Text("e.g., Indiranagar, Bengaluru") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it.take(30) },
                        label = { Text("WhatsApp / Order Phone") },
                        placeholder = { Text("e.g., +91 98765 43210") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = tagline,
                        onValueChange = { tagline = it.take(120) },
                        label = { Text("Shop Tagline / Specialty") },
                        placeholder = { Text("e.g., Freshly baked everyday with pure ingredients") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "Default Post Language",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PostLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = preferredLanguage == lang,
                                onClick = { preferredLanguage = lang },
                                label = { Text(lang.label) }
                            )
                        }
                    }

                    Text(
                        text = "Default Brand Voice",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BrandTone.entries.forEach { tone ->
                            FilterChip(
                                selected = brandTone == tone,
                                onClick = { brandTone = tone },
                                label = { Text(tone.label) }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (shopName.trim().length < 2 || (category.isNotBlank() && category.trim().length < 2)) {
                                viewModel.notifyMessage("Enter a shop name of at least 2 characters. Category is optional.")
                                return@Button
                            }
                            viewModel.saveShopProfile(
                                ShopProfile(
                                    shopName = shopName,
                                    category = category.trim().ifBlank { "General retail" },
                                    city = city,
                                    tagline = tagline,
                                    contactPhone = contactPhone,
                                    preferredLanguage = preferredLanguage.label,
                                    brandTone = brandTone.label
                                ), onSaved
                            )
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_shop_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Saving…")
                        } else {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Shop Profile")
                        }
                    }
                }
            }

            // Account & Sign Out Card
            if (!com.example.BuildConfig.OFFLINE_PREVIEW) {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Column {
                            Text(
                                text = user?.displayName?.ifBlank { null } ?: "Google Account",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = user?.email.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { signOut(credentialManager, scope) },
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }
            }

            Text("Account & privacy", style = MaterialTheme.typography.titleLarge)
            LegalInfoLinks()
            deleteError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            TextButton(onClick = { confirmAccountDelete = true }, enabled = !deletingAccount) {
                Text("Delete my DukaanPost account", color = MaterialTheme.colorScheme.error)
            }
            } else { Text("Offline preview: shop profile stays on this device. No Google sign-in or live AI.") }
            Text("Free Gemini may use your non-personal product brief and selected photo to improve services. Do not include personal or confidential details. Saved shop contact details are not sent automatically. Saved copy and shop details are stored in Firestore. Editable drafts, product library, logos, photos and campaign reminders are stored locally under your account. Voice input uses the device speech service and may be processed by that provider online. Background removal processes the photo on the device; the first model download needs a connection.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

