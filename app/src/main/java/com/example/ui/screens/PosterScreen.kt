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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import com.example.util.PosterVideoExporter
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import com.example.util.PosterFormat
import android.graphics.Bitmap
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
    val attachedBitmap by viewModel.draftBitmap.collectAsStateWithLifecycle()
    val localState by viewModel.workspaceState.collectAsStateWithLifecycle()
    val logo = remember(localState.brand.logo) { viewModel.workspace.bitmap(localState.brand.logo) }
    val shopState by viewModel.shopProfileState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSavingPost.collectAsStateWithLifecycle()
    val shopProfile: ShopProfile? = (shopState as? UiState.Success)?.data

    val scope = rememberCoroutineScope()
    var exportingVideo by remember { mutableStateOf(false) }
    var format by rememberSaveable { mutableStateOf(PosterFormat.PORTRAIT) }
    var pendingExport by remember { mutableStateOf<Bitmap?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val image = pendingExport
        pendingExport = null
        if (uri != null && image != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
                } ?: error("Unable to open file")
            }.onSuccess { viewModel.notifyMessage("Poster downloaded successfully.") }
             .onFailure { viewModel.notifyMessage("Could not save poster.") }
        }
    }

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
            val shopDisplayName = shopProfile?.shopName?.ifBlank { null } ?: "My Local Dukaan"
            val cityDisplay = shopProfile?.city.orEmpty()
            val phoneDisplay = shopProfile?.contactPhone.orEmpty()
            val preview = remember(currentDraft, shopDisplayName, cityDisplay, phoneDisplay, attachedBitmap, format, logo) {
                PosterShareHelper.renderPosterBitmap(
                    shopDisplayName, cityDisplay, phoneDisplay, currentDraft.offerBadge,
                    currentDraft.title, currentDraft.callToAction, currentDraft.posterTheme, attachedBitmap, format, logo
                )
            }
            val copyText = PosterShareHelper.formatShareableCopy(
                currentDraft.title, currentDraft.caption, currentDraft.callToAction,
                currentDraft.hashtags, shopDisplayName, phoneDisplay, localState.brand.website, localState.brand.social
            )

            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Preview & export", style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    PosterFormat.entries.forEach { choice ->
                        FilterChip(selected = format == choice, onClick = { format = choice }, label = { Text(choice.label) })
                    }
                }
                Image(
                    bitmap = preview.asImageBitmap(),
                    contentDescription = "Exact exported poster preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().aspectRatio(format.width.toFloat() / format.height).clip(RoundedCornerShape(18.dp))
                )
                Text("Review your product details before sharing. Your customer's photo is not altered.", style = MaterialTheme.typography.bodySmall)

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

                        OutlinedTextField(
                            value = currentDraft.caption,
                            onValueChange = { viewModel.updateCurrentDraft(caption = it.take(2000)) },
                            label = { Text("Caption / video script") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(onClick = {
                            pendingExport = preview
                            export.launch("DukaanPost-${System.currentTimeMillis()}.png")
                        }, modifier = Modifier.fillMaxWidth()) { Text("Download PNG") }
                        OutlinedButton(
                            enabled = !exportingVideo,
                            onClick = {
                                exportingVideo = true
                                scope.launch {
                                    try {
                                        val slides = viewModel.selectedExportPhotos().map { photo ->
                                            PosterShareHelper.renderPosterBitmap(shopDisplayName, cityDisplay, phoneDisplay, currentDraft.offerBadge, currentDraft.title, currentDraft.callToAction, currentDraft.posterTheme, photo, PosterFormat.STORY, logo)
                                        }.ifEmpty { listOf(PosterShareHelper.renderPosterBitmap(shopDisplayName, cityDisplay, phoneDisplay, currentDraft.offerBadge, currentDraft.title, currentDraft.callToAction, currentDraft.posterTheme, attachedBitmap, PosterFormat.STORY, logo)) }
                                        val file = try { withTimeout(100_000) { PosterVideoExporter.exportSlides(context, slides) } } finally { slides.forEach { it.recycle() } }
                                        PosterShareHelper.shareFile(context, file, "video/mp4", copyText)
                                    } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                                        viewModel.notifyMessage("Video export timed out. Try again.")
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        viewModel.notifyMessage("Video export failed on this device.")
                                    } finally {
                                        exportingVideo = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (exportingVideo) "Exporting video…" else "Create vertical video") }
                        Text("Silent 7-second poster clip or multi-photo slideshow for Status, Reels or Shorts. AI script is available in the caption; this is not full-motion AI video.", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = {
                            runCatching {
                                PosterShareHelper.openCalendarReminder(context, currentDraft.title, currentDraft.platform.label, copyText)
                            }.onFailure { viewModel.notifyMessage("No calendar app is available.") }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Set posting reminder in calendar") }
                        Text("You'll choose the date and time in your calendar. This does not publish automatically.", style = MaterialTheme.typography.bodySmall)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    runCatching { PosterShareHelper.sharePoster(context, preview, copyText) }
                                        .onSuccess { viewModel.notifyMessage("Share opened. Confirm your post in the selected app.") }
                                        .onFailure { viewModel.notifyMessage("Unable to share poster.") }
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

