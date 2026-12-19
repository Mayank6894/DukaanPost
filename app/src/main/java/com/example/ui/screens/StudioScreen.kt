package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.graphics.Bitmap
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import com.example.local.MAX_CAMPAIGN_PHOTOS
import com.example.local.LocalCampaign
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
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
    onOpenShopProfile: () -> Unit,
    onOpenWorkspace: () -> Unit = {},
    onOpenCalendar: () -> Unit = onOpenWorkspace
) {
    val context = LocalContext.current
    val shopState by viewModel.shopProfileState.collectAsStateWithLifecycle()
    val genState by viewModel.generationState.collectAsStateWithLifecycle()
    val ideasState by viewModel.ideasState.collectAsStateWithLifecycle()
    val attachedBitmap by viewModel.attachedBitmap.collectAsStateWithLifecycle()
    val isSavingPost by viewModel.isSavingPost.collectAsStateWithLifecycle()

    val shopProfile: ShopProfile? = (shopState as? UiState.Success)?.data

    val localState by viewModel.workspaceState.collectAsStateWithLifecycle()
    val active = localState.current ?: return
    val photosByPath by viewModel.photoByPath.collectAsStateWithLifecycle()
    val photoBusy by viewModel.photoBusy.collectAsStateWithLifecycle()
    val assistantBusy by viewModel.assistantBusy.collectAsStateWithLifecycle()
    val briefSuggestion by viewModel.briefSuggestion.collectAsStateWithLifecycle()
    val briefError by viewModel.briefError.collectAsStateWithLifecycle()
    val aiConnectConfig by viewModel.aiConfig.collectAsStateWithLifecycle()
    var aiDialog by rememberSaveable(active.id) { mutableStateOf("") }
    if(aiConnectConfig.enabled) when(aiDialog) {
        "photos" -> AiPhotoshootDialog(viewModel){aiDialog=""}
        "gallery" -> AiGalleryDialog(viewModel){aiDialog=""}
        "brief" -> AiBriefDialog(viewModel){aiDialog=""}
        "content" -> AiContentDialog(viewModel){aiDialog=""}
    }
    val briefText = active.brief
    val confirmedOffer = active.offer
    var safeInputConfirmed by remember(active.id) { mutableStateOf(false) }
    LaunchedEffect(active.id, active.brief, active.offer, active.photos) { safeInputConfirmed = false }
    val selectedMask = active.platforms
    val selectedPlatforms = MarketingPlatform.entries.filter { selectedMask and (1 shl it.ordinal) != 0 }
    val drafts by viewModel.drafts.collectAsStateWithLifecycle()
    val generationNote by viewModel.generationNote.collectAsStateWithLifecycle()
    val busy = genState is AiGenState.Loading || genState is AiGenState.Streaming || photoBusy || assistantBusy
    val selectedCampaign = active.type
    val selectedLanguage = active.language
    val selectedTone = active.tone
    var editingIndex by remember(active.id) { mutableStateOf<Int?>(null) }
    var variantsIndex by remember(active.id) { mutableStateOf<Int?>(null) }
    variantsIndex?.let { i -> active.photos.getOrNull(i)?.let { photo ->
        PhotoVariantsDialog(viewModel, i, photo, onClose={ variantsIndex=null })
    }}
    var showAssistantConsent by remember { mutableStateOf(false) }
    var showPublish by remember { mutableStateOf(false) }
    var showSchedule by remember { mutableStateOf(false) }
    val step = active.resumeStep
    val scroll = rememberScrollState()
    LaunchedEffect(step, active.id) { scroll.scrollTo(0) }

    var scrollToResult by remember { mutableStateOf(false) }
    var resultOffset by remember { mutableStateOf(0) }
    LaunchedEffect(genState, resultOffset) {
        if (genState is AiGenState.Success && scrollToResult && resultOffset > 0) {
            scroll.animateScrollTo(resultOffset)
            scrollToResult = false
        }
    }
    val photoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_CAMPAIGN_PHOTOS)) { uris ->
        if (uris.isNotEmpty()) viewModel.addPhotos(uris)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        bitmap?.let { viewModel.addCameraPhoto(it) }
    }
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.editForm { it.copy(brief = listOf(it.brief, spoken).filter(String::isNotBlank).joinToString("\n").take(1500)) }
                viewModel.notifyMessage("Voice added. Check product names, prices and offers.")
            } else viewModel.notifyMessage("No speech recognized. Please try again.")
        }
    }
    editingIndex?.let { index ->
        val ref = active.photos.getOrNull(index)
        val bitmap = ref?.let { photosByPath[it.current] }
        if (bitmap != null && ref != null) {
            val original = remember(ref.original) { viewModel.workspace.bitmap(ref.original) ?: bitmap }
            PhotoStudioDialog(bitmap, original, onDismiss = { editingIndex = null }, onApply = { edited, done ->
                viewModel.applyPhoto(index, edited) { success -> done(success); if (success) editingIndex = null }
            })
        }
    }
    if(showAssistantConsent) AlertDialog(
        onDismissRequest={showAssistantConsent=false}, title={Text("AI brief assistant")},
        text={Text(if (com.example.BuildConfig.OFFLINE_PREVIEW) "Offline preview formats your brief locally. No Gemini request is made." else "Only non-personal product information will be sent to Gemini. Its free service may use input and responses to improve services. Check every fact, price and offer after AI organizes the text.")},
        confirmButton={TextButton({showAssistantConsent=false;viewModel.improveBrief(briefText)}){Text("Confirm and improve")}},
        dismissButton={TextButton({showAssistantConsent=false}){Text("Cancel")}}
    )
    briefSuggestion?.let { suggestion ->
        AlertDialog(
            onDismissRequest={viewModel.dismissBriefSuggestion()},
            title={Text(if(suggestion.fromAi) "Review AI suggestion" else "Review local formatting")},
            text={Column(Modifier.heightIn(max=340.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
                Text("Original",style=MaterialTheme.typography.titleSmall); Text(suggestion.original)
                Text("Suggested",style=MaterialTheme.typography.titleSmall); Text(suggestion.improved)
                Text("Check prices and all product facts before using.",style=MaterialTheme.typography.bodySmall)
            }},
            confirmButton={TextButton({viewModel.acceptBriefSuggestion()}){Text("Use suggestion")}},
            dismissButton={TextButton({viewModel.dismissBriefSuggestion()}){Text("Keep original")}}
        )
    }
    if(showPublish) PublishReviewDialog(viewModel,shopProfile,{showPublish=false})
    if(showSchedule) ScheduleCampaignDialog(viewModel,{showSchedule=false},onOpenCalendar)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text("Create campaign", style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                TextButton({viewModel.newLocalCampaign()},enabled=!busy){Text("New")}
                TextButton(onOpenWorkspace,enabled=!busy){Text("Drafts")}
            }
            Text("Editing locally • changes auto-save",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.secondary)
            Text("Add a product photo or describe your offer. Choose where you want to share.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val stepTitles = listOf("Product details", "Product photos", "Platforms", "Style & generate", "Review & publish")
            Text("Step $step of 5 • ${stepTitles[step-1]}", style=MaterialTheme.typography.titleMedium, modifier=Modifier.testTag("campaign_step"))
            LinearProgressIndicator(progress={step/5f},modifier=Modifier.fillMaxWidth())
            if(com.example.BuildConfig.OFFLINE_PREVIEW) Text("Preview • local templates; external AI Connect uses your own browser/app (no in-app cloud calls)",style=MaterialTheme.typography.labelSmall)
            // Main Campaign Generator Card
            if(step<5) ElevatedCard(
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
                    if(step==1){
                    Text(
                        text = "Product details",
                        style = MaterialTheme.typography.titleLarge
                    )

                    OutlinedTextField(
                        value = briefText,
                        onValueChange = { value -> viewModel.editForm { it.copy(brief = value.take(1500)) } },
                        enabled = !busy,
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
                        onValueChange = { value -> viewModel.editForm { it.copy(offer = value.take(30)) } },
                        enabled = !busy,
                        label = { Text("Exact offer / price (optional)") },
                        placeholder = { Text("e.g. ₹499 or 20% OFF") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        supportingText = { Text("Copied exactly onto your poster. Leave blank for no offer badge.") }
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            runCatching { voiceLauncher.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (selectedLanguage == PostLanguage.ENGLISH) "en-IN" else "hi-IN")
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Tell us about your product and offer")
                            }) }.onFailure { viewModel.notifyMessage("Voice recognition is unavailable on this device.") }
                        },enabled=!busy) {
                            Icon(Icons.Rounded.Mic,null,Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Speak details")
                        }
                        FilledTonalButton({if(com.example.BuildConfig.OFFLINE_PREVIEW) viewModel.formatBriefLocally(briefText) else showAssistantConsent=true},enabled=!busy&&briefText.isNotBlank()){
                            Icon(Icons.Rounded.AutoAwesome,null,Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(if(assistantBusy) "Organizing…" else if(com.example.BuildConfig.OFFLINE_PREVIEW) "Format details" else "AI improve")
                        }
                    }
                    if(briefError.isNotBlank()){
                        Text(briefError,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                        TextButton({viewModel.formatBriefLocally(briefText)},enabled=!busy&&briefText.isNotBlank()){Text("Format locally (no AI)")}
                    }
                    if(aiConnectConfig.enabled) OutlinedButton({aiDialog="brief"},enabled=!busy&&briefText.isNotBlank(),modifier=Modifier.fillMaxWidth().testTag("ai_connect_brief")){Text("Improve with my Gemini")}
                    Text("Voice uses your device's speech service. Check all numbers before continuing.",style=MaterialTheme.typography.bodySmall)
                    }
                    if(step==2){
                    Text("Product photos (${active.photos.size}/$MAX_CAMPAIGN_PHOTOS)",style=MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        OutlinedButton(onClick={photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))},enabled=!busy&&active.photos.size<MAX_CAMPAIGN_PHOTOS,modifier=Modifier.testTag("pick_photo_button")){
                            Icon(Icons.Rounded.AddPhotoAlternate,null,Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Add photos")
                        }
                        OutlinedButton(onClick={runCatching { cameraLauncher.launch(null) }.onFailure { viewModel.notifyMessage("Camera unavailable.") }},enabled=!busy&&active.photos.size<MAX_CAMPAIGN_PHOTOS){
                            Icon(Icons.Rounded.CameraAlt,null,Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Camera")
                        }
                    }
                    if(aiConnectConfig.enabled) {
                        Button({aiDialog="photos"},enabled=!busy,modifier=Modifier.fillMaxWidth().testTag("ai_connect_photos")){Text("AI Photoshoot with Gemini")}
                        OutlinedButton({aiDialog="gallery"},enabled=!busy,modifier=Modifier.fillMaxWidth().testTag("ai_connect_gallery")){Text("AI Gallery (${active.aiGallery.size} imported)")}
                    }
                    if(photoBusy) { LinearProgressIndicator(modifier=Modifier.fillMaxWidth()); Text("Preparing product photos and design options…") }
                    Text("Every new photo gets six local studio layouts (not generative photoshoots). Background removal uses on-device AI in the connected app when available.",style=MaterialTheme.typography.bodySmall)
                    if(active.photos.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        active.photos.forEachIndexed { index, photo ->
                            val bitmap = photosByPath[photo.current]
                            OutlinedCard(Modifier.width(138.dp)){
                                Column(Modifier.padding(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                    Box {
                                        if(bitmap!=null) Image(bitmap.asImageBitmap(),"Product photo ${index+1}",Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(10.dp)),contentScale=ContentScale.Crop)
                                        else Text("Photo unavailable. Remove or reselect.",Modifier.fillMaxWidth().height(96.dp),style=MaterialTheme.typography.bodySmall)
                                        Surface(modifier=Modifier.align(Alignment.TopEnd),shape=CircleShape,color=MaterialTheme.colorScheme.surface){
                                            IconButton({viewModel.removePhoto(index)},enabled=!busy,modifier=Modifier.size(32.dp).testTag("remove_photo_button")){
                                                Icon(Icons.Rounded.Close,"Remove photo",Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                    TextButton({variantsIndex=index},enabled=!busy&&active.photos.getOrNull(index)?.variants?.isNotEmpty()==true,modifier=Modifier.fillMaxWidth()){Text("6 designs")}
                                    TextButton({editingIndex=index},enabled=!busy&&bitmap!=null,modifier=Modifier.fillMaxWidth()){Text("AI edit")}
                                    TextButton({viewModel.makeCover(index)},enabled=!busy&&index!=0,modifier=Modifier.fillMaxWidth()){Text(if(index==0) "Cover" else "Make cover")}
                                }
                            }
                        }
                    }

                    }
                    if(step==3){
                    Text(
                        text = "Where do you want to share?",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${selectedPlatforms.size} selected", style = MaterialTheme.typography.labelMedium)
                        TextButton(onClick = { viewModel.editForm { it.copy(platforms = if (selectedPlatforms.size == MarketingPlatform.entries.size) 0 else (1 shl MarketingPlatform.entries.size) - 1) } }, enabled = !busy) {
                            Text(if (selectedPlatforms.size == MarketingPlatform.entries.size) "Clear all" else "Select all")
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MarketingPlatform.entries.forEach { platform ->
                            FilterChip(
                                selected = platform in selectedPlatforms,
                                onClick = { viewModel.editForm { it.copy(platforms = selectedMask xor (1 shl platform.ordinal)) } },
                                enabled = !busy,
                                label = { Text(platform.label) }
                            )
                        }
                    }

                    }
                    if(step==4){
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
                                onClick = { viewModel.editForm { it.copy(type = type) } },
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
                                onClick = { viewModel.editForm { it.copy(language = lang) } },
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
                                onClick = { viewModel.editForm { it.copy(tone = tone) } },
                                label = { Text(tone.label) }
                            )
                        }
                    }

                    if(aiConnectConfig.enabled) {
                        Button({aiDialog="content"},enabled=!busy&&selectedPlatforms.isNotEmpty()&&active.hasContent,modifier=Modifier.fillMaxWidth().testTag("ai_connect_content")){Text("AI Content Writer • My Gemini")}
                        Text("Use your own Gemini account, then import its response. No DukaanPost generation charge.",style=MaterialTheme.typography.bodySmall)
                    }
                    Text(if(com.example.BuildConfig.OFFLINE_PREVIEW) "This preview creates local template copy without a cloud request." else "Free AI: Google may use submitted product details, photos and responses to improve its services, including human review. Do not include names, phone numbers, customer data, people’s faces or confidential information. Your saved shop contact details are not sent automatically.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = safeInputConfirmed, onCheckedChange = { safeInputConfirmed = it }, enabled = !busy)
                        Text("I confirm this brief and photos contain only non-personal, non-confidential product information.", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton({ viewModel.saveLocalDraft(); onOpenWorkspace() },modifier=Modifier.fillMaxWidth(),enabled=!busy&&active.hasContent) { Text("Save Draft") }
                    Button(
                        onClick = {
                            safeInputConfirmed = false
                            scrollToResult = true
                            viewModel.generateCampaign(
                                brief = briefText,
                                confirmedOffer = confirmedOffer,
                                platforms = selectedPlatforms,
                                campaignType = selectedCampaign,
                                language = selectedLanguage,
                                tone = selectedTone
                            )
                        },
                        enabled = !busy && selectedPlatforms.isNotEmpty() && safeInputConfirmed,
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
                                    text = "Generate ${selectedPlatforms.size} campaign${if (selectedPlatforms.size == 1) "" else "s"}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        if(step>1) OutlinedButton({viewModel.setWizardStep(step - 1)},modifier=Modifier.weight(1f),enabled=!busy){Text("Back")}
                        if(step<4) Button({viewModel.setWizardStep(step + 1)},modifier=Modifier.weight(1f),enabled=!busy&&(step!=3||selectedPlatforms.isNotEmpty())){Text("Next")}
                    }
                    if(step<4) OutlinedButton({viewModel.saveLocalDraft();onOpenWorkspace()},modifier=Modifier.fillMaxWidth(),enabled=!busy&&active.hasContent){Text("Save Draft")}
                    if(step==4 && active.results.isNotEmpty() && !busy) TextButton({viewModel.setWizardStep(5)}){Text("Review existing results")}
                }
            }
            if(step==5 && genState !is AiGenState.Success) Button({viewModel.setWizardStep(4)}){Text("Back to campaign")}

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
            if (successDraft != null && step==5) {
                ElevatedCard(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { resultOffset = (it.positionInRoot().y + scroll.value).toInt().coerceAtLeast(1) }
                        .testTag("generated_result_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Text("Your campaigns",style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
                            TextButton({viewModel.setWizardStep(4)}){Text("Edit inputs")}
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            drafts.forEach { draft ->
                                FilterChip(
                                    selected = successDraft.platform == draft.platform,
                                    onClick = { viewModel.selectGeneratedDraft(draft.platform) },
                                    label = { Text(draft.platform.label) }
                                )
                            }
                        }
                        val brandLogo = remember(localState.brand.logo) { viewModel.workspace.bitmap(localState.brand.logo) }
                        val preview = remember(successDraft,attachedBitmap,shopProfile,brandLogo) {
                            PosterShareHelper.renderPosterBitmap(shopProfile?.shopName.orEmpty(),shopProfile?.city.orEmpty(),shopProfile?.contactPhone.orEmpty(),successDraft.offerBadge,successDraft.title,successDraft.callToAction,successDraft.posterTheme,attachedBitmap,brandLogo=brandLogo)
                        }
                        Image(preview.asImageBitmap(),"Campaign poster preview",Modifier.fillMaxWidth().height(285.dp).clip(RoundedCornerShape(14.dp)),contentScale=ContentScale.Fit)
                        if(!com.example.BuildConfig.OFFLINE_PREVIEW) ReportAiContent { reason -> viewModel.reportAiContent(successDraft, reason) }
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

                        listOf("Description" to successDraft.description,"SEO keywords" to successDraft.seoKeywords.joinToString(", "),"Poster copy" to successDraft.posterCopy,"Reel / Shorts script" to successDraft.videoScript).filter { it.second.isNotBlank() }.forEach { (label,value) ->
                            Text(label,style=MaterialTheme.typography.titleSmall);Text(value);TextButton({PosterShareHelper.copyToClipboard(context,label,value);viewModel.notifyMessage("$label copied")}){Text("Copy $label")}
                        }
                        if(successDraft.externalSource.isNotBlank()) Text("Imported via AI Connect — review all facts and photos before publishing.",style=MaterialTheme.typography.bodySmall)
                        if(aiConnectConfig.enabled) OutlinedButton({aiDialog="content"},enabled=!busy,modifier=Modifier.fillMaxWidth().testTag("ai_connect_edit_content")){Text("Edit / regenerate AI content")}
                        Button({showPublish=true},modifier=Modifier.fillMaxWidth(), enabled=!busy) { Text("Publish Now") }
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            OutlinedButton({viewModel.saveLocalDraft();onOpenWorkspace()},modifier=Modifier.weight(1f),enabled=!busy){Text("Save Draft")}
                            OutlinedButton({showSchedule=true},modifier=Modifier.weight(1f),enabled=!busy){Text("Schedule")}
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
                                Text(if (isSavingPost) "Saving…" else "Save to library")
                            }

                            OutlinedButton(
                                onClick = {
                                    val copyText = PosterShareHelper.formatShareableCopy(
                                        title = successDraft.title,
                                        caption = successDraft.caption,
                                        callToAction = successDraft.callToAction,
                                        hashtags = successDraft.hashtags,
                                        shopName = shopProfile?.shopName.orEmpty(),
                                        contactPhone = shopProfile?.contactPhone.orEmpty(),
                                        website = localState.brand.website, social = localState.brand.social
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
                                        contactPhone = shopProfile?.contactPhone.orEmpty(),
                                        website = localState.brand.website, social = localState.brand.social
                                    )
                                    runCatching { PosterShareHelper.shareTextOnly(context, shareText, successDraft.title) }.onSuccess { viewModel.notifyMessage("Share opened. Confirm the post in the selected app.") }.onFailure { viewModel.notifyMessage("Unable to open sharing.") }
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

            // Quick AI Campaign Ideas Strip
            if(step==1) ElevatedCard(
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
                                                    viewModel.editForm { it.copy(brief=idea.promptSummary,offer="",platforms=1 shl idea.platform.ordinal,type=idea.campaignType) }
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
                                                ReportAiContent { reason ->
                                                    viewModel.reportIdea(idea, reason)
                                                }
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

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

