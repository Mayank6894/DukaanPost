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
import com.example.data.DukaanRepository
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
    private val repository: DukaanRepository,
    private val aiService: MarketingAiService,
    private val currentUserId: String,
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
        if (brief.isBlank() && _attachedBitmap.value == null) {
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
        editingGenerated = true
        viewModelScope.launch {
            _generationNote.value = "Creating ${platforms.distinct().size} selected campaign drafts together…"
            try {
                val result = aiService.generateCampaigns(
                    brief = listOf(brief, confirmedOffer.takeIf { it.isNotBlank() }?.let { "Confirmed offer (use exactly): $it" }.orEmpty()).filter { it.isNotBlank() }.joinToString("\n"),
                    shopProfile = profile, platforms = platforms,
                    campaignType = campaignType, language = language, tone = tone, productBitmap = photo,
                    onStreamProgress = { chars -> _generationState.value = AiGenState.Streaming(chars) }
                )
                _drafts.value = result.map { it.copy(offerBadge = confirmedOffer.trim().take(30)) }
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
                Log.w(TAG, "Campaign batch failed", e)
                _generationState.value = AiGenState.Error("Could not generate campaigns. Check your connection and try again.")
                _generationNote.value = ""
            }
        }
    }

    fun sparkWeeklyIdeas() {
        val profile = (shopProfileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            _ideasState.value = UiState.Loading
            try {
                val ideas = aiService.generateQuickIdeas(profile)
                _ideasState.value = UiState.Success(ideas)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Ideas generation timed out", e)
                _ideasState.value = UiState.Error("Ideas request timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Ideas generation failed", e)
                _ideasState.value = UiState.Error(e.localizedMessage ?: "Could not generate ideas.")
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
            }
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

    fun saveShopProfile(profile: ShopProfile) {
        viewModelScope.launch {
            _isSavingProfile.value = true
            val result = repository.saveShopProfile(profile)
            _isSavingProfile.value = false
            if (result.isSuccess) {
                _actionMessage.emit("Shop profile updated!")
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

