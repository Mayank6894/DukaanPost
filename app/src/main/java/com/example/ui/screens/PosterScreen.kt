package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.PosterTheme
import com.example.model.ShopProfile
import com.example.model.UiState
import com.example.util.PosterShareHelper
import com.example.viewmodel.DukaanViewModel

@Composable
fun PosterScreen(
    viewModel: DukaanViewModel,
    onNavigateToStudio: () -> Unit
) {
    val context = LocalContext.current
    val draft by viewModel.selectedDraft.collectAsStateWithLifecycle()
    val attachedBitmap by viewModel.attachedBitmap.collectAsStateWithLifecycle()
    val shopState by viewModel.shopProfileState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSavingPost.collectAsStateWithLifecycle()
    val shopProfile: ShopProfile? = (shopState as? UiState.Success)?.data

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val currentDraft = draft
        if (currentDraft == null) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_campaigns),
                    contentDescription = "Empty poster studio illustration",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(20.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Your Poster Studio is ready",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Generate a campaign in the Studio tab or open any saved post to design and share a high-res store poster.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onNavigateToStudio,
                    modifier = Modifier.testTag("poster_empty_to_studio_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Go to Studio")
                }
            }
        } else {
            val (gradStart, gradEnd, badgeBg, badgeFg) = when (currentDraft.posterTheme) {
                PosterTheme.TERRACOTTA -> PosterPalette(Color(0xFFC84B31), Color(0xFF7D2314), Color(0xFFFFEBC8), Color(0xFF3A2300))
                PosterTheme.SAFFRON -> PosterPalette(Color(0xFFE89B2D), Color(0xFFB86209), Color(0xFF1E2640), Color.White)
                PosterTheme.INDIGO -> PosterPalette(Color(0xFF1E2640), Color(0xFF0E1324), Color(0xFFF6BD60), Color(0xFF2B1B00))
                PosterTheme.EMERALD -> PosterPalette(Color(0xFF1B7A57), Color(0xFF0D4D36), Color(0xFFFFF3D6), Color(0xFF28200A))
            }
            val shopDisplayName = shopProfile?.shopName?.ifBlank { null } ?: "My Local Dukaan"
            val cityDisplay = shopProfile?.city.orEmpty()
            val phoneDisplay = shopProfile?.contactPhone.orEmpty()

            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Live Poster Preview Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(listOf(gradStart, gradEnd)))
                        .padding(18.dp)
                ) {
                    Surface(
                        color = Color(0xFFFFFBF5),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = shopDisplayName.uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = gradStart
                            )

                            if (currentDraft.offerBadge.isNotBlank()) {
                                Surface(
                                    color = badgeBg,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = currentDraft.offerBadge.uppercase(),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeFg,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            if (attachedBitmap != null) {
                                Image(
                                    bitmap = attachedBitmap!!.asImageBitmap(),
                                    contentDescription = "Poster product photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            }

                            Text(
                                text = currentDraft.title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color(0xFF1C1917)
                            )

                            if (currentDraft.callToAction.isNotBlank()) {
                                Text(
                                    text = currentDraft.callToAction,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color(0xFF57534E)
                                )
                            }

                            Surface(
                                color = gradStart,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val footerText = listOf(phoneDisplay, cityDisplay)
                                    .filter { it.isNotBlank() }
                                    .joinToString("  •  ")
                                    .ifBlank { "Visit us today • DukaanPost" }
                                Text(
                                    text = footerText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                // Theme Swatch Picker
                ElevatedCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Customize Poster",
                            style = MaterialTheme.typography.titleMedium
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PosterTheme.entries.forEach { theme ->
                                val swatchColor = when (theme) {
                                    PosterTheme.TERRACOTTA -> Color(0xFFC84B31)
                                    PosterTheme.SAFFRON -> Color(0xFFE89B2D)
                                    PosterTheme.INDIGO -> Color(0xFF1E2640)
                                    PosterTheme.EMERALD -> Color(0xFF1B7A57)
                                }
                                val isSelected = currentDraft.posterTheme == theme
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .then(
                                            if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                            else Modifier
                                        )
                                        .clickable {
                                            viewModel.updateCurrentDraft(posterTheme = theme)
                                        }
                                        .testTag("poster_theme_${theme.name.lowercase()}")
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = "${theme.label} selected",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = currentDraft.offerBadge,
                            onValueChange = { viewModel.updateCurrentDraft(offerBadge = it.take(30)) },
                            label = { Text("Offer Badge") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = currentDraft.title,
                            onValueChange = { viewModel.updateCurrentDraft(title = it.take(100)) },
                            label = { Text("Poster Headline") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = currentDraft.callToAction,
                            onValueChange = { viewModel.updateCurrentDraft(callToAction = it.take(160)) },
                            label = { Text("Call to Action") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    PosterShareHelper.renderAndSharePoster(
                                        context = context,
                                        shopName = shopDisplayName,
                                        city = cityDisplay,
                                        contactPhone = phoneDisplay,
                                        offerBadge = currentDraft.offerBadge,
                                        headline = currentDraft.title,
                                        callToAction = currentDraft.callToAction,
                                        caption = currentDraft.caption,
                                        hashtags = currentDraft.hashtags,
                                        theme = currentDraft.posterTheme,
                                        productBitmap = attachedBitmap
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("share_poster_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Share Poster")
                            }

                            FilledTonalButton(
                                onClick = { viewModel.saveDraftToLibrary(currentDraft) },
                                enabled = !isSaving,
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("poster_save_button")
                            ) {
                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

private data class PosterPalette(
    val start: Color,
    val end: Color,
    val badgeBg: Color,
    val badgeFg: Color
)
