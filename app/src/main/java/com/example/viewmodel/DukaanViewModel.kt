package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.MarketingAiService
import com.example.local.*
import com.example.util.CampaignPhotoTools
import android.net.Uri
import com.example.data.CampaignRepository
import com.example.model.AiGenState
import com.example.model.BrandTone
import com.example.model.CampaignIdea
import com.example.model.CampaignType
import com.example.model.GeneratedCampaignDraft
import com.example.model.MarketingPlatform
import com.example.model.MarketingPost
import com.example.model.PostLanguage
import com.example.model.PosterTheme
import com.example.model.ShopProfile
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "DukaanViewModel"
private const val STOP_TIMEOUT_MILLIS = 5000L

class DukaanViewModel(
    private val repository: CampaignRepository,
    private val aiService: MarketingAiService?,
    val currentUserId: String,
    private val appContext: Context
) : ViewModel() {

    val shopProfileState: StateFlow<UiState<ShopProfile?>> = repository.observeShopProfile(currentUserId)
        .map<ShopProfile?, UiState<ShopProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing shop profile", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load shop profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val postsState: StateFlow<UiState<List<MarketingPost>>> = repository.observePosts(currentUserId)
        .map<List<MarketingPost>, UiState<List<MarketingPost>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing saved posts", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load saved campaigns"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _generationState = MutableStateFlow<AiGenState>(AiGenState.Idle)
    val generationState: StateFlow<AiGenState> = _generationState.asStateFlow()

    private val _ideasState = MutableStateFlow<UiState<List<CampaignIdea>>>(UiState.Success(emptyList()))
    val ideasState: StateFlow<UiState<List<CampaignIdea>>> = _ideasState.asStateFlow()

    private val _selectedDraft = MutableStateFlow<GeneratedCampaignDraft?>(null)
    val selectedDraft: StateFlow<GeneratedCampaignDraft?> = _selectedDraft.asStateFlow()

    private val _attachedBitmap = MutableStateFlow<Bitmap?>(null)
    val attachedBitmap: StateFlow<Bitmap?> = _attachedBitmap.asStateFlow()

    private val _drafts = MutableStateFlow<List<GeneratedCampaignDraft>>(emptyList())
    val drafts: StateFlow<List<GeneratedCampaignDraft>> = _drafts.asStateFlow()
    private val _draftBitmap = MutableStateFlow<Bitmap?>(null)
    val draftBitmap: StateFlow<Bitmap?> = _draftBitmap.asStateFlow()
    private val _generationNote = MutableStateFlow("")
    val generationNote: StateFlow<String> = _generationNote.asStateFlow()

    private fun localPhoto(postId: String): File {
        require(postId.matches(Regex("[A-Za-z0-9_-]+")))
        val dir = File(appContext.filesDir, "campaign_photos/${currentUserId}").apply { mkdirs() }
        return File(dir, "$postId.jpg")
    }

    fun selectGeneratedDraft(platform: MarketingPlatform) {
        val draft = _drafts.value.firstOrNull { it.platform == platform } ?: return
        editingGenerated = true
        _selectedDraft.value = draft
        _draftBitmap.value = generatedPhoto
        _generationState.value = AiGenState.Success(draft)
    }

    private var generatedPhoto: Bitmap? = null
    private var editingGenerated = false

    private val _isSavingProfile = MutableStateFlow(false)
    val isSavingProfile: StateFlow<Boolean> = _isSavingProfile.asStateFlow()

    private val _isSavingPost = MutableStateFlow(false)
    val isSavingPost: StateFlow<Boolean> = _isSavingPost.asStateFlow()

    private val _actionMessage = MutableSharedFlow<String>()
    val actionMessage: SharedFlow<String> = _actionMessage.asSharedFlow()

    val workspace = LocalWorkspace(appContext, currentUserId)
    val workspaceState = workspace.state
    private val _photoState = MutableStateFlow<List<Bitmap>>(emptyList())
    val photoState = _photoState.asStateFlow()
    private val _photoBusy = MutableStateFlow(false)
    val photoBusy = _photoBusy.asStateFlow()
    private val _assistantBusy = MutableStateFlow(false)
    val assistantBusy = _assistantBusy.asStateFlow()

    init { restoreWorkspace() }

    private fun refreshPhotos() {
        val list = workspace.active.photos.mapNotNull { workspace.bitmap(it.current) }
        _photoState.value = list
        _attachedBitmap.value = CampaignPhotoTools.collage(list)
        if (editingGenerated) {
            generatedPhoto = _attachedBitmap.value
            _draftBitmap.value = generatedPhoto
        }
    }

    fun restoreWorkspace() {
        val local = workspace.active
        _drafts.value = local.results
        editingGenerated = true
        refreshPhotos()
        _selectedDraft.value = local.results.firstOrNull()
        _generationState.value = local.results.firstOrNull()?.let { AiGenState.Success(it) } ?: AiGenState.Idle
        _generationNote.value = ""
    }

    fun editForm(edit: (LocalCampaign) -> LocalCampaign) {
        if (_generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) return
        val old = workspace.active
        val next = edit(old)
        if (next == old) return
        workspace.updateActive { next.copy(results = emptyList(), shared = emptyList(), confirmed = emptyList()) }
        _drafts.value = emptyList()
        _selectedDraft.value = null
        _generationState.value = AiGenState.Idle
    }

    suspend fun prepareProductPhoto(bitmap: Bitmap): LocalPhoto = withContext(Dispatchers.IO) {
        val original = workspace.saveBitmap(bitmap)
        val cutout = if (com.example.BuildConfig.OFFLINE_PREVIEW) null else try {
            kotlinx.coroutines.withTimeoutOrNull(8000) { CampaignPhotoTools.removeBackground(bitmap) }
        } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
        val subject = cutout ?: bitmap
        val options = listOf(
            Triple("Enhanced original", 0, 0),
            Triple(if(cutout != null) "AI white studio" else "White frame", 0xfffafafa.toInt(), 800),
            Triple(if(cutout != null) "AI warm studio" else "Warm frame", 0xfff2e4d2.toInt(), 800),
            Triple(if(cutout != null) "AI indigo studio" else "Indigo frame", 0xff202952.toInt(), 800),
            Triple("Portrait story", 0xffe8eaf6.toInt(), 1000),
            Triple("Landscape banner", 0xffe0f2f1.toInt(), 520)
        )
        try {
            val variants=options.map { (label,color,height) ->
                val image = if(height==0) CampaignPhotoTools.enhance(bitmap, 6f, 1.06f)
                            else CampaignPhotoTools.framed(subject,color,800,height)
                try { LocalVariant(label,workspace.saveBitmap(image)) } finally { image.recycle() }
            }
            LocalPhoto(original, variants=variants)
        } finally { if(cutout != null && cutout !== bitmap) cutout.recycle() }
    }

    fun useVariant(index: Int, variant: LocalVariant) {
        if (_photoBusy.value || index !in workspace.active.photos.indices) return
        if (variant !in workspace.active.photos[index].variants) return
        workspace.updateActive { c -> c.copy(photos=c.photos.mapIndexed { i,p -> if(i==index) p.copy(edited=variant.path) else p },shared=emptyList(),confirmed=emptyList()) }
        refreshPhotos(); notifyMessage("Photo design selected.")
    }

    fun addVariantToCampaign(index: Int, variant: LocalVariant) {
        val source=workspace.active.photos.getOrNull(index) ?: return
        if (_photoBusy.value || variant !in source.variants) return
        if(workspace.active.photos.size>=MAX_CAMPAIGN_PHOTOS){notifyMessage("Campaign has five photos. Remove one first.");return}
        if(workspace.active.photos.any { it.current==variant.path }){notifyMessage("This design is already selected.");return}
        workspace.updateActive { c->c.copy(photos=c.photos+source.copy(edited=variant.path),shared=emptyList(),confirmed=emptyList()) }
        refreshPhotos();notifyMessage("Design added to campaign.")
    }

    fun addPhotos(uris: List<Uri>) {
        if (_photoBusy.value) return
        val campaignId = workspace.active.id
        val remaining = MAX_CAMPAIGN_PHOTOS - workspace.active.photos.size
        if (remaining <= 0) { notifyMessage("You can add up to five photos."); return }
        _photoBusy.value = true
        viewModelScope.launch {
            try {
                val added = withContext(Dispatchers.IO) {
                    uris.take(remaining).mapNotNull { uri ->
                        CampaignPhotoTools.read(appContext, uri)?.let { photo ->
                            try { prepareProductPhoto(photo) } finally { photo.recycle() }
                        }
                    }
                }
                if (workspace.active.id == campaignId && added.isNotEmpty()) {
                    workspace.updateActive { it.copy(photos = (it.photos + added).take(MAX_CAMPAIGN_PHOTOS), shared = emptyList(), confirmed = emptyList()) }
                    refreshPhotos()
                }
                notifyMessage(if (added.size == uris.size) "${added.size} photo(s) added — six design options each." else "${added.size} photo(s) added; remaining images could not be loaded or exceeded the limit.")
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { notifyMessage("Could not add photos. Check available storage.") }
            finally { _photoBusy.value = false }
        }
    }
    fun addCameraPhoto(bitmap: Bitmap) {
        if (_photoBusy.value || workspace.active.photos.size >= MAX_CAMPAIGN_PHOTOS) { notifyMessage("Photo limit reached."); return }
        _photoBusy.value = true
        val id = workspace.active.id
        viewModelScope.launch {
            try {
                val photo = withContext(Dispatchers.IO) { prepareProductPhoto(bitmap) }
                if (workspace.active.id == id) {
                    workspace.updateActive { it.copy(photos = it.photos + photo, shared = emptyList(), confirmed = emptyList()) }
                    refreshPhotos()
                    notifyMessage("Camera photo added — six design options ready.")
                }
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { notifyMessage("Could not save camera photo.") }
            finally { _photoBusy.value = false }
        }
    }
    fun removePhoto(index: Int) {
        if (_photoBusy.value || index !in workspace.active.photos.indices) return
        workspace.updateActive { c -> c.copy(photos = c.photos.filterIndexed { i, _ -> i != index }, shared = emptyList(), confirmed = emptyList()) }
        refreshPhotos(); workspace.pruneMedia(); notifyMessage("Photo removed.")
    }
    fun makeCover(index: Int) {
        if (index !in workspace.active.photos.indices) return
        workspace.updateActive { c -> c.copy(photos = listOf(c.photos[index]) + c.photos.filterIndexed { i, _ -> i != index }, shared = emptyList(), confirmed = emptyList()) }
        refreshPhotos(); notifyMessage("Cover photo updated.")
    }
    fun applyPhoto(index: Int, edited: Bitmap?) {
        if (_photoBusy.value || index !in workspace.active.photos.indices) return
        val campaignId = workspace.active.id
        val previous = workspace.active.photos[index]
        _photoBusy.value = true
        viewModelScope.launch {
            try {
                val path = if (edited == null) "" else withContext(Dispatchers.IO) { workspace.saveBitmap(edited, png = true) }
                if (workspace.active.id == campaignId && workspace.active.photos.getOrNull(index) == previous) {
                    workspace.updateActive { c -> c.copy(photos = c.photos.mapIndexed { i, photo -> if (i == index) photo.copy(edited = path) else photo }, shared = emptyList(), confirmed = emptyList()) }
                    refreshPhotos(); workspace.pruneMedia(); notifyMessage(if (edited == null) "Original restored." else "Photo updated.")
                }
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { notifyMessage("Could not save edited photo.") }
            finally { _photoBusy.value = false }
        }
    }
    fun newLocalCampaign() {
        if (_photoBusy.value || _generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) { notifyMessage("Wait for the current task."); return }
        runCatching {
            val profile = (shopProfileState.value as? UiState.Success)?.data
            workspace.newCampaign(LocalCampaign(language = PostLanguage.fromLabel(profile?.preferredLanguage), tone = BrandTone.fromLabel(profile?.brandTone)))
            restoreWorkspace()
        }.onFailure { notifyMessage(it.message ?: "Cannot create a draft.") }
    }
    fun openLocalCampaign(id: String): Boolean {
        if (_photoBusy.value || _assistantBusy.value || _generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) { notifyMessage("Wait for the current task."); return false }
        return runCatching { workspace.open(id); restoreWorkspace(); true }.getOrElse { notifyMessage("Draft unavailable."); false }
    }
    fun useLocalProduct(product: LocalProduct): Boolean {
        if (_photoBusy.value || _assistantBusy.value || _generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) { notifyMessage("Wait for the current task."); return false }
        return runCatching { workspace.productFromCampaign(product); restoreWorkspace(); true }.getOrElse { notifyMessage("Could not use product."); false }
    }
    fun selectedExportPhotos(): List<Bitmap> = if (editingGenerated) _photoState.value else listOfNotNull(_draftBitmap.value)
    fun saveLocalDraft() {
        if (!workspace.active.hasContent) { notifyMessage("Add product information or photos first."); return }
        workspace.updateActive { it }; notifyMessage("Draft saved on this device.")
    }
    fun improveBrief(brief: String) {
        if (_assistantBusy.value || brief.isBlank()) return
        val id = workspace.active.id
        _assistantBusy.value = true
        viewModelScope.launch {
            try {
                val result = aiService?.organizeBrief(brief) ?: brief.trim().lineSequence().filter { it.isNotBlank() }.joinToString("\n") { "• " + it.trim() }
                if (workspace.active.id == id && workspace.active.brief == brief) {
                    editForm { it.copy(brief = result.take(1500)) }
                    notifyMessage(if (aiService == null) "Preview: locally formatted brief." else "AI organized your brief. Verify every fact and offer before generating.")
                }
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { notifyMessage("AI assistant unavailable. You can still enter details manually.") }
            finally { _assistantBusy.value = false }
        }
    }
    fun setAttachedBitmap(bitmap: Bitmap?) {
        _attachedBitmap.value = bitmap
    }

    fun generateCampaign(
        brief: String,
        confirmedOffer: String,
        platforms: List<MarketingPlatform>,
        campaignType: CampaignType,
        language: PostLanguage,
        tone: BrandTone
    ) {
        if (_generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) return
        if (platforms.isEmpty()) {
            _generationState.value = AiGenState.Error("Select at least one platform.")
            return
        }
        if (brief.length > 1500) {
            _generationState.value = AiGenState.Error("Keep product details to 1,500 characters.")
            return
        }
        if (brief.isBlank() && confirmedOffer.isBlank() && _attachedBitmap.value == null) {
            _generationState.value = AiGenState.Error("Enter an offer or attach a product photo first.")
            return
        }
        val profile = (shopProfileState.value as? UiState.Success)?.data
        val photo = _attachedBitmap.value
        _generationState.value = AiGenState.Loading
        _generationNote.value = ""
        _drafts.value = emptyList()
        _selectedDraft.value = null
        _draftBitmap.value = null
        generatedPhoto = photo
        val localId = workspace.active.id
        editingGenerated = true
        viewModelScope.launch {
            _generationNote.value = "Creating ${platforms.distinct().size} selected campaign drafts together…"
            try {
                val result = aiService?.generateCampaigns(
                    brief = listOf(brief, confirmedOffer.takeIf { it.isNotBlank() }?.let { "Confirmed offer (use exactly): $it" }.orEmpty()).filter { it.isNotBlank() }.joinToString("\n"),
                    shopProfile = profile, platforms = platforms,
                    campaignType = campaignType, language = language, tone = tone, productBitmap = photo,
                    onStreamProgress = { chars -> _generationState.value = AiGenState.Streaming(chars) }
                ) ?: platforms.distinct().map { platform -> GeneratedCampaignDraft(
                    title = brief.lineSequence().firstOrNull { it.isNotBlank() }?.take(80) ?: "Product spotlight",
                    offerBadge = confirmedOffer, caption = listOf(brief, confirmedOffer).filter { it.isNotBlank() }.joinToString("\n"),
                    callToAction = "Contact the shop for details.", hashtags = emptyList(), marketingTip = "Offline preview template — not Gemini-generated.",
                    platform = platform, campaignType = campaignType, language = language) }
                _drafts.value = result.map { it.copy(offerBadge = confirmedOffer.trim().take(30), posterTheme = PosterTheme.entries.firstOrNull { theme -> theme.label == workspace.state.value.brand.accent } ?: it.posterTheme) }
                if (workspace.active.id == localId) workspace.updateActive { it.copy(results = _drafts.value, shared = emptyList(), confirmed = emptyList()) }
                val first = _drafts.value.firstOrNull()
                if (first == null) {
                    _generationState.value = AiGenState.Error("No suitable campaign was returned. Try a clear, lawful product brief.")
                    _generationNote.value = ""
                } else {
                    selectGeneratedDraft(first.platform)
                    val missing = platforms.distinct().filter { platform -> result.none { it.platform == platform } }
                    _generationNote.value = if (missing.isEmpty()) "" else "Not generated: ${missing.joinToString { it.label }}. Other drafts are ready."
                }
            } catch (e: TimeoutCancellationException) {
                _generationState.value = AiGenState.Error("Generation timed out. Try fewer platforms or retry.")
                _generationNote.value = ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Campaign batch failed: ${e.javaClass.simpleName}")
                _generationState.value = AiGenState.Error("Could not generate campaigns. Check your connection and try again.")
                _generationNote.value = ""
            }
        }
    }

    fun sparkWeeklyIdeas() {
        viewModelScope.launch {
            _ideasState.value = UiState.Loading
            try {
                val ideas = aiService?.generateQuickIdeas() ?: listOf(CampaignIdea("New arrival spotlight", CampaignType.PRODUCT_SPOTLIGHT, MarketingPlatform.WHATSAPP, "Show a new product and its verified offer."))
                _ideasState.value = UiState.Success(ideas)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Ideas generation timed out", e)
                _ideasState.value = UiState.Error("Ideas request timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Ideas generation failed: ${e.javaClass.simpleName}")
                _ideasState.value = UiState.Error("Could not generate ideas. Check connection or AI setup and try again.")
            }
        }
    }

    fun updateCurrentDraft(
        title: String = _selectedDraft.value?.title.orEmpty(),
        offerBadge: String = _selectedDraft.value?.offerBadge.orEmpty(),
        caption: String = _selectedDraft.value?.caption.orEmpty(),
        callToAction: String = _selectedDraft.value?.callToAction.orEmpty(),
        posterTheme: PosterTheme = _selectedDraft.value?.posterTheme ?: PosterTheme.TERRACOTTA
    ) {
        val current = _selectedDraft.value ?: return
        val updated = current.copy(
            title = title,
            offerBadge = offerBadge,
            caption = caption,
            callToAction = callToAction,
            posterTheme = posterTheme
        )
        _selectedDraft.value = updated
        if (editingGenerated) {
            _drafts.value = _drafts.value.map { if (it.platform == updated.platform) updated else it }
            workspace.updateActive { it.copy(results = _drafts.value, shared = emptyList(), confirmed = emptyList()) }
            if (_generationState.value is AiGenState.Success) _generationState.value = AiGenState.Success(updated)
        }
    }

    fun loadPostIntoPoster(post: MarketingPost) {
        if (_generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) return
        editingGenerated = false
        _draftBitmap.value = null
        val photo = runCatching { BitmapFactory.decodeFile(localPhoto(post.id).absolutePath) }.getOrNull()
        _draftBitmap.value = photo
        _selectedDraft.value = GeneratedCampaignDraft(
            title = post.title,
            offerBadge = post.offerBadge,
            caption = post.caption,
            callToAction = post.callToAction,
            hashtags = post.hashtags,
            marketingTip = "Loaded from saved library.",
            platform = MarketingPlatform.fromRaw(post.platform),
            campaignType = CampaignType.fromRaw(post.campaignType),
            language = PostLanguage.fromLabel(post.language),
            posterTheme = PosterTheme.fromRaw(post.posterTheme)
        )
    }

    fun saveDraftToLibrary(draft: GeneratedCampaignDraft) {
        if (_isSavingPost.value) return
        val profile = (shopProfileState.value as? UiState.Success)?.data
        val photo = if (editingGenerated) generatedPhoto else _draftBitmap.value
        _isSavingPost.value = true
        viewModelScope.launch {
            val post = MarketingPost(
                userId = currentUserId,
                title = draft.title,
                platform = draft.platform.name,
                campaignType = draft.campaignType.name,
                language = draft.language.label,
                offerBadge = draft.offerBadge,
                caption = draft.caption,
                callToAction = draft.callToAction,
                hashtags = draft.hashtags,
                posterTheme = draft.posterTheme.name,
                shopNameSnapshot = profile?.shopName.orEmpty(),
                favorite = false
            )
            val result = repository.savePost(post)
            if (result.isSuccess) {
                val photoSaved = if (photo == null) true else withContext(Dispatchers.IO) {
                    runCatching {
                        localPhoto(result.getOrThrow()).outputStream().use {
                            check(photo.compress(Bitmap.CompressFormat.JPEG, 94, it))
                        }
                    }.isSuccess
                }
                _isSavingPost.value = false
                _actionMessage.emit(if (photoSaved) "Campaign saved. Photos stay on this device." else "Text saved, but photo could not be saved on this device.")
            } else {
                _isSavingPost.value = false
                _actionMessage.emit(result.exceptionOrNull()?.localizedMessage ?: "Failed to save campaign.")
            }
        }
    }

    fun toggleFavorite(post: MarketingPost) {
        viewModelScope.launch {
            val result = repository.toggleFavorite(post.id, !post.favorite)
            if (result.isFailure) {
                _actionMessage.emit(result.exceptionOrNull()?.localizedMessage ?: "Could not update favorite.")
            } else { _actionMessage.emit(if (post.favorite) "Removed from favourites." else "Added to favourites.") }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            val result = repository.deletePost(postId)
            if (result.isSuccess) {
                withContext(Dispatchers.IO) { runCatching { localPhoto(postId).delete() } }
                _actionMessage.emit("Campaign deleted.")
            } else {
                _actionMessage.emit(result.exceptionOrNull()?.localizedMessage ?: "Failed to delete campaign.")
            }
        }
    }

    fun saveShopProfile(profile: ShopProfile, onSaved: () -> Unit = {}) {
        if (_isSavingProfile.value) return
        _isSavingProfile.value = true
        viewModelScope.launch {
            val result = repository.saveShopProfile(profile)
            _isSavingProfile.value = false
            if (result.isSuccess) {
                onSaved()
                _actionMessage.emit("Shop profile saved successfully!")
            } else {
                _actionMessage.emit(result.exceptionOrNull()?.localizedMessage ?: "Failed to save shop profile.")
            }
        }
    }

    suspend fun deleteOwnedAccountData() {
        check(!_isSavingPost.value && !_isSavingProfile.value && _generationState.value !is AiGenState.Loading && _generationState.value !is AiGenState.Streaming) { "Wait for your current task to finish." }
        repository.deleteOwnedAccountData(currentUserId)
        withContext(Dispatchers.IO) {
            val directory = File(appContext.filesDir, "campaign_photos/$currentUserId")
            check(!directory.exists() || directory.deleteRecursively()) { "Could not remove local saved photos." }
            com.example.local.PostReminder.cancelAll(appContext, currentUserId)
            workspace.clear()
        }
        _drafts.value = emptyList()
        _selectedDraft.value = null
        _draftBitmap.value = null
        _attachedBitmap.value = null
        generatedPhoto = null
        _generationState.value = AiGenState.Idle
    }

    suspend fun reportAiContent(draft: GeneratedCampaignDraft, reason: String): Boolean =
        submitReport(draft.platform.name, reason, listOf(draft.title, draft.caption, draft.callToAction).joinToString("\n"))

    suspend fun reportIdea(idea: CampaignIdea, reason: String): Boolean =
        submitReport(idea.platform.name, reason, idea.title + "\n" + idea.promptSummary)

    private suspend fun submitReport(platform: String, reason: String, text: String): Boolean {
        return try {
            repository.submitContentReport(platform, reason, text)
            _actionMessage.emit("Report sent for review. Thank you.")
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _actionMessage.emit("Report could not be sent. Please try again.")
            false
        }
    }

    fun notifyMessage(message: String) {
        viewModelScope.launch {
            _actionMessage.emit(message)
        }
    }
}

