package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.AiGenState
import com.example.model.BrandTone
import com.example.model.CampaignType
import com.example.model.MarketingPlatform
import com.example.model.PostLanguage
import com.example.model.ShopProfile
import com.example.model.UiState
import com.example.util.PosterShareHelper
import com.example.viewmodel.DukaanViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    viewModel: DukaanViewModel,
    onOpenPoster: () -> Unit,
    onOpenShopProfile: () -> Unit
) {
    val context = LocalContext.current
    val shopState by viewModel.shopProfileState.collectAsStateWithLifecycle()
    val genState by viewModel.generationState.collectAsStateWithLifecycle()
    val ideasState by viewModel.ideasState.collectAsStateWithLifecycle()
    val attachedBitmap by viewModel.attachedBitmap.collectAsStateWithLifecycle()
    val isSavingPost by viewModel.isSavingPost.collectAsStateWithLifecycle()

    val shopProfile: ShopProfile? = (shopState as? UiState.Success)?.data

    var briefText by rememberSaveable { mutableStateOf("") }
    var confirmedOffer by rememberSaveable { mutableStateOf("") }
    var selectedMask by rememberSaveable { mutableStateOf(1 shl MarketingPlatform.WHATSAPP.ordinal) }
    val selectedPlatforms = MarketingPlatform.entries.filter { selectedMask and (1 shl it.ordinal) != 0 }
    val drafts by viewModel.drafts.collectAsStateWithLifecycle()
    val generationNote by viewModel.generationNote.collectAsStateWithLifecycle()
    val busy = genState is AiGenState.Loading || genState is AiGenState.Streaming
    var selectedCampaign by rememberSaveable { mutableStateOf(CampaignType.PRODUCT_SPOTLIGHT) }
    var selectedLanguage by rememberSaveable { mutableStateOf(PostLanguage.ENGLISH) }
    var selectedTone by rememberSaveable { mutableStateOf(BrandTone.WARM_LOCAL) }
    var initializedFromProfile by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(shopProfile) {
        if (!initializedFromProfile && shopProfile != null) {
            selectedLanguage = PostLanguage.fromLabel(shopProfile.preferredLanguage)
            selectedTone = BrandTone.fromLabel(shopProfile.brandTone)
            initializedFromProfile = true
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bitmap: Bitmap? = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val largest = maxOf(info.size.width, info.size.height)
                        if (largest > 1600) {
                            val scale = 1600f / largest
                            decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
                        }
                        decoder.isMutableRequired = true
                    }
                } else {
                    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
                    context.contentResolver.openInputStream(uri)?.use {
                        android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
                    }
                }
            } catch (_: Exception) {
                null
            }
            if (bitmap != null) {
                viewModel.setAttachedBitmap(bitmap)
            } else {
                viewModel.notifyMessage("Unable to load selected image.")
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Shop Banner Card
            ElevatedCard(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box {
                    Image(
                        painter = painterResource(id = R.drawable.img_dukaan_hero),
                        contentDescription = "Storefront banner",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(108.dp),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(108.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        androidx.compose.ui.graphics.Color(0xFF17234A).copy(alpha = 0.92f),
                                        androidx.compose.ui.graphics.Color(0xFF17234A).copy(alpha = 0.70f)
                                    )
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .align(Alignment.CenterStart),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = shopProfile?.shopName?.ifBlank { null } ?: "Set Up Your Dukaan",
                                style = MaterialTheme.typography.titleLarge,
                                color = androidx.compose.ui.graphics.Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (shopProfile != null) {
                                    listOf(shopProfile.category, shopProfile.city)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • ")
                                } else {
                                    "Add your shop name & tone for tailored posts"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onOpenShopProfile,
                            modifier = Modifier.testTag("setup_shop_cta")
                        ) {
                            Icon(
                                Icons.Rounded.Storefront,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (shopProfile == null) "Setup" else "Edit")
                        }
                    }
                }
            }

            // Quick AI Campaign Ideas Strip
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.fillMaxWidth()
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.TipsAndUpdates,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "Need inspiration?",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        TextButton(
                            onClick = { viewModel.sparkWeeklyIdeas() },
                            enabled = ideasState !is UiState.Loading,
                            modifier = Modifier.testTag("spark_ideas_button")
                        ) {
                            if (ideasState is UiState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text("Spark 3 Ideas")
                        }
                    }

                    when (val state = ideasState) {
                        is UiState.Error -> {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        is UiState.Success -> {
                            if (state.data.isEmpty()) {
                                Text(
                                    text = "Tap 'Spark 3 Ideas' to get tailored promos for your store category.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    state.data.forEach { idea ->
                                        OutlinedCard(
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .width(220.dp)
                                                .clickable {
                                                    briefText = idea.promptSummary
                                                    confirmedOffer = ""
                                                    selectedMask = 1 shl idea.platform.ordinal
                                                    selectedCampaign = idea.campaignType
                                                }
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "${idea.platform.label} • ${idea.campaignType.label}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = idea.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = idea.promptSummary,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        UiState.Loading -> {
                            Text(
                                text = "Brainstorming local promos…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Main Campaign Generator Card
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
                    Text(
                        text = "Create once. Reach everywhere.",
                        style = MaterialTheme.typography.titleLarge
                    )

                    OutlinedTextField(
                        value = briefText,
                        onValueChange = { briefText = it },
                        label = { Text("What are you promoting today?") },
                        placeholder = { Text("Product, price, confirmed offer, stock or expiry (optional)") },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offer_prompt_input")
                    )

                    OutlinedTextField(
                        value = confirmedOffer,
                        onValueChange = { confirmedOffer = it.take(30) },
                        label = { Text("Exact offer / price (optional)") },
                        placeholder = { Text("e.g. ₹499 or 20% OFF") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        supportingText = { Text("Copied exactly onto your poster. Leave blank for no offer badge.") }
                    )

                    // Optional Product Photo Attachment (Zero-Permission Android Photo Picker)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("pick_photo_button")
                        ) {
                            Icon(
                                Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (attachedBitmap == null) "Attach Product Photo" else "Change Photo")
                        }

                        if (attachedBitmap != null) {
                            Box {
                                Image(
                                    bitmap = attachedBitmap!!.asImageBitmap(),
                                    contentDescription = "Selected product photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                    shape = CircleShape,
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    IconButton(
                                        onClick = { viewModel.setAttachedBitmap(null) },
                                        modifier = Modifier.testTag("remove_photo_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Remove product photo",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "Choose platforms (select more than one)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MarketingPlatform.entries.forEach { platform ->
                            FilterChip(
                                selected = platform in selectedPlatforms,
                                onClick = { selectedMask = selectedMask xor (1 shl platform.ordinal) },
                                enabled = !busy,
                                label = { Text(platform.label) }
                            )
                        }
                    }

                    Text(
                        text = "Campaign Goal",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CampaignType.entries.forEach { type ->
                            FilterChip(
                                selected = selectedCampaign == type,
                                onClick = { selectedCampaign = type },
                                label = { Text(type.label) }
                            )
                        }
                    }

                    Text(
                        text = "Language & Voice",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PostLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = selectedLanguage == lang,
                                onClick = { selectedLanguage = lang },
                                label = { Text(lang.label) }
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BrandTone.entries.forEach { tone ->
                            FilterChip(
                                selected = selectedTone == tone,
                                onClick = { selectedTone = tone },
                                label = { Text(tone.label) }
                            )
                        }
                    }

                    Text("AI processes your brief and selected photo with Google Firebase AI. Nothing is published until you share it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(
                        onClick = {
                            viewModel.generateCampaign(
                                brief = briefText,
                                confirmedOffer = confirmedOffer,
                                platforms = selectedPlatforms,
                                campaignType = selectedCampaign,
                                language = selectedLanguage,
                                tone = selectedTone
                            )
                        },
                        enabled = !busy && selectedPlatforms.isNotEmpty(),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("generate_button")
                    ) {
                        when (val state = genState) {
                            is AiGenState.Loading -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Crafting campaign…")
                            }
                            is AiGenState.Streaming -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Writing your campaign…")
                            }
                            else -> {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Generate ${selectedPlatforms.size} campaign(s)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                }
            }

            if (generationNote.isNotBlank()) {
                Text(generationNote, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Error State
            AnimatedVisibility(visible = genState is AiGenState.Error) {
                val err = (genState as? AiGenState.Error)?.message.orEmpty()
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Could not generate campaign",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Generated Campaign Output Card
            val successDraft = (genState as? AiGenState.Success)?.draft
            if (successDraft != null) {
                ElevatedCard(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generated_result_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Your campaigns", style = MaterialTheme.typography.titleLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            drafts.forEach { draft ->
                                FilterChip(
                                    selected = successDraft.platform == draft.platform,
                                    onClick = { viewModel.selectGeneratedDraft(draft.platform) },
                                    label = { Text(draft.platform.label) }
                                )
                            }
                        }
                        Text("Review all prices, offers and details before sharing.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = successDraft.offerBadge.ifBlank { successDraft.campaignType.label },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            Text(
                                text = "${successDraft.platform.label} • ${successDraft.language.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Text(
                            text = successDraft.title,
                            style = MaterialTheme.typography.headlineSmall
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = successDraft.caption,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(14.dp)
                            )
                        }

                        if (successDraft.callToAction.isNotBlank()) {
                            Text(
                                text = "CTA: ${successDraft.callToAction}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (successDraft.hashtags.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                successDraft.hashtags.forEach { tag ->
                                    Text(tag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }

                        if (successDraft.marketingTip.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        Icons.Rounded.Lightbulb,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = successDraft.marketingTip,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }

                        // Action Buttons Row
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    viewModel.selectGeneratedDraft(successDraft.platform)
                                    onOpenPoster()
                                },
                                modifier = Modifier.testTag("preview_poster_button")
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Poster Studio")
                            }

                            FilledTonalButton(
                                onClick = {
                                    viewModel.selectGeneratedDraft(successDraft.platform)
                                    viewModel.saveDraftToLibrary(successDraft)
                                },
                                enabled = !isSavingPost,
                                modifier = Modifier.testTag("save_post_button")
                            ) {
                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isSavingPost) "Saving…" else "Save")
                            }

                            OutlinedButton(
                                onClick = {
                                    val copyText = PosterShareHelper.formatShareableCopy(
                                        title = successDraft.title,
                                        caption = successDraft.caption,
                                        callToAction = successDraft.callToAction,
                                        hashtags = successDraft.hashtags,
                                        shopName = shopProfile?.shopName.orEmpty(),
                                        contactPhone = shopProfile?.contactPhone.orEmpty()
                                    )
                                    PosterShareHelper.copyToClipboard(context, "DukaanPost Copy", copyText)
                                    viewModel.notifyMessage("Caption copied to clipboard!")
                                },
                                modifier = Modifier.testTag("copy_caption_button")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy")
                            }

                            OutlinedButton(
                                onClick = {
                                    val shareText = PosterShareHelper.formatShareableCopy(
                                        title = successDraft.title,
                                        caption = successDraft.caption,
                                        callToAction = successDraft.callToAction,
                                        hashtags = successDraft.hashtags,
                                        shopName = shopProfile?.shopName.orEmpty(),
                                        contactPhone = shopProfile?.contactPhone.orEmpty()
                                    )
                                    PosterShareHelper.shareTextOnly(context, shareText, successDraft.title)
                                },
                                modifier = Modifier.testTag("share_text_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

