package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.CampaignType
import com.example.model.MarketingPlatform
import com.example.model.MarketingPost
import com.example.model.ShopProfile
import com.example.model.UiState
import com.example.util.PosterShareHelper
import com.example.viewmodel.DukaanViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavedPostsScreen(
    viewModel: DukaanViewModel,
    onOpenInPoster: (MarketingPost) -> Unit,
    onNavigateToStudio: () -> Unit
) {
    val context = LocalContext.current
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val detailsRevision by viewModel.savedDetailsRevision.collectAsStateWithLifecycle()
    val shopState by viewModel.shopProfileState.collectAsStateWithLifecycle()
    val shopProfile: ShopProfile? = (shopState as? UiState.Success)?.data

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var selectedPlatform by rememberSaveable { mutableStateOf<MarketingPlatform?>(null) }

    var confirmDelete by rememberSaveable { mutableStateOf<String?>(null) }
    confirmDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete campaign?") },
            text = { Text("This removes the saved campaign and its photo from this device.") },
            confirmButton = { TextButton(onClick = { viewModel.deletePost(id); confirmDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } }
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search saved posts or hashtags…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("saved_search_input")
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !favoritesOnly && selectedPlatform == null,
                        onClick = {
                            favoritesOnly = false
                            selectedPlatform = null
                        },
                        label = { Text("All") }
                    )
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        label = { Text("Favorites") },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Star,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    MarketingPlatform.entries.forEach { platform ->
                        FilterChip(
                            selected = selectedPlatform == platform,
                            onClick = {
                                selectedPlatform = if (selectedPlatform == platform) null else platform
                            },
                            label = { Text(platform.label) }
                        )
                    }
                }
            }

            when (val state = postsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val filtered = state.data.filter { post ->
                        val matchesFav = !favoritesOnly || post.favorite
                        val matchesPlatform = selectedPlatform == null || post.platform == selectedPlatform?.name
                        val q = searchQuery.trim().lowercase()
                        val matchesQuery = q.isEmpty() ||
                            post.title.lowercase().contains(q) ||
                            post.caption.lowercase().contains(q) ||
                            post.hashtags.any { it.lowercase().contains(q) }
                        matchesFav && matchesPlatform && matchesQuery
                    }

                    if (filtered.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_campaigns),
                                contentDescription = "No saved campaigns illustration",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(20.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = if (state.data.isEmpty()) "No saved campaigns yet" else "No matching campaigns",
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Generate your first WhatsApp, Instagram, or storefront offer in the Studio tab and save it here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onNavigateToStudio,
                                modifier = Modifier.testTag("saved_empty_create_button")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Create Post")
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.id }) { post ->
                                val platformLabel = MarketingPlatform.fromRaw(post.platform).label
                                val campaignLabel = CampaignType.fromRaw(post.campaignType).label
                                val details by produceState<com.example.local.SavedPostDetails?>(null, post.id, detailsRevision) {
                                    value = viewModel.readSavedPostDetails(post.id)
                                }
                                var showDetails by remember(post.id) { mutableStateOf(false) }
                                val sections = details?.sections().orEmpty()
                                if (showDetails && sections.isNotEmpty()) {
                                    AlertDialog(
                                        onDismissRequest = { showDetails = false },
                                        title = { Text("Saved AI content") },
                                        text = {
                                            Column(
                                                Modifier.verticalScroll(rememberScrollState()),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text("Stored on this device.", style = MaterialTheme.typography.bodySmall)
                                                sections.forEach { (label, value) ->
                                                    Text(label, style = MaterialTheme.typography.titleSmall)
                                                    Text(value)
                                                    TextButton(onClick = {
                                                        PosterShareHelper.copyToClipboard(context, label, value + "\n\n" + PosterShareHelper.ATTRIBUTION)
                                                        viewModel.notifyMessage("$label copied.")
                                                    }) { Text("Copy $label") }
                                                }
                                            }
                                        },
                                        confirmButton = { TextButton({ showDetails = false }) { Text("Close") } }
                                    )
                                }

                                ElevatedCard(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.elevatedCardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("saved_post_card_${post.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    shape = CircleShape
                                                ) {
                                                    Text(
                                                        text = platformLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                    )
                                                }
                                                Text(
                                                    text = campaignLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            IconButton(
                                                onClick = { viewModel.toggleFavorite(post) },
                                                modifier = Modifier.testTag("favorite_toggle_${post.id}")
                                            ) {
                                                Icon(
                                                    imageVector = if (post.favorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                                    contentDescription = if (post.favorite) "Remove from favorites" else "Add to favorites",
                                                    tint = if (post.favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        Text(
                                            text = post.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )

                                        Text(
                                            text = post.caption,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 4,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        if (sections.isNotEmpty()) {
                                            TextButton(
                                                onClick = { showDetails = true },
                                                modifier = Modifier.testTag("saved_ai_details")
                                            ) { Text("View AI content") }
                                        }
                                        if (post.hashtags.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                post.hashtags.take(4).forEach { tag ->
                                                    Text(tag, style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary)

                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(
                                                    onClick = { onOpenInPoster(post) }
                                                ) {
                                                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Poster")
                                                }
                                                IconButton(
                                                    onClick = {
                                                        val copyText = PosterShareHelper.formatShareableCopy(
                                                            title = post.title,
                                                            caption = post.caption,
                                                            callToAction = post.callToAction,
                                                            hashtags = post.hashtags,
                                                            shopName = post.shopNameSnapshot.ifBlank { shopProfile?.shopName.orEmpty() },
                                                            contactPhone = shopProfile?.contactPhone.orEmpty()
                                                        )
                                                        PosterShareHelper.copyToClipboard(context, "DukaanPost Copy", copyText)
                                                        viewModel.notifyMessage("Copied to clipboard!")
                                                    }
                                                ) {
                                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy caption")
                                                }
                                                IconButton(
                                                    onClick = {
                                                        val shareText = PosterShareHelper.formatShareableCopy(
                                                            title = post.title,
                                                            caption = post.caption,
                                                            callToAction = post.callToAction,
                                                            hashtags = post.hashtags,
                                                            shopName = post.shopNameSnapshot.ifBlank { shopProfile?.shopName.orEmpty() },
                                                            contactPhone = shopProfile?.contactPhone.orEmpty()
                                                        )
                                                        PosterShareHelper.shareTextOnly(context, shareText, post.title)
                                                    }
                                                ) {
                                                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Share campaign")
                                                }
                                            }

                                            IconButton(
                                                onClick = { confirmDelete = post.id },
                                                modifier = Modifier.testTag("delete_post_${post.id}")
                                            ) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Delete saved campaign",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

